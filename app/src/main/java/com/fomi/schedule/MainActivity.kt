package com.fomi.schedule

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this)
        tv.text = "Виджет расписания установлен.\n\nДобавь его на главный экран: долгое нажатие на пустое место → Виджеты → Расписание."
        tv.textSize = 18f
        tv.setPadding(48, 120, 48, 48)
        setContentView(tv)
        ScheduleWidget.updateAll(this)
    }
}
