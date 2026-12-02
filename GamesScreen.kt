package com.mike.gameassistant

import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

private fun nameOf(pm: PackageManager, pkg: String): String =
    try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }

private fun iconOf(pm: PackageManager, pkg: String): ImageBitmap? =
    try { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null }

@Composable
fun GamesScreen(tick: Int) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    var games by remember { mutableStateOf(Prefs.games(ctx)) }
    var picker by remember { mutableStateOf(false) }
    val icons = remember(games) { games.associateWith { iconOf(pm, it) } }
    val times = remember(games, tick) { games.associateWith { Tools.playtime(ctx, it) } }
    val grad = Brush.horizontalGradient(listOf(C.Neon, C.Cyan))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TitleRow(FaI.Gamepad, "GAME SPACE")
                Text("Calls are blocked only while these games are open", color = C.Dim, fontSize = 12.sp)
            }
            Row(
                Modifier.background(grad, RoundedCornerShape(20.dp)).clickable { picker = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Fa(FaI.Plus, Color.Black, 14.sp)
                Spacer(Modifier.width(6.dp))
                Text("ADD", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (games.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 30.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Radar(C.Cyan, 160.dp, "ADD")
                    Spacer(Modifier.height(12.dp))
                    Text("No games yet. Tap ADD and pick your games.", color = C.Dim)
                }
            }
        }
        games.toList().forEach { pkg ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .background(C.Card, RoundedCornerShape(18.dp))
                    .border(1.dp, C.Neon.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icons[pkg]?.let { Image(it, null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(nameOf(pm, pkg), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Played " + Tools.fmt(times[pkg] ?: 0L), color = C.Dim, fontSize = 12.sp)
                }
                Fa(
                    FaI.Xmark, C.Dim, 16.sp,
                    Modifier.clickable { games = games - pkg; Prefs.setGames(ctx, games) }.padding(10.dp)
                )
                Row(
                    Modifier
                        .background(grad, RoundedCornerShape(18.dp))
                        .clickable {
                            val i = pm.getLaunchIntentForPackage(pkg)
                            if (i != null) {
                                Tools.cleanMemory(ctx)
                                Tools.startSession(ctx, pkg)
                                val cooled = Tools.applyAutoCool(ctx)
                                Toast.makeText(
                                    ctx,
                                    if (cooled) "Boosted and cooled. Launching..." else "Boosted. Allow cooling permission in the Cool tab.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                ctx.startActivity(i)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Fa(FaI.Play, Color.Black, 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Text("PLAY", color = Color.Black, fontWeight = FontWeight.Black)
                }
            }
        }
    }

    if (picker) {
        val apps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }.distinct()
                .filter { it != ctx.packageName }.sortedBy { nameOf(pm, it).lowercase() }
        }
        AlertDialog(
            onDismissRequest = { picker = false },
            containerColor = C.Card,
            confirmButton = { TextButton(onClick = { picker = false }) { Text("Done", color = C.Neon) } },
            title = { Text("Choose a game", color = Color.White) },
            text = {
                LazyColumn {
                    items(apps) { pkg ->
                        Text(
                            nameOf(pm, pkg), color = Color.White,
                            modifier = Modifier.fillMaxWidth().clickable {
                                games = games + pkg
                                Prefs.setGames(ctx, games)
                                picker = false
                            }.padding(vertical = 12.dp)
                        )
                    }
                }
            }
        )
    }
}
