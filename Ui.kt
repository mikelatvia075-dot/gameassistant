package com.mike.gameassistant

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

object C {
    val Bg = Color(0xFF070B14)
    val Card = Color(0xFF121A2B)
    val Neon = Color(0xFF00F5A0)
    val Cyan = Color(0xFF18D2FF)
    val Purple = Color(0xFF7C4DFF)
    val Amber = Color(0xFFFFC107)
    val Red = Color(0xFFFF5252)
    val Dim = Color(0xFF8A94A8)
}

/** Live phone readings, refreshed every 3 s while the app is on screen. */
class Live {
    var net by mutableStateOf("...")
    var ping by mutableStateOf<Int?>(null)
    var bat by mutableStateOf(Battery(0, 0f, false))
    var thermal by mutableStateOf("")
    var freeMb by mutableStateOf(0L)
    var totalMb by mutableStateOf(1L)
    var rssi by mutableStateOf<Int?>(null)
}

@Composable
fun rememberLive(): Live {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val live = remember { Live() }
    var resumed by remember { mutableStateOf(true) }
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) resumed = true
            if (e == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(resumed) {
        while (resumed) {
            live.net = Tools.netType(ctx)
            live.bat = Tools.battery(ctx)
            live.thermal = Tools.thermal(ctx)
            live.freeMb = Tools.freeRamMb(ctx)
            live.totalMb = Tools.totalRamMb(ctx)
            live.rssi = Tools.wifiRssi(ctx)
            live.ping = Tools.pingMs()
            delay(3000)
        }
    }
    return live
}

@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF16213A), C.Card)), RoundedCornerShape(20.dp))
            .border(1.dp, C.Neon.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun NeonButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(C.Neon, C.Cyan)) else Brush.horizontalGradient(listOf(C.Dim, C.Dim)),
                RoundedCornerShape(26.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit) {
    Text(
        text, color = C.Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .border(1.dp, C.Cyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
fun QuickTile(icon: String, title: String, value: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .background(C.Card, RoundedCornerShape(18.dp))
            .border(1.dp, (if (active) C.Neon else C.Dim).copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Fa(icon, if (active) C.Neon else C.Dim, 24.sp)
        Spacer(Modifier.height(4.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(value, color = if (active) C.Neon else C.Dim, fontSize = 12.sp)
    }
}

@Composable
fun StatTile(label: String, value: String, color: Color, fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(800), label = "stat")
    Column(
        modifier
            .background(C.Card, RoundedCornerShape(18.dp))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val s = 6.dp.toPx()
                val tl = Offset(s / 2, s / 2)
                val sz = Size(size.width - s, size.height - s)
                drawArc(color.copy(alpha = 0.15f), 135f, 270f, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
                drawArc(color, 135f, 270f * f, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
            }
            Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = C.Dim, fontSize = 12.sp)
    }
}

/** Big rotating boost button with spinning neon rings. */
@Composable
fun BoostOrb(text: String, sub: String, running: Boolean, size: Dp, onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "orb")
    val a1 by t.animateFloat(0f, 360f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "a1")
    val a2 by t.animateFloat(360f, 0f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "a2")
    val pulse by t.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    Box(
        Modifier.size(size).scale(if (running) pulse else 1f).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = this.size.minDimension / 2
            val sw = 8.dp.toPx()
            rotate(if (running) a1 * 2f else a1, c) {
                drawCircle(Brush.sweepGradient(listOf(C.Neon, C.Cyan, C.Purple, C.Neon), c), r - sw, c, style = Stroke(sw))
            }
            rotate(a2, c) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color.Transparent, C.Purple, Color.Transparent, C.Cyan, Color.Transparent), c),
                    r - sw * 3.2f, c, style = Stroke(sw * 0.6f)
                )
            }
            drawCircle(Brush.radialGradient(listOf(Color(0xFF1B2A4A), Color(0xFF0B1224)), c, r * 0.62f), r * 0.62f, c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Fa(FaI.Bolt, C.Neon, 30.sp)
            Text(text, color = C.Neon, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(sub, color = C.Dim, fontSize = 12.sp)
        }
    }
}

/** Rotating radar sweep, used for network and call blocker. */
@Composable
fun Radar(color: Color, size: Dp, label: String) {
    val t = rememberInfiniteTransition(label = "radar")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "sweep")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = this.size.minDimension / 2
            for (i in 1..3) drawCircle(color.copy(alpha = 0.22f), r * i / 3f, c, style = Stroke(2.dp.toPx()))
            drawLine(color.copy(alpha = 0.15f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
            drawLine(color.copy(alpha = 0.15f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
            rotate(a, c) {
                drawCircle(
                    Brush.sweepGradient(0f to Color.Transparent, 0.75f to Color.Transparent, 1f to color.copy(alpha = 0.6f), center = c),
                    r, c
                )
            }
            drawCircle(color.copy(alpha = 1f - ring), r * ring, c, style = Stroke(2.dp.toPx()))
            drawCircle(color, 4.dp.toPx(), Offset(c.x + r * 0.45f, c.y - r * 0.3f))
            drawCircle(color, 3.dp.toPx(), Offset(c.x - r * 0.5f, c.y + r * 0.2f))
            drawCircle(color, 3.dp.toPx(), Offset(c.x + r * 0.15f, c.y + r * 0.6f))
        }
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SignalBars(level: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..4) {
            Box(
                Modifier
                    .width(7.dp)
                    .height((6 + i * 5).dp)
                    .background(if (i <= level) color else color.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun PingGauge(ping: Int?) {
    val target = if (ping == null) 0.03f else (1f - ping / 250f).coerceIn(0.05f, 1f)
    val frac by animateFloatAsState(target, tween(700), label = "gauge")
    val col = when {
        ping == null -> C.Red
        ping < 60 -> C.Neon
        ping < 120 -> C.Amber
        else -> C.Red
    }
    Box(Modifier.width(240.dp).height(130.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 16.dp.toPx()
            val w = size.width
            val tl = Offset(s / 2, s / 2)
            val sz = Size(w - s, w - s)
            drawArc(Color(0xFF1E2A44), 180f, 180f, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
            drawArc(col, 180f, 180f * frac, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (ping == null) "--" else "$ping", color = col, fontSize = 38.sp, fontWeight = FontWeight.Black)
            Text("ms ping", color = C.Dim, fontSize = 12.sp)
        }
    }
}

// ---- Font Awesome Free (Solid) icons: only the glyphs this app uses are bundled (about 3 KB) ----
val FA = FontFamily(Font(R.font.fa_solid))

object FaI {
    const val Rocket = "\uf135"
    const val Wifi = "\uf1eb"
    const val Gamepad = "\uf11b"
    const val Shield = "\uf3ed"
    const val Snow = "\uf2dc"
    const val PhoneSlash = "\uf3dd"
    const val Bolt = "\uf0e7"
    const val Play = "\uf04b"
    const val Plus = "\uf067"
    const val Xmark = "\uf00d"
    const val Check = "\uf00c"
}

@Composable
fun Fa(icon: String, color: Color = Color.White, size: TextUnit = 20.sp, modifier: Modifier = Modifier) {
    Text(icon, color = color, fontSize = size, fontFamily = FA, modifier = modifier)
}

@Composable
fun TitleRow(icon: String, title: String, color: Color = C.Neon) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Fa(icon, color, 20.sp)
        Spacer(Modifier.width(10.dp))
        Text(title, color = C.Neon, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
}
