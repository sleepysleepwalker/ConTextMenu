package org.sleepysleepwalker.contextmenu

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.nativeClipboardManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.getSelectedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * State controller that programmatically displays the system text context menu ([TextToolbar])
 * for mouse interactions on Android.
 *
 * On Android devices where right-click is intercepted by the firmware as a Back event and touch
 * selection handles do not appear for mouse input, this controller triggers the floating toolbar
 * on mouse text selection release or primary button long-press.
 */
class TextFieldContextMenuController(
    private val textToolbar: TextToolbar,
    private val clipboard: Clipboard,
    private val scope: CoroutineScope,
    private val resolveText: (ClipData) -> String,
    private val getValue: () -> TextFieldValue,
    private val setValue: (TextFieldValue) -> Unit,
    private val getReadOnly: () -> Boolean,
) {
    internal val focusRequester = FocusRequester()
    internal var bounds: Rect = Rect.Zero

    internal val currentSelection: TextRange
        get() = getValue().selection

    val onValueChange: (TextFieldValue) -> Unit = { newValue ->
        val oldValue = getValue()
        if (newValue.text != oldValue.text || newValue.selection != oldValue.selection) {
            hide()
        }
        setValue(newValue)
    }

    fun show(targetValue: TextFieldValue = getValue()) {
        focusRequester.requestFocus()

        val canEdit = !getReadOnly()
        val hasSelection = !targetValue.selection.collapsed
        val hasText = targetValue.text.isNotEmpty()
        val description = clipboard.nativeClipboardManager.primaryClipDescription
        val canPaste = description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true ||
            description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) == true

        textToolbar.showMenu(
            rect = bounds,
            onCopyRequested = if (hasSelection) ::copy else null,
            onCutRequested = if (hasSelection && canEdit) ::cut else null,
            onPasteRequested = if (canPaste && canEdit) ::paste else null,
            onSelectAllRequested = if (hasText && targetValue.selection.length != targetValue.text.length) ::selectAll else null
        )
    }

    fun hide() {
        textToolbar.hide()
    }

    private fun copy() {
        val selected = getValue().getSelectedText().text
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, selected)))
        }
        hide()
    }

    private fun cut() {
        val current = getValue()
        val selected = current.getSelectedText().text
        val min = current.selection.min
        val max = current.selection.max
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, selected)))
        }
        setValue(
            current.copy(
                text = current.text.removeRange(min, max),
                selection = TextRange(min)
            )
        )
        hide()
    }

    private fun paste() {
        scope.launch {
            val clipEntry = clipboard.getClipEntry() ?: return@launch
            val pastedText = resolveText(clipEntry.clipData)
            if (pastedText.isEmpty()) return@launch

            val current = getValue()
            val min = current.selection.min
            val max = current.selection.max
            setValue(
                current.copy(
                    text = current.text.replaceRange(min, max, pastedText),
                    selection = TextRange(min + pastedText.length)
                )
            )
        }
        hide()
    }

    private fun selectAll() {
        val current = getValue()
        val updated = current.copy(selection = TextRange(0, current.text.length))
        setValue(updated)
        scope.launch {
            yield()
            show(updated)
        }
    }
}

/**
 * Creates and remembers a [TextFieldContextMenuController] bound to the current [TextFieldValue].
 *
 * Pass [TextFieldContextMenuController.onValueChange] to the text field so the toolbar is
 * dismissed only when the text or selection actually changes, ignoring no-op IME callbacks.
 */
@Composable
fun rememberTextFieldContextMenuController(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    readOnly: Boolean,
): TextFieldContextMenuController {
    val textToolbar = LocalTextToolbar.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentReadOnly by rememberUpdatedState(readOnly)

    return remember(textToolbar, clipboard, scope, context) {
        TextFieldContextMenuController(
            textToolbar = textToolbar,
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
            setValue = { currentOnValueChange(it) },
            getReadOnly = { currentReadOnly }
        )
    }
}

/**
 * Attaches focus tracking, layout bounds reporting, and mouse pointer handling from a
 * [TextFieldContextMenuController] to a text field.
 *
 * When combined with [tvTextFieldControl], apply [tvTextFieldControl] **before** this modifier:
 * both observe [PointerEventPass.Initial] without consuming events, so `tvTextFieldControl`
 * switches `readOnly` off on `Press` before this modifier shows the menu on `Release`.
 */
fun Modifier.textFieldContextMenu(
    controller: TextFieldContextMenuController,
): Modifier = this
    .focusRequester(controller.focusRequester)
    .onFocusChanged { focusState ->
        if (!focusState.isFocused) {
            controller.hide()
        }
    }
    .onGloballyPositioned { coordinates ->
        controller.bounds = coordinates.boundsInRoot()
    }
    .pointerInput(controller) {
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis

        awaitPointerEventScope {
            var pressTimeMillis: Long? = null

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.type == PointerType.Mouse } ?: continue

                when (event.type) {
                    PointerEventType.Press -> {
                        if (change.changedToDown() && event.buttons.isPrimaryPressed) {
                            pressTimeMillis = change.uptimeMillis
                        }
                    }

                    PointerEventType.Release -> {
                        if (change.changedToUp()) {
                            val downTime = pressTimeMillis
                            pressTimeMillis = null

                            val isLongPress = downTime != null &&
                                (change.uptimeMillis - downTime) >= longPressTimeout
                            val hasSelection = !controller.currentSelection.collapsed

                            if (hasSelection || isLongPress) {
                                controller.show()
                            }
                        }
                    }
                }

                // Do not consume pointer events here: rely on the underlying text field to place the cursor
                // and handle text selection (both drag and double-click) natively before Release.
            }
        }
    }
