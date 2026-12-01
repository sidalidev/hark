package dev.sidali.hark

import kotlin.random.Random

/** The twelve notes, C first. */
object Notes {
    val letters = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    val solfege = listOf("Do", "Do♯", "Ré", "Ré♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "La♯", "Si")

    /** Equal temperament, A4 = 440 Hz; octave 4 starts at middle C. */
    fun frequency(note: Int, octave: Int): Double = 440.0 * Math.pow(2.0, (note - 9) / 12.0 + (octave - 4))
}

/** The path, from three notes to twelve over three octaves. */
enum class Stage(val notes: List<Int>) {
    THREE(listOf(2, 4, 9)),
    FIVE(listOf(2, 4, 7, 9, 11)),
    NATURALS(listOf(0, 2, 4, 5, 7, 9, 11)),
    TWELVE((0..11).toList()),
    OCTAVES((0..11).toList()),
}

/** What plays the notes: its home octave, every octave it has, and the octave its home is written in. */
enum class Instrument(val file: String, val home: Int, val all: List<Int>, val written: Int) {
    /** Guitar music is written an octave above what sounds. */
    GUITAR("guitar", 3, listOf(3, 4), 4),
    PIANO("piano", 4, listOf(3, 4, 5), 4),
    FLUTE("flute", 5, listOf(5), 5),
    /** Tin whistle music is written an octave below what sounds. */
    WHISTLE("whistle", 5, listOf(5), 4);

    fun octaves(stage: Stage) = if (stage == Stage.OCTAVES) all else listOf(home)
}

data class Question(val note: Int, val octave: Int) {
    /** MIDI number, 69 = A4. */
    val midi get() = 12 * (octave + 1) + note
}

/** One round of [LENGTH] questions. Pure state: no sound, no clock, so it can be tested. */
data class Round(
    val stage: Stage,
    val question: Question? = null,
    val answer: Int? = null,
    val right: Int = 0,
    val asked: Int = 0,
    /** Right or wrong, one per answer. */
    val marks: List<Boolean> = emptyList(),
) {
    val over get() = asked == LENGTH && answer == null && question == null
    val passed get() = over && right >= PASS

    /** The next question. The answer is never the same note more than twice in a row ([last] two). */
    fun ask(random: Random, last: List<Int> = emptyList(), instrument: Instrument = Instrument.GUITAR): Round {
        val stuck = last.takeLast(2).let { it.size == 2 && it[0] == it[1] }
        val pool = if (stuck) stage.notes - last.last() else stage.notes
        return copy(question = Question(pool.random(random), instrument.octaves(stage).random(random)), answer = null)
    }

    fun answer(note: Int): Round {
        val q = question ?: return this
        if (answer != null) return this
        val ok = note == q.note
        return copy(answer = note, asked = asked + 1, right = right + if (ok) 1 else 0, marks = marks + ok)
    }

    fun clear(): Round = copy(question = null, answer = null)

    companion object {
        const val LENGTH = 20
        const val PASS = 18
    }
}
