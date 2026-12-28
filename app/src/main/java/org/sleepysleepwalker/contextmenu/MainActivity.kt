package org.sleepysleepwalker.contextmenu

import android.os.Bundle
import android.util.Log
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.sleepysleepwalker.contextmenu.ui.theme.ConTextMenuTheme

private const val TAG = "ContextMenuDebug"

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
    val contextMenu = rememberTextFieldContextMenuController(
        label = label,
        value = value,
        onValueChange = onValueChange
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                Log.d(TAG, "[$label] onValueChange: '${it.text}', sel=${it.selection}")
                contextMenu.hide("onValueChange")
                onValueChange(it)
            },
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focusState ->
                    Log.d(TAG, "[$label] onFocusChanged: isFocused=${focusState.isFocused}")
                }
                .textFieldContextMenu(contextMenu),
            label = { Text(label) }
        )

        Button(
            onClick = {
                Log.d(TAG, "[$label] Button clicked")
                contextMenu.show()
            }
        ) {
            Text("Меню")
        }
    }
}
