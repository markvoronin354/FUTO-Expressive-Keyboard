package org.futo.inputmethod.latin.uix.actions

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.futo.inputmethod.latin.uix.ActionInputTransaction
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.PREFER_BLUETOOTH
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.utils.ModelOutputSanitizer
import org.futo.voiceinput.shared.ModelDoesNotExistException
import org.futo.voiceinput.shared.RecognizerView
import org.futo.voiceinput.shared.RecognizerViewListener
import org.futo.voiceinput.shared.types.ModelLoader
import org.futo.voiceinput.shared.ui.MicrophoneDeviceState
import java.util.Locale

/**
 * Voice input without its own panel, like Gboard's mic: the first tap on the mic button starts
 * recording, the second tap stops it and inserts the text. Long-pressing the button cancels.
 *
 * The recognizer is the same one the panel uses ([RecognizerView]); it just is never drawn. The
 * only feedback is [phase], which the action bar shows by morphing the mic button's shape.
 *
 * Whenever something needs the panel (no model installed, no microphone permission, the model
 * failing to load) the session hands over to the normal voice input window.
 */
object InlineVoiceInput {
    enum class Phase {
        Idle,

        /** Recognizer is being created / the model is loading. */
        Starting,

        /** Listening. */
        Recording,

        /** Stopped listening, the text is being decoded. */
        Processing
    }

    /** Read from composables to animate the mic button. */
    val phase: MutableState<Phase> = mutableStateOf(Phase.Idle)

    private fun setPhase(p: Phase) {
        android.util.Log.d("InlineVoiceInput", "phase ${phase.value} -> $p")
        phase.value = p
    }

    private const val MIN_PROCESSING_MS = 400L

    private var session: Session? = null

    val isActive: Boolean get() = session != null

    /**
     * Handles a press of the mic button. Returns false if no inline session could be started
     * and the caller should open the normal voice input window instead.
     */
    fun press(
        manager: KeyboardManagerForAction,
        state: VoiceInputPersistentState,
        model: ModelLoader?,
        locales: List<Locale>,
        openPanel: () -> Unit,
        keepScreenOn: (Boolean) -> Unit
    ): Boolean {
        if (session != null) {
            tapWhileActive()
            return true
        }

        if (model == null) return false

        session = Session(manager, state, model, locales, openPanel, keepScreenOn).also { it.begin() }
        keepScreenOn(true)
        setPhase(Phase.Starting)
        return true
    }

    /**
     * A tap on the mic button while a session is running. The action bar calls this directly:
     * while a session holds the input transaction, key events are swallowed by it and never
     * reach [press].
     */
    fun tapWhileActive() {
        val current = session ?: return
        when (phase.value) {
            // Tapping while it's still starting up just aborts
            Phase.Starting -> cancel()
            Phase.Recording -> current.finish()
            // Decoding is already running, nothing to do
            else -> {}
        }
    }

    /** Stop recording and throw the audio away. */
    fun cancel() {
        val s = session ?: return
        session = null
        setPhase(Phase.Idle)
        s.keepScreenOn(false)
        s.abort()
    }

    private fun sessionEnded(s: Session) {
        if (session === s) {
            session = null
            setPhase(Phase.Idle)
            s.keepScreenOn(false)
        }
    }

    private class Session(
        val manager: KeyboardManagerForAction,
        val state: VoiceInputPersistentState,
        val model: ModelLoader,
        val locales: List<Locale>,
        val openPanel: () -> Unit,
        val keepScreenOn: (Boolean) -> Unit
    ) : RecognizerViewListener {
        private val context = manager.getContext()
        private val inputTransaction: ActionInputTransaction = manager.createInputTransaction()

        /** Makes starting the recognizer (background thread) and aborting it (main thread) atomic. */
        private val startLock = Any()

        @Volatile private var shouldPlaySounds = false
        @Volatile private var recognizerView: RecognizerView? = null
        @Volatile private var recordingBegan = false
        @Volatile private var wasFinished = false
        @Volatile private var aborted = false
        @Volatile private var handedOver = false
        private var initJob: Job? = null
        private var processingSince = 0L

        /** Keeps the decoding indicator on screen long enough to be seen, even if decoding is instant. */
        private suspend fun holdProcessingIndicator() {
            // The phase belongs to whichever session is current
            if (session !== this || phase.value != Phase.Processing) return
            val remaining = MIN_PROCESSING_MS - (System.currentTimeMillis() - processingSince)
            if (remaining > 0) delay(remaining)
        }

        fun begin() {
            initJob = manager.getLifecycleScope().launch(Dispatchers.Default) {
                yield()
                val (settings, sounds) = loadRecognizerSettings(context, state, model, locales)
                shouldPlaySounds = sounds

                yield()
                val view = try {
                    RecognizerView(
                        context = context,
                        listener = this@Session,
                        settings = settings,
                        lifecycleScope = manager.getLifecycleScope(),
                        modelManager = state.modelManager
                    )
                } catch (e: ModelDoesNotExistException) {
                    handOver()
                    return@launch
                }

                synchronized(startLock) {
                    // A view that was never started holds nothing that needs releasing
                    if (aborted) return@launch

                    recognizerView = view
                    view.reset()
                    view.start()
                }
            }
        }

        /** The user tapped again: stop listening and decode what was said. */
        fun finish() {
            recognizerView?.finish()
        }

        /** Listening stopped: the user tapped, silence was detected or the time limit was hit. */
        override fun processing() {
            if (session !== this) return
            processingSince = System.currentTimeMillis()
            setPhase(Phase.Processing)
        }

        /** Throw everything away. */
        fun abort() {
            synchronized(startLock) {
                aborted = true
                initJob?.cancel()
                recognizerView?.cancel()
            }
            state.modelManager.cancelAll()
            inputTransaction.cancel()
        }

        /** Give up on the inline route and show the regular voice input window. */
        private fun handOver() {
            if (handedOver) return
            handedOver = true
            manager.getLifecycleScope().launch(Dispatchers.Main) {
                // Cancelled in the meantime: don't pop the panel open
                if (session !== this@Session) return@launch
                abort()
                sessionEnded(this@Session)
                openPanel()
            }
        }

        override fun cancelled() {
            if (wasFinished || handedOver) return

            // Cancelled before listening ever began: the model or the microphone isn't usable,
            // and the panel is where that gets explained.
            if (!recordingBegan && !aborted) {
                handOver()
                return
            }

            manager.getLifecycleScope().launch(Dispatchers.Main) {
                if (!aborted) holdProcessingIndicator()
                if (!aborted && shouldPlaySounds) state.soundPlayer?.playCancelSound()
                inputTransaction.cancel()
                sessionEnded(this@Session)
            }
        }

        override fun recordingStarted(device: MicrophoneDeviceState) {
            recordingBegan = true
            manager.getLifecycleScope().launch(Dispatchers.Main) {
                if (session === this@Session && phase.value == Phase.Starting) {
                    setPhase(Phase.Recording)
                }
            }

            if (shouldPlaySounds) {
                state.soundPlayer?.playStartSound()
            }

            if (device.bluetoothAvailable) {
                manager.getLifecycleScope().launch {
                    context.setSetting(PREFER_BLUETOOTH, device.bluetoothActive)
                }
            }
        }

        override fun finished(result: String) {
            wasFinished = true

            manager.getLifecycleScope().launch(Dispatchers.Main) {
                if (!aborted) holdProcessingIndicator()
                if (!aborted) {
                    val sanitized = ModelOutputSanitizer.sanitize(result, inputTransaction.textContext)
                    inputTransaction.commit(sanitized)
                    manager.announce(result)
                }
                sessionEnded(this@Session)
            }
        }

        override fun partialResult(result: String) {
            if (aborted) return
            manager.getLifecycleScope().launch(Dispatchers.Main) {
                val sanitized = ModelOutputSanitizer.sanitize(result, inputTransaction.textContext)
                inputTransaction.updatePartial(sanitized)
            }
        }

        override fun requestPermission(onGranted: () -> Unit, onRejected: () -> Unit): Boolean {
            // No microphone permission yet: the panel is what shows the permission error.
            handOver()
            return false
        }

        override fun openSettings() {
            handOver()
        }
    }
}
