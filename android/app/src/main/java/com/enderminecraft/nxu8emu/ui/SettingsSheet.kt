package com.enderminecraft.nxu8emu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.enderminecraft.nxu8emu.ShellUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    state: ShellUiState,
    onDismiss: () -> Unit,
    onUpdate: (ShellUiState) -> Unit,
    onToggleTool: (Int) -> Unit = {},
    onCloseAllTools: () -> Unit = {}
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.showToolPill && state.toolNames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Emulator Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        onCloseAllTools()
                        onDismiss()
                    }) {
                        Text("Close All")
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.toolNames.forEachIndexed { index, name ->
                        val isOpen = state.toolOpenStates.getOrElse(index) { false }
                        FilterChip(
                            selected = isOpen,
                            onClick = {
                                onToggleTool(index)
                                onDismiss()
                            },
                            label = { Text(name) }
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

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
