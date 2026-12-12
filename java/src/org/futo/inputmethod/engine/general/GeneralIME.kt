package org.futo.inputmethod.engine.general

import android.os.Build
import android.os.Looper
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.futo.inputmethod.annotations.UsedForTesting
import org.futo.inputmethod.engine.ExpandableSuggestionBarConfiguration
import org.futo.inputmethod.engine.GlobalIMEMessage
import org.futo.inputmethod.engine.IMEHelper
import org.futo.inputmethod.engine.IMEInterface
import org.futo.inputmethod.engine.IMEMessage
import org.futo.inputmethod.engine.NonExpandableSuggestionBar
import org.futo.inputmethod.event.Event
import org.futo.inputmethod.event.InputTransaction
import org.futo.inputmethod.keyboard.KeyboardSwitcher
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.Dictionary
import org.futo.inputmethod.latin.DictionaryFacilitator
import org.futo.inputmethod.latin.DictionaryFacilitatorProvider
import org.futo.inputmethod.latin.NgramContext
import org.futo.inputmethod.latin.RichInputMethodManager
import org.futo.inputmethod.latin.Subtypes.switchToNextLanguage
import org.futo.inputmethod.latin.SuggestedWords
import org.futo.inputmethod.latin.SuggestedWords.SuggestedWordInfo
import org.futo.inputmethod.latin.SuggestionBlacklist
import org.futo.inputmethod.latin.WordComposer
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.common.InputPointers
import org.futo.inputmethod.latin.inputlogic.InputLogic
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.suggestions.SuggestionStripViewAccessor
import org.futo.inputmethod.latin.uix.CursorLoupeText
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.throwIfDebug
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.isDirectBootUnlocked
import org.futo.inputmethod.latin.utils.AsyncResultHolder
import org.futo.inputmethod.latin.xlm.LanguageModelFacilitator
import org.futo.inputmethod.v2keyboard.KeyboardLayoutSetV2
import java.util.concurrent.atomic.AtomicInteger

interface WordLearner {
    fun addToHistory(
        word: String,
        wasCapitalized: Boolean,
        ngramContext: NgramContext,
        timestamp: Long,
        blockOffensive: Boolean,
        importance: Int
    )

    fun removeFromHistory(
        word: String,
        ngramContext: NgramContext,
        timestamp: Long,
        eventType: Int
    )
}

interface OnGetSuggestedWordsCallbackWithInputStyle {
    fun onGetSuggestedWords(suggestedWords: SuggestedWords, inputStyle: Int, sequenceNumber: Int)
}

val UseExpandableSuggestionsForGeneralIME = SettingsKey(
    booleanPreferencesKey("use_expandable_suggestions_for_generalime"),
    false
)

/** How far ahead a dragged selection can be moved in one step (the end of the text, usually). */
private const val DRAG_LOOKAHEAD = 10_000
/** How much text around dropped text is read to tidy its spaces. */
private const val DRAG_TIDY_CONTEXT = 1_000

/** With text selected, moving the cursor with the space bar moves the selected text. */
val DragSelectedTextSetting = SettingsKey(
    booleanPreferencesKey("drag_selected_text"),
    false
)

/**
 * General IME implementation that works for Latin-based languages and some
 * more: Cyrillic, Hangul (with combiner), etc.
 *
 * Uses BinaryDictionary, etc
 */
class GeneralIME(val helper: IMEHelper) : IMEInterface, WordLearner, SuggestionStripViewAccessor, OnGetSuggestedWordsCallbackWithInputStyle {
    private val TAG = "GeneralIME"
    private val context = helper.context

    private val availabilityListener =
        object : DictionaryFacilitator.DictionaryInitializationListener {
            override fun onUpdateMainDictionaryAvailability(isMainDictionaryAvailable: Boolean) {
                helper.updateGestureAvailability(isGestureHandlingAvailable())
                updateSuggestions(SuggestedWords.INPUT_STYLE_TYPING)

                dictionaryFacilitator.updateSwipeLayoutAndDictsIfNeeded(
                    Settings.getInstance().current,
                    helper.keyboardSwitcher.keyboard
                )
            }
        }

    private val dictionaryFacilitator: DictionaryFacilitator =
        DictionaryFacilitatorProvider.getDictionaryFacilitator(
            false /* isNeededForSpellChecking */
        )

    private val inputLogic: InputLogic = InputLogic(
        helper, this, dictionaryFacilitator,
        this
    )

    private val settings = Settings.getInstance()

    private val suggestionBlacklist = SuggestionBlacklist(
        settings,
        context,
        helper.lifecycleScope
    )

    private val languageModelFacilitator = LanguageModelFacilitator(
        context = context,
        inputLogic = inputLogic,
        dictionaryFacilitator = dictionaryFacilitator,
        settings = settings,
        keyboardSwitcher = KeyboardSwitcher.getInstance(),
        lifecycleScope = helper.lifecycleScope,
        suggestionBlacklist = suggestionBlacklist,
        suggestedWordsCallback = this
    )

    override fun addToHistory(
        word: String,
        wasCapitalized: Boolean,
        ngramContext: NgramContext,
        timestamp: Long,
        blockOffensive: Boolean,
        importance: Int
    ) {
        val isWordBlacklisted = SuggestionBlacklist.getCapitalVariants(word, settings.current.mLocale).any { !suggestionBlacklist.isWordOk(it) }
        if(isWordBlacklisted) return

        dictionaryFacilitator.addToUserHistory(
            word, wasCapitalized,
            ngramContext, timestamp,
            blockOffensive
        )

        if (settings.current.mTransformerPredictionEnabled) {
            languageModelFacilitator.addToHistory(
                word, wasCapitalized,
                ngramContext, timestamp,
                blockOffensive, importance
            )
        }
    }

    override fun removeFromHistory(
        word: String,
        ngramContext: NgramContext,
        timestamp: Long,
        eventType: Int
    ) {
        dictionaryFacilitator.unlearnFromUserHistory(
            word, ngramContext, timestamp, eventType
        )

        if (settings.current.mTransformerPredictionEnabled) {
            languageModelFacilitator.unlearnFromHistory(
                word, ngramContext, timestamp, eventType
            )
        }
    }


    fun resetDictionaryFacilitator(force: Boolean = false, reloadAllDicts: Boolean = false) {
        if(!context.isDirectBootUnlocked) return

        val settings = settings.current

        val locales = settings.mInputAttributes.mLocaleOverride?.let {
            listOf(it)
        } ?: RichInputMethodManager.getInstance().currentSubtypeLocales
        if ((!force)
            && dictionaryFacilitator.isForLocales(locales)
            && dictionaryFacilitator.isForAccount(settings.mAccount)
        ) {
            return
        }

        dictionaryFacilitator.resetDictionaries(
            context,
            locales, settings.mUseContactsDict,
            settings.mUsePersonalizedDicts,
            reloadAllDicts,
            settings.mAccount, "",  /* dictNamePrefix */
            availabilityListener /* DictionaryInitializationListener */
        )

        if (settings.mAutoCorrectionEnabledPerUserSettings) {
            inputLogic.mSuggest.setAutoCorrectionThreshold(
                settings.mAutoCorrectionThreshold
            )
        }
        inputLogic.mSuggest.setPlausibilityThreshold(
            settings.mPlausibilityThreshold
        )
    }

    override fun onCreate() {
        languageModelFacilitator.launchProcessor()
        if (context.isDirectBootUnlocked) onDeviceUnlocked()

        suggestionBlacklist.init()

        helper.lifecycleScope.launch {
            GlobalIMEMessage.collect { message ->
                when(message) {
                    IMEMessage.ReloadResources -> withContext(Dispatchers.Main) {
                        resetDictionaryFacilitator(force = true, reloadAllDicts = true)
                    }
                    else -> {}
                }
            }
        }
    }

    override fun onDestroy() {
        dictionaryFacilitator.closeDictionaries()
        languageModelFacilitator.saveHistoryLog()

        runBlocking {
            languageModelFacilitator.destroyModel()
            languageModelFacilitator.close()
        }
    }

    override fun onDeviceUnlocked() {
        languageModelFacilitator.loadHistoryLog()
    }

    private val expandableExpandableCfg = ExpandableSuggestionBarConfiguration(true, false)
    private var expandableCfg: ExpandableSuggestionBarConfiguration = NonExpandableSuggestionBar
    override fun onStartInput() {
        expandableCfg = if(helper.context.getSetting(UseExpandableSuggestionsForGeneralIME)) {
            expandableExpandableCfg
        } else {
            NonExpandableSuggestionBar
        }

        resetDictionaryFacilitator()
        setNeutralSuggestionStrip()
        dictionaryFacilitator.onStartInput()
        languageModelFacilitator.onStartInput()
        inputLogic.startInput(
            RichInputMethodManager.getInstance().combiningRulesExtraValueOfCurrentSubtype,
            settings.current
        )

        cancelSync()
        endCursorGesture(drop = false)
    }

    var dictSyncJob: Job? = null
    private fun delayedSync() {
        if (!context.isDirectBootUnlocked) return

        dictSyncJob?.cancel()
        dictSyncJob = helper.lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                delay(5000L)
                withContext(Dispatchers.Main) {
                    dictionaryFacilitator.flushUserHistoryDictionaries()
                    languageModelFacilitator.saveHistoryLog()
                }
            }
        }
    }

    private fun cancelSync() {
        dictSyncJob?.cancel()
    }

    override fun onOrientationChanged() {
        inputLogic.onOrientationChange(settings.current)
    }

    override fun onFinishInput() {
        endCursorGesture(drop = false)
        inputLogic.finishInput()
        dictionaryFacilitator.onFinishInput(context)
        updateSuggestionJob?.cancel()
        delayedSync()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        composingSpanStart: Int,
        composingSpanEnd: Int
    ) {
        inputLogic.onUpdateSelection(
            oldSelStart, oldSelEnd,
            newSelStart, newSelEnd,
            composingSpanStart, composingSpanEnd,
            Settings.getInstance().current
        )
    }

    override fun isGestureHandlingAvailable(): Boolean =
        dictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()

    private fun onEventInternal(event: Event, ignoreSuggestionUpdate: Boolean = false) {
        helper.requestCursorUpdate()

        val cursorBefore = inputLogic.mConnection.mExpectedSelStart

        val inputTransaction = when (event.eventType) {
            Event.EVENT_TYPE_INPUT_KEYPRESS,
            Event.EVENT_TYPE_INPUT_KEYPRESS_RESUMED -> {
                inputLogic.onCodeInput(
                    settings.current,
                    event,
                    helper.keyboardShiftMode,
                    helper.currentKeyboardScriptId
                )
            }

            Event.EVENT_TYPE_SOFTWARE_GENERATED_STRING -> {
                inputLogic.onTextInput(
                    settings.current,
                    event,
                    helper.keyboardShiftMode
                )
            }

            Event.EVENT_TYPE_SUGGESTION_PICKED -> {
                inputLogic.onPickSuggestionManually(
                    settings.current,
                    event.mSuggestedWordInfo!!,
                    helper.keyboardShiftMode,
                    helper.currentKeyboardScriptId
                )
            }

            Event.EVENT_TYPE_DOWN_UP_KEYEVENT -> {
                inputLogic.sendDownUpKeyEvent(
                    event.mKeyCode,
                    event.mX
                )
                InputTransaction(
                    settings.current,
                    event,
                    System.currentTimeMillis(),
                    0,
                    0
                ).apply { setRequiresUpdateSuggestions() }
            }

            Event.EVENT_TYPE_NOT_HANDLED -> { null }

            Event.EVENT_TYPE_TOGGLE -> { null }

            Event.EVENT_TYPE_MODE_KEY -> { null }

            Event.EVENT_TYPE_GESTURE -> { null }

            Event.EVENT_TYPE_CURSOR_MOVE -> { null }
            else -> { null }
        }

        inputLogic.mConnection.send()

        val cursorAfter = inputLogic.mConnection.mExpectedSelStart

        inputLogic.afterEventCursorDelta(cursorBefore, cursorAfter - cursorBefore)

        when(inputTransaction?.requiredShiftUpdate) {
            InputTransaction.SHIFT_UPDATE_LATER,
            InputTransaction.SHIFT_UPDATE_NOW ->
                helper.keyboardSwitcher.requestUpdatingShiftState(getCurrentAutoCapsState())
        }

        if(inputTransaction?.requiresUpdateSuggestions() == true && !ignoreSuggestionUpdate) {
            val inputStyle = if(inputTransaction.mEvent.isSuggestionStripPress) {
                SuggestedWords.INPUT_STYLE_NONE
            } else if(inputTransaction.mEvent.isGesture) {
                SuggestedWords.INPUT_STYLE_TAIL_BATCH
            } else {
                SuggestedWords.INPUT_STYLE_TYPING
            }

            updateSuggestions(inputStyle)
        }
    }

    override fun onEvent(event: Event) = onEventInternal(event)

    override fun onGetSuggestedWords(
        suggestedWords: SuggestedWords,
        inputStyle: Int,
        sequenceNumber: Int
    ) = onGetSuggestedWordsInternal(suggestedWords, inputStyle, sequenceNumber, true)

    private fun onGetSuggestedWordsInternal(
        suggestedWords: SuggestedWords,
        inputStyle: Int,
        sequenceNumber: Int,
        swipeDistinct: Boolean = true
    ) {
        if(sequenceNumber < sequenceId.get() && inputStyle != SuggestedWords.INPUT_STYLE_TAIL_BATCH) {
            return
        }
        val unfilteredWords = when {
            suggestedWords.isEmpty && (inputStyle == SuggestedWords.INPUT_STYLE_TAIL_BATCH ||
                    inputStyle == SuggestedWords.INPUT_STYLE_UPDATE_BATCH
                    ) -> inputLogic.mSuggestedWords

            else -> suggestedWords
        }

        val words = unfilteredWords?.let { suggestionBlacklist.filterBlacklistedSuggestions(it) }
            ?: SuggestedWords.getEmptyInstance()


        // If any blacklisted learned words are here, we must unlearn them
        val wordsToUnlearn = unfilteredWords.mSuggestedWordInfoList
            .filter { it.mSourceDict?.mDictType == Dictionary.TYPE_USER_HISTORY }
            .filterNot { suggestionBlacklist.isSuggestedWordOk(it) }
        wordsToUnlearn.forEach {
            removeFromHistory(
                it.mWord,
                NgramContext.EMPTY_PREV_WORDS_INFO,
                -1,
                Constants.NOT_A_CODE
            )
        }

        showSuggestionStrip(words)
        when(inputStyle) {
            SuggestedWords.INPUT_STYLE_TAIL_BATCH -> {
                val updateBatch = {
                    inputLogic.onUpdateTailBatchInputCompleted(
                        settings.current,
                        words,
                        helper.keyboardSwitcher,
                        swipeDistinct
                    )

                    if(settings.current.mVibrateOn) {
                        helper.keyboardSwitcher.mainKeyboardView?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE)
                    }
                }
                if(Looper.myLooper() != Looper.getMainLooper()) {
                    helper.lifecycleScope.launch(Dispatchers.Main) { updateBatch() }
                } else {
                    updateBatch()
                }
            }
        }
    }

    var updateSuggestionJob: Job? = null
    var lmUpdateJob: Job? = null
    private suspend fun updateSuggestionsDictionaryInternal(inputStyle: Int, sequenceNumber: Int) {
        // This method returns null for us if LM is disabled
        val predictionInputValues = languageModelFacilitator.makePredictionInputValues(inputStyle)

        var dictResult: SuggestedWords? = null
        var lmResult: ArrayList<SuggestedWordInfo>? = null
        if(predictionInputValues != null) {
            // This runs asynchronously
            val lmResultHolder = AsyncResultHolder<ArrayList<SuggestedWordInfo>?>("LMSuggest")
            lmUpdateJob?.cancel()
            lmUpdateJob = helper.lifecycleScope.launch(languageModelFacilitator.languageModelScope) {
                val result = languageModelFacilitator.getLanguageModelSuggestions(predictionInputValues)
                lmResultHolder.set(result ?: arrayListOf())
            }

            // This runs synchronously
            inputLogic.getSuggestedWords(
                settings.current,
                helper.keyboardSwitcher.keyboard ?: return,
                helper.keyboardShiftMode,
                inputStyle,
                sequenceNumber
            ) { suggestedWords -> dictResult = suggestedWords }

            // Wait for LM to report result
            lmResult = lmResultHolder.get(null, 350L)
            if(lmResult == null) languageModelFacilitator.reportTimeout()
        } else {
            inputLogic.getSuggestedWords(
                settings.current,
                helper.keyboardSwitcher.keyboard ?: return,
                helper.keyboardShiftMode,
                inputStyle,
                sequenceNumber
            ) { suggestedWords -> dictResult = suggestedWords }
        }

        when {
            !lmResult.isNullOrEmpty() && dictResult != null && predictionInputValues != null -> {
                val processed = languageModelFacilitator.processAndMergeSuggestions(
                    predictionInputValues,
                    dictResult,
                    lmResult
                )
                if(processed != null) {
                    onGetSuggestedWords(processed, inputStyle, sequenceNumber)
                } else {
                    throwIfDebug(IllegalStateException(
                        "The processAndMergeSuggestions method should not typically return null"
                    ))

                    onGetSuggestedWords(dictResult, inputStyle, sequenceNumber)
                }
            }

            dictResult != null -> {
                onGetSuggestedWords(dictResult, inputStyle, sequenceNumber)
            }

            // Note: we don't support LM results but not dict
            else -> {
                setNeutralSuggestionStrip()
            }
        }
    }


    private var sequenceId = AtomicInteger(0)
    private val sequenceIdCompleted = AtomicInteger(0)
    private val computationMutex = Mutex()
    private var timeTakenToUpdate = 40L
    fun updateSuggestions(inputStyle: Int) {
        updateSuggestionJob?.cancel()

        val isSwipe = inputStyle == SuggestedWords.INPUT_STYLE_TAIL_BATCH
                || inputStyle == SuggestedWords.INPUT_STYLE_UPDATE_BATCH

        if(!isSwipe) {
            if (!settings.current.needsToLookupSuggestions()) {
                setNeutralSuggestionStrip()
                return
            }

            if (!inputLogic.mWordComposer.isComposingWord && !settings.current.mBigramPredictionEnabled) {
                setNeutralSuggestionStrip()
                return
            }
        }

        val seqId = sequenceId.incrementAndGet()

        val delayTime = when {
            // With transformer off keep 40ms static delay for legacy reasons (less battery use)
            languageModelFacilitator.shouldPassThroughToLegacy() -> 40L

            // On fast devices, prefer to wait less to improve responsiveness
            else -> 40L.coerceAtMost(timeTakenToUpdate / 2).coerceAtLeast(16L)
        }

        updateSuggestionJob = helper.lifecycleScope.launch {
            when(inputStyle) {
                SuggestedWords.INPUT_STYLE_TYPING -> delay(delayTime)
            }
            withContext(NonCancellable + dictionaryScope) {
                computationMutex.withLock {
                    // double check in case sequence id incremented after we acquired scope
                    if (sequenceId.get() > seqId) return@withContext

                    val t0 = System.currentTimeMillis()
                    updateSuggestionsDictionaryInternal(inputStyle, seqId)
                    val t1 = System.currentTimeMillis()
                    timeTakenToUpdate = (timeTakenToUpdate + (t1 - t0)) / 2

                    if(BuildConfig.DEBUG) Log.d(TAG, "Time taken for suggestions update = ${t1-t0} ms (avg $timeTakenToUpdate ms)")

                    sequenceIdCompleted.set(seqId)
                }
            }
        }
    }

    fun ensureSuggestionsCompleted(): Boolean {
        val currJob = updateSuggestionJob

        val seqId = sequenceId.get()
        if(sequenceIdCompleted.get() < seqId) {
            currJob?.cancel()

            val newJob = helper.lifecycleScope.launch(NonCancellable + dictionaryScope) {
                if(sequenceIdCompleted.get() < seqId) {
                    updateSuggestionsDictionaryInternal(SuggestedWords.INPUT_STYLE_TYPING, seqId)
                    sequenceIdCompleted.set(seqId)
                }
            }

            updateSuggestionJob = newJob

            return runBlocking {
                (withTimeoutOrNull(450L) {
                    newJob.join()
                    true
                } == true)
            }
        }
        return true
    }

    override fun onStartBatchInput() {
        inputLogic.onStartBatchInput(
            settings.current,
            helper.keyboardSwitcher,
        )
    }

    override fun onUpdateBatchInput(batchPointers: InputPointers?) {
        inputLogic.onUpdateBatchInput(batchPointers)
    }

    override fun onEndBatchInput(batchPointers: InputPointers?) {
        inputLogic.onEndBatchInput(batchPointers)
    }

    override fun onCancelBatchInput() {
        inputLogic.onCancelBatchInput()
    }

    override fun onCancelInput() {
        // GeneralIME does nothing
    }

    override fun onFinishSlidingInput() {
        // GeneralIME does nothing
    }

    override fun onCustomRequest(requestCode: Int): Boolean {
        return false // GeneralIME does nothing
    }

    override fun onMovePointer(steps: Int, stepOverWords: Boolean, select: Boolean?) {
        // select == null: a finger on the space bar or a swiping letter, not a toolbar button
        val fromGesture = select == null
        if (fromGesture && dragSelection(steps)) {
            updateCursorLoupe()
            return
        }

        setNeutralSuggestionStrip()

        val shiftMode: Int = helper.keyboardShiftMode
        val select = select
            ?: ((shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFTED) || (shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFT_LOCKED))

        if (select) {
            inputLogic.disableRecapitalization()
        }

        if (steps < 0) {
            inputLogic.cursorLeft(steps, stepOverWords, select)
        } else {
            inputLogic.cursorRight(steps, stepOverWords, select)
        }

        if (fromGesture) updateCursorLoupe()
    }

    override fun onMovePointerVertical(steps: Int) {
        // Moving by lines would drop the selection being dragged
        if (dragText != null) return

        setNeutralSuggestionStrip()

        val shiftMode: Int = helper.keyboardShiftMode
        val select = (shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFTED)
                || (shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFT_LOCKED)
        if (select) {
            inputLogic.disableRecapitalization()
        }

        inputLogic.cursorUpDown(steps, select)
        updateCursorLoupe()
    }

    /** The text being dragged with the space bar, and where it started, or null. */
    private var dragText: String? = null
    private var dragFrom = -1
    /** Where the dragged text will be dropped (in the text as it was), snapped to a [DropPoints]. */
    private var dragCaret = -1
    /** Where the finger has moved the drop point to, before snapping. */
    private var dragRaw = -1
    /** The text around the selection, read once when the drag starts, and where it starts. */
    private var dragDoc = ""
    private var dragDocOffset = 0
    /** Whether this gesture already decided between dragging text and moving the cursor. */
    private var dragDecided = false

    private fun selectionStart(): Int = minOf(
        inputLogic.mConnection.expectedSelectionStart,
        inputLogic.mConnection.expectedSelectionEnd
    )

    /**
     * Drag Selected Text (idea from ios-keyboard-android, Apache 2.0). While the finger moves, only
     * a plain cursor moves, to show where the text will land (the magnifier shows the text there);
     * the text itself is moved once, when the finger is lifted ([finishTextDrag]). Moving it on
     * every step took five edits each time, and the app's late reports of those edits made the
     * keyboard lose track of where the selection was. Returns false to move the cursor instead.
     */
    private fun dragSelection(steps: Int): Boolean {
        val conn = inputLogic.mConnection
        if (dragText == null) {
            if (dragDecided) return false
            dragDecided = true

            val shiftMode = helper.keyboardShiftMode
            if (!conn.hasSelection() || !conn.hasCursorPosition()
                || shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFTED
                || shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFT_LOCKED
                || settings.current.mInputAttributes.mIsPasswordField
                || !context.getSetting(DragSelectedTextSetting)
            ) return false

            val selected = conn.getSelectedText(0)?.toString()
            if (selected.isNullOrBlank()) return false
            // Spaces at either end of the selection stay where they are
            val text = selected.trim()
            val start = selectionStart() + (selected.length - selected.trimStart().length)
            val before = conn.getTextBeforeCursor(DRAG_LOOKAHEAD, 0)?.toString().orEmpty() +
                    selected.substring(0, selected.length - selected.trimStart().length)
            val after = selected.substring(selected.trimEnd().length) +
                    conn.getTextAfterCursor(DRAG_LOOKAHEAD, 0)?.toString().orEmpty()
            dragText = text
            dragFrom = start
            dragDoc = before + text + after
            dragDocOffset = start - before.length
            // Start from the edge of the selection in the direction of travel
            val firstDelta = if (settings.current.mIsRTL) -steps else steps
            dragCaret = if (firstDelta < 0) start else start + text.length
            dragRaw = dragCaret
        }

        val delta = if (settings.current.mIsRTL) -steps else steps
        dragRaw = (dragRaw + delta).coerceIn(dragDocOffset, dragDocOffset + dragDoc.length)
        val next = dragDocOffset + DropPoints.nearest(dragDoc, dragRaw - dragDocOffset, delta > 0)
        if (next != dragCaret) {
            dragCaret = next
            // The word under the previous position may have been picked up for suggestions
            inputLogic.finishComposing()
            conn.send()
            conn.setSelection(next, next)
        }
        return true
    }

    /**
     * Moves the dragged text to where the cursor ended up ([drop]), or just forgets it. Dropped
     * text stays selected, with one space left where it was and a space on each side where it landed.
     */
    private fun finishTextDrag(drop: Boolean) {
        val text = dragText
        val from = dragFrom
        val caret = dragCaret
        dragText = null
        dragFrom = -1
        dragCaret = -1
        dragRaw = -1
        dragDoc = ""
        if (text == null || from < 0 || !drop) return

        val conn = inputLogic.mConnection
        val end = from + text.length
        // A word picked up for suggestions would be replaced by the edits below
        inputLogic.finishComposing()
        conn.send()
        // Dropped where it already was: select it again
        if (caret < 0 || caret in from..end) {
            conn.setSelection(from, end)
            return
        }
        // The text must still be where the drag started
        conn.setSelection(from, end)
        if (conn.getSelectedText(0)?.toString() != text) {
            conn.setSelection(caret, caret)
            return
        }
        replaceText(from, text.length, "")
        val at = if (caret > end) caret - text.length else caret
        replaceText(at, 0, text)
        conn.setSelection(at, at + text.length)

        tidyDroppedText(text, from, at)
    }

    /**
     * Replaces [delete] characters at [pos] with [insert]. Deleting is done explicitly: committing
     * empty text over a selection does nothing here (the connection wrapper types the committed
     * characters one by one). Each edit is sent right away: the buffering connection queues
     * deletes and commits (merging them) but moves the cursor immediately, so otherwise they all
     * landed wherever the cursor was last put, overwriting text instead of moving it.
     */
    private fun replaceText(pos: Int, delete: Int, insert: String) {
        val conn = inputLogic.mConnection
        conn.send()
        if (delete > 0) {
            conn.setSelection(pos + delete, pos + delete)
            conn.deleteTextBeforeCursor(delete)
            conn.send()
        }
        if (insert.isNotEmpty()) {
            conn.setSelection(pos, pos)
            conn.commitText(insert, 1)
            conn.send()
        }
    }

    /** One space where [text] was (at [from]), a space on each side where it landed (at [at]). */
    private fun tidyDroppedText(text: String, from: Int, at: Int) {
        val conn = inputLogic.mConnection
        val before = conn.getTextBeforeCursor(DRAG_TIDY_CONTEXT, 0)?.toString() ?: return
        val after = conn.getTextAfterCursor(DRAG_TIDY_CONTEXT, 0)?.toString() ?: return

        val local = before + text + after
        val offset = at - before.length
        val localFrom = from - offset
        val gap = if (localFrom < before.length) localFrom else localFrom + text.length
        // Don't tidy at the edges of what was read: that isn't the start or end of the text
        val beforeCut = before.length >= DRAG_TIDY_CONTEXT
        val afterCut = after.length >= DRAG_TIDY_CONTEXT
        if (gap < 0 || gap > local.length) return
        if ((beforeCut && gap <= 0) || (afterCut && gap >= local.length)) return

        val edits = MoveTidy.edits(local, before.length, text.length, localFrom)
        if (edits.isEmpty()) return

        var start = before.length
        conn.beginBatchEdit()
        for (e in edits) {
            replaceText(offset + e.pos, e.delete, e.insert)
            if (e.pos < start || (e.pos == start && e.insert.isNotEmpty())) {
                start += e.insert.length - e.delete
            }
        }
        conn.setSelection(offset + start, offset + start + text.length)
        conn.endBatchEdit()
    }

    /** Shows the text around the cursor in the suggestion bar while it's being moved. */
    private fun updateCursorLoupe() {
        if (settings.current.mInputAttributes.mIsPasswordField) return
        val conn = inputLogic.mConnection
        // Ask the app where its caret is, so the magnifier can float right above it
        if (!watchingCaret) watchingCaret = conn.requestCursorUpdates(true, true)
        helper.setCursorLoupe(
            CursorLoupeText.of(
                conn.getTextBeforeCursor(CursorLoupeText.CONTEXT, 0),
                conn.getTextAfterCursor(CursorLoupeText.CONTEXT, 0),
                moving = dragText
            )
        )
    }

    /**
     * The finger is up: drop the text being dragged ([drop]) and hide the magnifier. When the
     * field is closing or a new one opens, the drag is dropped without moving anything.
     */
    private fun endCursorGesture(drop: Boolean = true) {
        finishTextDrag(drop)
        dragDecided = false
        if (watchingCaret) {
            inputLogic.mConnection.requestCursorUpdates(false, false)
            watchingCaret = false
        }
        helper.setCursorLoupe(null)
    }

    /** Whether the app is reporting caret positions to us during the current cursor gesture. */
    private var watchingCaret = false

    override fun onMoveDeletePointer(steps: Int) {
        setNeutralSuggestionStrip()
        if (inputLogic.mConnection.hasCursorPosition()) {
            val stepOverWords =
                settings.current.mBackspaceMode == Settings.BACKSPACE_MODE_WORDS
            if (steps < 0) {
                inputLogic.cursorLeft(steps, stepOverWords, true)
            } else {
                inputLogic.cursorRight(steps, stepOverWords, true)
            }
        } else {
            var steps = steps
            while (steps < 0) {
                onEvent(
                    Event.createSoftwareKeypressEvent(
                        Event.NOT_A_CODE_POINT,
                        Constants.CODE_DELETE,
                        Constants.NOT_A_COORDINATE,
                        Constants.NOT_A_COORDINATE,
                        false
                    )
                )
                steps++
            }
        }
    }

    override fun onUpWithDeletePointerActive() {
        endCursorGesture()
        if (inputLogic.mConnection.hasSelection()) {
            val selection: CharSequence? = inputLogic.mConnection.getSelectedText(0)

            onEventInternal(
                Event.createSoftwareKeypressEvent(
                    Event.NOT_A_CODE_POINT,
                    Constants.CODE_DELETE,
                    Constants.NOT_A_COORDINATE,
                    Constants.NOT_A_COORDINATE,
                    false
                ),
                ignoreSuggestionUpdate = true
            )

            if (selection != null && settings.current.mInputAttributes.mShouldShowSuggestions) {
                val info = ArrayList<SuggestedWordInfo?>()
                info.add(
                    SuggestedWordInfo(
                        selection.toString(),
                        "",
                        0,
                        SuggestedWordInfo.KIND_UNDO,
                        null,
                        0,
                        0
                    )
                )
                showSuggestionStrip(
                    SuggestedWords(
                        info,
                        null,
                        null,
                        false,
                        false,
                        false,
                        0,
                        0
                    )
                )
            }
        } else {
            onUpWithPointerActive()
        }
    }

    override fun onUpWithPointerActive() {
        endCursorGesture()
        inputLogic.restartSuggestionsOnWordTouchedByCursor(
            settings.current, null,
            false,
            helper.currentKeyboardScriptId
        )
    }

    override fun onSwipeLanguage(direction: Int) {
        switchToNextLanguage(context, direction)
    }

    override fun onMovingCursorLockEvent(canMoveCursor: Boolean) {
        // GeneralIME does nothing
    }

    override fun clearUserHistoryDictionaries() {
        dictionaryFacilitator.clearUserHistoryDictionary(context)
        resetDictionaryFacilitator(force = true)
    }

    override fun requestSuggestionRefresh() {
        inputLogic.mSuggestedWords?.let {
            onGetSuggestedWordsInternal(
                it,
                it.mInputStyle,
                sequenceIdCompleted.get(),
                false
            )
        }
    }

    override fun getCurrentAutoCapsState(): Int =
        inputLogic.getCurrentAutoCapsState(settings.current)

    override fun onLayoutUpdated(layout: KeyboardLayoutSetV2) {
        inputLogic.mWordComposer.setCombiners(layout.mainLayout.combiners)

        dictionaryFacilitator.updateSwipeLayoutAndDictsIfNeeded(
            Settings.getInstance().current,
            helper.keyboardSwitcher.keyboard
        )
    }

    override fun setNeutralSuggestionStrip() {
        inputLogic.setSuggestedWords(SuggestedWords.getEmptyInstance())
        helper.setNeutralSuggestionStrip(expandableCfg)
    }

    override fun showSuggestionStrip(words: SuggestedWords?) {
        inputLogic.setSuggestedWords(words)

        if(settings.current.isSuggestionsEnabledPerUserSettings) {
            helper.showSuggestionStrip(words, expandableCfg)
        } else {
            helper.setNeutralSuggestionStrip(expandableCfg)
        }
    }

    fun debugInfo(): List<String> = buildList {
        if(!settings.current.mInputAttributes.mIsPasswordField) {
            add("composingText = ${inputLogic.mConnection.composingTextForDebug}")
            add("committedTextBeforeComposingText = ${inputLogic.mConnection.committedTextBeforeComposingTextForDebug}")
        }
        add("LM.shouldPassThroughToLegacy = ${languageModelFacilitator.shouldPassThroughToLegacy()}")
        add("LM.isTransformerDisabledDueToTimeout = ${languageModelFacilitator.isTransformerDisabled()}")
        add("expected cursor = ${inputLogic.mConnection.mExpectedSelStart}:${inputLogic.mConnection.mExpectedSelEnd}")
        add("dictionary loaded = ${dictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()}, ${!dictionaryFacilitator.hasAtLeastOneUninitializedMainDictionary()}")
        add("autoCapsFlags = ${getCurrentAutoCapsState()}")
    }

    fun debugInfoS() = debugInfo().joinToString("\n")

    @UsedForTesting
    override fun recycle() {
        inputLogic.recycle()
    }

    fun cursorStepped(steps: Int, overWords: Boolean) {
        if(!settings.current.mVibrateOn) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            helper.keyboardSwitcher.mainKeyboardView?.performHapticFeedback(
                if(overWords) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        };
    }

    override fun hasMoreTextToDelete(): Boolean =
        inputLogic.mConnection.codePointBeforeCursor != Constants.NOT_A_CODE
                || inputLogic.mWordComposer.isComposingWord

    companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        val dictionaryScope = Dispatchers.Default.limitedParallelism(1)
    }
}