package org.sleepysleepwalker.contextmenu

import android.content.ClipData
import android.content.ClipDescription
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.getSelectedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "ContextMenuDebug"

class TextFieldContextMenuController(
    private val label: String,
    private val textToolbar: TextToolbar,
    private val clipboard: Clipboard,
    private val scope: CoroutineScope,
    private val resolveText: (ClipData) -> String,
    private val getValue: () -> TextFieldValue,
    private val onValueChange: (TextFieldValue) -> Unit
) {
    internal val focusRequester = FocusRequester()
    internal var bounds: Rect = Rect.Zero

    fun show(targetValue: TextFieldValue = getValue()) {
        Log.d(TAG, "[$label] controller.show() START, toolbarStatus=${textToolbar.status}")
        focusRequester.requestFocus()

        val hasSelection = !targetValue.selection.collapsed
        val hasText = targetValue.text.isNotEmpty()
        val description = clipboard.nativeClipboard.primaryClipDescription
        val canPaste = description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true ||
                description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) == true

        textToolbar.showMenu(
            rect = bounds,
            onCopyRequested = if (hasSelection) ::copy else null,
            onCutRequested = if (hasSelection) ::cut else null,
            onPasteRequested = if (canPaste) ::paste else null,
            onSelectAllRequested = if (hasText && targetValue.selection.length != targetValue.text.length) ::selectAll else null
        )
        Log.d(TAG, "[$label] controller.show() END, toolbarStatus=${textToolbar.status}")
    }

    fun hide(reason: String = "manual") {
        Log.d(TAG, "[$label] controller.hide(reason=$reason), toolbarStatus=${textToolbar.status}")
        textToolbar.hide()
    }

    private fun copy() {
        Log.d(TAG, "[$label] action: copy")
        val selected = getValue().getSelectedText().text
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, selected)))
        }
        hide("copy")
    }

    private fun cut() {
        Log.d(TAG, "[$label] action: cut")
        val current = getValue()
        val selected = current.getSelectedText().text
        val min = current.selection.min
        val max = current.selection.max
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, selected)))
        }
        onValueChange(
            current.copy(
                text = current.text.removeRange(min, max),
                selection = TextRange(min)
            )
        )
        hide("cut")
    }

    private fun paste() {
        Log.d(TAG, "[$label] action: paste")
        scope.launch {
            val clipEntry = clipboard.getClipEntry() ?: return@launch
            val pastedText = resolveText(clipEntry.clipData)
            if (pastedText.isEmpty()) return@launch

            val current = getValue()
            val min = current.selection.min
            val max = current.selection.max
            onValueChange(
                current.copy(
                    text = current.text.replaceRange(min, max, pastedText),
                    selection = TextRange(min + pastedText.length)
                )
            )
        }
        hide("paste")
    }

    private fun selectAll() {
        Log.d(TAG, "[$label] action: selectAll")
        val current = getValue()
        val updated = current.copy(selection = TextRange(0, current.text.length))
        onValueChange(updated)
        scope.launch {
            kotlinx.coroutines.yield() // даём текущему ActionMode завершиться после клика
            show(updated)
        }
    }
}

@Composable
fun rememberTextFieldContextMenuController(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit
): TextFieldContextMenuController {
    val rawTextToolbar = LocalTextToolbar.current
    val loggingTextToolbar = remember(rawTextToolbar) {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = rawTextToolbar.status

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?
            ) {
                Log.d(TAG, ">>> TextToolbar.showMenu() rect=$rect")
                rawTextToolbar.showMenu(
                    rect,
                    onCopyRequested,
                    onPasteRequested,
                    onCutRequested,
                    onSelectAllRequested
                )
            }

            override fun hide() {
                Log.d(TAG, "<<< TextToolbar.hide() called by:\n${Throwable().stackTrace.take(8).joinToString("\n")}")
                rawTextToolbar.hide()
            }
        }
    }

    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    return remember(loggingTextToolbar, clipboard, scope, context, label) {
        TextFieldContextMenuController(
            label = label,
            textToolbar = loggingTextToolbar,
            clipboard = clipboard,
            scope = scope,
            resolveText = { clipData ->
                if (clipData.itemCount > 0) {
                    clipData.getItemAt(0).coerceToText(context)?.toString().orEmpty()
                } else {
                    ""
                }
            },
            getValue = { currentValue },
            onValueChange = { currentOnValueChange(it) }
        )
    }
}

fun Modifier.textFieldContextMenu(controller: TextFieldContextMenuController): Modifier = this
    .focusRequester(controller.focusRequester)
    .onGloballyPositioned { controller.bounds = it.boundsInRoot() }