package com.fomi.schedule

import java.util.Calendar

const val KIND_LESSON = 0
const val KIND_BREAK = 1
const val KIND_BEFORE = 2
const val KIND_ENDED = 3

/** Что происходит прямо сейчас. Используется и виджетом, и приложением. */
class LessonState(
    val kind: Int,
    val ended: String? = null,
    val label: String = "",
    val labelShort: String = "",
    val name: String = "",
    val nameShort: String = "",
    val cab: String = "",
    val sub: String = "",
    val remaining: Long = 0L,
    val total: Long = 1L,
    val cur: Int = -1,
    val upNext: Int = 0,
    val lessons: List<Lesson> = emptyList(),
    val nextUpdate: Long = 0L,
    val dayLeft: Long = 0L,
    val msOfDay: Long = 0L
)

object Status {
    const val MIN = 60_000L

    fun lessonText(l: Lesson): String = if (l.cab.isEmpty()) l.short else l.short + " · " + l.cab

    /** «1 ч 52 мин» / «37 мин» */
    fun durationText(ms: Long): String {
        val m = (ms + MIN - 1) / MIN
        val h = m / 60
        val r = m % 60
        return if (h > 0) h.toString() + " ч " + r + " мин" else r.toString() + " мин"
    }

    /** Сколько уроков ещё осталось (текущий считается). */
    fun lessonsLeft(s: LessonState): Int =
        if (s.cur >= 0) s.lessons.size - s.cur else s.lessons.size - s.upNext

    fun heroValue(remaining: Long): String {
        if (remaining < MIN) return ((remaining + 999) / 1000).toString()
        val mins = (remaining + MIN - 1) / MIN
        return if (mins >= 100) ((mins + 59) / 60).toString() else mins.toString()
    }

    fun heroUnit(remaining: Long): String {
        if (remaining < MIN) return "сек"
        val mins = (remaining + MIN - 1) / MIN
        return if (mins >= 100) "ч" else "мин"
    }

    fun compute(nowMs: Long = System.currentTimeMillis()): LessonState {
        val now = Calendar.getInstance()
        now.timeInMillis = nowMs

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

        val lessons = Schedule.week[now.get(Calendar.DAY_OF_WEEK)] ?: emptyList()
        if (lessons.isEmpty()) {
            return LessonState(KIND_ENDED, ended = "Сегодня выходной!", nextUpdate = nextMidnight)
        }

        val n = lessons.size
        fun st(i: Int): Long = Schedule.bells[i].first * MIN
        fun en(i: Int): Long = Schedule.bells[i].second * MIN

        if (ms >= en(n - 1)) {
            return LessonState(KIND_ENDED, ended = "Уроки окончены, можно домой!", lessons = lessons, upNext = n, nextUpdate = nextMidnight)
        }

        if (ms < st(0)) {
            val remaining = st(0) - ms
            var nextUpdate = nextMinute
            if (remaining > 61 * MIN) {
                nextUpdate = minOf(nowMs + 30 * MIN, nowMs + remaining - 60 * MIN)
            }
            return LessonState(
                KIND_BEFORE, null, "ДО НАЧАЛА УРОКОВ", "ДО УРОКОВ", "Скоро уроки", "Скоро уроки", "",
                "Далее: " + lessonText(lessons[0]), remaining, 60 * MIN, -1, 0, lessons, nextUpdate, en(n - 1) - ms, ms
            )
        }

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
            val l = lessons[idx]
            val sub = if (idx + 1 < n) "Далее: " + lessonText(lessons[idx + 1]) else "Далее: домой!"
            return LessonState(
                KIND_LESSON, null, "ДО КОНЦА УРОКА", "ДО КОНЦА", l.full, l.short, l.cab, sub,
                en(idx) - ms, en(idx) - st(idx), idx, idx + 1, lessons, nextMinute, en(n - 1) - ms, ms
            )
        }
        return LessonState(
            KIND_BREAK, null, "ДО КОНЦА ПЕРЕМЕНЫ", "ПЕРЕМЕНА", "Перемена", "Перемена", "",
            "Далее: " + lessonText(lessons[idx + 1]), st(idx + 1) - ms, st(idx + 1) - en(idx), -1, idx + 1, lessons, nextMinute, en(n - 1) - ms, ms
        )
    }
}
