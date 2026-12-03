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

/** Основной виджет 4×3. Остальные размеры — наследники, вся логика общая. */
open class ScheduleWidget : AppWidgetProvider() {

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
        updateAll(context)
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

        /** Что есть в каждом размере: день, блок «Далее», число строк списка, короткий статус. */
        private class Spec(
            val cls: Class<*>,
            val layout: Int,
            val day: Boolean,
            val next: Boolean,
            val rows: Int,
            val shortStatus: Boolean
        )

        private val SPECS = listOf(
            Spec(ScheduleWidget::class.java, R.layout.widget, true, true, 8, false),
            Spec(Widget2x1::class.java, R.layout.widget_2x1, false, false, 0, true),
            Spec(Widget4x1::class.java, R.layout.widget_4x1, false, true, 0, true),
            Spec(Widget2x2::class.java, R.layout.widget_2x2, true, true, 0, true),
            Spec(Widget4x2::class.java, R.layout.widget_4x2, true, true, 4, false),
            Spec(Widget3x3::class.java, R.layout.widget_3x3, true, true, 5, false),
            Spec(Widget4x4::class.java, R.layout.widget_4x4, true, true, 8, false)
        )

        private class State(
            val ended: String? = null,
            val dayLine: String = "",
            val status: String = "",
            val statusShort: String = "",
            val big: String = "",
            val nextText: String = "",
            val remaining: Long = 0L,
            val total: Long = 1L,
            val cur: Int = -1,
            val anchor: Int = 0,
            val lessons: List<Lesson> = emptyList(),
            val nextUpdate: Long = 0L
        )

        private fun tickIntent(context: Context): PendingIntent {
            val i = Intent(context, ScheduleWidget::class.java).setAction(ACTION_TICK)
            return PendingIntent.getBroadcast(
                context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            var state: State? = null
            for (spec in SPECS) {
                val ids = mgr.getAppWidgetIds(ComponentName(context, spec.cls))
                if (ids.isEmpty()) continue
                val s = state ?: compute()
                state = s
                mgr.updateAppWidget(ids, bind(context, spec, s))
            }
            val done = state
            if (done == null) {
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(tickIntent(context))
                return
            }
            scheduleAt(context, done.nextUpdate)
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

        private fun fillRows(v: RemoteViews, lessons: List<Lesson>, cur: Int, rows: Int, start: Int) {
            for (k in 0 until rows) {
                val i = start + k
                if (i >= lessons.size) {
                    v.setViewVisibility(BOX[k], View.GONE)
                    continue
                }
                val l = lessons[i]
                val isCur = i == cur
                v.setViewVisibility(BOX[k], View.VISIBLE)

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
                v.setTextViewText(NAME[k], sb)

                val b = Schedule.bells[i]
                v.setTextViewText(TIME[k], fmt(b.first) + "–" + fmt(b.second))
                v.setTextColor(TIME[k], if (isCur) BLUE else GRAY)
            }
        }

        /** Считает, что сейчас происходит и когда нужно обновиться в следующий раз. */
        private fun compute(): State {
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
                return State(ended = "Сегодня выходной!", nextUpdate = nextMidnight)
            }

            val n = lessons.size
            fun st(i: Int): Long = Schedule.bells[i].first * MIN
            fun en(i: Int): Long = Schedule.bells[i].second * MIN

            if (ms >= en(n - 1)) {
                return State(ended = "Уроки окончены, можно домой!", nextUpdate = nextMidnight)
            }

            var cur = -1
            var anchor = 0
            var status = ""
            var statusShort = ""
            var big = ""
            var dayLine = DAYS[dow]
            var remaining = 0L
            var total = 1L
            var nextText = ""
            var nextUpdate = nextMinute

            if (ms < st(0)) {
                status = "ДО НАЧАЛА УРОКОВ"
                statusShort = "ДО УРОКОВ"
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
                    anchor = idx
                    val l = lessons[idx]
                    status = "СЕЙЧАС ИДЁТ УРОК " + (idx + 1)
                    statusShort = "УРОК " + (idx + 1)
                    big = l.full
                    if (l.cab.isNotEmpty()) dayLine = dayLine + " · КАБ. " + l.cab
                    remaining = en(idx) - ms
                    total = en(idx) - st(idx)
                    nextText = if (idx + 1 < n) lessonText(lessons[idx + 1]) else "домой!"
                } else {
                    anchor = idx + 1
                    status = "ДО КОНЦА ПЕРЕМЕНЫ"
                    statusShort = "ПЕРЕМЕНА"
                    big = "Перемена"
                    remaining = st(idx + 1) - ms
                    total = st(idx + 1) - en(idx)
                    nextText = lessonText(lessons[idx + 1])
                }
            }

            return State(
                null, dayLine, status, statusShort, big, nextText,
                remaining, total, cur, anchor, lessons, nextUpdate
            )
        }

        private fun bind(context: Context, spec: Spec, s: State): RemoteViews {
            val v = RemoteViews(context.packageName, spec.layout)

            val ended = s.ended
            if (ended != null) {
                v.setViewVisibility(R.id.content, View.GONE)
                v.setViewVisibility(R.id.tvEnd, View.VISIBLE)
                v.setTextViewText(R.id.tvEnd, ended)
                return v
            }
            v.setViewVisibility(R.id.content, View.VISIBLE)
            v.setViewVisibility(R.id.tvEnd, View.GONE)

            if (spec.day) v.setTextViewText(R.id.tvDay, s.dayLine)
            v.setTextViewText(R.id.tvStatus, if (spec.shortStatus) s.statusShort else s.status)
            v.setTextViewText(R.id.tvName, s.big)
            if (spec.next) v.setTextViewText(R.id.tvNext, s.nextText)

            v.setImageViewBitmap(
                R.id.ring,
                ringBitmap((s.remaining.toFloat() / s.total.toFloat()).coerceIn(0f, 1f))
            )

            var cap = "мин"
            if (s.remaining < MIN) {
                cap = "сек"
                v.setViewVisibility(R.id.tvMin, View.GONE)
                v.setViewVisibility(R.id.chrono, View.VISIBLE)
                v.setChronometerCountDown(R.id.chrono, true)
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + s.remaining, null, true)
            } else {
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.chrono, View.GONE)
                v.setViewVisibility(R.id.tvMin, View.VISIBLE)
                val mins = (s.remaining + MIN - 1) / MIN
                if (mins >= 100) {
                    cap = "ч"
                    v.setTextViewText(R.id.tvMin, ((mins + 59) / 60).toString())
                } else {
                    v.setTextViewText(R.id.tvMin, mins.toString())
                }
            }
            v.setTextViewText(R.id.tvCap, cap)

            if (spec.rows > 0) {
                val start = s.anchor.coerceAtMost(s.lessons.size - spec.rows).coerceAtLeast(0)
                fillRows(v, s.lessons, s.cur, spec.rows, start)
            }
            return v
        }
    }
}

class Widget2x1 : ScheduleWidget()
class Widget4x1 : ScheduleWidget()
class Widget2x2 : ScheduleWidget()
class Widget4x2 : ScheduleWidget()
class Widget3x3 : ScheduleWidget()
class Widget4x4 : ScheduleWidget()
