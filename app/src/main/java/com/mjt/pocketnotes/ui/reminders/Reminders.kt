package com.mjt.pocketnotes.ui.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mjt.pocketnotes.MainActivity
import com.mjt.pocketnotes.PocketNotesApp
import java.util.concurrent.TimeUnit

/**
 * Schedules note reminders with WorkManager. Survives reboots because WorkManager
 * persists its queue, which avoids needing a separate BOOT_COMPLETED receiver.
 */
object ReminderScheduler {
    private const val CHANNEL_ID = "note_reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(CHANNEL_ID, "Note reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminders you set on notes"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(context: Context, noteId: Long, triggerAt: Long, title: String) {
        ensureChannel(context)
        val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.NONE)
            .setInputData(workDataOf("noteId" to noteId, "title" to title, "triggerAt" to triggerAt))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(noteId), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, noteId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(noteId))
    }

    /** Returns false when notifications are blocked, so the reminder can stay queued. */
    fun notifyNow(context: Context, noteId: Long, title: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            // Nothing can be shown without the runtime permission; leave the
            // reminder stored so it fires once the user allows notifications.
            return false
        }
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NOTE_ID, noteId)
        }
        val pending = PendingIntent.getActivity(
            context, noteId.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title.ifBlank { "Note reminder" })
            .setContentText("Tap to open your note")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(noteId.toInt(), notification)
        return true
    }

    private fun workName(noteId: Long) = "note-reminder-$noteId"

    /** True on Android 13+ until the user allows notifications, when reminders cannot be shown. */
    fun needsNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val noteId = inputData.getLong("noteId", 0L)
        val title = inputData.getString("title").orEmpty()
        val shown = ReminderScheduler.notifyNow(applicationContext, noteId, title)
        // Clear the stored reminder only once it was actually shown.
        if (shown) runCatching { PocketNotesApp.database.clearReminder(noteId) }
        return Result.success()
    }
}

/** Re-arms reminders that were stored but not yet delivered. Called at startup. */
object ReminderBootstrap {
    fun restore(context: Context) {
        Thread {
            runCatching {
                val now = System.currentTimeMillis()
                val pending = PocketNotesApp.database.pendingReminders(now)
                pending.forEach { reminder ->
                    // Anything overdue is delivered promptly rather than lost.
                    ReminderScheduler.schedule(context, reminder.noteId, now + 1500, reminder.noteTitle)
                }
            }
        }.start()
    }
}
