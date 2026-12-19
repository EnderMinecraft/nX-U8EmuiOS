package com.enderminecraft.nxu8emu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.enderminecraft.nxu8emu.ShellUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: ShellUiState,
    onDismiss: () -> Unit,
    onUpdate: (ShellUiState) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            SettingSwitchRow(
                title = "Adaptive Theme (System)",
                checked = state.followSystemTheme,
                onCheckedChange = { onUpdate(state.copy(followSystemTheme = it)) }
            )
            if (!state.followSystemTheme) {
                SettingSwitchRow(
                    title = "Dark Mode",
                    checked = state.isDarkMode,
                    onCheckedChange = { onUpdate(state.copy(isDarkMode = it)) }
                )
            }
            SettingSwitchRow(
                title = "Haptic Feedback",
                checked = state.hapticsEnabled,
                onCheckedChange = { onUpdate(state.copy(hapticsEnabled = it)) }
            )
            SettingSwitchRow(
                title = "Low Power Mode (25 FPS)",
                checked = state.lowPowerMode,
                onCheckedChange = { onUpdate(state.copy(lowPowerMode = it)) }
            )
            SettingSwitchRow(
                title = "Limit Emulator Speed",
                checked = state.limitEmuSpeed,
                onCheckedChange = { onUpdate(state.copy(limitEmuSpeed = it)) }
            )
            SettingSwitchRow(
                title = "Disable Audio Stream",
                checked = state.disableAudioStream,
                onCheckedChange = { onUpdate(state.copy(disableAudioStream = it)) }
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "UI Scale: %.2f×".format(state.uiScale),
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = state.uiScale,
                    onValueChange = { onUpdate(state.copy(uiScale = it)) },
                    valueRange = 0.5f..3.0f
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
