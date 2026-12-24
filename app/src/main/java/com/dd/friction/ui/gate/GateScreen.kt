package com.dd.friction.ui.gate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dd.friction.R
import java.util.Locale

@Composable
fun GateScreen(
    onExit: () -> Unit,
    viewModel: GateViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.startGate() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.stopGate() }

    GateContent(
        state = state,
        intention = viewModel.intention,
        onIntentionChange = viewModel::onIntentionChange,
        onTapUnlock = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.onTapUnlock()
        },
        onOpen = { if (viewModel.open()) onExit() },
        onEmergencyOpen = { if (viewModel.emergencyOpen()) onExit() },
        onCancel = onExit,
    )
}

@Composable
private fun GateContent(
    state: GateUiState,
    intention: String,
    onIntentionChange: (String) -> Unit,
    onTapUnlock: () -> Unit,
    onOpen: () -> Unit,
    onEmergencyOpen: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.gate_opening),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = state.appLabel, style = MaterialTheme.typography.titleLarge)

        Spacer(Modifier.height(32.dp))

        if (state.isFrozen) {
            Text(
                text = stringResource(R.string.gate_frozen_title).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatFreezeTime(state.freezeRemainingSeconds),
                style = MaterialTheme.typography.displayLarge,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.gate_frozen_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.appOpensToday > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.gate_frozen_repeats,
                        state.appOpensToday,
                        state.appOpensToday,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            if (state.requireIntention) {
                Text(text = stringResource(R.string.gate_question), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = intention,
                    onValueChange = onIntentionChange,
                    placeholder = { Text(stringResource(R.string.gate_hint)) },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(28.dp))
            }

            if (state.requiredTaps > 0) {
                val progress = state.tapCount.toFloat() / state.requiredTaps.toFloat()
                val progressText = if (state.tapsRemaining > 0) {
                    stringResource(R.string.gate_tap_progress, state.tapCount, state.requiredTaps)
                } else {
                    stringResource(R.string.gate_tap_unlocked, state.tapCount, state.requiredTaps)
                }
                Text(
                    text = progressText,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = MaterialTheme.colorScheme.onBackground,
                    trackColor = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onTapUnlock,
                    enabled = state.tapsRemaining > 0,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                ) {
                    val label = if (state.tapsRemaining > 0) {
                        stringResource(R.string.gate_tap_button, state.tapsRemaining)
                    } else {
                        stringResource(R.string.gate_tap_done)
                    }
                    Text(text = label, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(16.dp))
            }

            if (state.nextFreezeMinutes > 0) {
                Text(
                    text = stringResource(R.string.gate_next_freeze, state.nextFreezeMinutes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        // The safe choice is the big, obvious one.
        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(text = stringResource(R.string.gate_cancel), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onOpen,
            enabled = state.canOpen,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.gate_open))
        }
        TextButton(
            onClick = onEmergencyOpen,
            enabled = state.canEmergencyOpen,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val emergencyLabel = if (state.emergenciesRemaining > 0) {
                stringResource(R.string.gate_emergency_open, state.emergenciesRemaining)
            } else {
                stringResource(R.string.gate_emergency_none)
            }
            Text(
                text = emergencyLabel,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

private fun formatFreezeTime(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    val hours = safeSeconds / 3600L
    val minutes = (safeSeconds % 3600L) / 60L
    val seconds = safeSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}
