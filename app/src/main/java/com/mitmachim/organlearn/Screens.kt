package com.mitmachim.organlearn

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Navy = Color(0xFF1E2A44)
private val Gold = Color(0xFFF5B700)

/** התקדמות נשמרת במכשיר (תרגילים ואקורדים שהושלמו). */
class Progress(ctx: Context) {
    private val sp = ctx.getSharedPreferences("progress", Context.MODE_PRIVATE)
    var done by mutableStateOf(sp.getStringSet("done", emptySet())!!.toSet())
        private set

    fun mark(key: String) {
        if (key in done) return
        done = done + key
        sp.edit().putStringSet("done", done.toSet()).apply()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganApp(engine: ToneEngine) {
    val ctx = LocalContext.current
    val progress = remember { Progress(ctx) }
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy,
            secondary = Gold,
            secondaryContainer = Color(0xFFFFE9A8),
            background = Color(0xFFF6F7FB),
            surface = Color.White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            var tab by rememberSaveable { mutableIntStateOf(0) }
            val tabs = listOf("📖" to "למד", "🎶" to "אקורדים", "🎯" to "תרגול", "ℹ️" to "אודות")
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // מסך נמוך (מצב רוחב / טלפון קטן): בלי כותרת עליונה, ותפריט צדדי במקום תחתון
                val landscape = maxWidth > maxHeight
                Scaffold(
                    topBar = {
                        if (!landscape) {
                            CenterAlignedTopAppBar(
                                title = { Text("לימוד אורגנית", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
                                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                    containerColor = Navy,
                                    titleContentColor = Color.White
                                )
                            )
                        }
                    },
                    bottomBar = {
                        if (!landscape) {
                            NavigationBar {
                                tabs.forEachIndexed { i, (icon, label) ->
                                    NavigationBarItem(
                                        selected = tab == i,
                                        onClick = { tab = i },
                                        icon = { Text(icon, fontSize = 20.sp) },
                                        label = { Text(label, fontSize = 12.sp, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { pad ->
                    Row(Modifier.padding(pad).fillMaxSize()) {
                        if (landscape) {
                            NavigationRail {
                                tabs.forEachIndexed { i, (icon, label) ->
                                    NavigationRailItem(
                                        selected = tab == i,
                                        onClick = { tab = i },
                                        icon = { Text(icon, fontSize = 20.sp) },
                                        label = { Text(label, fontSize = 11.sp, maxLines = 1) }
                                    )
                                }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
                            when (tab) {
                                0 -> LearnScreen()
                                1 -> ChordsScreen(engine, progress)
                                2 -> PracticeScreen(engine, progress)
                                else -> AboutScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LearnScreen() {
    var sec by rememberSaveable { mutableIntStateOf(0) }
    val lists = listOf(structureTopics, playingTopics, chordTopics)
    val names = listOf("מבנה הכלי", "טכניקת נגינה", "תיאוריית אקורדים")
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            names.forEachIndexed { i, n ->
                FilterChip(selected = sec == i, onClick = { sec = i }, label = { Text(n) })
            }
        }
        InfoList(lists[sec], showDiagram = sec == 0)
    }
}

@Composable
fun InfoList(items: List<Topic>, showDiagram: Boolean = false) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showDiagram) item { OrganDiagram() }
        items(items) { t ->
            var open by rememberSaveable(t.title) { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth().clickable { open = !open },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Navy,
                            modifier = Modifier.weight(1f)
                        )
                        Text(if (open) "▴" else "▾", fontSize = 18.sp, color = Navy)
                    }
                    if (open) {
                        Spacer(Modifier.height(8.dp))
                        Text(t.body, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Start)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Chip(text: String, bg: Color, w: Float = 1f, h: Int = 40, fg: Color = Color.Black) {
    Box(
        Modifier
            .weight(w)
            .height(h.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = fg, textAlign = TextAlign.Center)
    }
}

/** תרשים סכמטי של אורגנית. */
@Composable
fun OrganDiagram() {
    Column(Modifier.fillMaxWidth()) {
        Text("תרשים סכמטי של אורגנית", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy)
        Spacer(Modifier.height(8.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2B2B2B))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("עוצמה", Color(0xFFFFCC80))
                    Chip("טמפו", Color(0xFFFFCC80))
                    Chip("סגנון / קצב", Color(0xFFFFCC80))
                    Chip("צליל / כלי", Color(0xFFFFCC80))
                }
                Row { Chip("מסך תצוגה", Color(0xFF9FD3C7), h = 44) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("אזור אקורדים\n(יד שמאל)", Color(0xFFB39DDB), w = 3f, h = 56)
                    Chip("אזור מנגינה (יד ימין)", Color(0xFF90CAF9), w = 5f, h = 56)
                }
                Row { Chip("מקלדת: קלידים לבנים ושחורים", Color.White, h = 56) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "הפריסה משתנה בין דגמים, אך זה המבנה הכללי. צלילים נמוכים משמאל וגבוהים מימין. לחץ על כרטיס כדי לפתוח אותו.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

/**
 * מקלדת מותאמת מסך: מספר הקלידים הלבנים נקבע לפי הרוחב (8 עד 15), וגם הגובה מגיע מבחוץ.
 * תומכת במגע מרובה (אקורדים). startMidi חייב להיות קליד לבן.
 */
@Composable
fun Keyboard(
    modifier: Modifier,
    startMidi: Int,
    targets: Set<Int>,
    showNames: Boolean,
    engine: ToneEngine,
    onDown: (Int) -> Unit,
    onUp: (Int) -> Unit
) {
    val pressed = remember { mutableStateMapOf<Int, Boolean>() }
    val downNow by rememberUpdatedState(onDown)
    val upNow by rememberUpdatedState(onUp)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF222222))
                .padding(2.dp)
        ) {
            val count = (maxWidth / 40.dp).toInt().coerceIn(8, 15)
            val whites = ArrayList<Int>()
            var m = startMidi
            repeat(count) {
                whites.add(m)
                m += if (m % 12 == 4 || m % 12 == 11) 1 else 2
            }
            val whiteW: Dp = maxWidth / count
            val blackW: Dp = whiteW * 0.62f
            val blackH: Dp = maxHeight * 0.6f
            val wide = whiteW >= 34.dp

            fun touch(midi: Int): Modifier = Modifier.pointerInput(midi) {
                detectTapGestures(onPress = {
                    pressed[midi] = true
                    engine.noteOn(midi)
                    downNow(midi)
                    try {
                        tryAwaitRelease()
                    } finally {
                        pressed[midi] = false
                        engine.noteOff(midi)
                        upNow(midi)
                    }
                })
            }

            Row(Modifier.fillMaxSize()) {
                whites.forEach { midi ->
                    val isT = midi in targets
                    val bg = when {
                        isT -> Gold
                        pressed[midi] == true -> Color(0xFFBBDEFB)
                        else -> Color.White
                    }
                    Box(
                        Modifier
                            .width(whiteW)
                            .fillMaxHeight()
                            .padding(horizontal = 1.dp)
                            .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(bg)
                            .then(touch(midi)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (showNames || isT) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                if (wide) {
                                    Text(
                                        noteNamesHe[midi % 12], fontSize = 12.sp, color = Color.Black,
                                        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false
                                    )
                                }
                                Text(
                                    noteNamesEn[midi % 12], fontSize = 11.sp, color = Color.DarkGray,
                                    maxLines = 1, softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            for (i in 0 until whites.size - 1) {
                if (whites[i + 1] - whites[i] != 2) continue
                val midi = whites[i] + 1
                val isT = midi in targets
                val bg = when {
                    isT -> Gold
                    pressed[midi] == true -> Color(0xFF616161)
                    else -> Color(0xFF111111)
                }
                Box(
                    Modifier
                        .offset(x = whiteW * (i + 1) - blackW / 2)
                        .width(blackW)
                        .height(blackH)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(bg)
                        .then(touch(midi)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (isT) {
                        Text(
                            noteNamesEn[midi % 12], fontSize = 10.sp, color = Color.Black,
                            modifier = Modifier.padding(bottom = 4.dp), maxLines = 1, softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * פריסה אחידה לשני מסכי האימון.
 * לאורך: כרטיס מידע, מקלדת, ואז בקרים (הכול נגלל). לרוחב: מידע ובקרים בצד, מקלדת גדולה בכל הגובה.
 */
@Composable
fun TrainerLayout(
    header: @Composable ColumnScope.() -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    keyboard: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row(
                Modifier.fillMaxSize().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    header()
                    footer()
                }
                Box(Modifier.weight(1.5f).fillMaxHeight()) { keyboard(Modifier.fillMaxSize()) }
            }
        } else {
            val kbH = (maxWidth * 0.55f).coerceIn(170.dp, 260.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                header()
                keyboard(Modifier.fillMaxWidth().height(kbH))
                footer()
            }
        }
    }
}

@Composable
private fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
fun PracticeScreen(engine: ToneEngine, progress: Progress) {
    var baseMidi by rememberSaveable { mutableIntStateOf(60) }
    var exIdx by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var done by rememberSaveable { mutableStateOf(false) }
    var showNames by rememberSaveable { mutableStateOf(true) }
    val ex = exercises[exIdx]
    val target: Int? = if (done) null else ex.seq.getOrNull(step)?.let { baseMidi + it }

    TrainerLayout(
        header = {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                exercises.forEachIndexed { i, e ->
                    val ok = "ex$i" in progress.done
                    FilterChip(
                        selected = i == exIdx,
                        onClick = { exIdx = i; step = 0; done = false },
                        label = { Text(if (ok) "✓ ${e.title}" else e.title) }
                    )
                }
            }
            InfoCard {
                Text(ex.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text(ex.desc, fontSize = 14.sp, lineHeight = 20.sp)
                if (ex.seq.isNotEmpty()) {
                    val msg = if (done) {
                        "🎉 כל הכבוד! סיימת את התרגיל."
                    } else {
                        "צעד ${step + 1} מתוך ${ex.seq.size}: נגן ${noteName(ex.seq[step])}"
                    }
                    Text(msg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { if (baseMidi > 48) { baseMidi -= 12; step = 0; done = false } },
                    enabled = baseMidi > 48, contentPadding = PaddingValues(horizontal = 10.dp)
                ) { Text("אוקטבה ↓") }
                Text("אוקטבה ${baseMidi / 12 - 1}", fontSize = 14.sp)
                OutlinedButton(
                    onClick = { if (baseMidi < 72) { baseMidi += 12; step = 0; done = false } },
                    enabled = baseMidi < 72, contentPadding = PaddingValues(horizontal = 10.dp)
                ) { Text("אוקטבה ↑") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = showNames, onCheckedChange = { showNames = it })
                Text("שמות צלילים", fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Button(onClick = { step = 0; done = false }, enabled = ex.seq.isNotEmpty()) { Text("מההתחלה") }
            }
        },
        keyboard = { mod ->
            Keyboard(
                mod, baseMidi, if (target != null) setOf(target) else emptySet(), showNames, engine,
                onDown = { midi ->
                    if (!done && ex.seq.isNotEmpty() && midi == baseMidi + ex.seq[step]) {
                        if (step + 1 >= ex.seq.size) {
                            done = true
                            progress.mark("ex$exIdx")
                        } else step++
                    }
                },
                onUp = { }
            )
        }
    )
}

@Composable
fun ChordsScreen(engine: ToneEngine, progress: Progress) {
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 ספרייה, 1 רצפים
    var root by rememberSaveable { mutableIntStateOf(0) }
    var qIdx by rememberSaveable { mutableIntStateOf(0) }
    var progIdx by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var progDone by rememberSaveable { mutableStateOf(false) }
    var showNames by rememberSaveable { mutableStateOf(false) }
    var needRelease by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(setOf<Int>()) }

    val prog = progressions[progIdx]
    val chord: Chord = if (mode == 0) Chord(root, qualities[qIdx]) else prog.chords[step.coerceAtMost(prog.chords.size - 1)]
    val targets: Set<Int> = if (mode == 1 && progDone) emptySet() else chord.midis.toSet()
    val matched = mode == 0 && held.containsAll(targets)
    val rm = rootMidi(chord.root)
    val start = if (rm % 12 in listOf(0, 2, 4, 5, 7, 9, 11)) rm else rm - 1

    LaunchedEffect(matched, chord.name) {
        if (matched) progress.mark("ch_" + chord.name)
    }

    fun evaluate() {
        if (mode == 1 && !needRelease && !progDone && held.containsAll(targets)) {
            if (step + 1 >= prog.chords.size) {
                progDone = true
                progress.mark("prog$progIdx")
            } else step++
            needRelease = true
        }
    }

    fun play(list: List<Chord>) {
        scope.launch {
            for (c in list) {
                c.midis.forEach { engine.noteOn(it) }
                delay(900)
                c.midis.forEach { engine.noteOff(it) }
                delay(80)
            }
        }
    }

    TrainerLayout(
        header = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("ספריית אקורדים") })
                FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("רצפי אקורדים") })
            }
            if (mode == 0) {
                Text("נפוצים", fontSize = 13.sp, color = Color.Gray)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickChords.forEach { c ->
                        FilterChip(
                            selected = root == c.root && qualities[qIdx] == c.q,
                            onClick = { root = c.root; qIdx = qualities.indexOf(c.q) },
                            label = { Text(c.name) }
                        )
                    }
                }
                Text("שורש", fontSize = 13.sp, color = Color.Gray)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (r in 0 until 12) {
                        FilterChip(
                            selected = root == r,
                            onClick = { root = r },
                            label = { Text(noteNamesEn[r]) }
                        )
                    }
                }
                Text("סוג", fontSize = 13.sp, color = Color.Gray)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    qualities.forEachIndexed { i, q ->
                        FilterChip(selected = qIdx == i, onClick = { qIdx = i }, label = { Text(q.he) })
                    }
                }
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    progressions.forEachIndexed { i, p ->
                        val ok = "prog$i" in progress.done
                        FilterChip(
                            selected = progIdx == i,
                            onClick = { progIdx = i; step = 0; progDone = false; needRelease = false },
                            label = { Text(if (ok) "✓ ${p.title}" else p.title) }
                        )
                    }
                }
            }
            InfoCard {
                if (mode == 1) {
                    Text(prog.desc, fontSize = 13.sp, color = Color.Gray)
                    Text(
                        prog.chords.mapIndexed { i, c ->
                            if (i == step && !progDone) "[${c.name}]" else c.name
                        }.joinToString("  "),
                        fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Navy
                    )
                }
                if (mode == 1 && progDone) {
                    Text("🎉 כל הכבוד! סיימת את הרצף.", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        "${chord.name}  ·  ${chord.heName}",
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Navy
                    )
                    Text("צלילים: ${chord.notesHe}", fontSize = 15.sp)
                    Text(
                        "אצבועים: ימין ${chord.fingersRight}, שמאל ${chord.fingersLeft}",
                        fontSize = 14.sp, color = Color.DarkGray
                    )
                    if (matched) Text("✓ מצוין! נגנת את האקורד", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                    else Text("לחץ על כל הקלידים הצהובים יחד", fontSize = 14.sp)
                }
            }
        },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { play(listOf(chord)) }) { Text("🔊 שמע אקורד") }
                if (mode == 1) {
                    OutlinedButton(onClick = { play(prog.chords) }) { Text("שמע רצף") }
                    OutlinedButton(onClick = { step = 0; progDone = false; needRelease = false }) { Text("מההתחלה") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = showNames, onCheckedChange = { showNames = it })
                Text("שמות על כל הקלידים", fontSize = 14.sp)
            }
        },
        keyboard = { mod ->
            Keyboard(
                mod, start, targets, showNames, engine,
                onDown = { midi -> held = held + midi; evaluate() },
                onUp = { midi ->
                    held = held - midi
                    if (held.isEmpty()) needRelease = false
                }
            )
        }
    )
}

@Composable
fun AboutScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🎹", fontSize = 56.sp)
        Text("לימוד אורגנית", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("גרסה 1.1", color = Color.Gray)
        Text(
            "אפליקציה ללימוד נגינה בסיסית באורגנית: הסברים על מבנה הכלי, טכניקה, אקורדים, " +
                "ומקלדת אינטראקטיבית עם תרגילים מודרכים. פועלת כולה אופליין, בלי אינטרנט ובלי הרשאות.",
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center
        )
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD))) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("קרדיט", fontWeight = FontWeight.Bold, color = Navy)
                Spacer(Modifier.height(4.dp))
                Text("נוצר על ידי: יהודי לא פשוט@ מתמחים טופ", fontSize = 17.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
