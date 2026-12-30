package com.infinicada.focuspocus.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.infinicada.focuspocus.R
import java.util.Calendar

/** Turns one goal's reminder on and picks its time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderCard(
    /** Minutes since midnight; null while the reminder is off. */
    minute: Int?,
    suggestedMinute: Int,
    weekly: Boolean,
    notificationsAllowed: Boolean,
    onChange: (minute: Int?) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    extra: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    var picking by rememberSaveable { mutableStateOf(false) }
    AppCard {
        SwitchRow(
            title = stringResource(R.string.reminder_enable),
            description = stringResource(
                if (weekly) R.string.reminder_weekly_desc else R.string.reminder_daily_desc
            ),
            checked = minute != null,
            onCheckedChange = { onChange(if (it) suggestedMinute else null) }
        )
        if (minute != null) {
            val time = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, minute / 60)
                set(Calendar.MINUTE, minute % 60)
            }.time
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.reminder_time, DateFormat.getTimeFormat(context).format(time)),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { picking = true }) { Text(stringResource(R.string.reminder_change)) }
            }
            if (!notificationsAllowed) {
                Text(
                    stringResource(R.string.reminder_blocked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = onOpenNotificationSettings) {
                    Text(stringResource(R.string.reminder_allow))
                }
            }
        }
        extra()
    }

    if (picking && minute != null) {
        val state = rememberTimePickerState(
            initialHour = minute / 60,
            initialMinute = minute % 60,
            is24Hour = DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                Button(onClick = {
                    picking = false
                    onChange(state.hour * 60 + state.minute)
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { TimePicker(state = state) }
        )
    }
}
