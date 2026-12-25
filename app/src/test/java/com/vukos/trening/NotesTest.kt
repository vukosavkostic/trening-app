package com.vukos.trening

import com.vukos.trening.data.CoachAi
import com.vukos.trening.data.DayNote
import com.vukos.trening.data.Notes
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NotesTest {
    private val today = LocalDate.of(2026, 12, 26)
    private fun note(daysAgo: Long, skipped: Boolean, reasons: Set<String>, parts: Set<String> = emptySet(), answer: String? = null, answeredDay: Long? = null) =
        DayNote(id = "n$daysAgo", day = today.toEpochDay() - daysAgo, text = "rame me zeza", skipped = skipped, reasons = reasons, parts = parts,
            answer = answer, answeredDay = answeredDay)

    @Test fun painNoteAsksNextDay() {
        val t = Notes.special(listOf(note(1, true, setOf(Notes.PAIN), setOf("shoulder"))), today)
        assertNotNull(t); assertTrue(t!!.id.startsWith("note_ask:"))
        assertEquals("Kako je rame?", t.title)
    }

    @Test fun noQuestionOnTheSameDay() {
        assertNull(Notes.special(listOf(note(0, true, setOf(Notes.PAIN), setOf("shoulder"))), today))
    }

    @Test fun answerShowsAdviceThatDay() {
        val n = note(1, true, setOf(Notes.PAIN), setOf("shoulder"), answer = "worse", answeredDay = today.toEpochDay())
        val t = Notes.special(listOf(n), today)!!
        assertTrue(t.id.startsWith("note_answer:"))
        assertEquals("Danas odmori rame", t.title)
        // Sutradan vise nema predloga.
        assertNull(Notes.special(listOf(n), today.plusDays(1)))
    }

    @Test fun oldNoteIsIgnored() {
        assertNull(Notes.special(listOf(note(4, true, setOf(Notes.PAIN), setOf("knee"))), today))
    }

    @Test fun tiredSkipGivesTip() {
        val t = Notes.special(listOf(note(1, true, setOf(Notes.TIRED))), today)!!
        assertTrue(t.id.startsWith("note_tip:"))
    }

    @Test fun jsonRoundTrip() {
        val n = note(1, true, setOf(Notes.SORE), setOf("back"), answer = "better", answeredDay = 5)
        assertEquals(n, DayNote.fromJson(JSONObject(n.toJson().toString())))
    }

    @Test fun parseNoteNeedsAnswers() {
        val ok = JSONObject().put("question", "Kako je rame?").put("better_title", "a").put("better_text", "b").put("worse_title", "c").put("worse_text", "d")
            .put("tip_title", "").put("tip_text", "")
        assertNotNull(CoachAi.parseNote(ok.toString()))
        assertNull(CoachAi.parseNote(ok.put("worse_text", "").toString()))
    }
}
