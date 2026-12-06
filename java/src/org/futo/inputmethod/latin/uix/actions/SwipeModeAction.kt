package org.futo.inputmethod.latin.uix.actions

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.KeyGestures
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.SwipeCursorSetting
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue

/** Flips swiping across the keys between typing words and moving the cursor. */
val SwipeModeAction: Action = Action(
    icon = R.drawable.swipe_icon,
    name = R.string.action_swipe_mode_title,
    simplePressImpl = { manager, _ ->
        val context = manager.getContext()
        val toCursor = KeyGestures.swipeTypingOn(context) || !context.getSetting(SwipeCursorSetting)
        manager.getLifecycleScope().launch {
            KeyGestures.setSwipeMode(
                context,
                if (toCursor) KeyGestures.SWIPE_CURSOR else KeyGestures.SWIPE_TYPES
            )
        }

        val message = context.getString(
            if (toCursor) R.string.action_swipe_mode_cursor else R.string.action_swipe_mode_typing
        )
        manager.announce(message)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    },
    windowImpl = null,
)

/** The icon to draw for an action: the swipe button shows which mode it is in. */
@Composable
fun actionIcon(action: Action): Int {
    if (action != SwipeModeAction) return action.icon

    val cursor = useDataStoreValue(SwipeCursorSetting)
    return if (cursor && !KeyGestures.swipeTypingOn(LocalContext.current)) {
        R.drawable.move
    } else {
        action.icon
    }
}
