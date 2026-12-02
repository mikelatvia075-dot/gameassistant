package com.mike.gameassistant

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

data class Battery(val pct: Int, val tempC: Float, val charging: Boolean)
data class NetStats(val avg: Int, val min: Int, val jitter: Int, val lossPct: Int)

object Tools {
    private fun tcp(host: String): Int? = try {
        val t = System.nanoTime()
        Socket().use { it.connect(InetSocketAddress(host, 443), 1500) }
        ((System.nanoTime() - t) / 1_000_000).toInt()
    } catch (e: Exception) { null }

    suspend fun pingMs(): Int? = withContext(Dispatchers.IO) { tcp("1.1.1.1") ?: tcp("8.8.8.8") }

    /** Several pings -> average, best, jitter (stability) and packet loss. */
    suspend fun netTest(samples: Int = 6): NetStats? = withContext(Dispatchers.IO) {
        val r = ArrayList<Int>()
        repeat(samples) { (tcp("1.1.1.1") ?: tcp("8.8.8.8"))?.let { r.add(it) } }
        if (r.isEmpty()) null
        else NetStats(
            r.average().toInt(),
            r.minOrNull() ?: 0,
            if (r.size > 1) r.zipWithNext { a, b -> abs(a - b) }.average().toInt() else 0,
            (samples - r.size) * 100 / samples
        )
    }

    fun netType(c: Context): String {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "No connection"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            else -> "Other"
        }
    }

    @Suppress("DEPRECATION")
    fun wifiRssi(c: Context): Int? = try {
        val wm = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val r = wm.connectionInfo.rssi
        if (r in -126..0) r else null
    } catch (e: Exception) { null }

    fun wifiLevel(rssi: Int?): Int = when {
        rssi == null -> 0
        rssi >= -55 -> 4
        rssi >= -65 -> 3
        rssi >= -75 -> 2
        else -> 1
    }

    fun battery(c: Context): Battery {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        return Battery(level * 100 / scale, temp, charging)
    }

    fun thermal(c: Context): String =
        when (c.getSystemService(PowerManager::class.java).currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Slightly warm"
            PowerManager.THERMAL_STATUS_MODERATE -> "Warm, may slow down"
            else -> "Hot, phone is throttling"
        }

    private fun memInfo(c: Context): ActivityManager.MemoryInfo {
        val mi = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        return mi
    }
    fun freeRamMb(c: Context): Long = memInfo(c).availMem / 1048576
    fun totalRamMb(c: Context): Long = memInfo(c).totalMem / 1048576

    // Apps that are never stopped: system apps, your games, the home screen, keyboard and phone app.
    private val killableSystem = setOf(
        "com.android.chrome", "com.google.android.youtube", "com.google.android.apps.maps",
        "com.google.android.apps.photos", "com.google.android.apps.docs", "com.google.android.gm",
        "com.google.android.apps.youtube.music", "com.google.android.videos"
    )

    private fun protectedPkgs(c: Context): Set<String> {
        val s = HashSet<String>()
        s.add(c.packageName)
        s.addAll(Prefs.games(c))
        s.add("com.android.vending")
        s.add("com.google.android.play.games")
        try {
            c.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName?.let { s.add(it) }
        } catch (e: Exception) { }
        try {
            Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')?.let { s.add(it) }
        } catch (e: Exception) { }
        try {
            c.getSystemService(TelecomManager::class.java).defaultDialerPackage?.let { s.add(it) }
        } catch (e: Exception) { }
        return s
    }

    private fun canKill(pm: PackageManager, p: String): Boolean = try {
        val sys = (pm.getApplicationInfo(p, 0).flags and ApplicationInfo.FLAG_SYSTEM) != 0
        !sys || p in killableSystem
    } catch (e: Exception) { false }

    /** Stops background apps you installed (never your games or system apps). Returns how many apps were asked to stop. */
    fun cleanMemory(c: Context): Int {
        val am = c.getSystemService(ActivityManager::class.java)
        val pm = c.packageManager
        val keep = protectedPkgs(c)
        val list = pm
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct()
            .filter { it !in keep && canKill(pm, it) }
        list.forEach { try { am.killBackgroundProcesses(it) } catch (e: Exception) { } }
        return list.size
    }

    /** True when Android is allowed to keep this app alive in the background (battery optimization off). */
    fun ignoringBatteryOpt(c: Context): Boolean = try {
        c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    } catch (e: Exception) { false }

    fun canWrite(c: Context) = Settings.System.canWrite(c)

    /** Cool mode: lowers screen brightness (screen = big heat and battery source). */
    fun setCool(c: Context, on: Boolean) {
        val r = c.contentResolver
        if (on) {
            Prefs.putInt(c, "bri", Settings.System.getInt(r, Settings.System.SCREEN_BRIGHTNESS, 128))
            Prefs.putInt(c, "briMode", Settings.System.getInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, 0))
            Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, 90)
        } else {
            Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, Prefs.getInt(c, "bri", 128))
            Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Prefs.getInt(c, "briMode", 0))
        }
        Prefs.setCool(c, on)
    }

    /** Oppo, Realme and OnePlus (ColorOS) ignore apps that try to change the refresh rate. */
    fun canCapRefresh(): Boolean = Build.MANUFACTURER.lowercase() !in listOf("oppo", "realme", "oneplus")

    /** Caps the screen to 60 Hz so games render fewer frames (less heat). Returns new cap state. */
    fun setRefreshCap(c: Context, on: Boolean): Boolean = try {
        val r = c.contentResolver
        if (on) {
            Prefs.putInt(c, "pkBits", java.lang.Float.floatToIntBits(Settings.System.getFloat(r, "peak_refresh_rate", 0f)))
            Prefs.putInt(c, "mnBits", java.lang.Float.floatToIntBits(Settings.System.getFloat(r, "min_refresh_rate", 0f)))
            Settings.System.putFloat(r, "peak_refresh_rate", 60f)
            Settings.System.putFloat(r, "min_refresh_rate", 60f)
        } else {
            val pk = java.lang.Float.intBitsToFloat(Prefs.getInt(c, "pkBits", 0))
            val mn = java.lang.Float.intBitsToFloat(Prefs.getInt(c, "mnBits", 0))
            Settings.System.putFloat(r, "peak_refresh_rate", if (pk > 0f) pk else 240f)
            Settings.System.putFloat(r, "min_refresh_rate", mn)
        }
        Prefs.putInt(c, "capOn", if (on) 1 else 0)
        on
    } catch (e: Exception) { false }

    /**
     * Applies cooling automatically (brightness only, so games never restart) and remembers what it changed so it can be undone.
     * shift 0 = used by PLAY button, shift 2 = used by Heat Guard.
     */
    fun applyAutoCool(c: Context, shift: Int = 0): Boolean {
        if (!canWrite(c)) return false
        var f = Prefs.getInt(c, "auto", 0)
        if (!Prefs.cool(c)) {
            setCool(c, true)
            f = f or (1 shl shift)
        }
        Prefs.putInt(c, "auto", f)
        return true
    }

    fun restoreAutoCool(c: Context, shift: Int = 0) {
        val f = Prefs.getInt(c, "auto", 0)
        val mine = 3 shl shift
        if ((f and mine) == 0 || !canWrite(c)) return
        if ((f and (1 shl shift)) != 0) setCool(c, false)
        if ((f and (2 shl shift)) != 0) setRefreshCap(c, false)
        Prefs.putInt(c, "auto", f and mine.inv())
    }

    // ---- Game detection (used by call blocking). Checked only when a call rings: no polling, no battery use. ----
    fun hasUsageAccess(c: Context): Boolean = try {
        c.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    private fun ignoredPkg(p: String): Boolean =
        p.contains("incallui") || p.contains("dialer") || p.contains("telecom") ||
            p == "com.android.systemui" || p == "com.android.phone"

    /** The app currently on screen, ignoring the phone's own call screens. */
    fun foregroundPkg(c: Context): String? = try {
        val um = c.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val ev = um.queryEvents(now - 6 * 3_600_000L, now)
        val e = UsageEvents.Event()
        var cur: String? = null
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            val p = e.packageName
            if (ignoredPkg(p)) continue
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) cur = p
            else if ((e.eventType == UsageEvents.Event.ACTIVITY_PAUSED || e.eventType == UsageEvents.Event.ACTIVITY_STOPPED) && p == cur) cur = null
        }
        cur
    } catch (e: Exception) { null }

    fun sessionActive(c: Context): Boolean {
        val s = Prefs.getLong(c, "ss", 0L)
        return s != 0L && System.currentTimeMillis() - s < 28_800_000L
    }

    /** True only while one of YOUR games is open (or a 2-minute test is running). */
    fun isPlaying(c: Context): Boolean {
        if (System.currentTimeMillis() < Prefs.getLong(c, "testUntil", 0L)) return true
        val games = Prefs.games(c)
        if (games.isEmpty()) return false
        if (!hasUsageAccess(c)) return sessionActive(c)
        val fg = foregroundPkg(c)
        return fg != null && fg in games
    }

    // Play-time tracking: time between pressing PLAY and coming back to this app.
    fun startSession(c: Context, pkg: String) {
        Prefs.putStr(c, "sp", pkg)
        Prefs.putLong(c, "ss", System.currentTimeMillis())
    }
    fun endSession(c: Context) {
        val s = Prefs.getLong(c, "ss", 0L)
        if (s == 0L) return
        val pkg = Prefs.getStr(c, "sp", "")
        val d = System.currentTimeMillis() - s
        if (pkg.isNotEmpty() && d >= 10_000L && d <= 28_800_000L) {
            Prefs.putLong(c, "t_$pkg", Prefs.getLong(c, "t_$pkg", 0L) + d)
        }
        Prefs.putLong(c, "ss", 0L)
    }
    fun playtime(c: Context, pkg: String): Long = Prefs.getLong(c, "t_$pkg", 0L)
    fun fmt(ms: Long): String {
        val m = ms / 60000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }
}
