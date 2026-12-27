package com.group6.newstracker.ui.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.group6.newstracker.R
import com.group6.newstracker.digest.canPostNotifications
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.settings.UserSettings
import com.group6.newstracker.ui.common.LoadingView
import com.group6.newstracker.ui.common.appViewModelFactory
import com.group6.newstracker.ui.common.label
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private enum class PendingAction { ENABLE, SEND_NOW }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel = viewModel(
        factory = appViewModelFactory { SettingsViewModel(it.settings, it.digestScheduler) },
    ),
) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var pendingAction by rememberSaveable { mutableStateOf<PendingAction?>(null) }

    fun perform(action: PendingAction) = when (action) {
        PendingAction.ENABLE -> viewModel.setDigestEnabled(true)
        PendingAction.SEND_NOW -> viewModel.sendDigestNow()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) pendingAction?.let(::perform)
        pendingAction = null
    }

    fun withPermission(action: PendingAction) {
        if (context.canPostNotifications()) {
            permissionDenied = false
            perform(action)
        } else {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_settings)) }) },
    ) { padding ->
        val current = settings
        if (current == null) {
            LoadingView(Modifier.padding(padding))
        } else {
            SettingsContent(
                settings = current,
                permissionDenied = permissionDenied,
                onDigestToggle = { enabled ->
                    if (enabled) withPermission(PendingAction.ENABLE) else viewModel.setDigestEnabled(false)
                },
                onTimeChange = viewModel::setDigestTime,
                onCategoryToggle = viewModel::toggleDigestCategory,
                onDayToggle = viewModel::toggleDigestDay,
                onLanguageChange = viewModel::setLanguage,
                onSendNow = { withPermission(PendingAction.SEND_NOW) },
                onOpenSystemSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun SettingsContent(
    settings: UserSettings,
    permissionDenied: Boolean,
    onDigestToggle: (Boolean) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
    onCategoryToggle: (Category) -> Unit,
    onDayToggle: (DayOfWeek) -> Unit,
    onLanguageChange: (NewsLanguage) -> Unit,
    onSendNow: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTimeDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .widthIn(max = 720.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(settings.digestEnabled, role = Role.Switch, onValueChange = onDigestToggle)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_digest), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_digest_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = settings.digestEnabled, onCheckedChange = null)
        }

        if (permissionDenied) {
            Text(
                stringResource(R.string.settings_permission_denied),
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = onOpenSystemSettings) {
                Text(stringResource(R.string.settings_open_system))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showTimeDialog = true }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.settings_digest_time))
            Text(settings.digestTime.toString(), color = MaterialTheme.colorScheme.primary)
        }

        SectionTitle(R.string.settings_digest_days)
        DayChips(selected = settings.digestDays, onToggle = onDayToggle)

        SectionTitle(R.string.settings_digest_categories)
        Category.entries.forEach { category ->
            val checked = category in settings.digestCategories
            OptionRow(
                label = stringResource(category.label),
                modifier = Modifier.toggleable(checked, role = Role.Checkbox) { onCategoryToggle(category) },
            ) { Checkbox(checked = checked, onCheckedChange = null) }
        }
        OutlinedButton(onClick = onSendNow) { Text(stringResource(R.string.settings_digest_now)) }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        SectionTitle(R.string.settings_language)
        NewsLanguage.entries.forEach { language ->
            val selected = language == settings.language
            OptionRow(
                label = stringResource(language.label),
                modifier = Modifier.selectable(selected, role = Role.RadioButton) { onLanguageChange(language) },
            ) { RadioButton(selected = selected, onClick = null) }
        }

        Text(
            stringResource(R.string.settings_source),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    if (showTimeDialog) {
        TimeDialog(
            initial = settings.digestTime,
            onDismiss = { showTimeDialog = false },
            onConfirm = {
                showTimeDialog = false
                onTimeChange(it)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChips(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit) {
    val russian = Locale.forLanguageTag("ru")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            FilterChip(
                selected = day in selected,
                onClick = { onToggle(day) },
                label = { Text(day.getDisplayName(TextStyle.SHORT_STANDALONE, russian)) },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun OptionRow(label: String, modifier: Modifier = Modifier, control: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        control()
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_digest_time)) },
        text = { TimeInput(state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
