package com.enderminecraft.nxu8emu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

@Composable
fun KeyboardToolbar(
    modifier: Modifier = Modifier,
    onAction: (Int) -> Unit,
    onPasteClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    fun fire(action: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onAction(action)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                IconButton(onClick = { fire(1) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                }
                IconButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPasteClick()
                }) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste")
                }
                IconButton(onClick = { fire(3) }) {
                    Icon(Icons.Rounded.KeyboardHide, contentDescription = "Done")
                }
            }
            Row {
                IconButton(onClick = { fire(4) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Left")
                }
                IconButton(onClick = { fire(5) }) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up")
                }
                IconButton(onClick = { fire(6) }) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down")
                }
                IconButton(onClick = { fire(7) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Right")
                }
            }
        }
    }
}
