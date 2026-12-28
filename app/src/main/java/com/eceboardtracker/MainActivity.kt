package com.eceboardtracker

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScoreRecord(
    val subject: String,
    val correct: Int,
    val total: Int,
    val date: String,
    val note: String
) {
    val percent: Double
        get() = if (total > 0) correct * 100.0 / total else 0.0

    fun json() = JSONObject()
        .put("subject", subject)
        .put("correct", correct)
        .put("total", total)
        .put("date", date)
        .put("note", note)

    companion object {
        fun from(o: JSONObject) = ScoreRecord(
            o.optString("subject"),
            o.optInt("correct"),
            o.optInt("total"),
            o.optString("date"),
            o.optString("note")
        )
    }
}

class MainActivity : Activity() {
    private val subjects = mutableListOf("ESAT", "MATH", "GEAS", "ELEX")
    private fun saveSubjects() { prefs.edit().putString("subjects", JSONArray(subjects).toString()).apply() }
    private fun loadSubjects() {
        val raw = prefs.getString("subjects", null) ?: return
        val arr = JSONArray(raw)
        if (arr.length() == 4) { subjects.clear(); for (i in 0 until arr.length()) subjects.add(arr.optString(i)) }
    }
    private val navy = Color.rgb(16, 33, 58)
    private val blue = Color.rgb(37, 99, 235)
    private val bg = Color.rgb(246, 248, 252)
    private val prefs by lazy { getSharedPreferences("ece_tracker", MODE_PRIVATE) }
    private val records = mutableListOf<ScoreRecord>()
    private data class Reviewer(val name: String, val uri: String, val subject: String, val type: String)
    private val reviewers = mutableListOf<Reviewer>()
    private val reviewerPickerRequest = 4102
    private lateinit var content: LinearLayout
    private var currentScreen = "dashboard"
    private var selectedSubject = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadRecords()
        loadSubjects()
        loadReviewers()
        showDashboard()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when (currentScreen) {
            "subject" -> showDashboard()
            "add", "history", "reviewers", "flashcards" -> showDashboard()
            else -> super.onBackPressed()
        }
    }

    private fun loadRecords() {
        records.clear()
        val raw = prefs.getString("records", "[]") ?: "[]"
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            records.add(ScoreRecord.from(arr.getJSONObject(i)))
        }
    }

    private fun saveRecords() {
        val arr = JSONArray()
        records.forEach { arr.put(it.json()) }
        prefs.edit().putString("records", arr.toString()).apply()
    }

    private fun base(title: String, backAction: (() -> Unit)? = null): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 10, 16, 10)
            setBackgroundColor(navy)
        }

        if (backAction != null) {
            val back = Button(this).apply {
                text = "‹"
                textSize = 32f
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.TRANSPARENT)
                minWidth = 48
                minHeight = 48
                setPadding(0, 0, 0, 4)
                contentDescription = "Back"
                setOnClickListener { backAction() }
            }
            header.addView(back, LinearLayout.LayoutParams(52, 52))
        }

        // If res/drawable/ekon_logo.png is added, it appears here automatically.
        val logoId = resources.getIdentifier("ekon_logo", "drawable", packageName)
        if (logoId != 0) {
            val logo = ImageView(this).apply {
                setImageResource(logoId)
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "EKON app logo"
            }
            header.addView(logo, LinearLayout.LayoutParams(42, 42).apply {
                rightMargin = 10
            })
        } else {
            val logoFallback = TextView(this).apply {
                text = "E"
                textSize = 22f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(blue)
                }
            }
            header.addView(logoFallback, LinearLayout.LayoutParams(42, 42).apply {
                rightMargin = 10
            })
        }

        val heading = TextView(this).apply {
            text = title
            textSize = 19f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(header)

        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 28)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(navy)
            gravity = Gravity.CENTER
        }
        nav.addView(navButton("Dashboard") { showDashboard() },
            LinearLayout.LayoutParams(0, 56, 1f))
        nav.addView(navButton("Add Score") { showAddScore() },
            LinearLayout.LayoutParams(0, 56, 1f))
        nav.addView(navButton("History") { showHistory() },
            LinearLayout.LayoutParams(0, 56, 1f))
        nav.addView(navButton("Reviewers") { showReviewers() },
            LinearLayout.LayoutParams(0, 56, 1f))
        root.addView(nav)

        setContentView(root)
        return content
    }

    private fun navButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(blue)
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
        currentScreen = "dashboard"
        selectedSubject = ""
        base("EKON • ECE BOARD TRACKER")
        val editSubjects = Button(this).apply {
            text = "Edit Subject Names"; isAllCaps = false
            setOnClickListener { editSubjectsDialog() }
        }
        addCard(editSubjects)

        val overall = if (records.isEmpty()) null else records.map { it.percent }.average()
        val summary = card()
        summary.addView(text("Overall practice average", 14f))
        summary.addView(text(
            overall?.let { String.format(Locale.US, "%.1f%%", it) } ?: "No scores yet",
            30f, true
        ))
        summary.addView(text("${records.size} practice test(s) recorded", 13f))
        addCard(summary)

        val subjectCard = card()
        subjectCard.addView(text("SUBJECT PERFORMANCE", 17f, true))
        subjectCard.addView(text("Tap a subject to see its individual tests.", 12f))
        subjects.forEach { subject ->
            val subjectRecords = records.filter { it.subject == subject }
            val avg = if (subjectRecords.isEmpty()) null
                else subjectRecords.map { it.percent }.average()

            val subjectRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 8)
                isClickable = true
                isFocusable = true
                setOnClickListener { showSubjectDashboard(subject) }
            }
            val label = TextView(this).apply {
                text = subject
                textSize = 16f
                setTextColor(navy)
                setTypeface(null, Typeface.BOLD)
            }
            subjectRow.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            subjectRow.addView(text(
                avg?.let { String.format(Locale.US, "%.1f%%", it) } ?: "No data",
                15f, true
            ))
            subjectRow.addView(text("  ›", 22f, true))
            subjectCard.addView(subjectRow)

            val bar = ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = avg?.toInt() ?: 0
                progressTintList =
                    android.content.res.ColorStateList.valueOf(blue)
            }
            subjectCard.addView(bar, LinearLayout.LayoutParams(-1, 10))
            subjectCard.addView(text("${subjectRecords.size} test(s) • Tap to open", 12f))
            val divider = View(this).apply {
                setBackgroundColor(Color.rgb(225, 229, 235))
            }
            subjectCard.addView(divider, LinearLayout.LayoutParams(-1, 1))
        }
        addCard(subjectCard)

        val analysis = card()
        analysis.addView(text("REVIEW PRIORITY", 17f, true))
        val ranked = subjects.mapNotNull { subject ->
            val list = records.filter { it.subject == subject }
            if (list.isEmpty()) null else subject to list.map { it.percent }.average()
        }.sortedBy { it.second }

        if (ranked.isEmpty()) {
            analysis.addView(text("Add your first score to see which subject needs the most attention."))
        } else {
            analysis.addView(text(
                "Needs most attention: ${ranked.first().first} " +
                    "(${String.format(Locale.US, "%.1f%%", ranked.first().second)})",
                16f, true
            ))
            if (ranked.size > 1) {
                analysis.addView(text(
                    "Strongest recorded subject: ${ranked.last().first} " +
                        "(${String.format(Locale.US, "%.1f%%", ranked.last().second)})"
                ))
            }
            analysis.addView(text(
                "Tip: Prioritize the lowest average, then take another practice test to measure improvement.",
                13f
            ))
        }
        addCard(analysis)

        val note = card()
        note.addView(text("How scoring works", 16f, true))
        note.addView(text(
            "Percentage = correct answers ÷ total questions × 100. " +
                "Averages are calculated from your recorded test percentages."
        ))
        addCard(note)

        val reviewerCard = card()
        reviewerCard.addView(text("REVIEWER LIBRARY", 17f, true))
        reviewerCard.addView(text("Save your PDF, Word, and PowerPoint reviewers here."))
        val openReviewers = Button(this).apply {
            text = "Open Reviewer Library"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
            setOnClickListener { showReviewers() }
        }
        reviewerCard.addView(openReviewers)
        addCard(reviewerCard)
    }

    private fun showSubjectDashboard(subject: String) {
        currentScreen = "subject"
        selectedSubject = subject
        base("$subject DASHBOARD", backAction = { showDashboard() })
        val list = records.filter { it.subject == subject }
        val avg = if (list.isEmpty()) 0.0 else list.map { it.percent }.average()
        val best = list.maxOfOrNull { it.percent } ?: 0.0
        addCard(card().apply {
            addView(text("$subject PERFORMANCE", 17f, true))
            addView(text("Average score: ${String.format(Locale.US, "%.1f%%", avg)}", 20f, true))
            addView(text("Best score: ${String.format(Locale.US, "%.1f%%", best)}"))
            addView(text("${list.size} practice test(s) recorded"))
        })
        addCard(card().apply {
            addView(text("STUDY TOOLS", 17f, true))
            addView(actionButton("Practice Test History") { showSubjectTests(subject) })
            addView(actionButton("Reviewer Library") { showReviewers(subject) })
            addView(actionButton("Flashcards") { showFlashcards(subject) })
            addView(actionButton("AI Quiz (up to 50 questions)") {
                AlertDialog.Builder(this@MainActivity).setTitle("AI Quiz")
                    .setMessage("AI quiz generation will be connected after the secure AI service is configured.")
                    .setPositiveButton("OK", null).show()
            })
        })
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun editSubjectsDialog() {
        val fields = subjects.map { name -> EditText(this).apply { setText(name); hint = "Subject name" } }
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        fields.forEach { wrap.addView(it) }
        AlertDialog.Builder(this).setTitle("Edit four subjects").setView(wrap)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val names = fields.map { it.text.toString().trim() }
                if (names.any { it.isBlank() } || names.distinct().size != 4) {
                    toast("Enter four different, non-empty subject names.")
                } else {
                    val old = subjects.toList()
                    records.replaceAll { r -> r.copy(subject = names[old.indexOf(r.subject).takeIf { it >= 0 } ?: 0]) }
                    reviewers.replaceAll { r -> r.copy(subject = names[old.indexOf(r.subject).takeIf { it >= 0 } ?: 0]) }
                    subjects.clear(); subjects.addAll(names); saveSubjects(); saveRecords(); saveReviewers(); showDashboard()
                    toast("Subject names updated.")
                }
            }.show()
    }

    private fun showFlashcards(subject: String) {
        currentScreen = "flashcards"
        base("$subject FLASHCARDS", backAction = { showSubjectDashboard(subject) })
        addCard(card().apply {
            addView(text("Flashcards", 19f, true))
            addView(text("Your flashcard study screen is ready for AI-generated cards from your selected reviewer."))
            addView(text("AI flashcard generation is not connected yet. It will use only the uploaded reviewer when the secure AI service is added."))
        })
    }

    private fun showSubjectTests(subject: String) {
        currentScreen = "subject"
        selectedSubject = subject
        base("$subject TEST HISTORY", backAction = { showSubjectDashboard(subject) })

        val subjectRecords = records.filter { it.subject == subject }
        val summary = card()
        summary.addView(text("$subject TEST HISTORY", 17f, true))
        summary.addView(text("${subjectRecords.size} practice test(s) recorded"))
        addCard(summary)

        if (subjectRecords.isEmpty()) {
            addCard(card().apply {
                addView(text("No $subject tests yet. Tap Add Score to record your first test."))
            })
            return
        }

        // Records are stored newest-first. Numbering is based on entry order:
        // the earliest saved record is Test 1, then Test 2, and so on.
        subjectRecords.forEachIndexed { index, record ->
            val testNumber = subjectRecords.size - index
            val testCard = card()
            testCard.addView(text("Test $testNumber", 18f, true))
            testCard.addView(text(
                String.format(Locale.US, "%.1f%%", record.percent), 26f, true
            ))
            testCard.addView(text(
                "${record.correct} correct out of ${record.total} • ${record.date}", 13f
            ))
            if (record.note.isNotBlank()) {
                testCard.addView(text("Note: ${record.note}", 13f))
            }
            testCard.addView(deleteButton(record) {
                showSubjectTests(subject)
            })
            addCard(testCard)
        }
    }

    private fun showAddScore() {
        currentScreen = "add"
        base("ADD PRACTICE SCORE", backAction = { showDashboard() })

        val form = card()
        form.addView(text("Subject", 15f, true))
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, subjects
        )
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

        form.addView(text("Test name or notes (optional)", 15f, true))
        val note = EditText(this).apply {
            hint = "e.g. Test 1 - Algebra / Reviewer"
        }
        form.addView(note)

        val save = Button(this).apply {
            text = "Save score"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
        }
        form.addView(save)

        save.setOnClickListener {
            val correctCount = correct.text.toString().toIntOrNull()
            val totalCount = total.text.toString().toIntOrNull()
            when {
                correctCount == null || totalCount == null || totalCount <= 0 ->
                    toast("Enter valid numbers for correct and total.")
                correctCount < 0 || correctCount > totalCount ->
                    toast("Correct answers must be between 0 and total questions.")
                else -> {
                    val date = SimpleDateFormat(
                        "yyyy-MM-dd", Locale.getDefault()
                    ).format(Date())
                    records.add(
                        0,
                        ScoreRecord(
                            spinner.selectedItem.toString(),
                            correctCount,
                            totalCount,
                            date,
                            note.text.toString().trim()
                        )
                    )
                    saveRecords()
                    toast("Score saved!")
                    showSubjectTests(spinner.selectedItem.toString())
                }
            }
        }
        addCard(form)
    }

    private fun loadReviewers() {
        reviewers.clear()
        val arr = JSONArray(prefs.getString("reviewers", "[]") ?: "[]")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            reviewers.add(Reviewer(o.optString("name"), o.optString("uri"), o.optString("subject"), o.optString("type")))
        }
    }

    private fun saveReviewers() {
        val arr = JSONArray()
        reviewers.forEach { r ->
            arr.put(JSONObject().put("name", r.name).put("uri", r.uri).put("subject", r.subject).put("type", r.type))
        }
        prefs.edit().putString("reviewers", arr.toString()).apply()
    }

    private fun showReviewers(subjectFilter: String? = null) {
        currentScreen = "reviewers"
        base("REVIEWER LIBRARY", backAction = { if (subjectFilter != null) showSubjectDashboard(subjectFilter) else showDashboard() })
        addCard(card().apply {
            addView(text("Upload a reviewer", 17f, true))
            addView(text("Supported formats: PDF (.pdf), Word (.docx), and PowerPoint (.pptx)."))
            val upload = Button(this@MainActivity).apply {
                text = "Choose reviewer file"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundColor(blue)
                setOnClickListener { openReviewerPicker() }
            }
            addView(upload)
        })

        addCard(card().apply {
            addView(text("SAVED REVIEWERS (${reviewers.size})", 17f, true))
            if (reviewers.isEmpty()) {
                addView(text("No reviewers uploaded yet."))
            } else {
                reviewers.filter { subjectFilter == null || it.subject == subjectFilter }.forEach { reviewer ->
                    addView(text(reviewer.name, 15f, true))
                    addView(text("${reviewer.subject} • ${reviewer.type}" , 12f))
                    val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                    val open = Button(this@MainActivity).apply {
                        text = "Open file"; isAllCaps = false
                        setOnClickListener {
                            try { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(reviewer.uri), mimeFor(reviewer.type)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                            catch (_: Exception) { toast("No app found to open this file.") }
                        }
                    }
                    val delete = Button(this@MainActivity).apply {
                        text = "Delete"; isAllCaps = false
                        setOnClickListener {
                            AlertDialog.Builder(this@MainActivity).setTitle("Delete reviewer?")
                                .setMessage("Remove ${reviewer.name} from your library?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete") { _, _ -> reviewers.remove(reviewer); saveReviewers(); showReviewers() }.show()
                        }
                    }
                    row.addView(open, LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(delete, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(row)
                    val line = View(this@MainActivity).apply { setBackgroundColor(Color.LTGRAY) }
                    addView(line, LinearLayout.LayoutParams(-1, 1))
                }
            }
        })

        addCard(card().apply {
            addView(text("AI QUIZ GENERATION", 17f, true))
            addView(text("The reviewer upload and library are ready in this stage. AI question generation is not connected yet; it needs a secure online service so your API key is not stored inside the app."))
            addView(text("Planned quiz sizes: 10 • 20 • 30 • 40 • 50 questions. Default: 30." , 13f, true))
        })
    }

    private fun openReviewerPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            ))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, reviewerPickerRequest)
    }

    @Deprecated("Deprecated by Android, retained for compatibility with this simple Activity project")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reviewerPickerRequest || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val mime = contentResolver.getType(uri) ?: ""
        val type = when {
            mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf") -> "PDF"
            mime.contains("wordprocessingml") || uri.toString().lowercase().endsWith(".docx") -> "Word (.docx)"
            mime.contains("presentationml") || uri.toString().lowercase().endsWith(".pptx") -> "PowerPoint (.pptx)"
            else -> { toast("Please choose a PDF, DOCX, or PPTX file."); return }
        }
        var name = "Reviewer file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && column >= 0) name = cursor.getString(column) ?: name
        }
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        val subjectNames = subjects.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose a subject for $name")
            .setItems(subjectNames) { _, which ->
                reviewers.add(0, Reviewer(name, uri.toString(), subjectNames[which], type))
                saveReviewers()
                toast("Reviewer saved!")
                showReviewers()
            }.setOnCancelListener { showReviewers() }.show()
    }

    private fun mimeFor(type: String): String = when (type) {
        "PDF" -> "application/pdf"
        "Word (.docx)" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        else -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    }

    private fun showHistory() {
        currentScreen = "history"
        base("SCORE HISTORY", backAction = { showDashboard() })

        if (records.isEmpty()) {
            addCard(card().apply {
                addView(text("No scores recorded yet. Tap Add Score to begin."))
            })
            return
        }

        subjects.forEach { subject ->
            val subjectRecords = records.filter { it.subject == subject }
            if (subjectRecords.isNotEmpty()) {
                val section = card()
                section.addView(text(subject, 17f, true))
                subjectRecords.forEachIndexed { index, record ->
                    val testNumber = subjectRecords.size - index
                    section.addView(text("Test $testNumber", 15f, true))
                    section.addView(text(
                        "${String.format(Locale.US, "%.1f%%", record.percent)} • " +
                            "${record.correct}/${record.total} correct • ${record.date}",
                        13f
                    ))
                    if (record.note.isNotBlank()) {
                        section.addView(text(record.note, 13f))
                    }
                    section.addView(deleteButton(record) { showHistory() })
                    val divider = View(this).apply {
                        setBackgroundColor(Color.rgb(225, 229, 235))
                    }
                    section.addView(divider,
                        LinearLayout.LayoutParams(-1, 1).apply {
                            topMargin = 8
                            bottomMargin = 8
                        })
                }
                addCard(section)
            }
        }
    }

    private fun deleteButton(record: ScoreRecord, refresh: () -> Unit) =
        Button(this).apply {
            text = "Delete test"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(185, 28, 28))
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Delete this test?")
                    .setMessage(
                        "This will permanently delete this ${record.subject} test record."
                    )
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        records.remove(record)
                        saveRecords()
                        toast("Test deleted.")
                        refresh()
                    }
                    .show()
            }
        }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
