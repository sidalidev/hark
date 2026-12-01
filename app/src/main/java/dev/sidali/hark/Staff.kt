package dev.sidali.hark

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/** Where a note sits on the treble staff, and what it needs around it. */
data class Place(val step: Int, val sharp: Boolean) {
    /** Steps of the ledger lines: below the staff (0 = middle C) or above it (12 = the A). */
    val ledgers: List<Int> get() = (0 downTo step).filter { it % 2 == 0 } + (12..step).filter { it % 2 == 0 }
    val stemUp get() = step < 6

    companion object {
        private val diatonic = listOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)
        private val sharps = setOf(1, 3, 6, 8, 10)

        /** [octave] is the written one: step 0 is middle C, C4; E4, the bottom line, is step 2. */
        fun of(note: Int, octave: Int) = Place((octave - 4) * 7 + diatonic[note], note in sharps)
    }
}

/** A treble clef and one note, as written for [instrument]'s home octave. Decorative: the name says it all. */
@Composable
fun Staff(note: Int, instrument: Instrument, ink: Color, lift: () -> Float, modifier: Modifier) {
    val clef = remember { PathParser().parsePathString(CLEF).toPath() }
    val place = Place.of(note, instrument.written)
    Canvas(modifier) {
        val gap = size.height / 8.6f
        val bottom = gap * 6.4f
        fun y(step: Int) = bottom - (step - 2) * gap / 2
        val thin = gap * 0.12f
        for (step in 2..10 step 2) drawLine(ink.copy(alpha = Tokens.staffAlpha), Offset(0f, y(step)), Offset(size.width, y(step)), thin)
        val k = gap / CLEF_GAP
        translate(gap * 0.2f, bottom - CLEF_BOTTOM * k) { scale(k, pivot = Offset.Zero) { drawPath(clef, ink) } }

        val x = size.width * 0.7f
        val head = Size(gap * 1.32f, gap * 0.96f)
        for (step in place.ledgers) drawLine(ink, Offset(x - gap * 1.1f, y(step)), Offset(x + gap * 1.1f, y(step)), thin * 1.3f)
        val c = Offset(x, y(place.step) - lift() * gap)
        rotate(-20f, c) { drawOval(ink, Offset(c.x - head.width / 2, c.y - head.height / 2), head) }
        val side = if (place.stemUp) 1 else -1
        val sx = c.x + side * gap * 0.57f
        drawLine(ink, Offset(sx, c.y - side * gap * 0.15f), Offset(sx, c.y - side * gap * 3.2f), thin * 1.2f, StrokeCap.Round)
        if (place.sharp) {
            val a = x - gap * 1.6f
            for (d in listOf(-0.22f, 0.22f)) drawLine(ink, Offset(a + d * gap, c.y + gap * (1.05f - d * 0.3f)), Offset(a + d * gap, c.y - gap * (1.05f + d * 0.3f)), thin)
            for (d in listOf(-0.36f, 0.36f)) drawLine(ink, Offset(a - gap * 0.5f, c.y + gap * (d + 0.14f)), Offset(a + gap * 0.5f, c.y + gap * (d - 0.14f)), thin * 2.2f)
        }
    }
}

// Outline of the treble clef of Noto Music (SIL Open Font License, see ASSETS.md), and its staff:
// distance between two lines, and height of the bottom line.
private const val CLEF_GAP = 9.7f
private const val CLEF_BOTTOM = 53.1f
private const val CLEF =
    "M10.7 21.5Q10.1 19.4 9.7 17.3Q9.4 15.2 9.4 13Q9.4 11.1 9.6 9.4Q9.9 7.8 10.4 6.3Q10.9 4.7 11.8 3.3Q12.6 1.9 13." +
    "6 0.9Q14.5 0 15.2 0Q16.2 0 17.9 3.4Q18.8 5.2 19.2 7.2Q19.6 9.2 19.6 11.5Q19.6 14.4 18.8 17.2Q18 20.1 16.6 22.6" +
    "Q15.1 25.1 13 27L14.4 33.8Q15 33.7 15.4 33.7Q15.8 33.6 16 33.6Q18.5 33.6 20.5 35Q22.4 36.4 23.5 38.7Q24.7 40.9" +
    " 24.7 43.6Q24.7 46.8 23.1 49.2Q21.5 51.7 18.3 52.9Q18.5 53.6 19.5 58.6Q19.7 59.9 19.8 60.6Q20 61.3 20 61.8Q20 " +
    "62.3 20 63Q20 65 19.1 66.6Q18.1 68.2 16.4 69.1Q14.7 70 12.7 70Q10.5 70 8.9 69.2Q7.3 68.4 6.4 67Q5.5 65.6 5.5 6" +
    "3.8Q5.5 61.9 6.5 60.6Q7.6 59.3 9.6 59.3Q11.3 59.3 12.3 60.5Q13.4 61.8 13.4 63.5Q13.4 64.9 12.4 66Q11.4 67.1 9." +
    "8 67.1H9.4Q10.4 68.7 12.7 68.7Q15.5 68.7 17.1 66.8Q18.6 65 18.6 62.2Q18.6 61.5 18.5 60.4Q18.3 59.2 17.9 57.6Q1" +
    "7.5 56 17.3 54.9Q17.1 53.9 17 53.4Q15.6 53.8 13.7 53.8Q10.3 53.8 7 51.8Q3.7 49.8 1.9 46.5Q0 43.2 0 39.3Q0 35.7" +
    " 1.7 32.5Q3.3 29.3 5.8 26.6Q8.2 24 10.7 21.5ZM11.8 20.5Q12.7 20 13.7 18.7Q14.8 17.4 15.8 15.7Q16.7 14 17.3 12." +
    "3Q17.9 10.6 17.9 9.2Q17.9 7.8 17.5 6.9Q17.1 6.1 16 6.1Q15 6.1 14.1 7Q13.2 7.8 12.5 9.3Q11.8 10.8 11.4 12.6Q11 " +
    "14.4 11 16.3Q11 17.6 11.2 18.7Q11.5 19.7 11.8 20.5ZM18 51.7Q21.9 50 21.9 44.7Q21.9 43 21.1 41.6Q20.2 40.1 18.7" +
    " 39.3Q17.2 38.4 15.3 38.4ZM14.1 38.6Q13 38.8 12 39.6Q11 40.4 10.4 41.5Q9.9 42.6 9.9 43.9Q9.9 44.9 10.4 46Q10.9" +
    " 47 11.7 47.7Q12.2 48.2 12.7 48.4Q13.3 48.7 13.3 48.9Q13.3 49.1 12.9 49.2Q11.4 48.8 10.2 47.8Q8.9 46.8 8.2 45." +
    "4Q7.5 43.9 7.5 42.3Q7.5 40.6 8.2 39Q8.9 37.3 10.2 36.1Q11.5 34.8 13.1 34.1L11.9 28Q7.2 31.8 5 35.5Q2.8 39.1 2." +
    "8 42.7Q2.8 45.3 4.2 47.6Q5.6 49.9 8 51.3Q10.3 52.7 13.3 52.7Q14.1 52.7 15 52.5Q15.8 52.3 16.7 52.1Z"
