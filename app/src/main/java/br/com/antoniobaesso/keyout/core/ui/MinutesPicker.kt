package br.com.antoniobaesso.keyout.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.antoniobaesso.keyout.R

/** Atalhos e campo para digitar os minutos. [text] só contém dígitos. */
@Composable
fun MinutesPicker(text: String, onChange: (String) -> Unit, options: List<Int>, enabled: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { minutes ->
                FilterChip(
                    selected = text == minutes.toString(),
                    onClick = { onChange(minutes.toString()) },
                    label = { Text(stringResource(R.string.minutes_short, minutes)) },
                    enabled = enabled,
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { typed -> onChange(typed.filter { it in '0'..'9' }.take(4)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            label = { Text(stringResource(R.string.minutes)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}
