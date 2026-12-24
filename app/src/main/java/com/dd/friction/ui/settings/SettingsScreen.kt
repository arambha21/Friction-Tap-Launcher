package com.dd.friction.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dd.friction.R
import com.dd.friction.domain.model.FrictionSettings
import com.dd.friction.domain.model.HomeText
import com.dd.friction.domain.model.InstalledApp
import com.dd.friction.domain.model.SearchMode
import com.dd.friction.domain.model.SettingChange
import com.dd.friction.domain.model.ThemeMode
import com.dd.friction.domain.model.UnlockPhrase
import com.dd.friction.ui.components.PlainTextButton
import com.dd.friction.ui.model.AppItem

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The built-in words stay in resources so they can be translated; nothing is stored until an edit.
    val homeText = HomeTextUi(
        reminders = state.settings.homeReminders ?: stringArrayResource(R.array.home_reminders).toList(),
        menuHint = state.settings.menuHint ?: stringResource(R.string.home_menu),
        isCustom = state.settings.homeReminders != null || state.settings.menuHint != null,
    )

    SettingsContent(
        state = state,
        homeText = homeText,
        hasPendingChange = viewModel.pendingChange != null,
        onBack = onBack,
        onRequest = viewModel::request,
        onAddHomeApp = viewModel::openHomeAppPicker,
        onRemoveHomeApp = viewModel::removeHomeApp,
        onEditReminder = { index -> viewModel.editReminder(index, homeText.reminders) },
        onRemoveReminder = { index -> viewModel.removeReminder(index, homeText.reminders) },
        onEditMenuHint = { viewModel.editMenuHint(homeText.menuHint) },
        onResetHomeText = viewModel::resetHomeText,
        onOpenHomeSettings = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
    )

    if (viewModel.isPickingHomeApp) {
        HomeAppPicker(
            candidates = state.homeCandidates,
            onPick = viewModel::addHomeApp,
            onDismiss = viewModel::closeHomeAppPicker,
        )
    }

    viewModel.editingText?.let { target ->
        HomeTextEditor(
            title = stringResource(
                when {
                    target is HomeTextTarget.MenuHint -> R.string.settings_home_text_edit_hint
                    target is HomeTextTarget.Reminder && target.index in homeText.reminders.indices ->
                        R.string.settings_home_text_edit_reminder
                    else -> R.string.settings_home_text_new_reminder
                },
            ),
            text = viewModel.draftText,
            maxLength = viewModel.draftMaxLength,
            isValid = viewModel.isDraftValid,
            onTextChange = viewModel::onDraftChange,
            onSave = { viewModel.saveDraft(homeText.reminders) },
            onDismiss = viewModel::closeEditor,
        )
    }

    viewModel.pendingChange?.let { change ->
        ConfirmDialog(
            change = change,
            text = viewModel.confirmationText,
            isValid = viewModel.isConfirmationValid,
            onTextChange = viewModel::onConfirmationChange,
            onConfirm = viewModel::confirm,
            onDismiss = viewModel::dismiss,
        )
    }
}

/** The home screen words as the screen shows them, with the built-in ones filled in. */
private data class HomeTextUi(
    val reminders: List<String>,
    val menuHint: String,
    val isCustom: Boolean,
)

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    homeText: HomeTextUi,
    hasPendingChange: Boolean,
    onBack: () -> Unit,
    onRequest: (SettingChange) -> Unit,
    onAddHomeApp: () -> Unit,
    onRemoveHomeApp: (InstalledApp) -> Unit,
    onEditReminder: (Int) -> Unit,
    onRemoveReminder: (Int) -> Unit,
    onEditMenuHint: () -> Unit,
    onResetHomeText: () -> Unit,
    onOpenHomeSettings: () -> Unit,
) {
    val settings = state.settings
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                PlainTextButton(
                    text = stringResource(R.string.settings_done),
                    onClick = onBack,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionTitle(stringResource(R.string.settings_home_apps_title))
            Text(
                text = stringResource(
                    R.string.settings_home_apps_hint,
                    state.homeApps.size,
                    FrictionSettings.MAX_HOME_APPS,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (state.homeApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_home_apps_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        items(items = state.homeApps, key = { "home:${it.app.packageName}" }) { item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AppLabel(item = item, modifier = Modifier.weight(1f))
                PlainTextButton(
                    text = stringResource(R.string.settings_remove),
                    onClick = { onRemoveHomeApp(item.app) },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            if (state.canAddHomeApp) {
                PlainTextButton(
                    text = stringResource(R.string.settings_home_apps_add),
                    onClick = onAddHomeApp,
                )
            } else {
                Text(
                    text = stringResource(R.string.settings_home_apps_full),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        item {
            SectionTitle(stringResource(R.string.settings_home_text_title))
            Text(
                text = stringResource(
                    R.string.settings_home_text_hint,
                    homeText.reminders.size,
                    HomeText.MAX_REMINDERS,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (homeText.reminders.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_home_text_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        // Keyed by position: two reminders can share the same words.
        itemsIndexed(items = homeText.reminders, key = { index, _ -> "reminder:$index" }) { index, reminder ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = reminder,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button) { onEditReminder(index) }
                        .padding(vertical = 12.dp),
                )
                PlainTextButton(
                    text = stringResource(R.string.settings_remove),
                    onClick = { onRemoveReminder(index) },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        }

        item {
            if (homeText.reminders.size < HomeText.MAX_REMINDERS) {
                PlainTextButton(
                    text = stringResource(R.string.settings_home_text_add),
                    onClick = { onEditReminder(homeText.reminders.size) },
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onEditMenuHint)
                    .padding(vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_home_text_hint_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = homeText.menuHint,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (homeText.isCustom) {
                PlainTextButton(
                    text = stringResource(R.string.settings_home_text_reset),
                    onClick = onResetHomeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            FrictionSliderSection(
                title = stringResource(R.string.settings_taps_title),
                description = stringResource(R.string.settings_taps_hint),
                value = settings.requiredTaps,
                minValue = FrictionSettings.MIN_REQUIRED_TAPS,
                maxValue = FrictionSettings.MAX_REQUIRED_TAPS,
                stepSize = FrictionSettings.TAP_STEP,
                hasPendingChange = hasPendingChange,
                minLabel = stringResource(R.string.settings_taps_min),
                maxLabel = stringResource(R.string.settings_taps_max),
                valueLabel = { taps ->
                    if (taps == 0) {
                        stringResource(R.string.settings_taps_off)
                    } else {
                        stringResource(R.string.settings_taps_value, taps)
                    }
                },
                onValueCommit = { taps -> onRequest(SettingChange.RequiredTaps(taps)) },
            )
        }

        item {
            FrictionSliderSection(
                title = stringResource(R.string.settings_freeze_title),
                description = stringResource(R.string.settings_freeze_hint),
                value = settings.freezeWaitMinutes,
                minValue = FrictionSettings.MIN_FREEZE_WAIT_MINUTES,
                maxValue = FrictionSettings.MAX_FREEZE_WAIT_MINUTES,
                stepSize = 1,
                hasPendingChange = hasPendingChange,
                minLabel = stringResource(R.string.settings_minutes_min),
                maxLabel = stringResource(R.string.settings_freeze_max),
                valueLabel = { minutes ->
                    if (minutes == 0) {
                        stringResource(R.string.settings_freeze_off)
                    } else {
                        stringResource(R.string.settings_freeze_value, minutes)
                    }
                },
                onValueCommit = { minutes -> onRequest(SettingChange.FreezeWait(minutes)) },
            )
        }

        item {
            FrictionSliderSection(
                title = stringResource(R.string.settings_escalation_title),
                description = stringResource(R.string.settings_escalation_hint),
                value = settings.escalationWaitMinutes,
                minValue = FrictionSettings.MIN_ESCALATION_WAIT_MINUTES,
                maxValue = FrictionSettings.MAX_ESCALATION_WAIT_MINUTES,
                stepSize = 1,
                hasPendingChange = hasPendingChange,
                minLabel = stringResource(R.string.settings_minutes_min),
                maxLabel = stringResource(R.string.settings_escalation_max),
                valueLabel = { minutes ->
                    if (minutes == 0) {
                        stringResource(R.string.settings_escalation_off)
                    } else {
                        stringResource(R.string.settings_escalation_value, minutes)
                    }
                },
                onValueCommit = { minutes -> onRequest(SettingChange.EscalationWait(minutes)) },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_emergency_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SectionTitle(stringResource(R.string.settings_search_title))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                SearchMode.entries.forEach { mode ->
                    val selected = mode == settings.searchMode
                    Text(
                        text = stringResource(mode.labelRes()),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .clickable(role = Role.RadioButton) { onRequest(SettingChange.Search(mode)) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
            Text(
                text = stringResource(settings.searchMode.descriptionRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SectionTitle(stringResource(R.string.settings_theme_title))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == settings.themeMode
                    Text(
                        text = stringResource(mode.labelRes()),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .clickable(role = Role.RadioButton) { onRequest(SettingChange.Theme(mode)) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                label = stringResource(R.string.settings_intention),
                checked = settings.requireIntention,
                onCheckedChange = { onRequest(SettingChange.RequireIntention(it)) },
            )
            ToggleRow(
                label = stringResource(R.string.settings_icons),
                checked = settings.showIcons,
                onCheckedChange = { onRequest(SettingChange.ShowIcons(it)) },
            )
        }

        item {
            SectionTitle(stringResource(R.string.settings_distractions_title))
            Text(
                text = stringResource(R.string.settings_distractions_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (state.distractions.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_distractions_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        items(items = state.distractions, key = { "distraction:${it.packageName}" }) { app ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                PlainTextButton(
                    text = stringResource(R.string.settings_remove),
                    onClick = { onRequest(SettingChange.RemoveDistraction(app.packageName, app.label)) },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionTitle(stringResource(R.string.settings_home_title))
            PlainTextButton(
                text = stringResource(R.string.settings_home_action),
                onClick = onOpenHomeSettings,
            )
        }
    }
}

/** App name, with a muted tag when it is a distraction. */
@Composable
private fun AppLabel(item: AppItem, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = item.app.label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (item.isDistraction) {
            Text(
                text = stringResource(R.string.settings_distraction_tag),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun HomeAppPicker(
    candidates: List<AppItem>,
    onPick: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_home_apps_pick)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = PickerMaxHeight)) {
                items(items = candidates, key = { it.app.packageName }) { item ->
                    AppLabel(
                        item = item,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onPick(item.app) }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

private val PickerMaxHeight = 420.dp

@Composable
private fun FrictionSliderSection(
    title: String,
    description: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    stepSize: Int,
    hasPendingChange: Boolean,
    minLabel: String,
    maxLabel: String,
    valueLabel: @Composable (Int) -> String,
    onValueCommit: (Int) -> Unit,
) {
    var draft by remember(value, hasPendingChange) { mutableFloatStateOf(value.toFloat()) }
    val snapped = ((draft / stepSize).roundToInt() * stepSize).coerceIn(minValue, maxValue)
    val steps = ((maxValue - minValue) / stepSize - 1).coerceAtLeast(0)

    SectionTitle(title)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Text(
            text = valueLabel(snapped),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(Modifier.height(4.dp))
    Slider(
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = {
            if (snapped != value) onValueCommit(snapped)
        },
        valueRange = minValue.toFloat()..maxValue.toFloat(),
        steps = steps,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.onBackground,
            activeTrackColor = MaterialTheme.colorScheme.onBackground,
            inactiveTrackColor = MaterialTheme.colorScheme.outline,
            activeTickColor = MaterialTheme.colorScheme.background,
            inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = minLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = maxLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 32.dp, bottom = 8.dp),
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A one-line editor for a home screen text, with a running character count. */
@Composable
private fun HomeTextEditor(
    title: String,
    text: String,
    maxLength: Int,
    isValid: Boolean,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                supportingText = {
                    Text(stringResource(R.string.settings_home_text_length, text.length, maxLength))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = isValid) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun ConfirmDialog(
    change: SettingChange,
    text: String,
    isValid: Boolean,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.confirm_title)) },
        text = {
            Column {
                Text(change.description(), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.confirm_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = UnlockPhrase.TEXT,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = isValid) {
                Text(stringResource(R.string.confirm_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.confirm_keep))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@StringRes
private fun SearchMode.labelRes(): Int = when (this) {
    SearchMode.Exact -> R.string.search_mode_exact
    SearchMode.Smart -> R.string.search_mode_smart
    SearchMode.Free -> R.string.search_mode_free
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.System -> R.string.theme_mode_system
    ThemeMode.Light -> R.string.theme_mode_light
    ThemeMode.Dark -> R.string.theme_mode_dark
}

@StringRes
private fun SearchMode.descriptionRes(): Int = when (this) {
    SearchMode.Exact -> R.string.search_mode_exact_desc
    SearchMode.Smart -> R.string.search_mode_smart_desc
    SearchMode.Free -> R.string.search_mode_free_desc
}

@Composable
private fun SettingChange.description(): String = when (this) {
    is SettingChange.RequiredTaps -> if (taps <= 0) {
        stringResource(R.string.confirm_taps_off)
    } else {
        stringResource(R.string.confirm_taps, taps)
    }
    is SettingChange.FreezeWait -> if (minutes <= 0) {
        stringResource(R.string.confirm_freeze_off)
    } else {
        stringResource(R.string.confirm_freeze, minutes)
    }
    is SettingChange.EscalationWait -> if (minutes <= 0) {
        stringResource(R.string.confirm_escalation_off)
    } else {
        stringResource(R.string.confirm_escalation, minutes)
    }
    is SettingChange.RequireIntention -> stringResource(R.string.confirm_intention_off)
    is SettingChange.ShowIcons -> stringResource(R.string.confirm_icons_on)
    is SettingChange.RemoveDistraction -> stringResource(R.string.confirm_remove, label)
    is SettingChange.AddHomeApp -> stringResource(R.string.confirm_home_add, label)
    is SettingChange.Search -> stringResource(
        R.string.confirm_search,
        stringResource(mode.labelRes()),
        stringResource(mode.descriptionRes()),
    )
    is SettingChange.AddDistraction,
    is SettingChange.RemoveHomeApp,
    is SettingChange.Theme,
    is SettingChange.HomeReminders,
    is SettingChange.MenuHint,
    -> ""
}
