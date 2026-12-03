package com.fomi.schedule

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val days = listOf(
        Calendar.MONDAY to "Пн", Calendar.TUESDAY to "Вт", Calendar.WEDNESDAY to "Ср",
        Calendar.THURSDAY to "Чт", Calendar.FRIDAY to "Пт"
    )
    private var selected = Calendar.MONDAY
    private var listKey = ""

    private lateinit var hero: LinearLayout
    private lateinit var tvLabel: TextView
    private lateinit var heroRow: LinearLayout
    private lateinit var tvHero: TextView
    private lateinit var tvUnit: TextView
    private lateinit var tvName: TextView
    private lateinit var tvSub: TextView
    private lateinit var bar: ProgressBar
    private lateinit var chips: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var dayBarView: ImageView
    private lateinit var tiles: LinearLayout
    private lateinit var tvTile1: TextView
    private lateinit var tvTile2: TextView

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun tv(text: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = sp
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun round(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun theme(kind: Int): IntArray = when (kind) {
        KIND_LESSON -> intArrayOf(Color.parseColor("#14171F"), Color.parseColor("#1D2433"))
        KIND_BREAK -> intArrayOf(Color.parseColor("#101915"), Color.parseColor("#16261F"))
        else -> intArrayOf(Color.parseColor("#16181D"), Color.parseColor("#1F232B"))
    }

    private fun accent(kind: Int): Int = when (kind) {
        KIND_LESSON -> Color.parseColor("#4C8DFF")
        KIND_BREAK -> Color.parseColor("#2BD4A0")
        else -> Color.parseColor("#F2B84B")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0E1014")
        window.navigationBarColor = Color.parseColor("#0E1014")

        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        selected = if (Schedule.week.containsKey(today)) today else Calendar.MONDAY

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.parseColor("#0E1014"))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(36), dp(16), dp(24))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Главная карточка
        hero = LinearLayout(this)
        hero.orientation = LinearLayout.VERTICAL
        hero.setPadding(dp(22), dp(20), dp(22), dp(22))
        tvLabel = tv("", 12f, Color.parseColor("#B3FFFFFF"), true)
        tvLabel.letterSpacing = 0.06f
        heroRow = LinearLayout(this)
        heroRow.orientation = LinearLayout.HORIZONTAL
        heroRow.gravity = Gravity.BOTTOM
        tvHero = tv("", 72f, Color.WHITE, true)
        tvHero.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        tvUnit = tv("", 24f, Color.parseColor("#E6FFFFFF"), true)
        tvUnit.setPadding(dp(8), 0, 0, dp(14))
        heroRow.addView(tvHero)
        heroRow.addView(tvUnit)
        tvName = tv("", 24f, Color.WHITE, true)
        tvSub = tv("", 14f, Color.parseColor("#B3FFFFFF"))
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 1000
        bar.progressDrawable = resources.getDrawable(R.drawable.pb_bar, theme)
        hero.addView(tvLabel)
        hero.addView(heroRow)
        hero.addView(tvName)
        hero.addView(tvSub)
        val barLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6))
        barLp.topMargin = dp(14)
        hero.addView(bar, barLp)
        root.addView(hero, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Полоска всего дня и счётчики
        dayBarView = ImageView(this)
        dayBarView.scaleType = ImageView.ScaleType.FIT_XY
        val dbLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12))
        dbLp.topMargin = dp(16)
        root.addView(dayBarView, dbLp)

        tvTile1 = tv("", 20f, Color.WHITE, true)
        tvTile2 = tv("", 20f, Color.WHITE, true)
        tiles = LinearLayout(this)
        tiles.orientation = LinearLayout.HORIZONTAL
        val t1 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        t1.marginEnd = dp(8)
        tiles.addView(tile("ОСТАЛОСЬ УРОКОВ", tvTile1), t1)
        tiles.addView(tile("ДО КОНЦА УРОКОВ", tvTile2), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val tilesLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        tilesLp.topMargin = dp(10)
        root.addView(tiles, tilesLp)

        // Дни недели
        chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL
        val chipsLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        chipsLp.topMargin = dp(18)
        root.addView(chips, chipsLp)
        buildChips()

        // Уроки выбранного дня
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        val listLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        listLp.topMargin = dp(10)
        root.addView(list, listLp)

        val hint = tv("Виджет: долгое нажатие на экране → Виджеты → Расписание. Растяни его — вид подстроится под размер.", 12f, Color.parseColor("#6B7482"))
        val hintLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        hintLp.topMargin = dp(20)
        root.addView(hint, hintLp)

        setContentView(scroll)
    }

    private fun tile(caption: String, value: TextView): LinearLayout {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.setPadding(dp(14), dp(12), dp(14), dp(12))
        t.background = round(Color.parseColor("#171A21"), 16)
        t.addView(tv(caption, 10f, Color.parseColor("#8A93A3"), true))
        t.addView(value)
        return t
    }

    private fun buildChips() {
        chips.removeAllViews()
        for (d in days) {
            val isSel = d.first == selected
            val t = tv(d.second, 15f, if (isSel) Color.WHITE else Color.parseColor("#9AA3B2"), true)
            t.gravity = Gravity.CENTER
            t.background = round(if (isSel) Color.parseColor("#4F6BFF") else Color.parseColor("#1B1F27"), 14)
            t.setPadding(0, dp(11), 0, dp(11))
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            lp.marginEnd = dp(6)
            t.setOnClickListener {
                selected = d.first
                buildChips()
                listKey = ""
                refresh()
            }
            chips.addView(t, lp)
        }
    }

    private fun refresh() {
        val s = Status.compute()
        val c = theme(s.kind)
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, c)
        g.cornerRadius = dp(28).toFloat()
        hero.background = g
        val ac = accent(s.kind)
        tvLabel.setTextColor(ac)
        bar.progressTintList = ColorStateList.valueOf(ac)

        val ended = s.ended
        if (ended != null) {
            tvLabel.visibility = View.GONE
            heroRow.visibility = View.GONE
            tvSub.visibility = View.GONE
            bar.visibility = View.GONE
            tvName.text = ended
            tvName.textSize = 26f
        } else {
            tvLabel.visibility = View.VISIBLE
            heroRow.visibility = View.VISIBLE
            tvSub.visibility = View.VISIBLE
            bar.visibility = View.VISIBLE
            tvLabel.text = s.label
            tvHero.text = Status.heroValue(s.remaining)
            tvUnit.text = Status.heroUnit(s.remaining)
            tvName.textSize = 24f
            tvName.text = if (s.cab.isNotEmpty()) s.name + " · каб. " + s.cab else s.name
            tvSub.text = s.sub
            bar.progress = ((s.remaining.toFloat() / s.total.toFloat()).coerceIn(0f, 1f) * 1000).toInt()
        }

        if (s.ended == null) {
            dayBarView.visibility = View.VISIBLE
            tiles.visibility = View.VISIBLE
            dayBarView.setImageBitmap(DayBar.draw(s.lessons, s.msOfDay, 900, 36, ac))
            tvTile1.text = Status.lessonsLeft(s).toString()
            tvTile2.text = Status.durationText(s.dayLeft)
        } else {
            dayBarView.visibility = View.GONE
            tiles.visibility = View.GONE
        }

        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val cur = if (selected == today) s.cur else -1
        val key = selected.toString() + ":" + cur + ":" + s.kind
        if (key != listKey) {
            listKey = key
            buildList(cur, ac)
        }
    }

    private fun buildList(cur: Int, accent: Int) {
        list.removeAllViews()
        val lessons = Schedule.week[selected] ?: emptyList()
        for (i in lessons.indices) {
            val l = lessons[i]
            val isCur = i == cur
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(14), dp(12), dp(14), dp(12))
            if (isCur) {
                val g = round(Color.parseColor("#222A3A"), 16)
                g.setStroke(dp(2), accent)
                row.background = g
            } else {
                row.background = round(Color.parseColor("#171A21"), 16)
            }

            val num = tv((i + 1).toString(), 15f, Color.WHITE, true)
            num.gravity = Gravity.CENTER
            num.background = round(if (isCur) accent else Color.parseColor("#252A34"), 12)
            row.addView(num, LinearLayout.LayoutParams(dp(34), dp(34)))

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(tv(l.full, 16f, Color.WHITE, true))
            if (l.cab.isNotEmpty()) {
                col.addView(tv("каб. " + l.cab, 12f, if (isCur) Color.parseColor("#CCFFFFFF") else Color.parseColor("#8A93A3")))
            }
            val colLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            colLp.marginStart = dp(12)
            row.addView(col, colLp)

            val b = Schedule.bells[i]
            val time = String.format("%02d:%02d–%02d:%02d", b.first / 60, b.first % 60, b.second / 60, b.second % 60)
            row.addView(tv(time, 13f, if (isCur) Color.WHITE else Color.parseColor("#8A93A3"), isCur))

            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = dp(8)
            list.addView(row, lp)
        }
    }

    override fun onResume() {
        super.onResume()
        ScheduleWidget.updateAll(this)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }
}
