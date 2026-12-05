package org.futo.inputmethod.latin.uix.actions

/*
 * AI Fix (one tap) and the AI writing tools window. Ported from Expressive Keyboard (MIT),
 * EK:KeyboardService.kt (aiFix / aiTool / aiRun) and the AI panel in EK:Panels.kt.
 *
 * They work on the selected text, or on the whole text field when nothing is selected. Text is never
 * read from password fields.
 */

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionTextEditor
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.ai.AiConfig
import org.futo.inputmethod.latin.uix.ai.AiFix
import org.futo.inputmethod.latin.uix.ai.AiTarget
import org.futo.inputmethod.latin.uix.ai.AiTask
import org.futo.inputmethod.latin.uix.settings.SettingsActivity

/** What an AI task read from the text field, and what it needs to put the answer back. */
private class AiSnapshot(
    val ic: InputConnection,
    val text: String,
    val hadSelection: Boolean,
    val beforeLen: Int,
    val afterLen: Int,
)

/** The last thing an AI task changed, so it can be undone while the cursor hasn't moved. */
private class AiLastEdit(val original: String, val result: String)

private object AiEditing {
    const val MAX_CHARS = 8000

    @Volatile var last: AiLastEdit? = null
    @Volatile var busy = false

    fun isPasswordField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    /**
     * The selection, or the whole field. For "continue" only the text before the cursor matters:
     * the answer is inserted there.
     */
    fun grab(ic: InputConnection, task: AiTask): AiSnapshot {
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty() && task != AiTask.Continue) {
            return AiSnapshot(ic, selected.toString(), true, 0, 0)
        }
        val before = ic.getTextBeforeCursor(MAX_CHARS + 1, 0)?.toString().orEmpty()
        val after = if (task == AiTask.Continue) "" else ic.getTextAfterCursor(MAX_CHARS + 1, 0)?.toString().orEmpty()
        return AiSnapshot(ic, before + after, false, before.length, after.length)
    }

    fun apply(snapshot: AiSnapshot, task: AiTask, result: String) {
        val ic = snapshot.ic
        ic.beginBatchEdit()
        try {
            ic.finishComposingText()
            when {
                task == AiTask.Continue -> {}
                snapshot.hadSelection -> {} // committing replaces the selection
                else -> ic.deleteSurroundingText(snapshot.beforeLen, snapshot.afterLen)
            }
            ic.commitText(result, 1)
        } finally {
            ic.endBatchEdit()
        }
        last = AiLastEdit(
            original = if (task == AiTask.Continue || task == AiTask.Custom && snapshot.text.isEmpty()) "" else snapshot.text,
            result = result,
        )
    }

    /** Undo the last edit if the cursor is still right after it. */
    fun undo(ic: InputConnection): Boolean {
        val edit = last ?: return false
        val before = ic.getTextBeforeCursor(edit.result.length, 0)?.toString().orEmpty()
        if (before != edit.result) return false
        ic.beginBatchEdit()
        try {
            ic.deleteSurroundingText(edit.result.length, 0)
            ic.commitText(edit.original, 1)
        } finally {
            ic.endBatchEdit()
        }
        last = null
        return true
    }
}

sealed class AiStatus {
    data object Idle : AiStatus()
    data object Working : AiStatus()
    data class Done(val who: String) : AiStatus()
    data class Failed(val message: String) : AiStatus()
}

/** Runs one AI task on the text field and reports progress; used by both the Fix key and the tools window. */
private fun runAiTask(
    manager: KeyboardManagerForAction,
    task: AiTask,
    instruction: String = "",
    report: (AiStatus) -> Unit,
) {
    val ime = manager.getLatinIMEForDebug()
    val ic = ime.getBaseInputConnection()
    if (ic == null) {
        report(AiStatus.Failed("No text field"))
        return
    }
    if (AiEditing.isPasswordField(ime.getBaseInputEditorInfo())) {
        report(AiStatus.Failed(manager.getContext().getString(R.string.ai_password_blocked)))
        return
    }
    if (AiEditing.busy) return

    val snapshot = AiEditing.grab(ic, task)
    if (snapshot.text.length > AiEditing.MAX_CHARS) {
        report(AiStatus.Failed(manager.getContext().getString(R.string.ai_text_too_long)))
        return
    }
    if (snapshot.text.isBlank() && task != AiTask.Custom) {
        report(AiStatus.Failed(manager.getContext().getString(R.string.ai_no_text)))
        return
    }

    AiEditing.busy = true
    report(AiStatus.Working)
    val context = manager.getContext().applicationContext
    val lang = manager.getActiveLocales().firstOrNull()?.language ?: "en"
    manager.getLifecycleScope().launch {
        try {
            val config = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { AiConfig.load(context) }
            val result = AiFix.run(context, snapshot.text, config, lang, task, instruction)
            result.fold(
                onSuccess = { (text, who: AiTarget) ->
                    // The text may have changed while we waited: don't overwrite something newer
                    val now = AiEditing.grab(snapshot.ic, task)
                    if (now.text != snapshot.text) {
                        report(AiStatus.Failed(context.getString(R.string.ai_text_changed)))
                    } else {
                        AiEditing.apply(snapshot, task, text)
                        report(AiStatus.Done(who.displayName))
                    }
                },
                onFailure = { report(AiStatus.Failed(it.message ?: "Error")) }
            )
        } finally {
            AiEditing.busy = false
        }
    }
}

/** One tap: fix the selection, or the whole text field. */
val AiFixAction = Action(
    icon = R.drawable.check_circle,
    name = R.string.action_ai_fix_title,
    simplePressImpl = { manager, _ ->
        val context = manager.getContext()
        runAiTask(manager, AiTask.Proofread) { status ->
            when (status) {
                AiStatus.Working -> Toast.makeText(context, R.string.ai_working, Toast.LENGTH_SHORT).show()
                is AiStatus.Done -> Toast.makeText(
                    context, context.getString(R.string.ai_done_with, status.who), Toast.LENGTH_SHORT
                ).show()
                is AiStatus.Failed -> Toast.makeText(context, status.message, Toast.LENGTH_LONG).show()
                AiStatus.Idle -> {}
            }
        }
    },
    windowImpl = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiToolsContents(manager: KeyboardManagerForAction) {
    val context = LocalContext.current
    val scheme = LocalKeyboardScheme.current
    var status by remember { mutableStateOf<AiStatus>(AiStatus.Idle) }
    var canUndo by remember { mutableStateOf(AiEditing.last != null) }
    val instruction: MutableState<String> = remember { mutableStateOf("") }

    val run = { task: AiTask, text: String ->
        runAiTask(manager, task, text) {
            status = it
            if (it is AiStatus.Done) canUndo = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp)
    ) {
        // Status line
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (val s = status) {
                AiStatus.Idle -> Text(
                    stringResource(R.string.ai_tools_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.0f)
                )
                AiStatus.Working -> {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.ai_working), modifier = Modifier.weight(1.0f))
                }
                is AiStatus.Done -> Text(
                    stringResource(R.string.ai_done_with, s.who),
                    color = scheme.primary,
                    modifier = Modifier.weight(1.0f)
                )
                is AiStatus.Failed -> Text(
                    s.message,
                    color = scheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1.0f)
                )
            }
            if (canUndo) {
                TextButton(onClick = {
                    val ic = manager.getLatinIMEForDebug().getBaseInputConnection()
                    if (ic != null && AiEditing.undo(ic)) {
                        canUndo = false
                        status = AiStatus.Idle
                    } else {
                        Toast.makeText(context, R.string.ai_cant_undo, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.ai_undo)) }
            }
            TextButton(onClick = { SettingsActivity.openToNavDest(context, "ai") }) {
                Text(stringResource(R.string.ai_open_settings))
            }
        }

        // Tools
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            AiTask.Tools.forEach { task ->
                Surface(
                    color = scheme.keyboardContainer,
                    contentColor = scheme.onKeyboardContainer,
                    shape = CircleShape,
                    modifier = Modifier.clip(CircleShape).clickable(enabled = status != AiStatus.Working) { run(task, "") }
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(task.icon)
                        Text(stringResource(task.title), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Custom instruction
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
            Surface(
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outline),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1.0f).heightIn(min = 48.dp)
            ) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                    ActionTextEditor(
                        text = instruction,
                        multiline = false,
                        autocorrect = true,
                        autofocus = false,
                        placeholder = stringResource(R.string.ai_instruction_hint),
                        modifier = Modifier.fillMaxWidth(),
                        onEnter = {
                            if (instruction.value.isNotBlank()) run(AiTask.Custom, instruction.value)
                        }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { run(AiTask.Custom, instruction.value) },
                enabled = instruction.value.isNotBlank() && status != AiStatus.Working,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(painterResource(R.drawable.check), contentDescription = stringResource(R.string.ai_task_custom))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** The AI writing tools: tone changes, shorten, expand, continue, or any instruction. */
val AiToolsAction = Action(
    icon = R.drawable.sparkles,
    name = R.string.action_ai_tools_title,
    simplePressImpl = null,
    canShowKeyboard = true,
    windowImpl = { manager, _ ->
        object : ActionWindow() {
            @Composable
            override fun windowName(): String = stringResource(R.string.action_ai_tools_title)

            @Composable
            override fun WindowContents(keyboardShown: Boolean) {
                AiToolsContents(manager)
            }
        }
    },
)
