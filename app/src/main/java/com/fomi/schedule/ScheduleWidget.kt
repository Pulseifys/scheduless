package com.fomi.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

/** Виджет 4×3. Остальные размеры — наследники, вся логика общая. */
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

        private val WHITE = Color.WHITE
        private val W85 = Color.parseColor("#E6FFFFFF")
        private val W70 = Color.parseColor("#B3FFFFFF")
        private val W60 = Color.parseColor("#99FFFFFF")
        private val W45 = Color.parseColor("#73FFFFFF")

        private fun accent(kind: Int): Int = when (kind) {
            KIND_LESSON -> Color.parseColor("#4C8DFF")
            KIND_BREAK -> Color.parseColor("#2BD4A0")
            else -> Color.parseColor("#F2B84B")
        }

        private val BOX = intArrayOf(R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6, R.id.b7, R.id.b8)
        private val NAME = intArrayOf(R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6, R.id.n7, R.id.n8)
        private val TIME = intArrayOf(R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6, R.id.t7, R.id.t8)

        /** Что есть в раскладке и какие базовые размеры шрифтов (в sp при расчётном размере dw×dh dp). */
        private class Spec(
            val layout: Int,
            val hero: Int,
            val dw: Int,
            val dh: Int,
            val label: Boolean = true,
            val name: Boolean = true,
            val nameShort: Boolean = false,
            val nameSp: Float = 13f,
            val sub: Boolean = false,
            val bar: Boolean = true,
            val rows: Int = 0,
            val times: Int = 0,
            val fullDay: Boolean = false,
            val shortLabel: Boolean = false,
            val dayBar: Boolean = false
        )

        private val L1X1 = Spec(R.layout.widget_1x1, 26, 40, 40, label = false, name = false, bar = false)
        private val L2X1 = Spec(R.layout.widget_2x1, 24, 110, 40, nameShort = true, nameSp = 12f, bar = false, shortLabel = true)
        private val L4X1 = Spec(R.layout.widget_4x1, 24, 250, 40, nameShort = true, nameSp = 13f, sub = true, bar = false, shortLabel = true)
        private val L2X2 = Spec(R.layout.widget_2x2, 32, 110, 110, nameShort = true, nameSp = 13f, shortLabel = true)
        private val L4X2 = Spec(R.layout.widget_4x2, 30, 250, 110, nameSp = 13f, rows = 3, times = 1)
        private val L2X3 = Spec(R.layout.widget_2x3, 34, 110, 180, nameSp = 14f, sub = true, rows = 3, shortLabel = true)
        private val L2X4 = Spec(R.layout.widget_2x4, 36, 110, 250, nameSp = 14f, sub = true, rows = 6, shortLabel = true)
        private val L3X3 = Spec(R.layout.widget_3x3, 36, 180, 180, nameSp = 13f, sub = true, rows = 3, times = 1)
        private val L4X3 = Spec(R.layout.widget, 36, 250, 180, nameSp = 13f, sub = true, rows = 8, times = 1, fullDay = true, dayBar = true)
        private val L4X4 = Spec(R.layout.widget_4x4, 40, 250, 250, nameSp = 14f, sub = true, rows = 8, times = 2, fullDay = true)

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

        private fun tickIntent(context: Context): PendingIntent {
            val i = Intent(context, ScheduleWidget::class.java).setAction(ACTION_TICK)
            return PendingIntent.getBroadcast(
                context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            var state: LessonState? = null
            for (p in PROVS) {
                val ids = mgr.getAppWidgetIds(ComponentName(context, p.cls))
                for (id in ids) {
                    val s = state ?: Status.compute()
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

        private fun fmt(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)

        private fun fillRows(v: RemoteViews, s: LessonState, spec: Spec, scale: Float, accent: Int) {
            val lessons = s.lessons
            val start = if (spec.fullDay) 0 else s.upNext
            val doneBefore = if (s.cur >= 0) s.cur else s.upNext

            val title = when {
                spec.fullDay -> "СЕГОДНЯ"
                s.upNext >= lessons.size -> "ПОСЛЕДНИЙ УРОК"
                else -> "ДАЛЬШЕ"
            }
            v.setTextViewText(R.id.tvListTitle, title)
            v.setTextViewTextSize(R.id.tvListTitle, TypedValue.COMPLEX_UNIT_SP, 9f * scale)

            for (k in 0 until spec.rows) {
                val i = start + k
                if (i >= lessons.size) {
                    v.setViewVisibility(BOX[k], View.GONE)
                    continue
                }
                val l = lessons[i]
                val isCur = i == s.cur
                val past = spec.fullDay && i < doneBefore
                val nameColor = if (isCur) WHITE else if (past) W45 else W85
                val dim = if (past) W45 else W60
                v.setViewVisibility(BOX[k], View.VISIBLE)

                val sb = SpannableStringBuilder()
                val num = (i + 1).toString() + "  "
                sb.append(num)
                sb.setSpan(ForegroundColorSpan(if (isCur) accent else dim), 0, num.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                val a = sb.length
                sb.append(l.short)
                sb.setSpan(ForegroundColorSpan(nameColor), a, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), a, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (l.cab.isNotEmpty()) {
                    val b = sb.length
                    sb.append(" · " + l.cab)
                    sb.setSpan(ForegroundColorSpan(dim), b, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                v.setTextViewText(NAME[k], sb)
                v.setTextViewTextSize(NAME[k], TypedValue.COMPLEX_UNIT_SP, 11f * scale)

                if (spec.times > 0) {
                    val bell = Schedule.bells[i]
                    v.setTextViewText(TIME[k], if (spec.times == 1) fmt(bell.first) else fmt(bell.first) + "–" + fmt(bell.second))
                    v.setTextColor(TIME[k], if (isCur) accent else dim)
                    v.setTextViewTextSize(TIME[k], TypedValue.COMPLEX_UNIT_SP, 9f * scale)
                }
            }
        }

        private fun bind(context: Context, spec: Spec, s: LessonState, w: Int, h: Int): RemoteViews {
            val v = RemoteViews(context.packageName, spec.layout)

            val bg = when (s.kind) {
                KIND_LESSON -> R.drawable.bg_lesson
                KIND_BREAK -> R.drawable.bg_break
                KIND_BEFORE -> R.drawable.bg_before
                else -> R.drawable.bg_ended
            }
            v.setInt(R.id.root, "setBackgroundResource", bg)

            val ended = s.ended
            if (ended != null) {
                v.setViewVisibility(R.id.content, View.GONE)
                v.setViewVisibility(R.id.tvEnd, View.VISIBLE)
                v.setTextViewText(R.id.tvEnd, ended)
                return v
            }
            v.setViewVisibility(R.id.content, View.VISIBLE)
            v.setViewVisibility(R.id.tvEnd, View.GONE)

            // Масштаб от реального размера виджета на экране
            val scale = if (w > 0 && h > 0)
                minOf(w.toFloat() / spec.dw, h.toFloat() / spec.dh).coerceIn(0.85f, 2.6f) else 1f
            val sp = TypedValue.COMPLEX_UNIT_SP

            // Главное — время до конца урока / перемены
            if (s.remaining < MIN) {
                v.setViewVisibility(R.id.tvHero, View.GONE)
                v.setViewVisibility(R.id.tvUnit, View.GONE)
                v.setViewVisibility(R.id.chrono, View.VISIBLE)
                v.setChronometerCountDown(R.id.chrono, true)
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + s.remaining, null, true)
            } else {
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.chrono, View.GONE)
                v.setViewVisibility(R.id.tvHero, View.VISIBLE)
                v.setViewVisibility(R.id.tvUnit, View.VISIBLE)
                v.setTextViewText(R.id.tvHero, Status.heroValue(s.remaining))
                v.setTextViewText(R.id.tvUnit, Status.heroUnit(s.remaining))
            }
            v.setTextViewTextSize(R.id.tvHero, sp, spec.hero * scale)
            v.setTextViewTextSize(R.id.tvUnit, sp, spec.hero * 0.4f * scale)
            v.setTextViewTextSize(R.id.chrono, sp, spec.hero * 0.8f * scale)

            if (spec.label) {
                v.setTextViewText(R.id.tvLabel, if (spec.shortLabel) s.labelShort else s.label)
                v.setTextViewTextSize(R.id.tvLabel, sp, 9f * scale)
                v.setTextColor(R.id.tvLabel, accent(s.kind))
            }
            if (spec.name) {
                val sb = SpannableStringBuilder()
                sb.append(if (spec.nameShort) s.nameShort else s.name)
                if (!spec.nameShort && s.cab.isNotEmpty()) {
                    val a = sb.length
                    sb.append("  каб. " + s.cab)
                    sb.setSpan(ForegroundColorSpan(W70), a, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(0.75f), a, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                v.setTextViewText(R.id.tvName, sb)
                v.setTextViewTextSize(R.id.tvName, sp, spec.nameSp * scale)
            }
            if (spec.sub) {
                v.setTextViewText(R.id.tvSub, s.sub)
                v.setTextViewTextSize(R.id.tvSub, sp, 10.5f * scale)
            }
            if (spec.bar) {
                val frac = (s.remaining.toFloat() / s.total.toFloat()).coerceIn(0f, 1f)
                v.setProgressBar(R.id.pb, 1000, (frac * 1000).toInt(), false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    v.setProgressTintList(R.id.pb, ColorStateList.valueOf(accent(s.kind)))
                }
            }
            if (spec.rows > 0) fillRows(v, s, spec, scale, accent(s.kind))
            if (spec.dayBar) {
                v.setImageViewBitmap(R.id.dayBar, DayBar.draw(s.lessons, s.msOfDay, 330, 30, accent(s.kind)))
                v.setTextViewText(R.id.tvDayLeft, "До конца уроков " + Status.durationText(s.dayLeft))
                v.setTextViewTextSize(R.id.tvDayLeft, sp, 9f * scale)
            }
            return v
        }
    }
}

class Widget1x1 : ScheduleWidget()
class Widget1x2 : ScheduleWidget()
class Widget1x3 : ScheduleWidget()
class Widget1x4 : ScheduleWidget()
class Widget2x1 : ScheduleWidget()
class Widget2x2 : ScheduleWidget()
class Widget2x3 : ScheduleWidget()
class Widget2x4 : ScheduleWidget()
class Widget3x1 : ScheduleWidget()
class Widget3x2 : ScheduleWidget()
class Widget3x3 : ScheduleWidget()
class Widget3x4 : ScheduleWidget()
class Widget4x1 : ScheduleWidget()
class Widget4x2 : ScheduleWidget()
class Widget4x4 : ScheduleWidget()
