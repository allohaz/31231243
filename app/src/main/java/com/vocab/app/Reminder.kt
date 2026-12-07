package com.vocab.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

object Reminder {
    const val CHANNEL = "reminder"

    private fun pending(ctx: Context, code: Int, kind: String): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).putExtra("kind", kind)
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun next(h: Int, m: Int): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis() + 60_000L) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    /** Основное напоминание в привычное время + вечернее «спасение серии», если урока ещё не было. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val main = pending(ctx, 1, "main")
        val rescue = pending(ctx, 3, "rescue")
        am.cancel(main); am.cancel(rescue)
        if (!Store.remind) return
        val smart = Store.smartRemind
        val t = if (smart) next(Store.typicalHour(), if (Store.rHour == Store.typicalHour()) Store.rMin else 0) else next(Store.rHour, Store.rMin)
        am.setAndAllowWhileIdle(AlarmManager.RTC, t, main)
        if (smart) am.setAndAllowWhileIdle(AlarmManager.RTC, next(20, 30), rescue)
    }

    fun show(ctx: Context, kind: String = "main") {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val done = Store.today() > 0
        val streak = Store.streak()
        if (Store.smartRemind) {
            if (done) return                                   // сегодня урок уже пройден, не беспокоим
            if (kind == "rescue" && streak == 0) return        // спасать нечего
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Напоминания", NotificationManager.IMPORTANCE_LOW)
            ch.setSound(null, null)
            ch.enableVibration(false)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
        val now = System.currentTimeMillis()
        val due = Data.words.count { Store.isDue(it.w, now) }
        val wod = Data.wordOfDay()
        val hi = if (Store.name.isBlank()) "" else "${Store.name}, "
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val title: String
        val text: String
        if (kind == "rescue" && streak > 0) {
            title = "Серия под угрозой"
            text = "${hi}до конца дня ${24 - h} ч. Один короткий урок сохранит серию $streak ${daysWord(streak)}."
        } else {
            title = "Время для слов"
            val wordLine = if (wod != null) " Слово дня: ${wod.s}: ${wod.m}." else ""
            text = (if (due > 0) "${hi}к повторению: $due ${plural(due)}." else "${hi}пора пройти урок.") +
                (if (streak > 0 && !done) " Серия $streak ${daysWord(streak)} ждёт." else "") + wordLine
        }
        val open = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(if (kind == "rescue") 8 else 7, n)
        } catch (e: SecurityException) {
        }
    }

    fun plural(n: Int): String {
        val a = n % 100
        val b = n % 10
        return when {
            a in 11..14 -> "слов"
            b == 1 -> "слово"
            b in 2..4 -> "слова"
            else -> "слов"
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Store.init(context)
        Data.load(context)
        Reminder.show(context, intent?.getStringExtra("kind") ?: "main")
        Reminder.schedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            Store.init(context)
            Reminder.schedule(context)
        }
    }
}
