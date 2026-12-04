package com.fomi.schedule

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

/** Полоска всего учебного дня: каждый урок — своя «таблетка», пройденные закрашены, текущий заполняется. */
object DayBar {
    fun draw(lessons: List<Lesson>, ms: Long, w: Int, h: Int, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val n = lessons.size
        if (n == 0) return bmp
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val min = 60_000L
        val t0 = Schedule.bells[0].first * min
        val span = (Schedule.bells[n - 1].second * min - t0).toFloat()
        val r = h / 2f
        val past = (accent and 0xFFFFFF) or (0x99 shl 24)
        for (i in 0 until n) {
            val start = Schedule.bells[i].first * min
            val end = Schedule.bells[i].second * min
            val a = (start - t0) / span * w
            val b = (end - t0) / span * w
            p.color = Color.parseColor("#33FFFFFF")
            c.drawRoundRect(RectF(a, 0f, b, h.toFloat()), r, r, p)
            if (ms >= end) {
                p.color = past
                c.drawRoundRect(RectF(a, 0f, b, h.toFloat()), r, r, p)
            } else if (ms > start) {
                val x = a + (b - a) * (ms - start).toFloat() / (end - start).toFloat()
                p.color = accent
                c.drawRoundRect(RectF(a, 0f, maxOf(x, a + h), h.toFloat()), r, r, p)
            }
        }
        return bmp
    }

    /** Тонкая полоска «сколько осталось»: фон + заполненная часть цветом акцента. */
    fun bar(frac: Float, w: Int, h: Int, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = h / 2f
        p.color = Color.parseColor("#40FFFFFF")
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, p)
        if (frac > 0f) {
            p.color = accent
            c.drawRoundRect(RectF(0f, 0f, maxOf(w * frac, h.toFloat()), h.toFloat()), r, r, p)
        }
        return bmp
    }
}
