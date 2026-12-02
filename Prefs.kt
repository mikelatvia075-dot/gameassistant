package com.mike.gameassistant

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("ga", Context.MODE_PRIVATE)
    fun blockCalls(c: Context) = sp(c).getBoolean("block", false)
    fun setBlockCalls(c: Context, v: Boolean) = sp(c).edit().putBoolean("block", v).apply()
    fun games(c: Context): Set<String> = sp(c).getStringSet("games", emptySet()) ?: emptySet()
    fun setGames(c: Context, g: Set<String>) = sp(c).edit().putStringSet("games", g).apply()
    fun cool(c: Context) = sp(c).getBoolean("cool", false)
    fun setCool(c: Context, v: Boolean) = sp(c).edit().putBoolean("cool", v).apply()
    fun getInt(c: Context, k: String, d: Int) = sp(c).getInt(k, d)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun getLong(c: Context, k: String, d: Long) = sp(c).getLong(k, d)
    fun putLong(c: Context, k: String, v: Long) = sp(c).edit().putLong(k, v).apply()
    fun getStr(c: Context, k: String, d: String) = sp(c).getString(k, d) ?: d
    fun putStr(c: Context, k: String, v: String) = sp(c).edit().putString(k, v).apply()
}
