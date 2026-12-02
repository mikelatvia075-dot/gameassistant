package com.mike.gameassistant

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun CheckRow(ok: Boolean, text: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Fa(if (ok) FaI.Check else FaI.Xmark, if (ok) C.Neon else C.Red, 14.sp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (!ok) {
            Text("FIX", color = C.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onFix).padding(8.dp))
        }
    }
}

@Composable
fun HomeScreen(live: Live, tick: Int, go: (Int) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val blockOn = Prefs.blockCalls(ctx)

    fun boost() {
        if (running) return
        running = true
        result = null
        scope.launch {
            step = "Testing network..."
            val before = Tools.netTest(4)
            val ramBefore = Tools.freeRamMb(ctx)
            step = "Stopping background apps..."
            val n = Tools.cleanMemory(ctx)
            delay(1200)
            step = "Re-testing network..."
            val after = Tools.netTest(4)
            val ramAfter = Tools.freeRamMb(ctx)
            live.freeMb = ramAfter
            val freed = maxOf(0L, ramAfter - ramBefore)
            result = "Ping: ${before?.avg ?: "--"} ms  →  ${after?.avg ?: "--"} ms\nMemory freed: $freed MB\nBackground apps stopped: $n"
            running = false
            step = ""
        }
    }

    // Setup check: re-read every time you come back to the app
    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    val rm = ctx.getSystemService(RoleManager::class.java)
    val roleOk = remember(tick) { rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) }
    val endOk = remember(tick) { has(Manifest.permission.ANSWER_PHONE_CALLS) && has(Manifest.permission.READ_PHONE_STATE) }
    val contactsOk = remember(tick) { has(Manifest.permission.READ_CONTACTS) }
    val usageOk = remember(tick) { Tools.hasUsageAccess(ctx) }
    val gamesOk = remember(tick) { Prefs.games(ctx).isNotEmpty() }
    val writeOk = remember(tick) { Tools.canWrite(ctx) }
    val notifOk = remember(tick) { Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS) }
    val guardOn = remember(tick) { Prefs.getInt(ctx, "guard", 0) == 1 }
    val batOk = remember(tick) { Tools.ignoringBatteryOpt(ctx) }
    val netOk = live.ping != null
    val score = listOf(roleOk, endOk, contactsOk, usageOk, gamesOk, writeOk, notifOk, guardOn, batOk, netOk).count { it }

    val usedPct = if (live.totalMb > 0) ((live.totalMb - live.freeMb) * 100 / live.totalMb).toInt() else 0
    val p = live.ping
    val hot = live.bat.tempC >= 42f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("GAME ASSISTANT", color = C.Neon, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("Boost  •  Block calls in games  •  Play smooth", color = C.Dim, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        BoostOrb(
            if (running) "BOOSTING" else "BOOST",
            if (running) "please wait" else "tap to optimize",
            running, 230.dp
        ) { boost() }
        Spacer(Modifier.height(10.dp))
        if (running) Text(step, color = C.Cyan, fontSize = 14.sp)
        result?.let {
            Spacer(Modifier.height(8.dp))
            Glass {
                Text("Boost complete", color = C.Neon, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(it, color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Text("Boost removes slowdowns on your phone. It cannot make your internet plan faster.", color = C.Dim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("RAM used", "$usedPct%", if (usedPct > 80) C.Red else C.Neon, usedPct / 100f, Modifier.weight(1f))
            StatTile("Temp", "${live.bat.tempC.toInt()}°C", if (hot) C.Red else C.Cyan, live.bat.tempC / 60f, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Ping", if (p == null) "--" else "${p}ms",
                if (p == null || p >= 120) C.Red else C.Neon, 1f - (p ?: 250) / 250f, Modifier.weight(1f)
            )
            StatTile("Battery", "${live.bat.pct}%", if (live.bat.pct < 20) C.Red else C.Purple, live.bat.pct / 100f, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(FaI.PhoneSlash, "Call Blocker", if (blockOn) "ON in games" else "OFF", blockOn, Modifier.weight(1f)) { go(3) }
            QuickTile(FaI.Wifi, "Network", live.net, true, Modifier.weight(1f)) { go(1) }
        }
        if (hot) {
            Spacer(Modifier.height(12.dp))
            Glass { Text("Phone is hot. Lower in-game graphics and remove the case.", color = C.Amber, fontSize = 13.sp) }
        }

        Spacer(Modifier.height(14.dp))
        Glass {
            Text("Setup check: $score of 10 ready", color = if (score == 10) C.Neon else C.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            CheckRow(gamesOk, "At least one game added") { go(2) }
            CheckRow(roleOk, "Call screening app") { go(3) }
            CheckRow(endOk, "Phone permission (hang up calls)") { go(3) }
            CheckRow(contactsOk, "Contacts permission (block saved contacts)") { go(3) }
            CheckRow(usageOk, "Usage access (knows when you are in a game)") {
                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            CheckRow(writeOk, "Modify system settings (cooling)") { go(4) }
            CheckRow(notifOk, "Notifications (Heat Guard)") { go(4) }
            CheckRow(guardOn, "Heat Guard auto cooling on") { go(4) }
            CheckRow(batOk, "Battery: let Android keep this app running") {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
                } catch (e: Exception) {
                    try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (e2: Exception) { }
                }
            }
            CheckRow(netOk, "Internet reachable") { go(1) }
        }
    }
}
