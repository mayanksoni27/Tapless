package com.tapless.app

import android.accessibilityservice.AccessibilityService
import org.json.JSONObject
import java.io.IOException

/** Kaam ko steps mein todta hai: screen dekho -> AI se pucho -> ek action karo -> dohrao. */
class Agent(private val svc: TaplessService, private val a: Actions, private val ov: Overlay) {
    private val history = ArrayList<String>()
    private var modelFixed = false
    private var curModel = ""

    companion object {
        const val MAX_STEPS = 20

        val SYSTEM = """
You are Tapless, a voice assistant that can chat AND control an Android phone through accessibility actions. The user speaks Hindi, English or Hinglish. Reply in the user's language (usually Hinglish).
Reply with ONE JSON object only (no markdown): {"say":"short Hinglish note for the user","action":"<name>", ...params}

Actions:
answer {"text":"..."}   (reply to a question or chat; plain text, concise and friendly, no markdown; ends the task)
open_app {"name":"app name in English"}
tap {"id":N}   long_press {"id":N}
type {"text":"...","id":N}   (id optional; sets the text of an input field. Tap the field first if needed)
enter {}   (press keyboard enter / search / send)
swipe {"direction":"up|down|left|right"}   (finger direction)
scroll {"direction":"up|down"}   (content direction: down = reveal content further down)
zoom_in {}  zoom_out {}
back {}  home {}  recents {}  notifications {}  quick_settings {}  screenshot {}
wait {"seconds":1-5}
web_search {"query":"..."}   open_url {"url":"https://..."}
call {"who":"contact name or phone number"}
alarm {"hour":0-23,"minute":0-59,"label":"..."}   timer {"seconds":N}
torch {"on":true|false}   volume {"direction":"up|down","steps":1-5}   brightness {"percent":0-100}
open_settings {"page":"wifi|bluetooth|display|sound|battery|location|apps|storage|accessibility|nfc|date|language|airplane|main"}
confirm {"question":"short yes/no question in Hinglish"}
done {"message":"short Hinglish result, or why it is not possible"}

Rules:
- If the user only asks a question or wants to chat, use answer right away. Do not touch the phone.
- Use element ids only from the CURRENT screen list. After every action you receive the new screen.
- For Wi-Fi, Bluetooth, airplane mode, hotspot, DND toggles: use quick_settings, then tap the matching tile.
- Prefer direct actions (open_app, alarm, timer, call, web_search, open_settings) over navigating through menus.
- Before sending a message or post, paying, deleting, or any irreversible step, use confirm first.
- Never type passwords, OTPs, card numbers or UPI PINs. If one is needed, use done and ask the user to do that step.
- If an action fails twice or you are stuck, use done and explain briefly.
- When the task is complete, use done.
""".trimIndent()
    }

    fun run(command: String) {
        val chatCtx = Bus.recentChat(6)
        Bus.user(command)

        if (Local.tryHandle(command, a, ov)) return

        val key = Store.apiKey(svc)
        if (key.isBlank()) {
            Bus.notice("⚠️ Is kaam ke liye Gemini key chahiye. Menu (⋮) → Settings mein key daalo. Torch, volume, call, app kholna jaise seedhe kaam bina key ke chalte hain.")
            return
        }
        curModel = Store.model(svc)
        val apps = a.launcherApps().joinToString(", ") { it.first }
        var lastSig = ""
        var repeats = 0

        for (step in 1..MAX_STEPS) {
            if (svc.cancelled) return
            val raw = Screen.capture(svc.rootInActiveWindow)
            val ownApp = raw != null && raw.pkg == svc.packageName
            val snap = if (ownApp) null else raw
            if (snap != null && (snap.sensitive || Screen.isBlocked(snap.pkg))) {
                Bus.notice("🔒 Ye screen private lagti hai (bank/UPI/password), isliye main yahan ruk gaya. Ye step aap khud karo.")
                return
            }
            Bus.thinking()

            val reply = try {
                askAI(key, buildPrompt(command, apps, snap, ownApp, chatCtx))
            } catch (e: Gemini.GeminiError) {
                Bus.notice("❌ ${e.message}")
                return
            } catch (e: IOException) {
                Bus.notice("❌ Internet ya server ki dikkat: ${e.message}")
                return
            }
            if (svc.cancelled) return

            val obj = parse(reply)
            if (obj == null) {
                Bus.notice("❌ AI ka jawab samajh nahi aaya. Dobara try karo.")
                return
            }
            val act = obj.optString("action")
            val say = obj.optString("say")
            if (act == "done" || act == "answer") {
                val msg = obj.optString("text").ifBlank { obj.optString("message") }.ifBlank { say }
                Bus.answer(msg.ifBlank { "Ho gaya." })
                return
            }
            if (say.isNotBlank()) Bus.step(say)

            val sig = obj.toString()
            if (sig == lastSig) repeats++ else { repeats = 0; lastSig = sig }
            if (repeats >= 2) {
                Bus.notice("🔁 Ek hi action baar baar ho raha hai, ruk gaya.")
                return
            }

            val result = try {
                execute(act, obj, snap)
            } catch (e: InterruptedException) {
                throw e
            } catch (e: Exception) {
                "error: ${e.message}"
            }
            if (result == "__stop__") {
                Bus.notice("Aapne mana kiya, ruk gaya.")
                return
            }
            history.add("$step. $sig -> $result")
            if (history.size > 8) history.removeAt(0)
            Bus.step(result)
            Thread.sleep(if (act == "wait") 100L else 1200L)
        }
        Bus.notice("⏱ Bahut steps ho gaye, ruk gaya.")
    }

    private fun askAI(key: String, prompt: String): String {
        try {
            return Gemini.ask(key, curModel, SYSTEM, prompt)
        } catch (e: Gemini.GeminiError) {
            if (e.code == 404 && !modelFixed) {
                modelFixed = true
                val m = Gemini.findWorkingModel(key)
                Store.saveModel(svc, m)
                curModel = m
                Bus.step("Model badalkar $m kiya")
                return Gemini.ask(key, curModel, SYSTEM, prompt)
            }
            throw e
        }
    }

    private fun buildPrompt(command: String, apps: String, snap: Screen.Snap?, ownApp: Boolean, chatCtx: String): String {
        val sb = StringBuilder()
        if (chatCtx.isNotBlank()) sb.append("Earlier in this chat:\n").append(chatCtx).append("\n\n")
        sb.append("Task: ").append(command).append("\n")
        sb.append("Installed apps: ").append(apps).append("\n")
        if (history.isNotEmpty()) {
            sb.append("Previous steps:\n")
            history.forEach { sb.append(it).append("\n") }
        }
        if (snap == null) {
            if (ownApp) {
                sb.append("Current screen: the Tapless chat itself is open and no other app is in front.\n")
            } else {
                sb.append("Current screen: (could not be read; try wait, back or home)\n")
            }
        } else {
            sb.append("Current screen (app package: ").append(snap.pkg).append("):\n").append(snap.text)
        }
        sb.append("\nGive the next single JSON action.")
        return sb.toString()
    }

    private fun parse(t: String): JSONObject? {
        val s = t.indexOf('{')
        val e = t.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        return try {
            JSONObject(t.substring(s, e + 1))
        } catch (x: Exception) {
            null
        }
    }

    private fun execute(act: String, o: JSONObject, snap: Screen.Snap?): String = when (act) {
        "open_app" -> a.openApp(o.optString("name"))
        "tap" -> a.tapNode(snap, o.optInt("id", -1), false)
        "long_press" -> a.tapNode(snap, o.optInt("id", -1), true)
        "type" -> a.typeText(snap, o.optInt("id", -1), o.optString("text"))
        "enter" -> a.pressEnter()
        "swipe" -> { a.leaveSelf(); a.swipe(o.optString("direction")) }
        "scroll" -> { a.leaveSelf(); a.scroll(o.optString("direction")) }
        "zoom_in" -> { a.leaveSelf(); a.pinch(true) }
        "zoom_out" -> { a.leaveSelf(); a.pinch(false) }
        "back" -> { a.leaveSelf(); a.global(AccessibilityService.GLOBAL_ACTION_BACK, "back") }
        "home" -> a.global(AccessibilityService.GLOBAL_ACTION_HOME, "home")
        "recents" -> a.global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")
        "notifications" -> a.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "notifications")
        "quick_settings" -> a.global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "quick settings")
        "screenshot" -> { a.leaveSelf(); a.screenshot() }
        "wait" -> {
            Thread.sleep(o.optInt("seconds", 1).coerceIn(1, 5) * 1000L)
            "wait poora hua"
        }
        "web_search" -> a.webSearch(o.optString("query"))
        "open_url" -> a.openUrl(o.optString("url"))
        "call" -> a.call(o.optString("who"), ov)
        "alarm" -> a.alarm(o.optInt("hour", -1), o.optInt("minute", 0), o.optString("label"))
        "timer" -> a.timer(o.optInt("seconds", 0))
        "torch" -> a.torch(o.optBoolean("on", true))
        "volume" -> a.volume(o.optString("direction") == "up", o.optInt("steps", 2))
        "brightness" -> a.brightness(o.optInt("percent", 50))
        "open_settings" -> a.openSettings(o.optString("page"))
        "confirm" -> if (ov.confirm(o.optString("question", "Karun?"))) "user ne haan kaha" else "__stop__"
        else -> "unknown action '$act'"
    }
}
