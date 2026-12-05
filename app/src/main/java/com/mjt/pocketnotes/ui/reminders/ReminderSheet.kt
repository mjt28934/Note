package com.mjt.pocketnotes.ui.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates
import java.util.Calendar

/** Simple, predictable reminder choices instead of a full date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSheet(
    existing: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppColors.current
    val options = buildList {
        add("In 1 hour" to System.currentTimeMillis() + 60 * 60 * 1000)
        add("This evening" to atHour(18))
        add("Tomorrow morning" to atHour(8, daysAhead = 1))
        add("Tomorrow evening" to atHour(18, daysAhead = 1))
        add("Next week" to atHour(9, daysAhead = 7))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceRaised) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIcon()
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Reminder", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (existing != null) "Currently ${Dates.full(existing)}" else "Get notified to come back",
                        color = colors.textTertiary,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            options.forEach { (label, time) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Radii.sm)
                        .clickable { onPick(time) }
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(Dates.day(time), color = colors.textTertiary, fontSize = 12.sp)
                }
            }
            if (existing != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Remove reminder",
                    color = colors.danger,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(Radii.sm).clickable { onPick(null) }.padding(vertical = 12.dp, horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CircleIcon() {
    val colors = LocalAppColors.current
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(colors.accentSoft)
            .border(1.dp, colors.accent.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(Icons.Default.Alarm, null, tint = colors.accent, modifier = Modifier.size(16.dp))
    }
}

private fun atHour(hour: Int, daysAhead: Int = 0): Long {
    val calendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysAhead)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    // If the chosen time already passed today, push it forward a day.
    if (daysAhead == 0 && calendar.timeInMillis <= System.currentTimeMillis()) {
        calendar.add(Calendar.DAY_OF_YEAR, 1)
    }
    return calendar.timeInMillis
}
