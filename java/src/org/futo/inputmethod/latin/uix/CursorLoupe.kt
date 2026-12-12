package org.futo.inputmethod.latin.uix

/*
 * Cursor magnifier: while the cursor is moved with the space bar, a capsule floats just above the
 * app's caret showing the text around it, enlarged, with the caret in the middle. The position
 * comes from the app's CursorAnchorInfo; when the app doesn't report it (or the caret is behind
 * the keyboard) the suggestion bar shows the text instead. Idea and sizing from
 * ios-keyboard-android (Apache 2.0), view/CursorLoupe.kt; a keyboard can't read the app's pixels,
 * so the text is drawn here.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import org.futo.inputmethod.latin.uix.theme.Typography

/**
 * The text just before and just after the cursor (line breaks shown as spaces), and the selected
 * text being dragged there with the space bar, if any (shown highlighted right after the caret).
 */
data class CursorLoupeText(val before: String, val after: String, val moving: String? = null) {
    companion object {
        /** How many characters are read on each side; more than fit, so the bar is always full. */
        const val CONTEXT = 40

        fun of(before: CharSequence?, after: CharSequence?, moving: String? = null) = CursorLoupeText(
            before = before?.toString().orEmpty().takeLast(CONTEXT).replace('\n', ' '),
            after = after?.toString().orEmpty().take(CONTEXT).replace('\n', ' '),
            moving = moving?.replace('\n', ' ')
        )
    }
}

/** The text after the caret, starting with the dragged text highlighted. */
@Composable
private fun CursorLoupeText.afterWithMoving(): AnnotatedString {
    val highlight = LocalKeyboardScheme.current.primary.copy(alpha = 0.3f)
    return buildAnnotatedString {
        moving?.let { withStyle(SpanStyle(background = highlight)) { append(it) } }
        append(after)
    }
}

/** The app's caret line, in the keyboard view's pixels. */
data class CursorCaret(val x: Float, val top: Float, val bottom: Float)

/** The magnifier floating over the app, just above [caret] (below it if there's no room). */
@Composable
fun FloatingCursorLoupe(loupe: CursorLoupeText, caret: CursorCaret) {
    val scheme = LocalKeyboardScheme.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        with(density) {
            val margin = 6.dp.toPx()
            val lineHeight = (caret.bottom - caret.top).coerceAtLeast(14.dp.toPx())
            val width = minOf(220.dp.toPx(), constraints.maxWidth - 2 * margin)
            val height = (lineHeight * 2.1f).coerceIn(52.dp.toPx(), 76.dp.toPx())
            val radius = height / 2f
            val left = (caret.x - width / 2f).coerceIn(margin, (constraints.maxWidth - width - margin).coerceAtLeast(margin))
            val top = (caret.top - height - 10.dp.toPx()).let {
                if (it < 4.dp.toPx()) caret.bottom + 10.dp.toPx() else it
            }
            // About 1.25x the app's line, with the caret where it really is (kept off the rounded ends)
            val textSize = (lineHeight * 1.25f).coerceIn(22.dp.toPx(), 34.dp.toPx()).toSp()
            val caretInside = caret.x.coerceIn(left + radius, left + width - radius) - left
            val style = Typography.Small.copy(fontSize = textSize).withCustomFont()
            val shape = RoundedCornerShape(50)

            Row(
                Modifier
                    .absoluteOffset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(width.toDp(), height.toDp())
                    .shadow(8.dp, shape)
                    .clip(shape)
                    .background(scheme.surfaceContainerHighest)
                    .border(1.dp, scheme.outlineVariant, shape)
                    .clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.width((caretInside - 1.dp.toPx()).coerceAtLeast(0f).toDp()).clipToBounds(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = loupe.before,
                        color = scheme.onSurface,
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.wrapContentWidth(Alignment.End, unbounded = true)
                    )
                }
                Box(
                    Modifier
                        .width(2.dp)
                        .height((textSize.toPx() * 1.15f).toDp())
                        .clip(RoundedCornerShape(1.dp))
                        .background(scheme.primary)
                )
                Box(Modifier.weight(1.0f).clipToBounds(), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = loupe.afterWithMoving(),
                        color = scheme.onSurface,
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    )
                }
            }
        }
    }
}

@Composable
fun RowScope.CursorLoupeView(loupe: CursorLoupeText) {
    val scheme = LocalKeyboardScheme.current
    val style = Typography.Small.copy(fontSize = 18.sp).withCustomFont()

    Box(
        Modifier
            .weight(1.0f)
            .fillMaxHeight()
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.surfaceContainerHighest)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The text before the cursor is pinned to the caret and runs off the left edge
            Box(Modifier.weight(1.0f).clipToBounds(), contentAlignment = Alignment.CenterEnd) {
                Text(
                    text = loupe.before,
                    color = scheme.onSurface,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.wrapContentWidth(Alignment.End, unbounded = true)
                )
            }
            Box(
                Modifier
                    .padding(horizontal = 1.dp)
                    .width(2.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(scheme.primary)
            )
            Box(Modifier.weight(1.0f).clipToBounds(), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = loupe.afterWithMoving(),
                    color = scheme.onSurface,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                )
            }
        }
    }
}
