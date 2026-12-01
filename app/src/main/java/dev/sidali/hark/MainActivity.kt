package dev.sidali.hark

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private val player = Player()
    private val effects by lazy { Effects(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HarkTheme { Screen(player, effects) } }
    }

    override fun onStop() {
        super.onStop()
        player.stop()
        effects.stop()
    }

    override fun onDestroy() {
        player.close()
        effects.close()
        super.onDestroy()
    }
}

/** The few choices kept on the phone: stage, note names, sound. */
private class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("hark", Context.MODE_PRIVATE)
    var stage: Stage
        get() = Stage.entries.getOrElse(p.getInt("stage", 0)) { Stage.THREE }
        set(v) = p.edit().putInt("stage", v.ordinal).apply()
    var solfege: Boolean
        get() = p.getBoolean("solfege", Locale.getDefault().language in setOf("fr", "it", "es", "pt", "ro"))
        set(v) = p.edit().putBoolean("solfege", v).apply()
    var instrument: Instrument
        get() = Instrument.entries.getOrElse(p.getInt("instrument", 0)) { Instrument.GUITAR }
        set(v) = p.edit().putInt("instrument", v.ordinal).apply()
    var between: Between
        get() = Between.entries.getOrElse(p.getInt("between", 0)) { Between.GLIDES }
        set(v) = p.edit().putInt("between", v.ordinal).apply()
}

@Composable
private fun stageName(s: Stage, names: List<String>): String = when (s) {
    Stage.THREE -> listOf(4, 9, 2).joinToString(" ") { names[it] }
    Stage.FIVE -> stringResource(R.string.stage_plus, listOf(7, 11).joinToString(" ") { names[it] })
    Stage.NATURALS -> stringResource(R.string.stage_naturals)
    Stage.TWELVE -> stringResource(R.string.stage_twelve)
    Stage.OCTAVES -> stringResource(R.string.stage_octaves)
}

@Composable
private fun Screen(player: Player, effects: Effects) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(ctx) }
    var solfege by remember { mutableStateOf(prefs.solfege) }
    var instrument by remember { mutableStateOf(prefs.instrument) }
    val notebook = remember(instrument) { Notebook(ctx.applicationContext, instrument) }
    DisposableEffect(notebook) { onDispose { notebook.close() } }
    val silence = { player.stop(); notebook.stop() }
    var between by remember { mutableStateOf(prefs.between) }
    var round by remember { mutableStateOf(Round(prefs.stage)) }
    var history by remember { mutableStateOf(emptyList<Int>()) }
    var washing by remember { mutableStateOf(false) }
    var heard by remember { mutableIntStateOf(0) } // which replay of a missed note we are on
    var job by remember { mutableStateOf<Job?>(null) }
    val names = if (solfege) Notes.solfege else Notes.letters
    DisposableEffect(Unit) { onDispose { job?.cancel(); player.stop() } }

    fun reset(stage: Stage) {
        job?.cancel(); silence()
        washing = false; heard = 0; history = emptyList()
        prefs.stage = stage
        round = Round(stage)
    }

    suspend fun sound(q: Question) {
        player.stop()
        if (notebook.play(q)) return
        player.play(withContext(Dispatchers.Default) { Synth.note(Notes.frequency(q.note, q.octave), instrument) })
    }

    fun next() {
        job?.cancel()
        job = scope.launch {
            round = round.ask(Random.Default, history, instrument)
            history = (history + round.question!!.note).takeLast(2)
            sound(round.question!!)
        }
    }

    fun replay() {
        val q = round.question ?: return
        job?.cancel()
        job = scope.launch { sound(q) }
    }

    fun answer(note: Int) {
        val q = round.question ?: return
        if (round.answer != null) return
        round = round.answer(note)
        val right = note == q.note
        effects.play(if (right) Effects.Fx.RIGHT else Effects.Fx.WRONG)
        view.performHapticFeedback(if (right) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT)
        job?.cancel()
        job = scope.launch {
            delay(450)
            if (right) { heard = 0; sound(q); delay(1400) }
            else for (i in 1..3) { heard = i; sound(q); delay(1800) }
            heard = 0
            if (round.asked == Round.LENGTH) {
                round = round.clear()
                if (round.passed) effects.play(Effects.Fx.PASSED)
                return@launch
            }
            washing = true
            notebook.stop()
            when (between) {
                Between.GLIDES -> { player.play(withContext(Dispatchers.Default) { Synth.glides(Random.Default) }); delay(2300) }
                Between.BREATH -> {
                    if (!effects.play(Effects.Fx.WASH)) player.play(withContext(Dispatchers.Default) { Synth.breath(Random.Default) })
                    delay(1600)
                }
                Between.SILENCE -> delay(900)
            }
            washing = false
            round = round.clear()
            round = round.ask(Random.Default, history, instrument)
            history = (history + round.question!!.note).takeLast(2)
            sound(round.question!!)
        }
    }

    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(horizontal = Tokens.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(Tokens.space24))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(Tokens.space8))
        val q = round.question
        val a = round.answer
        fun named(q: Question) = "${names[q.note]} ${q.octave}"
        val line = when {
            washing -> stringResource(R.string.washing)
            q != null && a != null && a == q.note -> stringResource(R.string.right, named(q))
            q != null && a != null -> stringResource(R.string.wrong, named(q), heard.coerceAtLeast(1))
            q != null -> stringResource(R.string.which, q.octave)
            round.passed -> stringResource(R.string.passed, round.right)
            round.over -> stringResource(R.string.failed, round.right)
            else -> stringResource(R.string.tagline)
        }
        val verdict = if (q != null && a != null && !washing) a == q.note else null
        Swap(line to verdict, Modifier.widthIn(max = Tokens.textWidth).heightIn(min = Tokens.buttonHeight).semantics { liveRegion = LiveRegionMode.Polite }) { (text, ok) ->
            Text(
                text, style = if (ok != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = when (ok) { true -> Tokens.colors.success; false -> Tokens.colors.danger; null -> Tokens.colors.secondaryText },
            )
        }
        Spacer(Modifier.height(Tokens.space8))
        Row {
            Swap(round.right) { Text(it.toString(), style = MaterialTheme.typography.headlineLarge) }
            Text(stringResource(R.string.slash), style = MaterialTheme.typography.headlineLarge)
            Swap(round.asked) { Text(it.toString(), style = MaterialTheme.typography.headlineLarge) }
        }
        Spacer(Modifier.height(Tokens.space8))
        Progress(round.marks)
        Spacer(Modifier.height(Tokens.space8))
        Text(stringResource(R.string.goal), style = MaterialTheme.typography.bodySmall, color = Tokens.colors.secondaryText)
        Spacer(Modifier.height(Tokens.space24))

        val columns = if (round.stage.notes.size > 7) 4 else 3
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space8)) {
            for ((line0, row) in round.stage.notes.chunked(columns).withIndex()) Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space8)) {
                for ((i, n) in row.withIndex()) NoteButton(
                    names[n], n, instrument,
                    state = when {
                        q == null || a == null || washing -> NoteState.PLAIN
                        n == q.note -> NoteState.RIGHT
                        n == a -> NoteState.WRONG
                        else -> NoteState.PLAIN
                    },
                    enabled = q != null && a == null,
                    modifier = Modifier.weight(1f).enter(round.stage to instrument, line0 * columns + i),
                ) { answer(n) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(Tokens.space24))

        when {
            round.passed && round.stage != Stage.entries.last() ->
                PrimaryButton(stringResource(R.string.next_stage)) { reset(Stage.entries[round.stage.ordinal + 1]); next() }
            round.over -> PrimaryButton(stringResource(R.string.again)) { reset(round.stage); next() }
            q == null -> PrimaryButton(stringResource(R.string.start)) { next() }
            else -> PrimaryButton(stringResource(R.string.replay), enabled = a == null) { replay() }
        }

        Spacer(Modifier.height(Tokens.space32))
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.cardGap)) {
            Card {
                SectionLabel(stringResource(R.string.stage))
                Spacer(Modifier.height(Tokens.space8))
                for (s in Stage.entries) Choice(stageName(s, names), s == round.stage) { reset(s) }
            }
            Card {
                SectionLabel(stringResource(R.string.names))
                Spacer(Modifier.height(Tokens.space8))
                Choice(stringResource(R.string.names_letters), !solfege) { solfege = false; prefs.solfege = false }
                Choice(stringResource(R.string.names_solfege), solfege) { solfege = true; prefs.solfege = true }
            }
            Card {
                SectionLabel(stringResource(R.string.instrument))
                Spacer(Modifier.height(Tokens.space8))
                for ((i, label) in listOf(
                    Instrument.GUITAR to R.string.guitar, Instrument.PIANO to R.string.piano,
                    Instrument.FLUTE to R.string.flute, Instrument.WHISTLE to R.string.whistle,
                )) Choice(stringResource(label), i == instrument) {
                    if (i != instrument) { prefs.instrument = i; instrument = i; reset(round.stage) }
                }
            }
            Card {
                SectionLabel(stringResource(R.string.between))
                Spacer(Modifier.height(Tokens.space8))
                for ((b, label) in listOf(
                    Between.GLIDES to R.string.between_glides,
                    Between.BREATH to R.string.between_breath,
                    Between.SILENCE to R.string.between_silence,
                )) Choice(stringResource(label), b == between) { between = b; prefs.between = b }
                Text(stringResource(R.string.between_why), style = MaterialTheme.typography.bodySmall, color = Tokens.colors.secondaryText)
            }
        }
        Spacer(Modifier.height(Tokens.space24))
        Text(
            stringResource(R.string.privacy), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = Tokens.colors.secondaryText, modifier = Modifier.widthIn(max = Tokens.textWidth),
        )
        Spacer(Modifier.height(Tokens.space8))
        Capsule(stringResource(R.string.about)) { AboutActivity.open(ctx) }
        Spacer(Modifier.height(Tokens.space16))
    }
}

private enum class NoteState { PLAIN, RIGHT, WRONG }

@Composable
private fun NoteButton(text: String, note: Int, instrument: Instrument, state: NoteState, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Tokens.colors
    val bg by animateColorAsState(
        when (state) { NoteState.PLAIN -> c.accent; NoteState.RIGHT -> c.success; NoteState.WRONG -> c.danger }, Motion.tint(), label = "bg",
    )
    val ink by animateColorAsState(
        when (state) {
            NoteState.PLAIN -> c.onAccent.copy(alpha = if (enabled) 1f else Tokens.waitingAlpha)
            NoteState.RIGHT -> c.onSuccess
            NoteState.WRONG -> c.onDanger
        },
        Motion.tint(), label = "ink",
    )
    val lift = hop(state == NoteState.RIGHT)
    // Up when it can be pressed, and up to show the right answer. Down otherwise.
    Key(
        bg, modifier.height(Tokens.noteHeight).react(state == NoteState.RIGHT, state == NoteState.WRONG),
        Tokens.cardRadius, Tokens.noteDepth, down = !enabled && state != NoteState.RIGHT, enabled = enabled, onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Staff(note, instrument, ink, lift, Modifier.size(Tokens.staffWidth, Tokens.staffHeight))
            Spacer(Modifier.height(Tokens.space4))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, color = ink, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                Pop(state) { s ->
                    if (s != NoteState.PLAIN) Row {
                        Spacer(Modifier.width(Tokens.space4))
                        Mark(s == NoteState.RIGHT, if (s == NoteState.RIGHT) c.onSuccess else c.onDanger)
                    }
                }
            }
        }
    }
}

/** Twenty dots, one per answer: green and filled, or red and hollow. */
@Composable
private fun Progress(marks: List<Boolean>) {
    val c = Tokens.colors
    val grown = (0 until Round.LENGTH).map { i ->
        animateFloatAsState(if (i < marks.size) 1f else 0f, Motion.bouncy(), label = "dot").value
    }
    Canvas(Modifier.fillMaxWidth().height(Tokens.progressDot)) {
        val gap = size.width / Round.LENGTH
        val r = size.height / 2
        for (i in 0 until Round.LENGTH) {
            val center = Offset(gap * (i + 0.5f), r)
            when (marks.getOrNull(i)) {
                true -> drawCircle(c.success, r * grown[i].coerceAtLeast(0f), center)
                false -> drawCircle(c.danger, r * 0.75f * grown[i].coerceAtLeast(0f), center, style = Stroke(r * 0.5f))
                null -> drawCircle(c.hairline, r * 0.6f, center)
            }
        }
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    val c = Tokens.colors
    val cap by animateColorAsState(if (on) c.accent else c.raised, Motion.tint(), label = "cap")
    Key(
        cap, Modifier.fillMaxWidth().padding(bottom = Tokens.space8).semantics { selected = on },
        down = on, base = if (on) lerp(cap, Color.Black, Tokens.keyShade) else c.keyBase, onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Tokens.touchTarget).padding(horizontal = Tokens.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (on) c.onAccent else c.text, modifier = Modifier.weight(1f))
            Pop(on) { if (it) Mark(true, c.onAccent) else Spacer(Modifier.size(Tokens.mark)) }
        }
    }
}
