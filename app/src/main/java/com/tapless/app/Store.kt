package com.tapless.app

import android.content.Context

/** Settings ka chhota sa store. Key sirf is app ki private memory mein rehti hai. */
object Store {
    const val DEFAULT_MODEL = "gemini-3.8-flash"

    private fun p(c: Context) = c.getSharedPreferences("tapless", Context.MODE_PRIVATE)

    fun apiKey(c: Context): String = p(c).getString("key", "") ?: ""
    fun model(c: Context): String = p(c).getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
    fun lang(c: Context): String = p(c).getString("lang", "hi-IN") ?: "hi-IN"

    const val DEFAULT_WAKE = "tapless, tap less, hey tapless, टैपलेस, टैप लेस, टेपलेस, टैपलस, टैपलैस"
    fun wake(c: Context): String = p(c).getString("wake", DEFAULT_WAKE) ?: DEFAULT_WAKE

    fun save(c: Context, key: String, model: String, wake: String) {
        val m = model.trim().ifEmpty { DEFAULT_MODEL }
        val w = wake.trim().ifEmpty { DEFAULT_WAKE }
        p(c).edit().putString("key", key.trim()).putString("model", m).putString("wake", w).apply()
    }

    fun asked(c: Context): Boolean = p(c).getBoolean("askedPerms", false)
    fun setAsked(c: Context) { p(c).edit().putBoolean("askedPerms", true).apply() }

    fun theme(c: Context): Int = p(c).getInt("theme", 0)   // 0 system, 1 light, 2 dark
    fun setTheme(c: Context, t: Int) { p(c).edit().putInt("theme", t).apply() }
    fun saveModel(c: Context, m: String) { p(c).edit().putString("model", m).apply() }

    fun saveLang(c: Context, lang: String) {
        p(c).edit().putString("lang", lang).apply()
    }
}
