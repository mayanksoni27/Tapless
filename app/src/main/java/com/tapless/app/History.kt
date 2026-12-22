package com.tapless.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kaun sa kaam kab bola gaya, ye phone ki private memory mein save hota hai (max 200). */
object History {
    private const val FILE = "history.json"
    private const val MAX = 200

    private fun load(c: Context): JSONArray = try {
        JSONArray(File(c.filesDir, FILE).readText())
    } catch (e: Exception) {
        JSONArray()
    }

    @Synchronized
    fun add(c: Context, cmd: String, result: String, time: Long) {
        val arr = load(c)
        arr.put(JSONObject().put("t", time).put("cmd", cmd).put("res", result))
        val out = JSONArray()
        for (i in maxOf(0, arr.length() - MAX) until arr.length()) out.put(arr.get(i))
        try {
            File(c.filesDir, FILE).writeText(out.toString())
        } catch (e: Exception) {
        }
    }

    @Synchronized
    fun text(c: Context): String {
        val arr = load(c)
        if (arr.length() == 0) return "Abhi koi history nahi hai."
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        val sb = StringBuilder()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.getJSONObject(i)
            sb.append(fmt.format(Date(o.optLong("t")))).append('\n')
            sb.append("🗣 ").append(o.optString("cmd")).append('\n')
            sb.append("→ ").append(o.optString("res")).append("\n\n")
        }
        return sb.toString().trim()
    }

    @Synchronized
    fun clear(c: Context) {
        try {
            File(c.filesDir, FILE).delete()
        } catch (e: Exception) {
        }
    }
}
