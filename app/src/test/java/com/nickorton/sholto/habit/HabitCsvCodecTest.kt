package com.nickorton.sholto.habit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitCsvCodecTest {
    @Test
    fun `empty or blank input decodes to empty log`() {
        assertTrue(HabitCsvCodec.decode("").entries.isEmpty())
        assertTrue(HabitCsvCodec.decode("   \n\r\n  ").entries.isEmpty())
    }

    @Test
    fun `round trips entries with commas quotes and newlines`() {
        val log =
            HabitLog(
                entries =
                    listOf(
                        HabitEntry(LocalDate.of(2027, 1, 1), DEFAULT_HABIT_SLUG, true, ""),
                        HabitEntry(LocalDate.of(2027, 1, 2), DEFAULT_HABIT_SLUG, true, "20 min footwork, felt sharp"),
                        HabitEntry(
                            LocalDate.of(2027, 1, 3),
                            DEFAULT_HABIT_SLUG,
                            false,
                            "Rest day\n\"sore shoulders\"",
                        ),
                    ),
            )
        val csv = HabitCsvCodec.encode(log)
        val decoded = HabitCsvCodec.decode(csv)
        assertEquals(log.sortedEntries(), decoded.sortedEntries())
        assertTrue(csv.startsWith("date,habit,done,note\n"))
        assertTrue(csv.contains("\"20 min footwork, felt sharp\""))
        assertTrue(csv.contains("\"Rest day\n\"\"sore shoulders\"\"\""))
    }

    @Test
    fun `preserves other habits and extra columns`() {
        val csv =
            """
            habit,date,source,done,note
            jump-rope,2027-01-02,agent,yes,10 minutes
            shadow-boxing,2027-01-01,phone,1,Great session
            """.trimIndent()

        val log = HabitCsvCodec.decode(csv)
        assertEquals(listOf("source"), log.extraColumns)
        assertEquals(2, log.entries.size)

        val updated = log.withEntry(LocalDate.of(2027, 1, 1), done = true, note = "Updated note")
        val encoded = HabitCsvCodec.encode(updated)
        val redecoded = HabitCsvCodec.decode(encoded)

        // Other habit untouched
        val jumpRope = redecoded.entryFor(LocalDate.of(2027, 1, 2), habit = "jump-rope")
        assertEquals(true, jumpRope?.done)
        assertEquals("10 minutes", jumpRope?.note)
        assertEquals(mapOf("source" to "agent"), jumpRope?.extras)

        // Extra column preserved on edited row
        val shadow = redecoded.entryFor(LocalDate.of(2027, 1, 1))
        assertEquals("Updated note", shadow?.note)
        assertEquals(mapOf("source" to "phone"), shadow?.extras)
    }

    @Test
    fun `accepts tolerant boolean values and strips utf8 bom`() {
        val csv =
            "\uFEFFdate,habit,done\n" +
                "2027-01-01,shadow-boxing,YES\n" +
                "2027-01-02,shadow-boxing,no\n" +
                "2027-01-03,shadow-boxing,1\n" +
                "2027-01-04,shadow-boxing,0\n"
        val log = HabitCsvCodec.decode(csv)
        assertTrue(log.isDone(LocalDate.of(2027, 1, 1)))
        assertFalse(log.isDone(LocalDate.of(2027, 1, 2)))
        assertTrue(log.isDone(LocalDate.of(2027, 1, 3)))
        assertFalse(log.isDone(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun `withEntry removes row when unchecked with blank note`() {
        val log =
            HabitLog()
                .withEntry(LocalDate.of(2027, 1, 1), done = true, note = "")
                .withEntry(LocalDate.of(2027, 1, 2), done = true, note = "Kept")

        val afterUncheck =
            log
                .withEntry(LocalDate.of(2027, 1, 1), done = false, note = "   ")
                .withEntry(LocalDate.of(2027, 1, 2), done = false, note = "Kept")

        assertNull(afterUncheck.entryFor(LocalDate.of(2027, 1, 1)))
        val kept = afterUncheck.entryFor(LocalDate.of(2027, 1, 2))
        assertEquals(false, kept?.done)
        assertEquals("Kept", kept?.note)
    }

    @Test(expected = HabitCsvFormatException::class)
    fun `throws when required column missing`() {
        HabitCsvCodec.decode("date,done,note\n2027-01-01,true,oops\n")
    }

    @Test(expected = HabitCsvFormatException::class)
    fun `throws on invalid date`() {
        HabitCsvCodec.decode("date,habit,done,note\n01/01/2027,shadow-boxing,true,\n")
    }

    @Test(expected = HabitCsvFormatException::class)
    fun `throws on invalid done value`() {
        HabitCsvCodec.decode("date,habit,done,note\n2027-01-01,shadow-boxing,maybe,\n")
    }

    @Test(expected = HabitCsvFormatException::class)
    fun `throws on unclosed quote`() {
        HabitCsvCodec.decode("date,habit,done,note\n2027-01-01,shadow-boxing,true,\"unterminated")
    }
}
