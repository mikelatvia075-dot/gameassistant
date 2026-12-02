package com.mike.gameassistant

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Status(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Fa(if (ok) FaI.Check else FaI.Xmark, if (ok) C.Neon else C.Red, 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(text, color = if (ok) C.Neon else C.Red, fontSize = 12.sp)
    }
}

@Composable
fun ShieldScreen(tick: Int) {
    val ctx = LocalContext.current
    val rm = ctx.getSystemService(RoleManager::class.java)
    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    var on by remember { mutableStateOf(Prefs.blockCalls(ctx)) }
    var roleOk by remember(tick) { mutableStateOf(rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) }
    var endOk by remember(tick) {
        mutableStateOf(has(Manifest.permission.ANSWER_PHONE_CALLS) && has(Manifest.permission.READ_PHONE_STATE))
    }
    var contactsOk by remember(tick) { mutableStateOf(has(Manifest.permission.READ_CONTACTS)) }
    val usageOk = remember(tick) { Tools.hasUsageAccess(ctx) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        roleOk = rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        endOk = has(Manifest.permission.ANSWER_PHONE_CALLS) && has(Manifest.permission.READ_PHONE_STATE)
        contactsOk = has(Manifest.permission.READ_CONTACTS)
        if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) roleOk = true
        else roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }
    fun grant() {
        permLauncher.launch(
            arrayOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_CONTACTS
            )
        )
    }
    val sw = SwitchDefaults.colors(checkedTrackColor = C.Neon, checkedThumbColor = Color.Black)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TitleRow(FaI.PhoneSlash, "CALL BLOCKER")
        Spacer(Modifier.height(10.dp))
        Radar(if (on) C.Neon else C.Dim, 170.dp, if (on) "ON" else "OFF")
        Spacer(Modifier.height(12.dp))
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Block calls while gaming", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (on) "Active only while one of your games is open. The rest of the time calls come through normally."
                        else "Turn on to stop calls interrupting your games.",
                        color = if (on) C.Neon else C.Dim, fontSize = 12.sp
                    )
                }
                Switch(checked = on, colors = sw, onCheckedChange = { want ->
                    on = want
                    Prefs.setBlockCalls(ctx, want)
                    if (want) grant()
                })
            }
            Spacer(Modifier.height(10.dp))
            Text("Needed for blocking. All four should be green:", color = Color.White, fontSize = 12.sp)
            Status(roleOk, "Call screening app (Allow when Android asks)")
            Status(endOk, "Phone permission (hangs up ringing calls)")
            Status(contactsOk, "Contacts permission (blocks saved contacts too)")
            Status(usageOk, "Usage access (knows when a game is open)")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton("Fix permissions") { grant() }
                if (!usageOk) SmallButton("Allow usage access") {
                    ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
            }
            Spacer(Modifier.height(10.dp))
            SmallButton("Test blocking for 2 minutes") {
                on = true
                Prefs.setBlockCalls(ctx, true)
                Prefs.putLong(ctx, "testUntil", System.currentTimeMillis() + 120_000L)
                grant()
                Toast.makeText(ctx, "Blocking for 2 minutes. Call your phone now.", Toast.LENGTH_LONG).show()
            }
        }
        Spacer(Modifier.height(12.dp))
        Glass {
            Text("WhatsApp calls", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Other apps cannot reject WhatsApp calls. This tries to hide the call alert while you play. It may not work on every phone, because Android protects call alerts.",
                color = C.Dim, fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Apps installed from a file are blocked from Notification access until you allow it: open App info, tap the three dots at the top right, choose Allow restricted settings, then turn on Notification access.",
                color = C.Dim, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            SmallButton("1. Open app info") {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }
            Spacer(Modifier.height(8.dp))
            SmallButton("2. Notification access") {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        Spacer(Modifier.height(12.dp))
        Glass {
            Text("If calls still get through", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "• Add your games in the Games tab. Only those games trigger blocking.\n" +
                    "• Allow usage access, otherwise blocking lasts from pressing PLAY until you come back to this app.\n" +
                    "• Allow auto-start and set battery to No restrictions for this app (Tecno, Infinix, Xiaomi, Samsung).\n" +
                    "• The caller may hear one short ring before the call is cut.",
                color = C.Dim, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Glass {
            Text("Touch sensitivity", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Android does not let apps change touch sensitivity. Use your phone's own game mode (Game Space or Special features in Settings).",
                color = C.Dim, fontSize = 12.sp
            )
        }
    }
}
