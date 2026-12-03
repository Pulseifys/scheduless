package com.fomi.schedule

import java.util.Calendar

/** full — для крупной надписи, short — для списка справа, cab — кабинет (пусто = не показывать). */
data class Lesson(val full: String, val short: String, val cab: String)

object Schedule {
    private fun t(h: Int, m: Int) = h * 60 + m

    /** Звонки: начало и конец каждого урока (минуты от полуночи). Номер урока = позиция + 1. */
    val bells: List<Pair<Int, Int>> = listOf(
        t(9, 0) to t(9, 40),
        t(9, 50) to t(10, 30),
        t(10, 50) to t(11, 30),
        t(11, 50) to t(12, 30),
        t(12, 40) to t(13, 20),
        t(13, 30) to t(14, 10),
        t(14, 20) to t(15, 0),
        t(15, 10) to t(15, 50),
    )

    private val TALK = Lesson("Разговоры о важном", "Разговоры", "3.21")
    private val ALG = Lesson("Алгебра", "Алгебра", "3.21")
    private val GEOM = Lesson("Геометрия", "Геом.", "3.20")
    private val ENG = Lesson("Английский язык", "Англ.яз", "2.14/2.15")
    private val PHYS = Lesson("Физика", "Физика", "3.16")
    private val LIT = Lesson("Литература", "Лит-ра", "4.5")
    private val BIO = Lesson("Биология", "Биол.", "4.2")
    private val MUSIC = Lesson("Музыка", "Музыка", "3.24")
    private val RUS = Lesson("Русский язык", "Рус.яз", "4.5")
    private val PE = Lesson("Физическая культура", "Физ-ра", "")
    private val GEO = Lesson("География", "Геогр.", "4.12")
    private val KAT = Lesson("Комплексный анализ текста", "КАТ", "4.5")
    private val LOGIC = Lesson("Математическая логика", "Мат.логика", "3.22")
    private val PROB = Lesson("Вероятность и статистика", "Вер. и стат.", "3.20")
    private val HIST = Lesson("История", "История", "3.6")
    private val LABOR = Lesson("Труд (технология)", "Труд", "2.58/1.34")
    private val INF = Lesson("Информатика", "Информ.", "")
    private val ART = Lesson("Изобразительное искусство", "ИЗО", "3.24")

    /** Ключ — Calendar.MONDAY ... Calendar.FRIDAY. В субботу и воскресенье уроков нет. */
    val week: Map<Int, List<Lesson>> = mapOf(
        Calendar.MONDAY to listOf(TALK, ALG, GEOM, ENG, PHYS, LIT, BIO, MUSIC),
        Calendar.TUESDAY to listOf(RUS, ALG, ENG, PE, LIT, GEO),
        Calendar.WEDNESDAY to listOf(GEOM, RUS, GEO, KAT, PHYS, LOGIC, PROB),
        Calendar.THURSDAY to listOf(HIST, RUS, LABOR, LABOR, PE, INF, HIST),
        Calendar.FRIDAY to listOf(ART, ENG, HIST, RUS, ALG),
    )
}
