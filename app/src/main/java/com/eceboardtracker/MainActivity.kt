package com.eceboardtracker

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScoreRecord(
    val subject: String, val correct: Int, val total: Int,
    val date: String, val note: String
) {
    val percent: Double get() = if (total > 0) correct * 100.0 / total else 0.0
    fun json() = JSONObject().put("subject", subject).put("correct", correct)
        .put("total", total).put("date", date).put("note", note)
    companion object {
        fun from(o: JSONObject) = ScoreRecord(
            o.optString("subject"), o.optInt("correct"), o.optInt("total"),
            o.optString("date"), o.optString("note")
        )
    }
}

class MainActivity : Activity() {
    private val subjects = listOf("ESAT", "MATH", "GEAS", "ELEX")
    private val navy = Color.rgb(16, 33, 58)
    private val blue = Color.rgb(37, 99, 235)
    private val bg = Color.rgb(246, 248, 252)
    private val prefs by lazy { getSharedPreferences("ece_tracker", MODE_PRIVATE) }
    private val records = mutableListOf<ScoreRecord>()
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadRecords()
        showDashboard()
    }

    private fun loadRecords() {
        records.clear()
        val raw = prefs.getString("records", "[]") ?: "[]"
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) records.add(ScoreRecord.from(arr.getJSONObject(i)))
    }

    private fun saveRecords() {
        val arr = JSONArray()
        records.forEach { arr.put(it.json()) }
        prefs.edit().putString("records", arr.toString()).apply()
    }

    private fun base(title: String): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val header = TextView(this).apply {
            text = title
            textSize = 22f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(20, 22, 20, 22)
            setBackgroundColor(navy)
        }
        root.addView(header)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 28)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
           setBackgroundColor(navy)
            gravity = Gravity.CENTER
        }
        nav.addView(navButton("Dashboard") { showDashboard() }, LinearLayout.LayoutParams(0, 54, 1f))
        nav.addView(navButton("Add score") { showAddScore() }, LinearLayout.LayoutParams(0, 54, 1f))
        nav.addView(navButton("History") { showHistory() }, LinearLayout.LayoutParams(0, 54, 1f))
        root.addView(nav)
        setContentView(root)
        return content
    }

    private fun navButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTextColor(Color.WHITE)
setBackgroundColor(Color.rgb(37, 99, 235))
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float = 15f, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(navy)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, 5, 0, 5)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16, 14, 16, 14)
        setBackgroundColor(Color.WHITE)
        elevation = 2f
    }

    private fun addCard(view: View) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.bottomMargin = 12
        content.addView(view, lp)
    }

    private fun showDashboard() {
        base("ECE BOARD EXAM TRACKER")
        val overall = if (records.isEmpty()) null else records.map { it.percent }.average()
        val c = card()
        c.addView(text("Overall practice average", 14f))
        c.addView(text(overall?.let { String.format(Locale.US, "%.1f%%", it) } ?: "No scores yet", 30f, true))
        c.addView(text("${records.size} practice test(s) recorded", 13f))
        addCard(c)

        val subjectCard = card()
        subjectCard.addView(text("SUBJECT PERFORMANCE", 17f, true))
        subjects.forEach { s ->
            val list = records.filter { it.subject == s }
            val avg = if (list.isEmpty()) null else list.map { it.percent }.average()
            subjectCard.addView(text("$s   " + (avg?.let { String.format(Locale.US, "%.1f%%", it) } ?: "No data"), 16f, true))
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = avg?.toInt() ?: 0
                progressTintList = android.content.res.ColorStateList.valueOf(blue)
            }
            subjectCard.addView(bar, LinearLayout.LayoutParams(-1, 12))
            subjectCard.addView(text("${list.size} test(s)", 12f))
        }
        addCard(subjectCard)

        val analysis = card()
        analysis.addView(text("REVIEW PRIORITY", 17f, true))
        val ranked = subjects.mapNotNull { s ->
            val l = records.filter { it.subject == s }
            if (l.isEmpty()) null else s to l.map { it.percent }.average()
        }.sortedBy { it.second }
        if (ranked.isEmpty()) {
            analysis.addView(text("Add your first score to see which subject needs the most attention."))
        } else {
            analysis.addView(text("Needs most attention: ${ranked.first().first} (${String.format(Locale.US, "%.1f%%", ranked.first().second)})", 16f, true))
            if (ranked.size > 1) analysis.addView(text("Strongest recorded subject: ${ranked.last().first} (${String.format(Locale.US, "%.1f%%", ranked.last().second)})"))
            analysis.addView(text("Tip: Prioritize the lowest average, then take another practice test to measure improvement.", 13f))
        }
        addCard(analysis)
        val note = card()
        note.addView(text("How scoring works", 16f, true))
        note.addView(text("Percentage = correct answers ÷ total questions × 100. Averages are calculated from your recorded test percentages."))
        addCard(note)
    }

    private fun showAddScore() {
        base("ADD PRACTICE SCORE")
        val form = card()
        form.addView(text("Subject", 15f, true))
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, subjects)
        form.addView(spinner)
        form.addView(text("Correct answers", 15f, true))
        val correct = EditText(this).apply {
            hint = "e.g. 35"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        form.addView(correct)
        form.addView(text("Total questions", 15f, true))
        val total = EditText(this).apply {
            hint = "e.g. 50"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        form.addView(total)
        form.addView(text("Notes (optional)", 15f, true))
        val note = EditText(this).apply { hint = "Topic, reviewer, or test name" }
        form.addView(note)
        val save = Button(this).apply {
            text = "Save score"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
        }
        form.addView(save)
        save.setOnClickListener {
            val c = correct.text.toString().toIntOrNull()
            val t = total.text.toString().toIntOrNull()
            when {
                c == null || t == null || t <= 0 -> toast("Enter valid numbers for correct and total.")
                c < 0 || c > t -> toast("Correct answers must be between 0 and total questions.")
                else -> {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    records.add(0, ScoreRecord(spinner.selectedItem.toString(), c, t, date, note.text.toString().trim()))
                    saveRecords()
                    toast("Score saved!")
                    showDashboard()
                }
            }
        }
        addCard(form)
    }

    private fun showHistory() {
        base("SCORE HISTORY")
        if (records.isEmpty()) {
            addCard(card().apply { addView(text("No scores recorded yet. Tap Add score to begin.")) })
            return
        }
        records.forEachIndexed { index, r ->
            val c = card()
            c.addView(text("${r.subject}  •  ${String.format(Locale.US, "%.1f%%", r.percent)}", 18f, true))
            c.addView(text("${r.correct} correct out of ${r.total}  •  ${r.date}", 13f))
            if (r.note.isNotBlank()) c.addView(text(r.note, 13f))
            val delete = Button(this).apply {
                text = "Delete this record"
                isAllCaps = false
                setOnClickListener {
                    records.removeAt(index)
                    saveRecords()
                    showHistory()
                }
            }
            c.addView(delete)
            addCard(c)
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
