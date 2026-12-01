package dev.sidali.hark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {
    @Test fun frequencies() {
        assertEquals(440.0, Notes.frequency(9, 4), 1e-9)
        assertEquals(261.6256, Notes.frequency(0, 4), 1e-3)
        assertEquals(16.3516, Notes.frequency(0, 0), 1e-3)
    }

    @Test fun firstStagesHaveNoSharps() {
        for (s in listOf(Stage.THREE, Stage.FIVE, Stage.NATURALS)) assertTrue(s.notes.none { "♯" in Notes.letters[it] })
        assertEquals(listOf("D", "E", "A"), Stage.THREE.notes.map { Notes.letters[it] })
    }

    @Test fun aRoundCountsAndEnds() {
        var r = Round(Stage.THREE)
        repeat(Round.LENGTH) { i ->
            r = r.ask(Random(i))
            assertTrue(r.question!!.note in Stage.THREE.notes)
            r = r.answer(if (i < 2) Stage.THREE.notes.first { it != r.question!!.note } else r.question!!.note)
            r = r.answer(r.question!!.note) // a second tap changes nothing
            assertFalse(r.over)
            r = r.clear()
        }
        assertEquals(18, r.right)
        assertEquals(List(2) { false } + List(18) { true }, r.marks)
        assertTrue(r.over && r.passed)
    }

    @Test fun neverThreeTimesTheSameNote() {
        val random = Random(1)
        var last = emptyList<Int>()
        repeat(500) {
            val n = Round(Stage.THREE).ask(random, last).question!!.note
            assertFalse(last.size == 2 && last.all { it == n })
            last = (last + n).takeLast(2)
        }
    }

    @Test fun instrumentsStayInTheirOctaves() {
        assertEquals(Instrument.GUITAR, Instrument.entries.first())
        for (i in Instrument.entries) {
            assertEquals(listOf(i.home), i.octaves(Stage.THREE))
            repeat(50) { assertTrue(Round(Stage.OCTAVES).ask(Random(it), emptyList(), i).question!!.octave in i.all) }
        }
        assertEquals(69, Question(9, 4).midi)
    }

    /** The computed sound really has the pitch it claims (zero crossings of the flute, nearly a sine). */
    @Test fun soundIsInTune() {
        for (n in 0..11) {
            val hz = Notes.frequency(n, 4)
            val s = Synth.note(hz, Instrument.FLUTE, 1.0)
            assertTrue(s.maxOf { kotlin.math.abs(it.toInt()) } in 20_000..32_767)
            var crossings = 0
            val from = Synth.RATE / 4; val to = Synth.RATE * 3 / 4
            for (i in from until to) if (s[i] < 0 && s[i + 1] >= 0) crossings++
            assertEquals(hz, crossings * 2.0, 2.5)
        }
        assertEquals(Synth.RATE * 2, Synth.glides(Random(2)).size)
        val breath = Synth.breath(Random(2))
        assertTrue(breath.any { it.toInt() != 0 } && breath.maxOf { kotlin.math.abs(it.toInt()) } < 10_000)
    }
}
