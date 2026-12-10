package com.example.codedrill

import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import java.util.Calendar

object Scheduler {
    /** Morning, afternoon, evening. Change these to whatever you like (hour, minute). */
    val TIMES = listOf(9 to 0, 14 to 0, 19 to 0)
    const val CHANNEL = "drill"
    const val NOTIF_ID = 42

    fun scheduleAll(c: Context) = TIMES.forEachIndexed { i, (h, m) -> schedule(c, i, h, m) }

    fun schedule(c: Context, code: Int, hour: Int, minute: Int) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }
        val fire = PendingIntent.getBroadcast(
            c, code, Intent(c, AlarmReceiver::class.java).putExtra("code", code),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val show = PendingIntent.getActivity(
            c, 100, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        // setAlarmClock = exact, survives Doze, needs no special permission
        c.getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(cal.timeInMillis, show), fire)
    }

    fun showQuiz(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Practice time", NotificationManager.IMPORTANCE_HIGH)
        )
        val pi = PendingIntent.getActivity(
            c, 0,
            Intent(c, QuizActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Practice time")
            .setContentText("Answer one question to continue")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val code = i.getIntExtra("code", 0)
        Scheduler.TIMES.getOrNull(code)?.let { (h, m) -> Scheduler.schedule(c, code, h, m) } // book tomorrow
        Scheduler.showQuiz(c)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = Scheduler.scheduleAll(c)
}
