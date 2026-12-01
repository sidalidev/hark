package dev.sidali.hark

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.draw.clip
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HarkTheme { Screen(player) } }
    }

    override fun onStop() {
        super.onStop()
        player.stop()
    }

    override fun onDestroy() {
        player.close()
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
    var voice: Voice
        get() = Voice.entries.getOrElse(p.getInt("voice", 0)) { Voice.PIANO }
        set(v) = p.edit().putInt("voice", v.ordinal).apply()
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
private fun Screen(player: Player) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(ctx) }
    var solfege by remember { mutableStateOf(prefs.solfege) }
    var voice by remember { mutableStateOf(prefs.voice) }
    var round by remember { mutableStateOf(Round(prefs.stage)) }
    var history by remember { mutableStateOf(emptyList<Int>()) }
    var washing by remember { mutableStateOf(false) }
    var heard by remember { mutableIntStateOf(0) } // which replay of a missed note we are on
    var job by remember { mutableStateOf<Job?>(null) }
    val names = if (solfege) Notes.solfege else Notes.letters
    DisposableEffect(Unit) { onDispose { job?.cancel(); player.stop() } }

    fun reset(stage: Stage) {
        job?.cancel(); player.stop()
        washing = false; heard = 0; history = emptyList()
        prefs.stage = stage
        round = Round(stage)
    }

    suspend fun sound(q: Question) {
        val samples = withContext(Dispatchers.Default) { Synth.note(Notes.frequency(q.note, q.octave), voice) }
        player.play(samples)
    }

    fun next() {
        job?.cancel()
        job = scope.launch {
            round = round.ask(Random.Default, history)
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
        view.performHapticFeedback(if (right) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT)
        job?.cancel()
        job = scope.launch {
            if (right) { heard = 0; sound(q); delay(1500) }
            else for (i in 1..3) { heard = i; sound(q); delay(1800) }
            heard = 0
            if (round.asked == Round.LENGTH) { round = round.clear(); return@launch }
            washing = true
            val wash = withContext(Dispatchers.Default) { Synth.wash(Random.Default) }
            player.play(wash)
            delay(3200)
            washing = false
            round = round.clear()
            round = round.ask(Random.Default, history)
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
        val line = when {
            washing -> stringResource(R.string.washing)
            q != null && a != null && a == q.note -> stringResource(R.string.right, names[q.note])
            q != null && a != null -> stringResource(R.string.wrong, names[q.note], heard.coerceAtLeast(1))
            q != null -> stringResource(R.string.which)
            round.passed -> stringResource(R.string.passed, round.right)
            round.over -> stringResource(R.string.failed, round.right)
            else -> stringResource(R.string.tagline)
        }
        Text(
            line, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = Tokens.colors.secondaryText,
            modifier = Modifier.widthIn(max = Tokens.textWidth).heightIn(min = Tokens.buttonHeight)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(Tokens.space8))
        Text(stringResource(R.string.score, round.right, round.asked), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.goal), style = MaterialTheme.typography.bodySmall, color = Tokens.colors.secondaryText)
        Spacer(Modifier.height(Tokens.space24))

        val columns = if (round.stage.notes.size > 7) 4 else 3
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space12)) {
            for (row in round.stage.notes.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space12)) {
                for (n in row) NoteButton(
                    names[n],
                    state = when {
                        q == null || a == null || washing -> NoteState.PLAIN
                        n == q.note -> NoteState.RIGHT
                        n == a -> NoteState.WRONG
                        else -> NoteState.PLAIN
                    },
                    enabled = q != null && a == null,
                    modifier = Modifier.weight(1f),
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
            else -> PrimaryButton(stringResource(R.string.replay)) { if (a == null) replay() }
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
                SectionLabel(stringResource(R.string.sound))
                Spacer(Modifier.height(Tokens.space8))
                Choice(stringResource(R.string.sound_piano), voice == Voice.PIANO) { voice = Voice.PIANO; prefs.voice = voice }
                Choice(stringResource(R.string.sound_flute), voice == Voice.FLUTE) { voice = Voice.FLUTE; prefs.voice = voice }
            }
        }
        Spacer(Modifier.height(Tokens.space24))
        Text(
            stringResource(R.string.privacy), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = Tokens.colors.secondaryText, modifier = Modifier.widthIn(max = Tokens.textWidth),
        )
        Spacer(Modifier.height(Tokens.space8))
        TextLink(stringResource(R.string.about)) { AboutActivity.open(ctx) }
        Spacer(Modifier.height(Tokens.space16))
    }
}

private enum class NoteState { PLAIN, RIGHT, WRONG }

@Composable
private fun NoteButton(text: String, state: NoteState, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Tokens.colors
    val (bg, fg) = when (state) {
        NoteState.PLAIN -> c.card to c.text
        NoteState.RIGHT -> c.success to c.onSuccess
        NoteState.WRONG -> c.danger to c.onDanger
    }
    Box(
        modifier.height(Tokens.noteHeight)
            .then(if (enabled) Modifier.pressable(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(Tokens.cardRadius)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg.copy(alpha = if (enabled || state != NoteState.PLAIN) 1f else Tokens.waitingAlpha), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Tokens.touchTarget).pressable(onClick = onClick).semantics { selected = on },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (on) Check() else EmptyCheck()
    }
}
