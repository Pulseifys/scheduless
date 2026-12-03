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
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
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

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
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

        /** Что есть в раскладке: день, статус, название, блок «Далее», число строк списка, время в списке. */
        private class Spec(
            val layout: Int,
            val day: Boolean,
            val status: Boolean,
            val name: Boolean,
            val next: Boolean,
            val rows: Int,
            val times: Boolean,
            val shortStatus: Boolean,
            val ring: Int,
            val dw: Int,
            val dh: Int,
            val nameH: Int
        )

        private val L1X1 = Spec(R.layout.widget_1x1, false, false, false, false, 0, false, true, 40, 40, 40, 0)
        private val L2X1 = Spec(R.layout.widget_2x1, false, true, true, false, 0, false, true, 38, 110, 40, 0)
        private val L4X1 = Spec(R.layout.widget_4x1, false, true, true, true, 0, false, true, 38, 250, 40, 0)
        private val L2X2 = Spec(R.layout.widget_2x2, true, true, true, true, 0, false, true, 42, 110, 110, 0)
        private val L4X2 = Spec(R.layout.widget_4x2, true, true, true, true, 4, true, false, 40, 250, 110, 0)
        private val L2X3 = Spec(R.layout.widget_2x3, true, true, true, true, 3, false, true, 40, 110, 180, 0)
        private val L2X4 = Spec(R.layout.widget_2x4, true, true, true, true, 6, false, true, 40, 110, 250, 0)
        private val L3X3 = Spec(R.layout.widget_3x3, true, true, true, true, 5, true, false, 46, 180, 180, 32)
        private val L4X3 = Spec(R.layout.widget, true, true, true, true, 8, true, false, 52, 250, 180, 0)
        private val L4X4 = Spec(R.layout.widget_4x4, true, true, true, true, 8, true, false, 56, 250, 250, 44)

        /** Подбирает раскладку по реальному размеру виджета в клетках. */
        private fun pick(wc: Int, hc: Int): Spec {
            if (wc <= 1) return L1X1
            if (hc <= 1) return if (wc <= 2) L2X1 else L4X1
            if (hc == 2) return if (wc <= 2) L2X2 else L4X2
            if (hc == 3) {
                if (wc <= 2) return L2X3
                return if (wc == 3) L3X3 else L4X3
            }
            return if (wc <= 2) L2X4 else L4X4
        }

        private fun cells(dp: Int): Int = Math.round((dp + 30) / 70f).coerceAtLeast(1)

        private class Prov(val cls: Class<*>, val wc: Int, val hc: Int)

        private val PROVS = listOf(
            Prov(Widget1x1::class.java, 1, 1), Prov(Widget1x2::class.java, 1, 2),
            Prov(Widget1x3::class.java, 1, 3), Prov(Widget1x4::class.java, 1, 4),
            Prov(Widget2x1::class.java, 2, 1), Prov(Widget2x2::class.java, 2, 2),
            Prov(Widget2x3::class.java, 2, 3), Prov(Widget2x4::class.java, 2, 4),
            Prov(Widget3x1::class.java, 3, 1), Prov(Widget3x2::class.java, 3, 2),
            Prov(Widget3x3::class.java, 3, 3), Prov(Widget3x4::class.java, 3, 4),
            Prov(Widget4x1::class.java, 4, 1), Prov(Widget4x2::class.java, 4, 2),
            Prov(ScheduleWidget::class.java, 4, 3), Prov(Widget4x4::class.java, 4, 4)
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
            for (p in PROVS) {
                val ids = mgr.getAppWidgetIds(ComponentName(context, p.cls))
                for (id in ids) {
                    val s = state ?: compute()
                    state = s
                    val o = mgr.getAppWidgetOptions(id)
                    val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                    var h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                    if (h <= 0) h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                    val wc = if (w > 0) cells(w) else p.wc
                    val hc = if (h > 0) cells(h) else p.hc
                    mgr.updateAppWidget(id, bind(context, pick(wc, hc), s, w, h))
                }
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
            val size = 320
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val stroke = 28f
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

        private fun fillRows(v: RemoteViews, lessons: List<Lesson>, cur: Int, rows: Int, start: Int, times: Boolean, scale: Float) {
            for (k in 0 until rows) {
                val i = start + k
                if (i >= lessons.size) {
                    v.setViewVisibility(BOX[k], View.GONE)
                    continue
                }
                val l = lessons[i]
                val isCur = i == cur
                v.setViewVisibility(BOX[k], View.VISIBLE)
                v.setTextViewTextSize(NAME[k], TypedValue.COMPLEX_UNIT_SP, 11f * scale)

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

                if (times) {
                    val b = Schedule.bells[i]
                    v.setTextViewText(TIME[k], fmt(b.first) + "–" + fmt(b.second))
                    v.setTextColor(TIME[k], if (isCur) BLUE else GRAY)
                    v.setTextViewTextSize(TIME[k], TypedValue.COMPLEX_UNIT_SP, 9f * scale)
                }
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

        private fun bind(context: Context, spec: Spec, s: State, w: Int, h: Int): RemoteViews {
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
            if (spec.status) v.setTextViewText(R.id.tvStatus, if (spec.shortStatus) s.statusShort else s.status)
            if (spec.name) v.setTextViewText(R.id.tvName, s.big)
            if (spec.next) v.setTextViewText(R.id.tvNext, s.nextText)

            // Масштаб от реального размера виджета на экране
            val scale = if (w > 0 && h > 0)
                minOf(w.toFloat() / spec.dw, h.toFloat() / spec.dh).coerceIn(0.85f, 2.6f) else 1f
            fun sz(id: Int, sp: Float) = v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp * scale)
            if (spec.day) sz(R.id.tvDay, 10.5f)
            if (spec.status) sz(R.id.tvStatus, 10.5f)
            if (spec.next) {
                sz(R.id.tvNext, 12.5f)
                sz(R.id.tvLbl, 10f)
            }
            sz(R.id.tvMin, spec.ring * 0.36f)
            sz(R.id.chrono, spec.ring * 0.27f)
            sz(R.id.tvCap, spec.ring * 0.17f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                v.setViewLayoutWidth(R.id.ringBox, spec.ring * scale, TypedValue.COMPLEX_UNIT_DIP)
                v.setViewLayoutHeight(R.id.ringBox, spec.ring * scale, TypedValue.COMPLEX_UNIT_DIP)
                if (spec.nameH > 0) {
                    v.setViewLayoutHeight(R.id.tvName, spec.nameH * scale, TypedValue.COMPLEX_UNIT_DIP)
                }
            }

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
                fillRows(v, s.lessons, s.cur, spec.rows, start, spec.times, scale)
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
class Widget1x1 : ScheduleWidget()
class Widget1x2 : ScheduleWidget()
class Widget1x3 : ScheduleWidget()
class Widget1x4 : ScheduleWidget()
class Widget2x3 : ScheduleWidget()
class Widget2x4 : ScheduleWidget()
class Widget3x1 : ScheduleWidget()
class Widget3x2 : ScheduleWidget()
class Widget3x4 : ScheduleWidget()
