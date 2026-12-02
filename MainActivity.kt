package com.mike.gameassistant

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Prefs.getInt(this, "guard", 0) == 1) {
            try { startForegroundService(Intent(this, HeatGuardService::class.java)) } catch (e: Exception) { }
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = C.Neon, background = C.Bg, surface = C.Card)) {
                Root(tick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Tools.endSession(this)
        Tools.restoreAutoCool(this)
        tick++
    }
}

@Composable
fun Root(tick: Int) {
    val live = rememberLive()
    var tab by remember { mutableIntStateOf(0) }
    val items = listOf(
        FaI.Rocket to "Boost", FaI.Wifi to "Network", FaI.Gamepad to "Games",
        FaI.Shield to "Shield", FaI.Snow to "Cool"
    )
    Scaffold(
        containerColor = C.Bg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D1424)) {
                items.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Fa(item.first, if (tab == i) C.Neon else C.Dim, 20.sp) },
                        label = { Text(item.second, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = C.Neon,
                            unselectedTextColor = C.Dim,
                            indicatorColor = Color(0xFF1B2A4A)
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(live, tick) { tab = it }
                1 -> NetworkScreen(live)
                2 -> GamesScreen(tick)
                3 -> ShieldScreen(tick)
                else -> CoolScreen(live)
            }
        }
    }
}
