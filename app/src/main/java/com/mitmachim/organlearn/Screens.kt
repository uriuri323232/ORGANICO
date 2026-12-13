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

    var level by mutableStateOf(sp.getInt("level", 0))
        private set

    fun changeLevel(v: Int) {
        level = v
        sp.edit().putInt("level", v).apply()
    }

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
    val lv = progress.level
    val lists = buildList {
        add(structureTopics); add(playingTopics); add(chordTopics)
        if (lv >= 1) add(theoryTopics)
        if (lv >= 2) add(advancedTopics)
        if (lv >= 3) add(expertTopics)
    }
    val names = buildList {
        add("מבנה הכלי"); add("טכניקת נגינה"); add("תיאוריית אקורדים")
        if (lv >= 1) add("תיאוריה")
        if (lv >= 2) add("מתקדם")
        if (lv >= 3) add("מומחה")
    }
    val secNow = sec.coerceAtMost(names.size - 1)
    LaunchedEffect(secNow) {
        if (secNow == 3) progress.mark("theory")
        if (secNow == 4) progress.mark("adv")
        if (secNow == 5) progress.mark("exp")
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            names.forEachIndexed { i, n ->
                FilterChip(selected = secNow == i, onClick = { sec = i }, label = { Text(n) })
            }
        }
        InfoList(lists[secNow], showDiagram = secNow == 0)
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
    wrong: Int? = null,
    minWhites: Int = 9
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
            val count = (maxWidth / 40.dp).toInt().coerceIn(minWhites, 15)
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
    val level = progress.level
    val visible = exercises.withIndex().filter { it.value.level == level }
    val cats = visible.map { it.value.cat }.distinct()
    val catNow = if (ex.level == level) ex.cat else (cats.firstOrNull() ?: "")
    val startMidi = whiteAtOrBelow(baseMidi + (ex.seq.minOrNull() ?: 0))
    val pMin = ((((ex.seq.maxOrNull() ?: 0) + baseMidi - startMidi) * 7) / 12 + 2).coerceIn(9, 15)
    val target: Int? = if (done) null else ex.seq.getOrNull(step)?.let { baseMidi + it }
    val finger: Int? = if (done) null else exerciseFingers[exIdx]?.getOrNull(step)

    LaunchedEffect(jumpEx) {
        if (jumpEx >= 0) {
            exIdx = jumpEx; step = 0; done = false
            onJumpHandled()
        }
    }
    LaunchedEffect(level) {
        if (exercises[exIdx].level != level) {
            exIdx = visible.firstOrNull()?.index ?: 0
            step = 0; done = false
        }
    }
    LaunchedEffect(wrong) {
        if (wrong != null) { delay(400); wrong = null }
    }

    TrainerLayout(
        header = {
            Text(levelNames[level], fontSize = 13.sp, color = Color.Gray)
            if (cats.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cats.forEach { cname ->
                        FilterChip(
                            selected = cname == catNow,
                            onClick = {
                                exIdx = visible.first { it.value.cat == cname }.index
                                step = 0; done = false
                            },
                            label = { Text(cname) }
                        )
                    }
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visible.filter { it.value.cat == catNow }.forEach { (i, e) ->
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
                mod, startMidi, if (target != null) setOf(target) else emptySet(), showNames, engine,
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
                wrong = wrong,
                minWhites = pMin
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
    var inv by rememberSaveable { mutableStateOf(0) }
    var showNames by rememberSaveable { mutableStateOf(true) }
    var needRelease by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(setOf<Int>()) }

    val level = progress.level
    val pool = remember(level) { challengePoolFor(level) }
    val qualList = when (level) { 0 -> qualities.take(8); 1, 2 -> qualities.take(18); else -> qualities }
    val prog = progressions[progIdx]
    val chord: Chord = when (mode) {
        0 -> Chord(root, qualities[qIdx])
        1 -> prog.chords[step.coerceAtMost(prog.chords.size - 1)]
        else -> pool[chIdx % pool.size]
    }
    val voiced: List<Int> = chord.midisInv(if (mode == 0) inv else 0)
    val targets: Set<Int> = if (mode == 1 && progDone) emptySet() else voiced.toSet()
    val matched = mode == 0 && held.containsAll(targets)
    val shownTargets: Set<Int> = if (mode == 2 && !hint) emptySet() else targets
    val lowest = voiced.minOrNull() ?: rootMidi(chord.root)
    val topN = voiced.maxOrNull() ?: lowest
    val start = whiteAtOrBelow(lowest)
    val minW = (((topN - start) * 7) / 12 + 2).coerceIn(9, 15)

    LaunchedEffect(jump) {
        if (jump >= 0) {
            if (jump >= 300) {
                mode = 2; needRelease = false
            } else if (jump >= 200) {
                val x = jump - 200
                mode = 0; root = x % 12; qIdx = (x / 12) % 32; inv = x / 384
            } else if (jump >= 100) {
                mode = 1; progIdx = jump - 100; step = 0; progDone = false; needRelease = false
            } else {
                mode = 0
                val qc = quickChords[jump]
                root = qc.root; qIdx = qualities.indexOf(qc.q)
            }
            onJumpHandled()
        }
    }
    LaunchedEffect(matched, chord.name, inv) {
        if (matched) {
            progress.mark("ch_" + chord.name)
            if (inv > 0) progress.mark("inv")
        }
    }
    LaunchedEffect(level) {
        if (progressions[progIdx].level != level) {
            progIdx = progressions.indexOfFirst { it.level == level }.coerceAtLeast(0)
            step = 0; progDone = false
        }
        if (qIdx >= qualList.size) qIdx = 0
        chIdx = 0
    }

    fun evaluate() {
        if (mode == 2 && !needRelease && held.containsAll(targets)) {
            score++
            if (score >= 10) progress.mark("chal10")
            if (score >= 15) progress.mark("chal15")
            chIdx = (0 until pool.size).filter { it != chIdx % pool.size }.random()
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

    fun play(list: List<List<Int>>) {
        scope.launch {
            for (c in list) {
                c.forEach { engine.noteOn(it) }
                delay(900)
                c.forEach { engine.noteOff(it) }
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
                            label = { Text(rootEn[r]) }
                        )
                    }
                }
                Text("סוג", fontSize = 13.sp, color = Color.Gray)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    qualList.forEachIndexed { i, q ->
                        FilterChip(selected = qIdx == i, onClick = { qIdx = i; inv = 0 }, label = { Text(q.he) })
                    }
                }
                if (level >= 1) {
                    Text("היפוך", fontSize = 13.sp, color = Color.Gray)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val invNames = listOf("בסיס", "היפוך 1", "היפוך 2", "היפוך 3")
                        for (i in 0 until qualities[qIdx].iv.size.coerceAtMost(4)) {
                            FilterChip(selected = inv == i, onClick = { inv = i }, label = { Text(invNames[i]) })
                        }
                    }
                }
            } else if (mode == 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    progressions.forEachIndexed { i, p ->
                        if (p.level != level) return@forEachIndexed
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
                Button(onClick = { play(listOf(voiced)) }) { Text("🔊 שמע אקורד") }
                if (mode == 1) {
                    OutlinedButton(onClick = { play(prog.chords.map { it.midis }) }) { Text("שמע רצף") }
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
                    val f = fingeringFor(order.size, leftHand)
                    order.zip(f).toMap()
                },
                minWhites = minW
            )
        }
    )
}

private class Step(val title: String, val desc: String, val tab: Int, val targets: List<Pair<String, Int>>)

private fun exI(title: String): Int = exercises.indexOfFirst { it.title == title }
private fun pI(title: String): Int = progressions.indexOfFirst { it.title == title }
private fun exT(title: String): Pair<String, Int> = ("ex" + exI(title)) to exI(title)
private fun pT(title: String): Pair<String, Int> = ("prog" + pI(title)) to (100 + pI(title))

private fun stepsFor(level: Int): List<Step> = when (level) {
    0 -> listOf(
        Step("הכר את הכלי", "קרא על הקלידים והכפתורים (2 דקות)", 1, listOf("read" to -1)),
        Step("מצא את דו", "הצליל הראשון והחשוב ביותר", 3, listOf("ex1" to 1)),
        Step("סולם דו", "שמונה צלילים עולים, עם אצבועים", 3, listOf("ex2" to 2)),
        Step("האקורד הראשון: C", "דו–מי–סול ביחד, באצבעות 1-3-5", 2, listOf("ch_C" to 0)),
        Step("אקורדים F ו-G", "שני האקורדים הבאים", 2, listOf("ch_F" to 1, "ch_G" to 2)),
        Step("רצף ראשון: C F G C", "מחברים אקורדים לליווי אמיתי", 2, listOf("prog0" to 100))
    )
    1 -> listOf(
        Step("קרא: סולמות, סימנים ומרווחים", "לשונית למד ← תיאוריה", 1, listOf("theory" to -1)),
        Step("סולמות מז'ור: סול ורה", "סימנים ראשונים: פה♯ ודו♯", 3,
            listOf(exT("סולם מז'ור סול"), exT("סולם מז'ור רה"))),
        Step("סולמות לה מינור", "טבעי והרמוני", 3,
            listOf(exT("מינור טבעי לה"), exT("מינור הרמוני לה"))),
        Step("היפוכי אקורדים", "אותו אקורד, בסדר צלילים אחר", 2, listOf("inv" to chordCode(0, qMaj, 1))),
        Step("אקורדי 7: G7 ו-Cmaj7", "ארבעה צלילים באקורד", 2,
            listOf("ch_G7" to chordCode(7, q7), "ch_Cmaj7" to chordCode(0, qMaj7))),
        Step("רצפים: ii–V–I ובלוז", "ההרמוניה שמאחורי הרבה נגינה", 2,
            listOf(pT("ii–V–I בדו"), pT("בלוז 12 תיבות בדו")))
    )
    2 -> listOf(
        Step("קרא: מתקדם", "מודוסים, הובלת קולות, אקורדים מורחבים", 1, listOf("adv" to -1)),
        Step("סולמות עם הרבה סימנים", "סי♭, מי♭ ופה♯ מז'ור", 3,
            listOf(exT("סולם מז'ור סי♭"), exT("סולם מז'ור מי♭"), exT("סולם מז'ור פה♯"))),
        Step("פנטטוני ובלוז", "סולמות לאלתור", 3,
            listOf(exT("פנטטוני מז'ור דו"), exT("בלוז לה"))),
        Step("מודוסים", "דוריאן ומיקסולידי", 3,
            listOf(exT("דוריאן רה"), exT("מיקסולידי סול"))),
        Step("אקורדים מורחבים", "C9 ו-Fmaj9", 2,
            listOf("ch_C9" to chordCode(0, q9), "ch_Fmaj9" to chordCode(5, qMaj9))),
        Step("רצפי ג'אז", "ii–V–I בשלושה סולמות והחלפת טריטון", 2,
            listOf(pT("ii–V–I בשלושה סולמות"), pT("החלפת טריטון"))),
        Step("אתגר מקצועי: 10 נקודות", "אקורדים אקראיים מכל הסוגים", 2, listOf("chal10" to 300))
    )
    else -> listOf(
        Step("קרא: מומחה", "מינור מלודי, אלטרד, דומיננטות משניות, ווייסינג", 1, listOf("exp" to -1)),
        Step("מינור מלודי וסימטריים", "מינור מלודי, שלם-טון, מוקטן", 3,
            listOf(exT("מינור מלודי לה"), exT("שלם-טון דו"), exT("מוקטן חצי-טון דו"))),
        Step("שתי אוקטבות", "דו וסול מז'ור על שתי אוקטבות", 3,
            listOf(exT("מז'ור שתי אוקטבות דו"), exT("מז'ור שתי אוקטבות סול"))),
        Step("אלטרד ולידי דומיננטי", "סולמות למתח ולצבע", 3,
            listOf(exT("אלטרד דו"), exT("לידי דומיננטי דו"))),
        Step("אקורדי מתח", "G7♭9 ו-C7♯9", 2,
            listOf("ch_G7b9" to chordCode(7, q7b9), "ch_C7#9" to chordCode(0, q7s9))),
        Step("אקורדים עשירים: 13 ו-m11", "ששה צלילים באקורד", 2,
            listOf("ch_G13" to chordCode(7, q13), "ch_Dm11" to chordCode(2, qMin11))),
        Step("ג'אז: בלוז ו-Rhythm changes", "מבנים קלאסיים", 2,
            listOf(pT("בלוז ג'אזי 12 תיבות"), pT("Rhythm changes: חלק A"))),
        Step("ii–V–I במעגל", "שישה סולמות ברצף", 2, listOf(pT("ii–V–I במעגל (6 סולמות)"))),
        Step("אתגר מומחה: 15 נקודות", "כל סוגי האקורדים בכל הסולמות", 2, listOf("chal15" to 300))
    )
}

@Composable
fun HomeScreen(progress: Progress, engine: ToneEngine, go: (Int, Int, Int) -> Unit) {
    val steps = stepsFor(progress.level)
    var previewKey by remember { mutableStateOf(0) }
    LaunchedEffect(previewKey) {
        if (previewKey > 0) {
            val ns = listOf(60, 64, 67)
            ns.forEach { engine.noteOn(it) }
            delay(700)
            ns.forEach { engine.noteOff(it) }
        }
    }
    val doneCount = steps.count { st -> st.targets.all { it.first in progress.done } }
    val next = steps.firstOrNull { st -> !st.targets.all { it.first in progress.done } }
    fun open(st: Step) {
        val t = st.targets.firstOrNull { it.first !in progress.done } ?: st.targets.first()
        go(st.tab, if (st.tab == 3) t.second else -1, if (st.tab == 2) t.second else -1)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("הרמה שלי", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    levelNames.forEachIndexed { i, n ->
                        FilterChip(selected = progress.level == i, onClick = { progress.changeLevel(i) }, label = { Text(n) })
                    }
                }
                Text(levelDesc[progress.level], fontSize = 13.sp, color = Color.Gray)
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Navy)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("מסלול הלימוד שלך", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${steps.size} משימות, 10 דקות ביום. הושלמו $doneCount מתוך ${steps.size}", fontSize = 15.sp, color = Color.White)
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
            val ok = st.targets.all { it.first in progress.done }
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
            Text("לימוד אורגנית · גרסה 1.6", fontWeight = FontWeight.Bold, color = Navy)
            Text("פועלת אופליין, בלי אינטרנט ובלי הרשאות.", fontSize = 14.sp, textAlign = TextAlign.Center)
            Text("נוצר על ידי: יהודי לא פשוט@ מתמחים טופ", fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}
