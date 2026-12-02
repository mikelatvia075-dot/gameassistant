package com.mike.gameassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Spinning cooling fan with the live temperature in the middle. */
@Composable
fun CoolFan(color: Color, size: Dp, label: String) {
    val t = rememberInfiniteTransition(label = "fan")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = this.size.minDimension / 2
            drawCircle(color.copy(alpha = 0.25f), r, c, style = Stroke(3.dp.toPx()))
            for (i in 0..2) {
                rotate(a + i * 120f, c) {
                    drawArc(
                        color.copy(alpha = 0.55f), -30f, 60f, true,
                        Offset(c.x - r * 0.9f, c.y - r * 0.9f), Size(r * 1.8f, r * 1.8f)
                    )
                }
            }
            drawCircle(Color(0xFF0B1224), r * 0.3f, c)
        }
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CoolScreen(live: Live) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cool by remember { mutableStateOf(Prefs.cool(ctx)) }
    var cap by remember { mutableStateOf(Prefs.getInt(ctx, "capOn", 0) == 1) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var guard by remember { mutableStateOf(Prefs.getInt(ctx, "guard", 0) == 1) }
    fun startGuard() {
        guard = true
        Prefs.putInt(ctx, "guard", 1)
        ctx.startForegroundService(Intent(ctx, HeatGuardService::class.java))
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { startGuard() }

    val temp = live.bat.tempC
    val hot = temp >= 42f
    val col = if (temp >= 45f) C.Red else if (hot) C.Amber else C.Cyan
    val sw = SwitchDefaults.colors(checkedTrackColor = C.Neon, checkedThumbColor = Color.Black)

    // Returns true if we had to send the user to grant "modify system settings".
    fun needPerm(): Boolean {
        if (Tools.canWrite(ctx)) return false
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        return true
    }

    fun coolNow() {
        if (busy || needPerm()) return
        busy = true
        scope.launch {
            msg = "Stopping background apps..."
            Tools.cleanMemory(ctx)
            delay(1000)
            msg = "Lowering brightness..."
            if (!cool) {
                Tools.setCool(ctx, true)
                cool = true
            }
            delay(600)
            if (Tools.canCapRefresh()) {
                msg = "Limiting refresh rate to 60 Hz..."
                if (!cap) cap = Tools.setRefreshCap(ctx, true)
            }
            delay(600)
            msg = "Cooling applied. Now lower graphics inside your game (see tips below)." +
                (if (Tools.canCapRefresh()) "" else " Also set Screen refresh rate to 60 Hz in Display settings.")
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TitleRow(FaI.Snow, "COOLING", C.Cyan)
        Spacer(Modifier.height(12.dp))
        CoolFan(col, 190.dp, "${temp.toInt()}°C")
        Spacer(Modifier.height(6.dp))
        Text(live.thermal.ifEmpty { "Reading temperature..." }, color = col, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (hot) {
            Text(
                "Phone is hot. Cool it down before playing more." + (if (live.bat.charging) " Unplug the charger." else ""),
                color = C.Amber, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        NeonButton(if (busy) "COOLING..." else "COOL DOWN NOW", enabled = !busy) { coolNow() }
        if (msg.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(msg, color = C.Cyan, fontSize = 12.sp)
        }

        Spacer(Modifier.height(14.dp))
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Cool mode", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Lowers screen brightness (screen is a big heat source)", color = C.Dim, fontSize = 12.sp)
                }
                Switch(checked = cool, colors = sw, onCheckedChange = { want ->
                    if (!needPerm()) {
                        Tools.setCool(ctx, want)
                        cool = want
                    }
                })
            }
            Spacer(Modifier.height(12.dp))
            if (Tools.canCapRefresh()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Limit to 60 Hz", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Games draw fewer frames, so the chip runs cooler. Works on many phones, not all.", color = C.Dim, fontSize = 12.sp)
                    }
                    Switch(checked = cap, colors = sw, onCheckedChange = { want ->
                        if (!needPerm()) cap = Tools.setRefreshCap(ctx, want)
                    })
                }
            } else {
                Text("Limit to 60 Hz", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Your phone's system does not let apps change this, so set it yourself: Settings > Display & Brightness > Screen refresh rate > Standard (60 Hz). Games then draw fewer frames and run cooler.",
                    color = C.Dim, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                SmallButton("Open display settings") { ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            }
        }

        Spacer(Modifier.height(12.dp))
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Auto cooling (Heat Guard)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Watches the temperature while you play. At 42°C it cools the phone by itself and tells you. Uses almost no battery. Cooling also starts automatically when you press PLAY.",
                        color = C.Dim, fontSize = 12.sp
                    )
                }
                Switch(checked = guard, colors = sw, onCheckedChange = { want ->
                    if (!want) {
                        guard = false
                        Prefs.putInt(ctx, "guard", 0)
                        ctx.stopService(Intent(ctx, HeatGuardService::class.java))
                    } else if (needPerm()) {
                        msg = "Allow 'modify system settings', then switch Heat Guard on again."
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        startGuard()
                    }
                })
            }
        }

        Spacer(Modifier.height(12.dp))
        Glass {
            Text("Lower the game's graphics", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Android does not let any app change another game's graphics. This is the biggest cooling step, and you do it once inside the game:",
                color = C.Dim, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            listOf(
                "Graphics: Smooth or Low",
                "Frame rate: Medium or High, not Extreme or Ultra",
                "Turn off shadows and anti-aliasing",
                "Use your phone's Game Space or Game Mode if it has one"
            ).forEach { Text("• $it", color = Color.White, fontSize = 13.sp) }
        }

        Spacer(Modifier.height(12.dp))
        Glass {
            Text("Quick heat rules", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            listOf(
                "Remove the phone case while gaming",
                "Do not play while charging",
                "Stay out of direct sun",
                "Rest 5 minutes if it feels very hot"
            ).forEach { Text("• $it", color = C.Dim, fontSize = 13.sp) }
        }
    }
}
