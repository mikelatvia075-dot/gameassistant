package com.mike.gameassistant

import android.content.Intent
import android.provider.Settings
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

private fun diagnose(s: NetStats, isWifi: Boolean, level: Int, hot: Boolean): String = when {
    s.lossPct >= 30 -> "Your connection is dropping data (${s.lossPct}% lost). This causes freezing and rubber-banding. Move closer to the router, or switch between Wi-Fi and mobile data."
    isWifi && level in 1..2 -> "Weak Wi-Fi signal is the main cause of your lag. Stand closer to the router or use 5 GHz Wi-Fi."
    s.jitter >= 40 -> "Your ping jumps up and down (jitter ${s.jitter} ms), which feels like random lag spikes. Pause other devices and downloads, or try the other connection type."
    s.avg >= 120 -> "Ping is high (${s.avg} ms). The delay is in the network, not your phone. Try switching Wi-Fi / mobile data, or set Private DNS."
    hot -> "Network looks fine, but the phone is hot and may slow the game. Let it cool down."
    else -> "Network looks healthy (${s.avg} ms). If the game still lags, lower in-game graphics or pick a closer game server."
}

@Composable
fun NetworkScreen(live: Live) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf("") }
    var before by remember { mutableStateOf<NetStats?>(null) }
    var after by remember { mutableStateOf<NetStats?>(null) }
    var done by remember { mutableStateOf(false) }

    fun boost() {
        if (busy) return
        busy = true
        done = false
        scope.launch {
            step = "Measuring connection..."
            before = Tools.netTest(6)
            step = "Stopping background apps..."
            Tools.cleanMemory(ctx)
            delay(1500)
            step = "Re-measuring..."
            after = Tools.netTest(6)
            done = true
            busy = false
            step = ""
        }
    }

    val ping = live.ping
    val rssi = live.rssi
    val isWifi = live.net == "Wi-Fi"
    val level = Tools.wifiLevel(rssi)
    val label = when (level) {
        4 -> "Excellent"
        3 -> "Good"
        2 -> "Fair"
        1 -> "Weak"
        else -> "No signal data"
    }
    val hot = live.bat.tempC >= 42f
    val radarColor = if (ping == null) C.Red else if (ping < 120) C.Neon else C.Amber

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TitleRow(FaI.Wifi, "NETWORK BOOST")
        Spacer(Modifier.height(12.dp))
        Radar(radarColor, 210.dp, live.net)
        Spacer(Modifier.height(8.dp))
        PingGauge(ping)
        Spacer(Modifier.height(8.dp))
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isWifi) {
                    SignalBars(level, C.Neon)
                    Spacer(Modifier.width(12.dp))
                    Text("Wi-Fi signal: $label" + (if (rssi != null) " ($rssi dBm)" else ""), color = Color.White, fontSize = 14.sp)
                } else {
                    Text("Connection: ${live.net}", color = Color.White, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        NeonButton(if (busy) step else "TEST & BOOST NETWORK", enabled = !busy) { boost() }

        val b = before
        val a = after
        if (done && b != null && a != null) {
            Spacer(Modifier.height(12.dp))
            Glass {
                Text("Result", color = C.Neon, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Average ping: ${b.avg} → ${a.avg} ms", color = Color.White, fontSize = 14.sp)
                Text("Best ping: ${b.min} → ${a.min} ms", color = Color.White, fontSize = 14.sp)
                Text("Stability (jitter): ${b.jitter} → ${a.jitter} ms", color = Color.White, fontSize = 14.sp)
                Text("Packet loss: ${b.lossPct}% → ${a.lossPct}%", color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                val diff = b.avg - a.avg
                if (diff > 5) Text("Improved by $diff ms.", color = C.Neon, fontSize = 13.sp)
                Text(diagnose(a, isWifi, level, hot), color = C.Amber, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        val tips = buildList {
            if (ping == null) add("No internet detected. Check your Wi-Fi or mobile data.")
            if (ping != null && ping >= 120) add("High ping: move closer to the router, or switch between Wi-Fi and mobile data.")
            if (isWifi && level in 1..2) add("Weak Wi-Fi signal: stand closer to the router and away from walls.")
            add("Pause downloads and streaming on other devices.")
            add("Try Private DNS (dns.google) in your phone's network settings.")
        }
        Glass {
            Text("Tips for lower ping", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            tips.forEach { Text("• $it", color = C.Dim, fontSize = 13.sp) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton("Wi-Fi settings") { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                SmallButton("Network settings") { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("No app can make your internet faster than your provider allows.", color = C.Dim, fontSize = 11.sp)
    }
}
