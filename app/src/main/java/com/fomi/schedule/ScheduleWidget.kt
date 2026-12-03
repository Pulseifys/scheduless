package com.fomi.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAll(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    override fun onDisabled(context: Context) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(tickIntent(context))
    }

    companion object {
        const val ACTION_TICK = "com.fomi.schedule.TICK"
        private const val MIN = 60_000L

        private val BLUE = Color.parseColor("#4C8DFF")
        private val WHITE = Color.WHITE
        private val GRAY = Color.parseColor("#99FFFFFF")

        private val BOX = intArrayOf(R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6, R.id.b7, R.id.b8)
        private val NAME = intArrayOf(R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6, R.id.n7, R.id.n8)
        private val TIME = intArrayOf(R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6, R.id.t7, R.id.t8)

        private val DAYS = arrayOf(
            "", "ВОСКРЕСЕНЬЕ", "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА"
        )

        private fun tickIntent(context: Context): PendingIntent {
            val i = Intent(context, ScheduleWidget::class.java).setAction(ACTION_TICK)
            return PendingIntent.getBroadcast(
                context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
            if (ids.isEmpty()) return
            val result = render(context)
            mgr.updateAppWidget(ids, result.first)
            scheduleAt(context, result.second)
        }

        private fun scheduleAt(context: Context, at: Long) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = tickIntent(context)
            try {
                val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
                if (exact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }

        private fun lessonText(l: Lesson): String =
            if (l.cab.isEmpty()) l.short else l.short + " (" + l.cab + ")"

        private fun fmt(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)

        private fun showEnd(v: RemoteViews, text: String) {
            v.setViewVisibility(R.id.content, View.GONE)
            v.setViewVisibility(R.id.tvEnd, View.VISIBLE)
            v.setTextViewText(R.id.tvEnd, text)
        }

        private fun ringBitmap(frac: Float): Bitmap {
            val size = 160
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val stroke = 14f
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke
            p.strokeCap = Paint.Cap.ROUND
            val pad = stroke / 2f + 2f
            val r = RectF(pad, pad, size - pad, size - pad)
            p.color = Color.parseColor("#33FFFFFF")
            c.drawArc(r, 0f, 360f, false, p)
            p.color = BLUE
            c.drawArc(r, -90f, 360f * frac, false, p)
            return bmp
        }

        private fun fillRows(v: RemoteViews, lessons: List<Lesson>, cur: Int) {
            for (i in 0 until 8) {
                if (i >= lessons.size) {
                    v.setViewVisibility(BOX[i], View.GONE)
                    continue
                }
                val l = lessons[i]
                val isCur = i == cur
                v.setViewVisibility(BOX[i], View.VISIBLE)

                val sb = SpannableStringBuilder()
                val num = (i + 1).toString() + ". "
                sb.append(num)
                sb.setSpan(
                    ForegroundColorSpan(if (isCur) BLUE else GRAY),
                    0, num.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                val s = sb.length
                sb.append(l.short)
                sb.setSpan(ForegroundColorSpan(if (isCur) BLUE else WHITE), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (l.cab.isNotEmpty()) {
                    val c0 = sb.length
                    sb.append(" (" + l.cab + ")")
                    sb.setSpan(
                        ForegroundColorSpan(if (isCur) BLUE else GRAY),
                        c0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                v.setTextViewText(NAME[i], sb)

                val b = Schedule.bells[i]
                v.setTextViewText(TIME[i], fmt(b.first) + "–" + fmt(b.second))
                v.setTextColor(TIME[i], if (isCur) BLUE else GRAY)
            }
        }

        /** Возвращает готовый виджет и время, когда его нужно обновить в следующий раз. */
        fun render(context: Context): Pair<RemoteViews, Long> {
            val v = RemoteViews(context.packageName, R.layout.widget)
            val now = Calendar.getInstance()
            val nowMs = now.timeInMillis

            val day = now.clone() as Calendar
            day.set(Calendar.HOUR_OF_DAY, 0)
            day.set(Calendar.MINUTE, 0)
            day.set(Calendar.SECOND, 0)
            day.set(Calendar.MILLISECOND, 0)
            val dayStart = day.timeInMillis
            day.add(Calendar.DAY_OF_MONTH, 1)
            val nextMidnight = day.timeInMillis + 5000L
            val ms = nowMs - dayStart
            val nextMinute = (nowMs / MIN + 1) * MIN + 500L

            val dow = now.get(Calendar.DAY_OF_WEEK)
            val lessons = Schedule.week[dow] ?: emptyList()
            if (lessons.isEmpty()) {
                showEnd(v, "Сегодня выходной!")
                return Pair(v, nextMidnight)
            }

            val n = lessons.size
            fun st(i: Int): Long = Schedule.bells[i].first * MIN
            fun en(i: Int): Long = Schedule.bells[i].second * MIN

            if (ms >= en(n - 1)) {
                showEnd(v, "Уроки окончены, можно домой!")
                return Pair(v, nextMidnight)
            }

            v.setViewVisibility(R.id.content, View.VISIBLE)
            v.setViewVisibility(R.id.tvEnd, View.GONE)

            var cur = -1
            var status = ""
            var big = ""
            var dayLine = DAYS[dow]
            var remaining = 0L
            var total = 1L
            var nextText = ""
            var nextUpdate = nextMinute

            if (ms < st(0)) {
                status = "ДО НАЧАЛА УРОКОВ"
                big = "Скоро уроки"
                remaining = st(0) - ms
                total = 60 * MIN
                nextText = lessonText(lessons[0])
                if (remaining > 61 * MIN) {
                    nextUpdate = minOf(nowMs + 30 * MIN, nowMs + remaining - 60 * MIN)
                }
            } else {
                var idx = 0
                var inBreak = false
                for (i in 0 until n) {
                    if (ms >= st(i) && ms < en(i)) {
                        idx = i
                        break
                    }
                    if (i < n - 1 && ms >= en(i) && ms < st(i + 1)) {
                        idx = i
                        inBreak = true
                        break
                    }
                }
                if (!inBreak) {
                    cur = idx
                    val l = lessons[idx]
                    status = "СЕЙЧАС ИДЁТ УРОК " + (idx + 1)
                    big = l.full
                    if (l.cab.isNotEmpty()) dayLine = dayLine + " · КАБ. " + l.cab
                    remaining = en(idx) - ms
                    total = en(idx) - st(idx)
                    nextText = if (idx + 1 < n) lessonText(lessons[idx + 1]) else "домой!"
                } else {
                    status = "ДО КОНЦА ПЕРЕМЕНЫ"
                    big = "Перемена"
                    remaining = st(idx + 1) - ms
                    total = st(idx + 1) - en(idx)
                    nextText = lessonText(lessons[idx + 1])
                }
            }

            v.setTextViewText(R.id.tvDay, dayLine)
            v.setTextViewText(R.id.tvStatus, status)
            v.setTextViewText(R.id.tvName, big)
            v.setTextViewText(R.id.tvNext, nextText)
            v.setImageViewBitmap(R.id.ring, ringBitmap((remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)))

            var cap = "мин"
            if (remaining < MIN) {
                cap = "сек"
                v.setViewVisibility(R.id.tvMin, View.GONE)
                v.setViewVisibility(R.id.chrono, View.VISIBLE)
                v.setChronometerCountDown(R.id.chrono, true)
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + remaining, null, true)
            } else {
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.chrono, View.GONE)
                v.setViewVisibility(R.id.tvMin, View.VISIBLE)
                val mins = (remaining + MIN - 1) / MIN
                if (mins >= 100) {
                    cap = "ч"
                    v.setTextViewText(R.id.tvMin, ((mins + 59) / 60).toString())
                } else {
                    v.setTextViewText(R.id.tvMin, mins.toString())
                }
            }
            v.setTextViewText(R.id.tvCap, cap)

            fillRows(v, lessons, cur)
            return Pair(v, nextUpdate)
        }
    }
}
