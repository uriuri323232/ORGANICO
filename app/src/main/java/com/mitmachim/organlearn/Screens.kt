package com.mitmachim.organlearn

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF1E2A44)
private val Gold = Color(0xFFF5B700)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganApp(engine: ToneEngine) {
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
            var tab by remember { mutableIntStateOf(0) }
            val tabs = listOf("🎹" to "מבנה", "📖" to "נגינה", "🎯" to "תרגול", "ℹ️" to "אודות")
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text("לימוד אורגנית", fontWeight = FontWeight.Bold) },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = Navy,
                            titleContentColor = Color.White
                        )
                    )
                },
                bottomBar = {
                    NavigationBar {
                        tabs.forEachIndexed { i, (icon, label) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Text(icon, fontSize = 20.sp) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    when (tab) {
                        0 -> InfoList(structureTopics) { OrganDiagram() }
                        1 -> InfoList(playingTopics)
                        2 -> PracticeScreen(engine)
                        else -> AboutScreen()
                    }
                }
            }
        }
    }
}

@Composable
fun InfoList(items: List<Topic>, header: (@Composable () -> Unit)? = null) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (header != null) item { header() }
        items(items) { t ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(t.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy)
                    Spacer(Modifier.height(8.dp))
                    Text(t.body, fontSize = 16.sp, lineHeight = 25.sp, textAlign = TextAlign.Start)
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
            "הפריסה משתנה בין דגמים, אך זה המבנה הכללי. צלילים נמוכים משמאל וגבוהים מימין.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

@Composable
fun PianoKeyboard(
    baseMidi: Int,
    target: Int?,
    showNames: Boolean,
    engine: ToneEngine,
    onKey: (Int) -> Unit
) {
    val pressed = remember { mutableStateMapOf<Int, Boolean>() }
    val onKeyNow by rememberUpdatedState(onKey)
    val whites = listOf(0, 2, 4, 5, 7, 9, 11, 12)
    val blacks = listOf(1 to 0, 3 to 1, 6 to 3, 8 to 4, 10 to 5)

    fun touch(off: Int): Modifier = Modifier.pointerInput(off, baseMidi) {
        detectTapGestures(onPress = {
            pressed[off] = true
            engine.noteOn(baseMidi + off)
            onKeyNow(off)
            try {
                tryAwaitRelease()
            } finally {
                pressed[off] = false
                engine.noteOff(baseMidi + off)
            }
        })
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF222222))
                .padding(2.dp)
        ) {
            val whiteW = maxWidth / whites.size
            val blackW = whiteW * 0.62f
            Row(Modifier.fillMaxSize()) {
                whites.forEach { off ->
                    val bg = when {
                        target == off -> Gold
                        pressed[off] == true -> Color(0xFFBBDEFB)
                        else -> Color.White
                    }
                    Box(
                        Modifier
                            .width(whiteW)
                            .fillMaxHeight()
                            .padding(horizontal = 1.dp)
                            .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(bg)
                            .then(touch(off)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (showNames) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Text(noteName(off), fontSize = 13.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                                Text(noteNamesEn[off % 12], fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
            blacks.forEach { (off, whiteIndex) ->
                val bg = when {
                    target == off -> Gold
                    pressed[off] == true -> Color(0xFF616161)
                    else -> Color(0xFF111111)
                }
                Box(
                    Modifier
                        .offset(x = whiteW * (whiteIndex + 1) - blackW / 2)
                        .width(blackW)
                        .height(140.dp)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(bg)
                        .then(touch(off))
                )
            }
        }
    }
}

@Composable
fun PracticeScreen(engine: ToneEngine) {
    var baseMidi by remember { mutableIntStateOf(60) }
    var exIdx by remember { mutableIntStateOf(0) }
    var step by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    var showNames by remember { mutableStateOf(true) }
    val ex = exercises[exIdx]
    val target: Int? = if (done) null else ex.seq.getOrNull(step)

    LaunchedEffect(baseMidi) {
        Thread { engine.warmUp(baseMidi) }.start()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("בחר תרגיל", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            exercises.forEachIndexed { i, e ->
                FilterChip(
                    selected = i == exIdx,
                    onClick = { exIdx = i; step = 0; done = false },
                    label = { Text(e.title) }
                )
            }
        }
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(ex.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text(ex.desc, fontSize = 15.sp, lineHeight = 22.sp)
                if (ex.seq.isNotEmpty()) {
                    val msg = if (done) {
                        "🎉 כל הכבוד! סיימת את התרגיל."
                    } else {
                        "צעד ${step + 1} מתוך ${ex.seq.size}: נגן ${noteName(ex.seq[step])}"
                    }
                    Text(msg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        PianoKeyboard(baseMidi, target, showNames, engine) { off ->
            if (!done && ex.seq.isNotEmpty() && off == ex.seq[step]) {
                if (step + 1 >= ex.seq.size) done = true else step++
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { if (baseMidi > 48) baseMidi -= 12 }, enabled = baseMidi > 48) { Text("אוקטבה ↓") }
            Text("אוקטבה ${baseMidi / 12 - 1}", fontSize = 15.sp)
            OutlinedButton(onClick = { if (baseMidi < 72) baseMidi += 12 }, enabled = baseMidi < 72) { Text("אוקטבה ↑") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = showNames, onCheckedChange = { showNames = it })
            Text("הצג שמות צלילים")
        }
        Button(onClick = { step = 0; done = false }, enabled = ex.seq.isNotEmpty()) { Text("מההתחלה") }
    }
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
        Text("🎹", fontSize = 64.sp)
        Text("לימוד אורגנית", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("גרסה 1.0", color = Color.Gray)
        Text(
            "אפליקציה ללימוד נגינה בסיסית באורגנית, כולל הסברים על מבנה הכלי ואיך מנגנים בו. " +
                "האפליקציה פועלת כולה אופליין, ללא צורך באינטרנט וללא הרשאות.",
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
