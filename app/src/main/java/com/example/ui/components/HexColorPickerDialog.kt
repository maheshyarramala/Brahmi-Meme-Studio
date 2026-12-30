package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Reusable custom Hex (#RRGGBB) and RGB slider picker dialog shared across
 * Image Editor and Video Editor color swatch rows.
 */
@Composable
fun HexColorPickerDialog(
    initialHex: Long,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit,
    title: String = "Custom Color"
) {
    val initRgb = initialHex and 0x00FFFFFFL
    var red by remember(initialHex) { mutableFloatStateOf(((initRgb shr 16) and 0xFF).toFloat()) }
    var green by remember(initialHex) { mutableFloatStateOf(((initRgb shr 8) and 0xFF).toFloat()) }
    var blue by remember(initialHex) { mutableFloatStateOf((initRgb and 0xFF).toFloat()) }
    var hexInput by remember(initialHex) {
        mutableStateOf(String.format("#%06X", initRgb))
    }
    val currentArgb = (0xFFL shl 24) or
        (red.toInt().coerceIn(0, 255).toLong() shl 16) or
        (green.toInt().coerceIn(0, 255).toLong() shl 8) or
        blue.toInt().coerceIn(0, 255).toLong()
    val hexValid = hexInput.trim().removePrefix("#").matches(Regex("^[0-9a-fA-F]{6}$"))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(currentArgb))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.trim().take(7)
                        hexInput = cleaned
                        val digits = cleaned.removePrefix("#")
                        if (digits.matches(Regex("^[0-9a-fA-F]{6}$"))) {
                            val parsed = digits.toLong(16)
                            red = ((parsed shr 16) and 0xFF).toFloat()
                            green = ((parsed shr 8) and 0xFF).toFloat()
                            blue = (parsed and 0xFF).toFloat()
                        }
                    },
                    singleLine = true,
                    isError = hexInput.isNotBlank() && !hexValid,
                    label = { Text("Hex (#RRGGBB)") },
                    modifier = Modifier.fillMaxWidth().testTag("hex_color_input")
                )
                Text(
                    "R: ${red.toInt()} • G: ${green.toInt()} • B: ${blue.toInt()}",
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = red,
                    onValueChange = {
                        red = it
                        hexInput = String.format("#%02X%02X%02X", red.toInt(), green.toInt(), blue.toInt())
                    },
                    valueRange = 0f..255f
                )
                Slider(
                    value = green,
                    onValueChange = {
                        green = it
                        hexInput = String.format("#%02X%02X%02X", red.toInt(), green.toInt(), blue.toInt())
                    },
                    valueRange = 0f..255f
                )
                Slider(
                    value = blue,
                    onValueChange = {
                        blue = it
                        hexInput = String.format("#%02X%02X%02X", red.toInt(), green.toInt(), blue.toInt())
                    },
                    valueRange = 0f..255f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(currentArgb) },
                modifier = Modifier.testTag("hex_color_apply_btn")
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
