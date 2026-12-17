package com.example.myapp

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val prefsName = "time_marks_prefs"
    private val keyTimestamps = "timestamps_csv"
    private val dateFormat = SimpleDateFormat("dd-MM-yyyy  HH:mm", Locale.getDefault())

    private val timestamps = mutableListOf<Long>()
    private lateinit var adapter: MarksAdapter
    private var skipNextRecord = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        skipNextRecord = savedInstanceState != null
        loadTimestamps()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FFFFFF"))
            setPadding(dp(16), dp(20), dp(16), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }

        val title = TextView(this).apply {
            text = "Отметки времени"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#111111"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val resetBtn = Button(this).apply {
            text = "Сброс"
            textSize = 15f
            setOnClickListener { confirmReset() }
        }

        header.addView(title)
        header.addView(resetBtn)

        val listView = ListView(this).apply {
            dividerHeight = dp(1)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        adapter = MarksAdapter()
        listView.adapter = adapter

        listView.setOnItemClickListener { _, _, position, _ ->
            editTimestamp(position)
        }

        listView.setOnItemLongClickListener { _, _, position, _ ->
            confirmDelete(position)
            true
        }

        val hint = TextView(this).apply {
            text = "Нажатие — изменить, удержание — удалить"
            textSize = 13f
            setTextColor(Color.parseColor("#666666"))
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }

        root.addView(header)
        root.addView(listView)
        root.addView(hint)
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        if (skipNextRecord) {
            skipNextRecord = false
            return
        }
        timestamps.add(0, System.currentTimeMillis())
        sortAndSave()
        adapter.notifyDataSetChanged()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) {
            skipNextRecord = true
        }
    }

    private fun editTimestamp(position: Int) {
        val current = Calendar.getInstance().apply {
            timeInMillis = timestamps[position]
        }
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    this,
                    { _, hourOfDay, minute ->
                        val updated = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        timestamps[position] = updated.timeInMillis
                        sortAndSave()
                        adapter.notifyDataSetChanged()
                    },
                    current.get(Calendar.HOUR_OF_DAY),
                    current.get(Calendar.MINUTE),
                    true
                ).show()
            },
            current.get(Calendar.YEAR),
            current.get(Calendar.MONTH),
            current.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun confirmDelete(position: Int) {
        val label = dateFormat.format(Date(timestamps[position]))
        AlertDialog.Builder(this)
            .setTitle("Удалить запись?")
            .setMessage(label)
            .setPositiveButton("Удалить") { _, _ ->
                timestamps.removeAt(position)
                sortAndSave()
                adapter.notifyDataSetChanged()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun confirmReset() {
        if (timestamps.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("Полный сброс")
            .setMessage("Удалить все сохранённые отметки?")
            .setPositiveButton("Очистить") { _, _ ->
                timestamps.clear()
                sortAndSave()
                adapter.notifyDataSetChanged()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun loadTimestamps() {
        timestamps.clear()
        val raw = getSharedPreferences(prefsName, MODE_PRIVATE)
            .getString(keyTimestamps, "") ?: ""
        if (raw.isNotBlank()) {
            raw.split(",")
                .mapNotNull { it.toLongOrNull() }
                .let { timestamps.addAll(it) }
            timestamps.sortDescending()
        }
    }

    private fun sortAndSave() {
        timestamps.sortDescending()
        val serialized = timestamps.joinToString(",")
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .edit()
            .putString(keyTimestamps, serialized)
            .apply()
    }

    private fun formatInterval(newerMs: Long, olderMs: Long): String {
        val totalMinutes = ((newerMs - olderMs) / 60_000L).coerceAtLeast(0L)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "Прошло: $days д $hours ч $minutes мин"
            hours > 0 -> "Прошло: $hours ч $minutes мин"
            else -> "Прошло: $minutes мин"
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private inner class MarksAdapter : BaseAdapter() {
        override fun getCount(): Int = timestamps.size
        override fun getItem(position: Int): Any = timestamps[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val container = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), dp(14), dp(4), dp(14))

                val mainLine = TextView(this@MainActivity).apply {
                    tag = "main"
                    textSize = 22f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor("#111111"))
                }
                val diffLine = TextView(this@MainActivity).apply {
                    tag = "diff"
                    textSize = 16f
                    setTextColor(Color.parseColor("#555555"))
                    setPadding(0, dp(4), 0, 0)
                }
                addView(mainLine)
                addView(diffLine)
            }

            val mainLine = container.findViewWithTag<TextView>("main")
            val diffLine = container.findViewWithTag<TextView>("diff")

            val currentMs = timestamps[position]
            mainLine.text = dateFormat.format(Date(currentMs))

            diffLine.text = if (position + 1 < timestamps.size) {
                formatInterval(currentMs, timestamps[position + 1])
            } else {
                "Первая запись"
            }
            return container
        }
    }
}
