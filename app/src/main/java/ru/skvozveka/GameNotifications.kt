package ru.skvozveka

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock

/**
 * Opt-in, one-shot offline reminder. The Activity owns permission prompts and
 * user preference; call schedule only after opt-in and cancel on foreground.
 * Register this receiver as exported=false. No exact-alarm/boot permission needed.
 */
class GameNotifications : BroadcastReceiver() {
    @SuppressLint("MissingPermission") // Guarded by canNotify; revocation is caught below.
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMIND) return
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (!preferences.getBoolean("scheduled", false)) return
        preferences.edit().putBoolean("scheduled", false).apply()
        if (!canNotify(context)) return
        val english = intent.getStringExtra("language") == "en"
        val launch = PendingIntent.getActivity(context, OPEN_REQUEST,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = if (english) "Your city awaits" else "Город ждёт вас"
        val text = if (english) "Four hours have passed. Return to collect your offline earnings."
            else "Прошло четыре часа. Вернитесь в город за офлайн-доходом."
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else Notification.Builder(context).setPriority(Notification.PRIORITY_LOW)
        val notification = builder
            .setSmallIcon(R.drawable.ic_tab_chronicle)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(launch)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        // Permission may be revoked between canNotify() and notify().
        try {
            manager(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // A reminder is optional and must never crash a saved game.
        }
    }

    companion object {
        private const val CHANNEL_ID = "offline_city"
        private const val ACTION_REMIND = "ru.skvozveka.OFFLINE_REMINDER"
        private const val PREFERENCES = "offline_reminder"
        private const val REMINDER_REQUEST = 4301
        private const val OPEN_REQUEST = 4302
        private const val NOTIFICATION_ID = 4303
        private const val FOUR_HOURS = 4 * 60 * 60 * 1000L
        private const val WINDOW = 15 * 60 * 1000L

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val english = context.resources.configuration.locales[0].language == "en"
            val channel = NotificationChannel(CHANNEL_ID,
                if (english) "City reminders" else "Напоминания о городе",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = if (english) "An optional reminder after four hours away."
                    else "Необязательное напоминание через четыре часа вне игры."
                setShowBadge(false)
            }
            manager(context).createNotificationChannel(channel)
        }

        /** Does not request permission, create an alarm or post a notification. */
        fun canNotify(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false
            val service = manager(context)
            if (!service.areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= 26 && service.getNotificationChannel(CHANNEL_ID)?.importance
                == NotificationManager.IMPORTANCE_NONE) return false
            return true
        }

        /**
         * Schedule a single inexact reminder in 4h (15 minute delivery window;
         * battery saving/Doze may defer it further). Never asks for permission.
         * Return false when blocked by Android or the user. No device posts here.
         */
        fun schedule(context: Context, language: String = "ru"): Boolean {
            createChannel(context)
            if (!canNotify(context)) {
                cancel(context)
                return false
            }
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pending = reminder(context, language)
            return try {
                alarm.setWindow(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + FOUR_HOURS, WINDOW, pending)
                context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                    .edit().putBoolean("scheduled", true).apply()
                true
            } catch (_: SecurityException) {
                cancel(context)
                false
            }
        }

        /** Cancel an outstanding alarm and clear an already displayed reminder. */
        fun cancel(context: Context) {
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit().putBoolean("scheduled", false).apply()
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pending = PendingIntent.getBroadcast(context, REMINDER_REQUEST,
                Intent(context, GameNotifications::class.java).setAction(ACTION_REMIND),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pending != null) {
                alarm.cancel(pending)
                pending.cancel()
            }
            manager(context).cancel(NOTIFICATION_ID)
        }

        private fun manager(context: Context) =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        private fun reminder(context: Context, language: String): PendingIntent =
            PendingIntent.getBroadcast(context, REMINDER_REQUEST,
                Intent(context, GameNotifications::class.java).setAction(ACTION_REMIND)
                    .putExtra("language", if (language == "en") "en" else "ru"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
