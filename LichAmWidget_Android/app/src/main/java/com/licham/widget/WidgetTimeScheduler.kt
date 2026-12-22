package com.licham.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object WidgetTimeScheduler {

    private const val PREF_NAME = "lich_am_time_sync_prefs"
    private const val KEY_AUTO_TIME_SYNC = "auto_time_sync_enabled"
    private const val KEY_LAST_TIME_SYNC_MS = "last_time_sync_ms"

    private const val REQ_MIDNIGHT = 3001
    private const val REQ_TIME_SYNC = 3002

    fun isAutoTimeSyncEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_TIME_SYNC, true)
    }

    fun setAutoTimeSyncEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_TIME_SYNC, enabled)
            .apply()
        if (enabled) {
            scheduleAll(context)
        } else {
            cancelAll(context)
        }
    }

    fun markLastSynced(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_TIME_SYNC_MS, System.currentTimeMillis())
            .apply()
    }

    fun getLastSyncedMs(context: Context): Long {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_TIME_SYNC_MS, 0L)
    }

    fun canUseExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAll(context: Context) {
        if (!isAutoTimeSyncEnabled(context)) return
        scheduleNextMidnight(context)
        scheduleNextTimeTick(context)
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildPendingIntent(context, LichAmWidgetProvider.ACTION_MIDNIGHT_SYNC, REQ_MIDNIGHT))
        am.cancel(buildPendingIntent(context, LichAmWidgetProvider.ACTION_TIME_SYNC, REQ_TIME_SYNC))
    }

    fun nextMidnightMillis(): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 3)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextQuarterHourMillis(): Long {
        val now = Calendar.getInstance()
        val curMin = now.get(Calendar.MINUTE)
        val nextQuarter = ((curMin / 15) + 1) * 15
        val cal = (now.clone() as Calendar).apply {
            if (nextQuarter >= 60) {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
            } else {
                set(Calendar.MINUTE, nextQuarter)
            }
            set(Calendar.SECOND, 2)
            set(Calendar.MILLISECOND, 0)
        }
        // Tránh đặt quá sát thời điểm hiện tại (< 30 giây)
        if (cal.timeInMillis - now.timeInMillis < 30_000L) {
            cal.add(Calendar.MINUTE, 15)
        }
        return cal.timeInMillis
    }

    private fun scheduleNextMidnight(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, LichAmWidgetProvider.ACTION_MIDNIGHT_SYNC, REQ_MIDNIGHT)
        scheduleSafe(context, am, nextMidnightMillis(), pi)
    }

    private fun scheduleNextTimeTick(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, LichAmWidgetProvider.ACTION_TIME_SYNC, REQ_TIME_SYNC)
        scheduleSafe(context, am, nextQuarterHourMillis(), pi)
    }

    private fun scheduleSafe(
        context: Context,
        am: AlarmManager,
        triggerAtMillis: Long,
        pi: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (canUseExactAlarms(context)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    private fun buildPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, LichAmWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun formatSyncSummary(context: Context): String {
        val enabled = isAutoTimeSyncEnabled(context)
        if (!enabled) {
            return "Trạng thái: Đang tắt tự động đồng bộ ngày giờ."
        }
        val mode = if (canUseExactAlarms(context)) "Chính xác từng giây (00:00 & mỗi 15 phút)" else "Tiêu chuẩn (AllowWhileIdle)"
        val fmtTime = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault())
        val fmtLast = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault())
        val lastMs = getLastSyncedMs(context)
        val lastStr = if (lastMs > 0L) fmtLast.format(Date(lastMs)) else "Chưa ghi nhận"
        val nextTick = fmtTime.format(Date(nextQuarterHourMillis()))
        val nextMid = fmtTime.format(Date(nextMidnightMillis()))
        return "Chế độ: $mode\nLần đồng bộ gần nhất: $lastStr\nĐồng bộ kế tiếp: $nextTick • Chuyển ngày: $nextMid"
    }
}
