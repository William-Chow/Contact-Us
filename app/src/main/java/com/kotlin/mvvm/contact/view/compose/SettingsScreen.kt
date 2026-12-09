package com.kotlin.mvvm.contact.view.compose

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.reminders.ReminderPrefs
import com.kotlin.mvvm.contact.reminders.ReminderSettings
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: ReminderPrefs,
    notificationsAllowed: Boolean,
    onBackClick: () -> Unit,
    onEnableNotifications: () -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onChange: ((ReminderPrefs) -> ReminderPrefs) -> Unit
) {
    val context = LocalContext.current
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var pickingDays by rememberSaveable { mutableStateOf(false) }
    val is24h = DateFormat.is24HourFormat(context)

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    TextButton(onClick = onBackClick, modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(stringResource(R.string.back), color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text(
                        text = stringResource(R.string.menu_reminder_settings),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            if (!notificationsAllowed) {
                SectionHeader(stringResource(R.string.settings_notifications))
                GroupedCard {
                    InfoRow(
                        label = stringResource(R.string.settings_notifications),
                        value = stringResource(R.string.settings_notifications_off),
                        valueColor = MaterialTheme.colorScheme.error,
                        trailing = {
                            TextButton(onClick = onEnableNotifications) {
                                Text(stringResource(R.string.notifications_turn_on), color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_reminders))
            GroupedCard {
                InfoRow(
                    label = stringResource(R.string.settings_time),
                    value = LocalTime.of(prefs.hour, prefs.minute).format(
                        DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", LocalConfiguration.current.locales[0])
                    ),
                    onClick = { pickingTime = true }
                )
                CardDivider()
                SwitchRow(stringResource(R.string.settings_birthdays), prefs.birthdays) { on ->
                    onChange { it.copy(birthdays = on) }
                }
                CardDivider()
                SwitchRow(stringResource(R.string.settings_day_before), prefs.dayBefore, enabled = prefs.birthdays) { on ->
                    onChange { it.copy(dayBefore = on) }
                }
                CardDivider()
                SwitchRow(stringResource(R.string.settings_catch_ups), prefs.catchUps) { on ->
                    onChange { it.copy(catchUps = on) }
                }
            }

            SectionHeader(stringResource(R.string.chat_temporary_contacts))
            GroupedCard {
                InfoRow(
                    label = stringResource(R.string.settings_temporary_keep_for),
                    value = pluralStringResource(R.plurals.days, prefs.temporaryDays, prefs.temporaryDays),
                    onClick = { pickingDays = true }
                )
            }
            Text(
                text = stringResource(R.string.settings_footer),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 24.dp)
            )
        }
    }

    if (pickingTime) {
        val state = rememberTimePickerState(prefs.hour, prefs.minute, is24h)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text(stringResource(R.string.settings_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    pickingTime = false
                    onTimeChange(state.hour, state.minute)
                }) { Text(stringResource(R.string.ok), color = MaterialTheme.colorScheme.tertiary) }
            },
            dismissButton = {
                TextButton(onClick = { pickingTime = false }) {
                    Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (pickingDays) {
        AlertDialog(
            onDismissRequest = { pickingDays = false },
            title = { Text(stringResource(R.string.settings_temporary_keep_for)) },
            text = {
                Column {
                    ReminderSettings.TEMPORARY_DAY_CHOICES.forEach { days ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pickingDays = false
                                    onChange { it.copy(temporaryDays = days) }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefs.temporaryDays == days,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(pluralStringResource(R.plurals.days, days, days))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingDays = false }) {
                    Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
        )
    }
}
