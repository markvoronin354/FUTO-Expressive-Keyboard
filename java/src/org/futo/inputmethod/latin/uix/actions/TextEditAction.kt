package org.futo.inputmethod.latin.uix.actions

/*
 * Text editor action window, extended with Home/End, Select All, Cut, auto-clearing select mode
 * on clipboard actions, and Expressive key styling. Ported in part from Expressive Keyboard (MIT),
 * EK:KeyboardService.kt (editKey, select mode) and EK:KeyboardHeader.kt (EditBar).
 */

import android.view.KeyEvent
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.isExpressiveHeader

@Composable
fun IconWithColor(@DrawableRes iconId: Int, iconColor: Color, modifier: Modifier = Modifier) {
    val icon = painterResource(id = iconId)

    Canvas(modifier = modifier) {
        translate(
            left = this.size.width / 2.0f - icon.intrinsicSize.width / 2.0f,
            top = this.size.height / 2.0f - icon.intrinsicSize.height / 2.0f
        ) {
            with(icon) {
                draw(
                    icon.intrinsicSize,
                    colorFilter = ColorFilter.tint(
                        iconColor
                    )
                )
            }
        }
    }
}

@Composable
fun TogglableKey(
    onToggle: (Boolean) -> Unit,
    toggled: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    contents: @Composable (color: Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val expressive = isExpressiveHeader()
    val scheme = LocalKeyboardScheme.current

    LaunchedEffect(isPressed) {
        if(isPressed) {
            onToggle(!toggled)
        }
    }

    val corner by animateDpAsState(
        targetValue = when {
            !expressive -> 8.dp
            isPressed -> 10.dp
            toggled -> 20.dp
            else -> 16.dp
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
        label = "editToggleCorner"
    )

    Surface(
        modifier = modifier
            .padding(4.dp)
            .then(
                if (description != null) {
                    Modifier.semantics { contentDescription = description }
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = { }
            ),
        shape = RoundedCornerShape(corner),
        color = if(toggled) scheme.secondary else scheme.keyboardContainer
    ) {
        contents(if(toggled) scheme.onSecondary else scheme.onKeyboardContainer)
    }

}

@Composable
fun Modifier.repeatablyClickableAction(
    repeatable: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onTrigger: (Boolean) -> Unit
): Modifier {
    val currentOnTrigger by rememberUpdatedState(onTrigger)

    LaunchedEffect(interactionSource, repeatable) {
        var repeatJob: Job? = null

        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    currentOnTrigger(false)

                    if (repeatable) {
                        repeatJob?.cancel()
                        repeatJob = launch {
                            delay(420L)
                            while (isActive) {
                                currentOnTrigger(true)
                                delay(55L)
                            }
                        }
                    }
                }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    repeatJob?.cancel()
                    repeatJob = null
                }
            }
        }
    }

    return this.clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        onClick = { }
    )
}

@Composable
fun ActionKey(
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier,
    repeatable: Boolean = true,
    color: Color = LocalKeyboardScheme.current.primary,
    description: String? = null,
    contents: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val expressive = isExpressiveHeader()

    val corner by animateDpAsState(
        targetValue = when {
            !expressive -> 8.dp
            isPressed -> 10.dp
            else -> 16.dp
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
        label = "editKeyCorner"
    )

    Surface(
        modifier = modifier
            .padding(4.dp)
            .then(
                if (description != null) {
                    Modifier.semantics { contentDescription = description }
                } else Modifier
            )
            .repeatablyClickableAction(
                repeatable = repeatable,
                interactionSource = interactionSource,
                onTrigger = { onTrigger() }
            ),
        shape = RoundedCornerShape(corner),
        color = color
    ) {
        contents()
    }
}

@Composable
fun ArrowKeys(
    modifier: Modifier,
    moveCursor: (direction: Direction) -> Unit
) {
    val scheme = LocalKeyboardScheme.current
    Row(modifier = modifier) {
        ActionKey(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight(),
            onTrigger = { moveCursor(Direction.Left) }
        ) {
            IconWithColor(
                iconId = R.drawable.arrow_left,
                iconColor = scheme.onPrimary
            )
        }

        Column(modifier = Modifier
            .weight(1.0f)
            .fillMaxHeight()) {
            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxWidth(),
                onTrigger = { moveCursor(Direction.Up) }
            ) {
                IconWithColor(
                    iconId = R.drawable.arrow_up,
                    iconColor = scheme.onPrimary
                )
            }


            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxWidth(),
                onTrigger = { moveCursor(Direction.Down) }
            ) {
                IconWithColor(
                    iconId = R.drawable.arrow_down,
                    iconColor = scheme.onPrimary
                )
            }
        }

        ActionKey(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight(),
            onTrigger = { moveCursor(Direction.Right) }
        ) {
            IconWithColor(
                iconId = R.drawable.arrow_right,
                iconColor = scheme.onPrimary
            )
        }
    }
}

@Composable
fun CtrlShiftMetaKeys(
    modifier: Modifier,
    ctrlState: MutableState<Boolean>,
    shiftState: MutableState<Boolean>,
    moveCursor: (direction: Direction) -> Unit
) {
    val scheme = LocalKeyboardScheme.current
    Row(modifier = modifier) {
        ActionKey(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight(),
            repeatable = false,
            color = scheme.primaryContainer,
            description = stringResource(R.string.action_text_editor_home),
            onTrigger = { moveCursor(Direction.Home) }
        ) {
            IconWithColor(
                iconId = R.drawable.cursor_home,
                iconColor = scheme.onPrimaryContainer
            )
        }
        TogglableKey(
            onToggle = { ctrlState.value = it },
            toggled = ctrlState.value,
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
        ) {
            IconWithColor(
                iconId = R.drawable.ctrl,
                iconColor = it
            )
        }
        TogglableKey(
            onToggle = { shiftState.value = it },
            toggled = shiftState.value,
            description = stringResource(R.string.action_text_editor_select_mode),
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
        ) {
            IconWithColor(
                iconId = R.drawable.shift,
                iconColor = it
            )
        }
        ActionKey(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight(),
            repeatable = false,
            color = scheme.primaryContainer,
            description = stringResource(R.string.action_text_editor_end),
            onTrigger = { moveCursor(Direction.End) }
        ) {
            IconWithColor(
                iconId = R.drawable.cursor_end,
                iconColor = scheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun SideKeys(
    modifier: Modifier,
    onEvent: (Int, Int) -> Unit,
    onCodePoint: (Int) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    keyboardShown: Boolean
) {
    val scheme = LocalKeyboardScheme.current
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxWidth()
        ) {
            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_text_editor_cut),
                onTrigger = onCut
            ) {
                IconWithColor(
                    iconId = R.drawable.scissors,
                    iconColor = scheme.onPrimaryContainer
                )
            }

            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_copy_title),
                onTrigger = onCopy
            ) {
                IconWithColor(
                    iconId = R.drawable.copy,
                    iconColor = scheme.onPrimaryContainer
                )
            }
        }

        Row(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxWidth()
        ) {
            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_text_editor_select_all),
                onTrigger = { onEvent(KeyEvent.KEYCODE_A, KeyEvent.META_CTRL_ON) }
            ) {
                IconWithColor(
                    iconId = R.drawable.select_all_box,
                    iconColor = scheme.onPrimaryContainer
                )
            }

            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_paste_title),
                onTrigger = onPaste
            ) {
                IconWithColor(
                    iconId = R.drawable.clipboard,
                    iconColor = scheme.onPrimaryContainer
                )
            }
        }

        if(!keyboardShown) {
            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxWidth(),
                repeatable = true,
                color = scheme.primaryContainer,
                onTrigger = { onCodePoint(Constants.CODE_DELETE) }
            ) {
                IconWithColor(
                    iconId = R.drawable.delete,
                    iconColor = scheme.onPrimaryContainer
                )
            }
        }


        Row(modifier = Modifier
            .weight(1.0f)
            .fillMaxWidth()) {
            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_undo_title),
                onTrigger = { onEvent(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON) }
            ) {
                IconWithColor(
                    iconId = R.drawable.undo,
                    iconColor = scheme.onPrimaryContainer
                )
            }

            ActionKey(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                repeatable = false,
                color = scheme.primaryContainer,
                description = stringResource(R.string.action_redo_title),
                onTrigger = { onEvent(KeyEvent.KEYCODE_Y, KeyEvent.META_CTRL_ON) }
            ) {
                IconWithColor(
                    iconId = R.drawable.redo,
                    iconColor = scheme.onPrimaryContainer
                )
            }
        }
    }
}

enum class Direction {
    Left,
    Right,
    Up,
    Down,
    Home,
    End
}

@Composable
fun TextEditScreen(
    onCodePoint: (Int) -> Unit,
    onEvent: (Int, Int) -> Unit,
    moveCursor: (direction: Direction, ctrl: Boolean, shift: Boolean) -> Unit,
    keyboardShown: Boolean,
    onCut: () -> Unit = { onEvent(KeyEvent.KEYCODE_X, KeyEvent.META_CTRL_ON) },
    onCopy: () -> Unit = { onEvent(KeyEvent.KEYCODE_C, KeyEvent.META_CTRL_ON) },
    onPaste: () -> Unit = { onEvent(KeyEvent.KEYCODE_V, KeyEvent.META_CTRL_ON) },
) {
    val shiftState = remember { mutableStateOf(false) }
    val ctrlState = remember { mutableStateOf(false) }

    val sendMoveCursor = { direction: Direction -> moveCursor(direction, ctrlState.value, shiftState.value) }

    Row(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier
            .fillMaxHeight()
            .weight(2.8f)) {
            ArrowKeys(
                modifier = Modifier
                    .weight(3.0f)
                    .fillMaxWidth(),
                moveCursor = sendMoveCursor
            )
            CtrlShiftMetaKeys(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxWidth(),
                ctrlState = ctrlState,
                shiftState = shiftState,
                moveCursor = sendMoveCursor
            )
        }
        SideKeys(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1.4f),
            onEvent = onEvent,
            onCodePoint = onCodePoint,
            onCut = {
                onCut()
                shiftState.value = false
            },
            onCopy = {
                onCopy()
                shiftState.value = false
            },
            onPaste = {
                onPaste()
                shiftState.value = false
            },
            keyboardShown = keyboardShown
        )
    }
}

val TextEditAction = Action(
    icon = R.drawable.edit_text,
    name = R.string.action_text_editor_title,
    simplePressImpl = null,
    persistentState = null,
    canShowKeyboard = true,
    windowImpl = { manager, persistentState ->
        object : ActionWindow() {
            @Composable
            override fun windowName(): String {
                return stringResource(R.string.action_text_editor_title)
            }

            @Composable
            override fun WindowContents(keyboardShown: Boolean) {
                val view = LocalView.current
                TextEditScreen(
                    onCodePoint = { a ->
                        manager.sendCodePointEvent(a)
                        manager.performHapticAndAudioFeedback(a, view)
                    },
                    onEvent = { a, b ->
                        manager.sendKeyEvent(a, b)
                        manager.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                    },
                    onCut = {
                        manager.copyToClipboard(cut = true)
                        manager.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                    },
                    onCopy = {
                        manager.copyToClipboard(cut = false)
                        manager.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                    },
                    onPaste = {
                        manager.pasteFromClipboard()
                        manager.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                    },
                    moveCursor = { direction, ctrl, shift ->
                        val keyEventMetaState = 0 or
                                (if(shift) { KeyEvent.META_SHIFT_ON } else { 0 }) or
                                (if(ctrl) { KeyEvent.META_CTRL_ON } else { 0 })

                         when {
                            keyEventMetaState == 0 && direction == Direction.Left ->
                                manager.activateAction(ArrowLeftAction)
                            keyEventMetaState == 0 && direction == Direction.Right ->
                                manager.activateAction(ArrowRightAction)
                            keyEventMetaState == 0 && direction == Direction.Up ->
                                manager.activateAction(ArrowUpAction)
                            keyEventMetaState == 0 && direction == Direction.Down ->
                                manager.activateAction(ArrowDownAction)

                            direction == Direction.Left -> manager.cursorLeft(1, stepOverWords = ctrl, select = shift)
                            direction == Direction.Right -> manager.cursorRight(1, stepOverWords = ctrl, select = shift)
                            direction == Direction.Up -> manager.sendKeyEvent(KeyEvent.KEYCODE_DPAD_UP, keyEventMetaState)
                            direction == Direction.Down -> manager.sendKeyEvent(KeyEvent.KEYCODE_DPAD_DOWN, keyEventMetaState)
                            direction == Direction.Home -> manager.sendKeyEvent(KeyEvent.KEYCODE_MOVE_HOME, keyEventMetaState)
                            direction == Direction.End -> manager.sendKeyEvent(KeyEvent.KEYCODE_MOVE_END, keyEventMetaState)
                        }

                        manager.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                    },
                    keyboardShown = keyboardShown
                )
            }
        }
    }
)

@Composable
@Preview(showBackground = true)
fun TextEditScreenPreview() {
    Surface(modifier = Modifier.height(256.dp)) {
        TextEditScreen(onCodePoint = { }, onEvent = { _, _ -> }, moveCursor = { _, _, _ -> }, keyboardShown = false)
    }
}
@Composable
@Preview(showBackground = true)
fun TextEditScreenPreviewWithKb() {
    Surface(modifier = Modifier.height(256.dp)) {
        TextEditScreen(onCodePoint = { }, onEvent = { _, _ -> }, moveCursor = { _, _, _ -> }, keyboardShown = true)
    }
}
