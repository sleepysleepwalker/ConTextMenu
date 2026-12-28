package org.sleepysleepwalker.contextmenu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.getSelectedText

class TextFieldContextMenuController(
    private val textToolbar: TextToolbar,
    private val clipboardManager: ClipboardManager,
    private val getValue: () -> TextFieldValue,
    private val onValueChange: (TextFieldValue) -> Unit
) {
    internal val focusRequester = FocusRequester()
    internal var bounds: Rect = Rect.Zero

    fun show() {
        focusRequester.requestFocus()

        val current = getValue()
        val hasSelection = !current.selection.collapsed
        val hasText = current.text.isNotEmpty()
        val canPaste = clipboardManager.hasText()

        textToolbar.showMenu(
            rect = bounds,
            onCopyRequested = if (hasSelection) ::copy else null,
            onCutRequested = if (hasSelection) ::cut else null,
            onPasteRequested = if (canPaste) ::paste else null,
            onSelectAllRequested = if (hasText && current.selection.length != current.text.length) ::selectAll else null
        )
    }

    fun hide() {
        textToolbar.hide()
    }

    private fun copy() {
        clipboardManager.setText(getValue().getSelectedText())
        hide()
    }

    private fun cut() {
        val current = getValue()
        clipboardManager.setText(current.getSelectedText())
        val min = current.selection.min
        val max = current.selection.max
        onValueChange(
            current.copy(
                text = current.text.removeRange(min, max),
                selection = TextRange(min)
            )
        )
        hide()
    }

    private fun paste() {
        val current = getValue()
        val pastedText = clipboardManager.getText()?.text.orEmpty()
        val min = current.selection.min
        val max = current.selection.max
        onValueChange(
            current.copy(
                text = current.text.replaceRange(min, max, pastedText),
                selection = TextRange(min + pastedText.length)
            )
        )
        hide()
    }

    private fun selectAll() {
        val current = getValue()
        onValueChange(
            current.copy(selection = TextRange(0, current.text.length))
        )
        hide()
    }
}

@Composable
fun rememberTextFieldContextMenuController(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit
): TextFieldContextMenuController {
    val textToolbar = LocalTextToolbar.current
    val clipboardManager = LocalClipboardManager.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    return remember(textToolbar, clipboardManager) {
        TextFieldContextMenuController(
            textToolbar = textToolbar,
            clipboardManager = clipboardManager,
            getValue = { currentValue },
            onValueChange = { currentOnValueChange(it) }
        )
    }
}

fun Modifier.textFieldContextMenu(controller: TextFieldContextMenuController): Modifier = this
    .focusRequester(controller.focusRequester)
    .onGloballyPositioned { controller.bounds = it.boundsInRoot() }