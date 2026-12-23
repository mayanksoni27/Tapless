package com.tapless.app

import android.accessibilityservice.AccessibilityService

/**
 * Seedhe commands jo AI ke bina chalte hain (free, tez, internet ki zaroorat nahi).
 * Handle ho gaya to true, warna false (phir AI ke paas jata hai).
 */
object Local {
    private fun has(t: String, vararg w: String) = w.any { t.contains(it) }

    private val openVerbs = setOf("kholo", "khol", "open", "chalao", "launch", "start", "chalu", "खोलो", "खोल", "चलाओ", "चालू")
    private val fillers = setOf(
        "kholo", "khol", "do", "chalao", "chalu", "karo", "kar", "open", "launch", "start", "please", "plz",
        "app", "एप", "ऐप", "जी", "ko", "को", "mujhe", "मुझे", "ek", "जरा", "zara", "ka", "की", "ki",
        "खोलो", "खोल", "दो", "चलाओ", "चालू", "करो", "कर", "the"
    )
    private val nameFillers = setOf("karo", "lagao", "kijiye", "kar", "do", "करो", "लगाओ", "कीजिए", "कर", "दो", "mujhe", "मुझे", "please")

    fun tryHandle(raw: String, a: Actions, ov: Overlay): Boolean {
        val t = raw.lowercase().replace(Regex("[.,!?।]"), " ").replace(Regex("\\s+"), " ").trim()
        if (t.isEmpty()) return true
        val words = t.split(" ")

        fun say(r: String) = Bus.answer(r.replaceFirstChar { it.uppercase() })

        // Torch
        if (has(t, "torch", "tourch", "flashlight", "flash light", "टॉर्च", "टार्च", "टोर्च", "फ्लैशलाइट")) {
            val off = has(t, "off", "band", "बंद", "बन्द", "bujha", "बुझा", "ऑफ")
            say(a.torch(!off))
            return true
        }

        // Volume
        if (has(t, "volume", "वॉल्यूम", "आवाज", "awaz")) {
            val down = has(t, "kam", "कम", "down", "low", "घटा", "ghata", "धीमी")
            val up = has(t, "badha", "बढ़ा", "बढा", "up", "zyada", "ज्यादा", "तेज", "tez", "high")
            if (down != up) {
                say(a.volume(up, 3))
                return true
            }
        }

        // Brightness
        if (has(t, "brightness", "ब्राइटनेस", "roshni", "रोशनी")) {
            val dn = has(t, "kam", "कम", "down", "low", "घटा", "ghata")
            val up = has(t, "badha", "बढ़ा", "बढा", "up", "zyada", "ज्यादा", "high")
            if (dn != up) { say(a.brightnessStep(up)); return true }
        }

        // System buttons
        if (has(t, "screenshot", "स्क्रीनशॉट", "स्क्रीन शॉट")) {
            a.leaveSelf(); say(a.screenshot()); return true
        }
        if (has(t, "notification", "नोटिफिकेशन", "नोटिफ़िकेशन")) {
            say(a.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "notifications")); return true
        }
        if (has(t, "recent", "रीसेंट")) {
            say(a.global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")); return true
        }
        if (words.size <= 3 && has(t, "back", "peeche", "pichhe", "पीछे", "वापस")) {
            a.leaveSelf(); say(a.global(AccessibilityService.GLOBAL_ACTION_BACK, "back")); return true
        }
        if (words.size <= 3 && has(t, "home", "होम")) {
            say(a.global(AccessibilityService.GLOBAL_ACTION_HOME, "home")); return true
        }

        // Swipe / scroll
        val dirDown = has(t, "down", "neeche", "niche", "नीचे")
        val dirUp = has(t, "up", "upar", "ऊपर")
        if (has(t, "swipe", "स्वाइप")) {
            val d = when {
                dirUp && !dirDown -> "up"
                dirDown && !dirUp -> "down"
                has(t, "left", "बाएं", "baye", "baen") -> "left"
                has(t, "right", "दाएं", "daye", "daen") -> "right"
                else -> null
            }
            if (d != null) { a.leaveSelf(); say(a.swipe(d)); return true }
        }
        if (has(t, "scroll", "स्क्रॉल")) {
            if (dirDown != dirUp) { a.leaveSelf(); say(a.scroll(if (dirDown) "down" else "up")); return true }
        }

        // Call
        val needsAi = has(t, "bolo", "bol do", "message", "msg", "whatsapp", "बोलो", "मैसेज", "व्हाट्सएप")
        if (!needsAi) {
            val m1 = Regex("^(.+?)\\s+(ko|को)\\s+(call|कॉल|phone|फोन|फ़ोन|dial).*$").find(t)
            val m2 = Regex("^(call|कॉल|phone|फोन|फ़ोन)\\s+(.+)$").find(t)
            val rawName = m1?.groupValues?.get(1) ?: m2?.groupValues?.get(2)
            if (rawName != null) {
                val name = rawName.split(" ").filter { it !in nameFillers }.joinToString(" ").trim()
                if (name.isNotEmpty()) {
                    say(a.call(name, ov))
                    return true
                }
            }
        }

        // App kholna
        if (words.any { it in openVerbs }) {
            val cand = words.filter { it !in fillers }.joinToString(" ").trim()
            if (cand.isNotEmpty() && cand.split(" ").size <= 3) {
                val app = a.findApp(cand)
                if (app != null) {
                    say(a.launchPackage(app))
                    return true
                }
            }
        }
        return false
    }
}
