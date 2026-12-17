package com.winter.overlay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class DecorItem(
    val id: String,
    val emoji: String,
    val label: String,
    var x: Float,
    var y: Float,
    var sizeSp: Float = 38f
)

object OverlayState {
    var snowEnabled = true
    var rainEnabled = false
    var sleetEnabled = false
    var toysEnabled = false

    var snowIntensity = 60
    var snowAccumulate = true
    var snowFreeze = false

    var rainIntensity = 55
    var rainFreeze = false

    var sleetIntensity = 60
    var sleetFreeze = false

    var editMode = false
    val decorations = mutableListOf<DecorItem>()

    private const val PREF = "winter_overlay_prefs"

    fun load(context: Context) {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        snowEnabled = sp.getBoolean("snowEnabled", true)
        rainEnabled = sp.getBoolean("rainEnabled", false)
        sleetEnabled = sp.getBoolean("sleetEnabled", false)
        toysEnabled = sp.getBoolean("toysEnabled", false)
        snowIntensity = sp.getInt("snowIntensity", 60)
        snowAccumulate = sp.getBoolean("snowAccumulate", true)
        snowFreeze = sp.getBoolean("snowFreeze", false)
        rainIntensity = sp.getInt("rainIntensity", 55)
        rainFreeze = sp.getBoolean("rainFreeze", false)
        sleetIntensity = sp.getInt("sleetIntensity", 60)
        sleetFreeze = sp.getBoolean("sleetFreeze", false)

        decorations.clear()
        val raw = sp.getString("decorations", null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    decorations.add(
                        DecorItem(
                            id = o.getString("id"),
                            emoji = o.getString("emoji"),
                            label = o.optString("label", ""),
                            x = o.getDouble("x").toFloat(),
                            y = o.getDouble("y").toFloat(),
                            sizeSp = o.optDouble("sizeSp", 38.0).toFloat()
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun save(context: Context) {
        val arr = JSONArray()
        for (d in decorations) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("emoji", d.emoji)
            o.put("label", d.label)
            o.put("x", d.x.toDouble())
            o.put("y", d.y.toDouble())
            o.put("sizeSp", d.sizeSp.toDouble())
            arr.put(o)
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("snowEnabled", snowEnabled)
            .putBoolean("rainEnabled", rainEnabled)
            .putBoolean("sleetEnabled", sleetEnabled)
            .putBoolean("toysEnabled", toysEnabled)
            .putInt("snowIntensity", snowIntensity)
            .putBoolean("snowAccumulate", snowAccumulate)
            .putBoolean("snowFreeze", snowFreeze)
            .putInt("rainIntensity", rainIntensity)
            .putBoolean("rainFreeze", rainFreeze)
            .putInt("sleetIntensity", sleetIntensity)
            .putBoolean("sleetFreeze", sleetFreeze)
            .putString("decorations", arr.toString())
            .apply()
    }
}
