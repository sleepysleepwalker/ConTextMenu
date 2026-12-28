package org.sleepysleepwalker.contextmenu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.getSelectedText
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.sleepysleepwalker.contextmenu.ui.theme.ConTextMenuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConTextMenuTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ExperimentScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun ExperimentScreen(modifier: Modifier = Modifier) {
    var textValue1 by remember {
        mutableStateOf(TextFieldValue("Первое поле с текстом"))
    }
    var textValue2 by remember {
        mutableStateOf(TextFieldValue("Второе поле"))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FieldRow(
            label = "Поле 1",
            value = textValue1,
            onValueChange = { textValue1 = it }
        )

        FieldRow(
            label = "Поле 2",
            value = textValue2,
            onValueChange = { textValue2 = it }
        )
    }
}

@Composable
fun FieldRow(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    val textToolbar = LocalTextToolbar.current
    val clipboardManager = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }
    var fieldBounds by remember { mutableStateOf(Rect.Zero) }

    fun showContextMenu() {
        focusRequester.requestFocus()

        val hasSelection = !value.selection.collapsed
        val hasText = value.text.isNotEmpty()
        val canPaste = clipboardManager.hasText()

        textToolbar.showMenu(
            rect = fieldBounds,
            onCopyRequested = if (hasSelection) {
                {
                    clipboardManager.setText(value.getSelectedText())
                    textToolbar.hide()
                }
            } else null,
            onCutRequested = if (hasSelection) {
                {
                    clipboardManager.setText(value.getSelectedText())
                    val min = value.selection.min
                    val max = value.selection.max
                    val newText = value.text.removeRange(min, max)
                    onValueChange(
                        value.copy(
                            text = newText,
                            selection = TextRange(min)
                        )
                    )
                    textToolbar.hide()
                }
            } else null,
            onPasteRequested = if (canPaste) {
                {
                    val pastedText = clipboardManager.getText()?.text.orEmpty()
                    val min = value.selection.min
                    val max = value.selection.max
                    val newText = value.text.replaceRange(min, max, pastedText)
                    val newCursor = min + pastedText.length
                    onValueChange(
                        value.copy(
                            text = newText,
                            selection = TextRange(newCursor)
                        )
                    )
                    textToolbar.hide()
                }
            } else null,
            onSelectAllRequested = if (hasText && value.selection.length != value.text.length) {
                {
                    onValueChange(
                        value.copy(
                            selection = TextRange(0, value.text.length)
                        )
                    )
                    // После выделения всего текста можно переоткрыть меню,
                    // чтобы появились пункты «Копировать» и «Вырезать»
                    textToolbar.hide()
                }
            } else null
        )
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                textToolbar.hide()
                onValueChange(it)
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onGloballyPositioned { coordinates ->
                    fieldBounds = coordinates.boundsInRoot()
                },
            label = { Text(label) }
        )

        Button(
            onClick = { showContextMenu() }
        ) {
            Text("Меню")
        }
    }
}