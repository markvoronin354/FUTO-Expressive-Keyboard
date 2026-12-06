package org.futo.inputmethod.latin

import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.TextBoundsInfo
import android.view.inputmethod.TextBoundsInfoResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.sign

private const val AWAIT_TRIES = 12
private const val AWAIT_STEP_MS = 8L
private const val BOUNDS_TIMEOUT_MS = 100L
// The answer holds a rectangle for every character and has to fit in one binder transaction
private const val BOUNDS_MAX_LENGTH = 8000
private const val FAR = 1e7f

/**
 * Moves the cursor up and down with the arrow keys, stopping at the top and bottom lines.
 *
 * Android answers "up" on the top line by jumping to the very start of the text, and "down" on the
 * bottom line by jumping to the very end. Only the app knows where its lines wrap. Where it can say
 * so, no key is sent from an outermost line. Elsewhere a move that lands on either end is checked
 * with Home / End and undone if it never left its line.
 */
class LineCursor(
    private val scope: CoroutineScope,
    private val connection: () -> InputConnection?
) {
    private var pending = 0
    private var select = false
    private var job: Job? = null
    /** The last move that had to be undone, so that dragging on doesn't try it over and over. */
    private var undone: Triple<Boolean, Int, Int>? = null

    /** Moves by [steps] lines; negative is up. */
    fun move(steps: Int, select: Boolean) {
        pending += steps
        this.select = select
        if (job?.isActive == true) return

        job = scope.launch(Dispatchers.Main.immediate) {
            while (pending != 0) {
                val direction = pending.sign
                pending -= direction
                if (!step(direction < 0)) pending = 0
            }
        }
    }

    fun cancel() {
        pending = 0
        job?.cancel()
        job = null
    }

    /** All positions are relative to the start of [text], which begins at [offset] in the field. */
    private class State(val text: CharSequence, val offset: Int, val anchor: Int, val cursor: Int)

    private fun read(ic: InputConnection): State? {
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return null
        val text = extracted.text ?: return null
        val range = 0..text.length
        if (extracted.selectionStart !in range || extracted.selectionEnd !in range) return null
        return State(text, extracted.startOffset, extracted.selectionStart, extracted.selectionEnd)
    }

    /** Key events are handled after a delay, so waits for the cursor to leave [from]. */
    private suspend fun awaitMove(ic: InputConnection, from: Int): State? {
        repeat(AWAIT_TRIES) {
            val now = read(ic) ?: return null
            if (now.cursor != from) return now
            delay(AWAIT_STEP_MS)
        }
        return null
    }

    /** Returns false once the cursor can't go further in this direction. */
    private suspend fun step(up: Boolean): Boolean {
        val ic = connection() ?: return false
        val key = if (up) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        val meta = if (select) KeyEvent.META_SHIFT_ON else 0

        val before = read(ic)
        if (before == null) {
            // No way to see where the cursor is; at least don't move focus out of the field
            val beyond = if (up) ic.getTextBeforeCursor(1, 0) else ic.getTextAfterCursor(1, 0)
            if (beyond.isNullOrEmpty()) return false
            sendKey(ic, key, meta)
            return true
        }

        val from = before.cursor
        if (!select && before.anchor != from) {
            sendKey(ic, key, meta)
            awaitMove(ic, from)
            return true
        }

        val end = if (up) 0 else before.text.length
        if (from == end) return false // The arrow would move focus out of the field

        // A line break on the way means there is a line to go to. Without one the lines may be
        // wrapped, or there may be no further line at all.
        val between = if (up) before.text.subSequence(0, from)
                      else before.text.subSequence(from, before.text.length)
        val outermost = if (between.contains('\n')) false else onOutermostLine(ic, before, up)
        if (outermost == true) return false

        val attempt = Triple(up, before.offset + from, before.text.toString().hashCode())
        if (outermost == null && attempt == undone) return false

        sendKey(ic, key, meta)
        val after = awaitMove(ic, from) ?: return false
        if (outermost == false || after.cursor != end) return true

        // The app couldn't say, and the cursor landed on an end of the text
        sendKey(ic, if (up) KeyEvent.KEYCODE_MOVE_END else KeyEvent.KEYCODE_MOVE_HOME, meta)
        val probe = awaitMove(ic, end)
        val jumped = when {
            // Can't tell, so stay put
            probe == null -> true
            // Was the cursor on the first line, which now ends at probe.cursor?
            up -> from < probe.cursor || (from == probe.cursor &&
                    (from >= probe.text.length || probe.text[from].isWhitespace()))
            // Was the cursor on the last line, which now starts at probe.cursor?
            else -> from >= probe.cursor
        }

        val target = before.offset + if (jumped) from else end
        val anchor = if (select) before.offset + before.anchor else target
        ic.setSelection(anchor, target)
        awaitMove(ic, probe?.cursor ?: end)
        if (jumped) undone = attempt

        return !jumped
    }

    /**
     * Whether the cursor is on the top (or bottom) line, according to the app's own text layout.
     * Null if it can't say: needs Android 14 and mostly works in standard text fields only.
     */
    private suspend fun onOutermostLine(ic: InputConnection, state: State, up: Boolean): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val length = state.text.length
        // Android's TextView throws, crashing the app, when asked about the empty line after a
        // final line break. Never ask about such a text.
        if (state.offset != 0 || length > BOUNDS_MAX_LENGTH || state.text.endsWith('\n')) return null

        val info = withTimeoutOrNull(BOUNDS_TIMEOUT_MS) {
            suspendCancellableCoroutine<TextBoundsInfo?> { continuation ->
                ic.requestTextBoundsInfo(RectF(-FAR, -FAR, FAR, FAR), { it.run() }) { result ->
                    val success = result.resultCode == TextBoundsInfoResult.CODE_SUCCESS
                    if (continuation.isActive) {
                        continuation.resume(if (success) result.textBoundsInfo else null)
                    }
                }
            }
        }
        if (info == null || info.startIndex != 0 || info.endIndex != length) return null

        val lines = info.lineSegmentFinder
        return if (up) {
            // A cursor at a wrap point is shown at the start of the line below
            val firstEnd = lines.nextEndBoundary(0)
            state.cursor < firstEnd || firstEnd == length
        } else {
            state.cursor >= lines.previousStartBoundary(length)
        }
    }

    private fun sendKey(ic: InputConnection, keyCode: Int, metaState: Int) {
        val eventTime = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            ic.sendKeyEvent(
                KeyEvent(
                    eventTime, eventTime, action, keyCode, 0, metaState,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                    KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
                )
            )
        }
    }
}
