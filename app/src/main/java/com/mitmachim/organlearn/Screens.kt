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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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

    var timbre by mutableStateOf(sp.getInt("timbre", 0))
        private set

    fun setTimbreIdx(i: Int) {
        timbre = i
        sp.edit().putInt("timbre", i).apply()
    }

    private var streak = sp.getInt("streak", 0)

    /** ימים רצופים של תרגול (מתאפס אם הוחמץ יום). */
    var liveStreak by mutableStateOf(
        run {
            val t = java.time.LocalDate.now().toEpochDay()
            if (sp.getLong("last", -1L) >= t - 1) sp.getInt("streak", 0) else 0
        }
    )
        private set

    fun touchToday() {
        val t = java.time.LocalDate.now().toEpochDay()
        val last = sp.getLong("last", -1L)
        if (last == t) return
        streak = if (last == t - 1) streak + 1 else 1
        liveStreak = streak
        sp.edit().putLong("last", t).putInt("streak", streak).apply()
    }

    var textScale by mutableStateOf(sp.getFloat("scale", 1f))
        private set

    fun setScale(v: Float) {
        textScale = v
        sp.edit().putFloat("scale", v).apply()
    }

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
    val baseDensity = LocalDensity.current
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy,
            secondary = Gold,
            secondaryContainer = Color(0xFFFFE9A8),
            background = Color(0xFFF6F7FB),
            surface = Color.White
        )
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * progress.textScale)
        ) {
            LaunchedEffect(Unit) { engine.setTimbre(progress.timbre) }
            var tab by rememberSaveable { mutableStateOf(0) }
            val tabs = listOf("🏠" to "התחל", "📖" to "למד", "🎶" to "אקורדים", "🎯" to "תרגול")
            var jumpEx by remember { mutableIntStateOf(-1) }
            var jumpChord by remember { mutableIntStateOf(-1) }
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
                                0 -> HomeScreen(progress, engine) { t, ex, ch -> tab = t; jumpEx = ex; jumpChord = ch }
                                1 -> LearnScreen(progress)
                                2 -> ChordsScreen(engine, progress, jumpChord) { jumpChord = -1 }
                                else -> PracticeScreen(engine, progress, jumpEx) { jumpEx = -1 }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LearnScreen(progress: Progress) {
    LaunchedEffect(Unit) { progress.mark("read") }
    var sec by rememberSaveable { mutableStateOf(0) }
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

@Composable
fun MetronomeBar(engine: ToneEngine) {
    var on by remember { mutableStateOf(false) }
    var bpm by rememberSaveable { mutableStateOf(80) }
    LaunchedEffect(on, bpm) {
        if (on) {
            var b = 0
            try {
                while (true) {
                    val note = if (b % 4 == 0) 91 else 84
                    engine.noteOn(note)
                    delay(45)
                    engine.noteOff(note)
                    b++
                    delay((60000L / bpm - 45).coerceAtLeast(10L))
                }
            } finally {
                engine.noteOff(91)
                engine.noteOff(84)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Switch(checked = on, onCheckedChange = { on = it })
        Text("מטרונום", fontSize = 14.sp)
        Spacer(Modifier.weight(1f))
        OutlinedButton(
            onClick = { if (bpm > 40) bpm -= 5 },
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) { Text("−", fontSize = 18.sp) }
        Text("$bpm", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        OutlinedButton(
            onClick = { if (bpm < 160) bpm += 5 },
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) { Text("+", fontSize = 18.sp) }
    }
}

@Composable
fun FingerBadge(f: Int, size: Int) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Navy),
        contentAlignment = Alignment.Center
    ) {
        Text("$f", color = Color.White, fontSize = (size * 0.55f).sp, fontWeight = FontWeight.Bold)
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
    onUp: (Int) -> Unit,
    fingers: Map<Int, Int> = emptyMap(),
    wrong: Int? = null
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
                        wrong == midi -> Color(0xFFEF5350)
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
                                fingers[midi]?.let { f ->
                                    FingerBadge(f, 24)
                                    Spacer(Modifier.height(4.dp))
                                }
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
                    wrong == midi -> Color(0xFFEF5350)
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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            fingers[midi]?.let { f -> FingerBadge(f, 20); Spacer(Modifier.height(2.dp)) }
                            Text(
                                noteNamesEn[midi % 12], fontSize = 10.sp, color = Color.White,
                                maxLines = 1, softWrap = false
                            )
                        }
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
fun PracticeScreen(engine: ToneEngine, progress: Progress, jumpEx: Int, onJumpHandled: () -> Unit) {
    val scope = rememberCoroutineScope()
    var wrong by remember { mutableStateOf<Int?>(null) }
    var baseMidi by rememberSaveable { mutableStateOf(60) }
    var exIdx by rememberSaveable { mutableStateOf(0) }
    var step by rememberSaveable { mutableStateOf(0) }
    var done by rememberSaveable { mutableStateOf(false) }
    var showNames by rememberSaveable { mutableStateOf(true) }
    val ex = exercises[exIdx]
    val target: Int? = if (done) null else ex.seq.getOrNull(step)?.let { baseMidi + it }
    val finger: Int? = if (done) null else exerciseFingers[exIdx]?.getOrNull(step)

    LaunchedEffect(jumpEx) {
        if (jumpEx >= 0) {
            exIdx = jumpEx; step = 0; done = false
            onJumpHandled()
        }
    }
    LaunchedEffect(wrong) {
        if (wrong != null) { delay(400); wrong = null }
    }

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
                    if (done) {
                        Text("🎉 כל הכבוד! סיימת את התרגיל.", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                    } else {
                        Text(
                            "נגן עכשיו: ${noteName(ex.seq[step])}  (${noteNamesEn[ex.seq[step] % 12]})",
                            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy
                        )
                        if (finger != null) Text("באצבע $finger של יד ימין", fontSize = 16.sp)
                        if (wrong != null) Text("✗ לא זה. חפש את הקליד הצהוב", fontSize = 15.sp, color = Color(0xFFC62828))
                        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFE0E0E0))) {
                            Box(Modifier.fillMaxWidth(step.toFloat() / ex.seq.size).fillMaxHeight().background(Gold))
                        }
                        Text("צעד ${step + 1} מתוך ${ex.seq.size}", fontSize = 13.sp, color = Color.Gray)
                    }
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
                Text("שמות", fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            for (n in ex.seq) {
                                engine.noteOn(baseMidi + n); delay(420); engine.noteOff(baseMidi + n); delay(40)
                            }
                        }
                    },
                    enabled = ex.seq.isNotEmpty(), contentPadding = PaddingValues(horizontal = 10.dp)
                ) { Text("🔊 שמע") }
                Button(onClick = { step = 0; done = false }, enabled = ex.seq.isNotEmpty()) { Text("מההתחלה") }
            }
            MetronomeBar(engine)
        },
        keyboard = { mod ->
            Keyboard(
                mod, baseMidi, if (target != null) setOf(target) else emptySet(), showNames, engine,
                onDown = { midi ->
                    progress.touchToday()
                    if (!done && ex.seq.isNotEmpty()) {
                        if (midi == baseMidi + ex.seq[step]) {
                            if (step + 1 >= ex.seq.size) {
                                done = true
                                progress.mark("ex$exIdx")
                            } else step++
                        } else wrong = midi
                    }
                },
                onUp = { },
                fingers = if (target != null && finger != null) mapOf(target to finger) else emptyMap(),
                wrong = wrong
            )
        }
    )
}

@Composable
fun ChordsScreen(engine: ToneEngine, progress: Progress, jump: Int, onJumpHandled: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(0) } // 0 ספרייה, 1 רצפים
    var root by rememberSaveable { mutableStateOf(0) }
    var qIdx by rememberSaveable { mutableStateOf(0) }
    var progIdx by rememberSaveable { mutableStateOf(0) }
    var step by rememberSaveable { mutableStateOf(0) }
    var progDone by rememberSaveable { mutableStateOf(false) }
    var chIdx by rememberSaveable { mutableStateOf(0) }
    var score by rememberSaveable { mutableStateOf(0) }
    var hint by rememberSaveable { mutableStateOf(false) }
    var leftHand by rememberSaveable { mutableStateOf(false) }
    var showNames by rememberSaveable { mutableStateOf(true) }
    var needRelease by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(setOf<Int>()) }

    val prog = progressions[progIdx]
    val chord: Chord = when (mode) {
        0 -> Chord(root, qualities[qIdx])
        1 -> prog.chords[step.coerceAtMost(prog.chords.size - 1)]
        else -> challengePool[chIdx % challengePool.size]
    }
    val targets: Set<Int> = if (mode == 1 && progDone) emptySet() else chord.midis.toSet()
    val matched = mode == 0 && held.containsAll(targets)
    val shownTargets: Set<Int> = if (mode == 2 && !hint) emptySet() else targets
    val rm = rootMidi(chord.root)
    val start = if (rm % 12 in listOf(0, 2, 4, 5, 7, 9, 11)) rm else rm - 1

    LaunchedEffect(jump) {
        if (jump >= 0) {
            if (jump >= 100) {
                mode = 1; progIdx = jump - 100; step = 0; progDone = false; needRelease = false
            } else {
                mode = 0
                val qc = quickChords[jump]
                root = qc.root; qIdx = qualities.indexOf(qc.q)
            }
            onJumpHandled()
        }
    }
    LaunchedEffect(matched, chord.name) {
        if (matched) progress.mark("ch_" + chord.name)
    }

    fun evaluate() {
        if (mode == 2 && !needRelease && held.containsAll(targets)) {
            score++
            chIdx = (0 until challengePool.size).filter { it != chIdx % challengePool.size }.random()
            needRelease = true
        }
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
                FilterChip(selected = mode == 0, onClick = { mode = 0; needRelease = false }, label = { Text("ספרייה") })
                FilterChip(selected = mode == 1, onClick = { mode = 1; needRelease = false }, label = { Text("רצפים") })
                FilterChip(selected = mode == 2, onClick = { mode = 2; needRelease = false }, label = { Text("🎲 אתגר") })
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
            } else if (mode == 1) {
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
                if (mode == 2) Text("🎲 אתגר אקראי · נקודות: $score", fontSize = 14.sp, color = Color.Gray)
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
                    if (mode != 2 || hint) {
                        Text("צלילים: ${chord.notesHe}", fontSize = 15.sp)
                        Text(
                            "אצבועים: ימין ${chord.fingersRight}, שמאל ${chord.fingersLeft}",
                            fontSize = 14.sp, color = Color.DarkGray
                        )
                    }
                    if (matched || (mode == 2 && needRelease)) Text("✓ מצוין! נגנת את האקורד", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                    else if (mode == 2 && !hint) Text("נגן את האקורד מהזיכרון. תקוע? הפעל רמז למטה.", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    else Text("לחץ יחד על כל הקלידים הצהובים (המספר על הקליד = האצבע)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
                Text("שמות", fontSize = 14.sp)
                if (mode == 2) {
                    Spacer(Modifier.weight(1f))
                    Switch(checked = hint, onCheckedChange = { hint = it })
                    Text("רמז", fontSize = 14.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = leftHand, onCheckedChange = { leftHand = it })
                Text("אצבועים ליד שמאל", fontSize = 14.sp)
            }
            MetronomeBar(engine)
        },
        keyboard = { mod ->
            Keyboard(
                mod, start, shownTargets, showNames, engine,
                onDown = { midi -> progress.touchToday(); held = held + midi; evaluate() },
                onUp = { midi ->
                    held = held - midi
                    if (held.isEmpty()) needRelease = false
                },
                fingers = if (shownTargets.isEmpty()) emptyMap() else {
                    val order = shownTargets.sorted()
                    val f = if (leftHand) {
                        if (order.size >= 4) listOf(5, 3, 2, 1) else listOf(5, 3, 1)
                    } else {
                        if (order.size >= 4) listOf(1, 2, 3, 5) else listOf(1, 3, 5)
                    }
                    order.zip(f).toMap()
                }
            )
        }
    )
}

private class Step(val title: String, val desc: String, val tab: Int, val ex: Int, val ch: Int, val keys: List<String>)

@Composable
fun HomeScreen(progress: Progress, engine: ToneEngine, go: (Int, Int, Int) -> Unit) {
    val steps = listOf(
        Step("הכר את הכלי", "קרא על הקלידים והכפתורים (2 דקות)", 1, -1, -1, listOf("read")),
        Step("מצא את דו", "הצליל הראשון והחשוב ביותר", 3, 1, -1, listOf("ex1")),
        Step("סולם דו", "שמונה צלילים עולים, עם אצבועים", 3, 2, -1, listOf("ex2")),
        Step("האקורד הראשון: C", "דו–מי–סול ביחד, באצבעות 1-3-5", 2, -1, 0, listOf("ch_C")),
        Step("אקורדים F ו-G", "שני האקורדים הבאים", 2, -1, 1, listOf("ch_F", "ch_G")),
        Step("רצף ראשון: C F G C", "מחברים אקורדים לליווי אמיתי", 2, -1, 100, listOf("prog0"))
    )
    var previewKey by remember { mutableStateOf(0) }
    LaunchedEffect(previewKey) {
        if (previewKey > 0) {
            val ns = listOf(60, 64, 67)
            ns.forEach { engine.noteOn(it) }
            delay(700)
            ns.forEach { engine.noteOff(it) }
        }
    }
    val doneCount = steps.count { st -> st.keys.all { it in progress.done } }
    val next = steps.firstOrNull { st -> !st.keys.all { it in progress.done } }
    fun open(st: Step) {
        val ch = if (st.ch >= 0 && st.keys.size > 1 && "ch_F" in st.keys && "ch_F" in progress.done) 2 else st.ch
        go(st.tab, st.ex, ch)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Navy)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("מסלול הלימוד שלך", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("שש משימות קצרות, 10 דקות ביום. הושלמו $doneCount מתוך ${steps.size}", fontSize = 15.sp, color = Color.White)
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x33FFFFFF))) {
                    if (doneCount > 0) Box(Modifier.fillMaxWidth(doneCount.toFloat() / steps.size).fillMaxHeight().background(Gold))
                }
                if (progress.liveStreak > 0) {
                    Text("🔥 ${progress.liveStreak} ימים ברצף של תרגול", fontSize = 15.sp, color = Gold, fontWeight = FontWeight.Bold)
                }
                if (next != null) {
                    Button(
                        onClick = { open(next) },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("▶ המשך: ${next.title}", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                } else {
                    Text("🎉 סיימת את כל המסלול! המשך לתרגל ולנסות אקורדים חדשים.", fontSize = 16.sp, color = Color.White)
                }
            }
        }
        steps.forEachIndexed { i, st ->
            val ok = st.keys.all { it in progress.done }
            Card(
                Modifier.fillMaxWidth().clickable { open(st) },
                colors = CardDefaults.cardColors(containerColor = if (ok) Color(0xFFE8F5E9) else Color.White)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(if (ok) Color(0xFF2E7D32) else Navy),
                        contentAlignment = Alignment.Center
                    ) { Text(if (ok) "✓" else "${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                    Column(Modifier.weight(1f)) {
                        Text(st.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Navy)
                        Text(st.desc, fontSize = 14.sp, color = Color.DarkGray)
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("סוג הצליל", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("אורגן", "רך", "בהיר").forEachIndexed { i, n ->
                        FilterChip(
                            selected = progress.timbre == i,
                            onClick = { progress.setTimbreIdx(i); engine.setTimbre(i); previewKey++ },
                            label = { Text(n) }
                        )
                    }
                }
                Text("גודל כתב", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("קטן" to 0.85f, "רגיל" to 1f, "גדול" to 1.2f, "ענק" to 1.4f).forEach { (n, v) ->
                        FilterChip(selected = progress.textScale == v, onClick = { progress.setScale(v) }, label = { Text(n) })
                    }
                }
            }
        }
        AboutCard()
    }
}

@Composable
fun AboutCard() {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD))) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("לימוד אורגנית · גרסה 1.4", fontWeight = FontWeight.Bold, color = Navy)
            Text("פועלת אופליין, בלי אינטרנט ובלי הרשאות.", fontSize = 14.sp, textAlign = TextAlign.Center)
            Text("נוצר על ידי: יהודי לא פשוט@ מתמחים טופ", fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}
