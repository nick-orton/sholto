package com.nickorton.sholto.habit

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Thrown when a habit CSV cannot be parsed cleanly, so callers avoid overwriting it. */
class HabitCsvFormatException(
    message: String,
) : Exception(message)

/**
 * Pure-Kotlin RFC 4180 CSV codec for [HabitLog].
 *
 * Columns are matched by header name (`date`, `habit`, `done`, optional `note`),
 * so column order doesn't matter and any extra columns are preserved on write.
 */
object HabitCsvCodec {
    private const val COL_DATE = "date"
    private const val COL_HABIT = "habit"
    private const val COL_DONE = "done"
    private const val COL_NOTE = "note"
    private val KNOWN_COLUMNS = setOf(COL_DATE, COL_HABIT, COL_DONE, COL_NOTE)
    private val REQUIRED_COLUMNS = listOf(COL_DATE, COL_HABIT, COL_DONE)

    /** Decodes CSV text into a [HabitLog]. Empty or whitespace-only text yields an empty log. */
    fun decode(text: String): HabitLog {
        val cleaned = text.removePrefix("\uFEFF")
        if (cleaned.isBlank()) return HabitLog()

        val rows = parseRows(cleaned)
        if (rows.isEmpty()) return HabitLog()

        val rawHeaders = rows.first().map { it.trim() }
        val headerIndex = mutableMapOf<String, Int>()
        val extraColumns = mutableListOf<String>()
        rawHeaders.forEachIndexed { idx, name ->
            val key = name.lowercase()
            if (key.isEmpty()) return@forEachIndexed
            if (key in headerIndex) {
                throw HabitCsvFormatException("Duplicate column header: \"$name\"")
            }
            headerIndex[key] = idx
            if (key !in KNOWN_COLUMNS) extraColumns += name
        }

        val missing = REQUIRED_COLUMNS.filter { it !in headerIndex }
        if (missing.isNotEmpty()) {
            throw HabitCsvFormatException("Missing required column(s): ${missing.joinToString(", ")}")
        }

        val dateIdx = headerIndex.getValue(COL_DATE)
        val habitIdx = headerIndex.getValue(COL_HABIT)
        val doneIdx = headerIndex.getValue(COL_DONE)
        val noteIdx = headerIndex[COL_NOTE]

        val entries = LinkedHashMap<Pair<LocalDate, String>, HabitEntry>()
        for (rowOffset in 1 until rows.size) {
            val row = rows[rowOffset]
            val lineNumber = rowOffset + 1
            if (row.size == 1 && row[0].isBlank()) continue

            val rawDate = row.getOrNull(dateIdx)?.trim().orEmpty()
            val date =
                try {
                    LocalDate.parse(rawDate)
                } catch (_: DateTimeParseException) {
                    throw HabitCsvFormatException("Line $lineNumber: invalid date \"$rawDate\" (expected YYYY-MM-DD)")
                }

            val habit = row.getOrNull(habitIdx)?.trim().orEmpty()
            if (habit.isEmpty()) {
                throw HabitCsvFormatException("Line $lineNumber: habit cannot be empty")
            }

            val rawDone = row.getOrNull(doneIdx)?.trim().orEmpty()
            val done =
                parseDone(rawDone)
                    ?: throw HabitCsvFormatException("Line $lineNumber: invalid done value \"$rawDone\"")

            val note = if (noteIdx != null) row.getOrNull(noteIdx).orEmpty() else ""
            val extras =
                buildMap {
                    for (col in extraColumns) {
                        val idx = headerIndex[col.lowercase()] ?: continue
                        val value = row.getOrNull(idx).orEmpty()
                        if (value.isNotEmpty()) put(col, value)
                    }
                }
            entries[date to habit] = HabitEntry(date = date, habit = habit, done = done, note = note, extras = extras)
        }

        return HabitLog(
            entries = entries.values.sortedWith(compareBy({ it.date }, { it.habit })),
            extraColumns = extraColumns,
        )
    }

    /** Encodes [log] as canonical RFC 4180 CSV sorted by date then habit. */
    fun encode(log: HabitLog): String {
        val headers = listOf(COL_DATE, COL_HABIT, COL_DONE, COL_NOTE) + log.extraColumns
        val sb = StringBuilder()
        sb.append(headers.joinToString(",") { escape(it) }).append('\n')
        for (entry in log.sortedEntries()) {
            val fields =
                buildList {
                    add(entry.date.toString())
                    add(entry.habit)
                    add(if (entry.done) "true" else "false")
                    add(entry.note)
                    for (col in log.extraColumns) {
                        add(entry.extras[col].orEmpty())
                    }
                }
            sb.append(fields.joinToString(",") { escape(it) }).append('\n')
        }
        return sb.toString()
    }

    private fun parseDone(raw: String): Boolean? =
        when (raw.lowercase()) {
            "true", "yes", "1" -> true
            "false", "no", "0" -> false
            else -> null
        }

    private fun escape(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuote) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    /** Minimal RFC 4180 row/field parser supporting quoted commas, doubled quotes, and newlines. */
    private fun parseRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                    } else {
                        inQuotes = false
                        i++
                    }
                } else {
                    field.append(c)
                    i++
                }
            } else {
                when (c) {
                    '"' -> {
                        if (field.isNotEmpty()) {
                            throw HabitCsvFormatException("Unexpected quote inside unquoted field near row ${rows.size + 1}")
                        }
                        inQuotes = true
                        i++
                    }

                    ',' -> {
                        row.add(field.toString())
                        field.setLength(0)
                        i++
                    }

                    '\r' -> {
                        row.add(field.toString())
                        field.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                        i += if (i + 1 < text.length && text[i + 1] == '\n') 2 else 1
                    }

                    '\n' -> {
                        row.add(field.toString())
                        field.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                        i++
                    }

                    else -> {
                        field.append(c)
                        i++
                    }
                }
            }
        }
        if (inQuotes) {
            throw HabitCsvFormatException("Unclosed quoted field in CSV")
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }
}
