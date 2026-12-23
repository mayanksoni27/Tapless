package com.tapless.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Phone par kiye ja sakne wale saare kaam. Har function ek chhota result text lautata hai. */
class Actions(private val svc: TaplessService) {

    // ---------- Apps ----------

    private val alias = mapOf(
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "यूट्यूब" to "youtube", "यू ट्यूब" to "youtube", "कैमरा" to "camera", "क्रोम" to "chrome",
        "गूगल" to "google", "इंस्टाग्राम" to "instagram", "फेसबुक" to "facebook", "सेटिंग्स" to "settings",
        "सेटिंग" to "settings", "गैलरी" to "gallery", "मैप्स" to "maps", "जीमेल" to "gmail",
        "टेलीग्राम" to "telegram", "स्नैपचैट" to "snapchat", "कैलकुलेटर" to "calculator",
        "फोनपे" to "phonepe", "फोन पे" to "phonepe", "पेटीएम" to "paytm", "नेटफ्लिक्स" to "netflix",
        "स्पॉटिफाई" to "spotify", "हॉटस्टार" to "hotstar", "संदेश" to "messages", "घड़ी" to "clock"
    )

    fun launcherApps(): List<Pair<String, String>> {
        val pm = svc.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }

    /** (label, package) lautata hai, ya null. */
    fun findApp(raw: String): Pair<String, String>? {
        var n = raw.lowercase().trim()
        for ((k, v) in alias) n = n.replace(k, v)
        n = n.trim()
        if (n.isEmpty()) return null
        val ns = n.replace(" ", "")
        val apps = launcherApps()
        apps.firstOrNull { it.first.lowercase() == n || it.first.lowercase().replace(" ", "") == ns }?.let { return it }
        apps.firstOrNull { it.first.lowercase().startsWith(n) }?.let { return it }
        apps.firstOrNull { it.first.lowercase().contains(n) }?.let { return it }
        if (n.split(" ").size <= 2) {
            apps.firstOrNull { it.first.length >= 3 && n.contains(it.first.lowercase()) }?.let { return it }
        }
        return null
    }

    private fun launch(i: Intent): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        svc.startActivity(i)
        true
    } catch (e: Exception) {
        false
    }

    fun launchPackage(app: Pair<String, String>): String {
        val i = svc.packageManager.getLaunchIntentForPackage(app.second)
            ?: return "${app.first} ka launch intent nahi mila"
        if (!launch(i)) return "${app.first} nahi khul paya"
        Thread.sleep(1500)
        val cur = svc.rootInActiveWindow?.packageName?.toString()
        return if (cur == app.second) {
            "${app.first} khul gaya"
        } else {
            "${app.first} kholne ki koshish ki, par screen par dikha nahi. Agar baar baar aisa ho to phone ki settings mein Tapless ko 'display over other apps' / 'background pop-up' allow karo."
        }
    }

    fun openApp(name: String): String {
        val app = findApp(name) ?: return "app '$name' nahi mila"
        return launchPackage(app)
    }

    /** Agar Tapless ka apna chat screen par hai, to use peeche bhejo taaki neeche wale app par kaam ho. */
    fun leaveSelf() {
        if (svc.rootInActiveWindow?.packageName?.toString() == svc.packageName) {
            UiHook.activity?.let { act -> act.runOnUiThread { act.moveTaskToBack(true) } }
            Thread.sleep(800)
        }
    }

    // ---------- Gestures ----------

    private fun dispatch(g: GestureDescription): Boolean {
        val latch = CountDownLatch(1)
        val ok = AtomicBoolean(false)
        val cb = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                ok.set(true)
                latch.countDown()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                latch.countDown()
            }
        }
        if (!svc.dispatchGesture(g, cb, null)) return false
        latch.await(5, TimeUnit.SECONDS)
        return ok.get()
    }

    private fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, dur: Long): GestureDescription.StrokeDescription {
        val p = Path()
        p.moveTo(x1, y1)
        if (x1 != x2 || y1 != y2) p.lineTo(x2, y2)
        return GestureDescription.StrokeDescription(p, 0, dur)
    }

    private fun tapAt(x: Float, y: Float, dur: Long): Boolean =
        dispatch(GestureDescription.Builder().addStroke(stroke(x, y, x, y, dur)).build())

    fun tapNode(snap: Screen.Snap?, id: Int, longPress: Boolean): String {
        val node = snap?.nodes?.get(id) ?: return "id $id screen par nahi mila"
        if (!longPress) {
            var n: AccessibilityNodeInfo? = node
            var d = 0
            while (n != null && d < 6) {
                if (n.isClickable && n.isEnabled && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return "tap hua [$id]"
                }
                n = n.parent
                d++
            }
        }
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.isEmpty) return "element ki jagah nahi mili"
        val ok = tapAt(r.exactCenterX(), r.exactCenterY(), if (longPress) 900 else 60)
        return if (ok) (if (longPress) "long press hua" else "tap hua (gesture)") else "gesture fail ho gaya"
    }

    fun swipe(dir: String): String {
        val m = svc.resources.displayMetrics
        val w = m.widthPixels.toFloat()
        val h = m.heightPixels.toFloat()
        val s = when (dir.lowercase()) {
            "up" -> stroke(w / 2, h * 0.72f, w / 2, h * 0.28f, 350)
            "down" -> stroke(w / 2, h * 0.28f, w / 2, h * 0.72f, 350)
            "left" -> stroke(w * 0.8f, h / 2, w * 0.2f, h / 2, 300)
            "right" -> stroke(w * 0.2f, h / 2, w * 0.8f, h / 2, 300)
            else -> return "direction samajh nahi aayi: $dir"
        }
        return if (dispatch(GestureDescription.Builder().addStroke(s).build())) "swipe $dir hua" else "swipe fail ho gaya"
    }

    /** direction = content ki disha. scroll down = neeche ka content dekhna = ungli upar. */
    fun scroll(dir: String): String = swipe(if (dir.lowercase() == "down") "up" else "down")

    fun pinch(zoomIn: Boolean): String {
        val m = svc.resources.displayMetrics
        val cx = m.widthPixels / 2f
        val cy = m.heightPixels / 2f
        val near = 40f
        val far = m.widthPixels * 0.3f
        val a = if (zoomIn) stroke(cx - near, cy, cx - far, cy, 400) else stroke(cx - far, cy, cx - near, cy, 400)
        val b = if (zoomIn) stroke(cx + near, cy, cx + far, cy, 400) else stroke(cx + far, cy, cx + near, cy, 400)
        val ok = dispatch(GestureDescription.Builder().addStroke(a).addStroke(b).build())
        return if (ok) (if (zoomIn) "zoom in hua" else "zoom out hua") else "zoom fail ho gaya"
    }

    // ---------- System buttons ----------

    fun global(code: Int, name: String): String {
        return if (svc.performGlobalAction(code)) "$name ho gaya" else "$name nahi ho paya"
    }

    fun screenshot(): String {
        if (Build.VERSION.SDK_INT < 28) return "screenshot is Android version par support nahi"
        return global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "screenshot")
    }

    // ---------- Text ----------

    fun typeText(snap: Screen.Snap?, id: Int, text: String): String {
        var node: AccessibilityNodeInfo? = snap?.nodes?.get(id)
        if (node == null || !node.isEditable) {
            node = svc.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        }
        if (node == null) return "koi text box focus mein nahi; pehle text box par tap karo"
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) "likh diya" else "likh nahi paya"
    }

    fun pressEnter(): String {
        if (Build.VERSION.SDK_INT < 30) return "enter is Android version par nahi hota; keyboard ka search/send button tap karo"
        val n = svc.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return "koi text box focus mein nahi"
        return if (n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) "enter dabaya" else "enter kaam nahi kiya"
    }

    // ---------- Phone ke kaam ----------

    fun webSearch(q: String): String {
        if (q.isBlank()) return "search ka text khali hai"
        return if (launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))) "search khol diya" else "browser nahi khula"
    }

    fun openUrl(url: String): String {
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return "sirf http/https link khol sakta hoon"
        return if (launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) "link khol diya" else "link nahi khula"
    }

    private fun lookupContact(name: String): Pair<String, String>? {
        if (svc.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        return try {
            val cur = svc.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%$name%"),
                null
            )
            cur.use {
                if (it != null && it.moveToFirst()) it.getString(0) to it.getString(1) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun call(who: String, ov: Overlay): String {
        val digits = who.filter { it.isDigit() || it == '+' }
        val name: String
        val number: String
        if (digits.length >= 6 && who.none { it.isLetter() }) {
            name = digits
            number = digits
        } else {
            if (svc.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return askPermissionsInApp("Naam se call karne ke liye Contacts ki permission chahiye.")
            }
            val r = lookupContact(who.trim())
                ?: return "contact '$who' nahi mila (naam Hindi/English mein alag ho sakta hai, ya contacts ki permission band hai)"
            name = r.first
            number = r.second
        }
        if (!ov.confirm("$name ($number) ko call karun?")) return "aapne call nahi lagane diya"
        val granted = svc.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val i = Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        return if (launch(i)) "call laga diya: $name" else "call shuru nahi hua"
    }

    fun alarm(hour: Int, minute: Int, label: String): String {
        if (hour !in 0..23 || minute !in 0..59) return "alarm ka time galat hai"
        val i = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return if (launch(i)) "alarm laga diya %02d:%02d".format(hour, minute) else "alarm app nahi mila"
    }

    fun timer(seconds: Int): String {
        if (seconds <= 0) return "timer ka time galat hai"
        val i = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return if (launch(i)) "timer laga diya: $seconds second" else "timer app nahi mila"
    }

    fun torch(on: Boolean): String {
        return try {
            val cm = svc.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "is phone mein flash nahi mila"
            cm.setTorchMode(id, on)
            if (on) "torch on" else "torch off"
        } catch (e: Exception) {
            "torch error: ${e.message}"
        }
    }

    fun volume(up: Boolean, steps: Int): String {
        val am = svc.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        repeat(steps.coerceIn(1, 10)) {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
        }
        return if (up) "volume badhaya" else "volume kam kiya"
    }

    fun brightness(percent: Int): String {
        if (!Settings.System.canWrite(svc)) {
            launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${svc.packageName}")))
            return "Brightness badalne ke liye 'Modify system settings' allow karo (settings khol di hain), phir dobara bolo."
        }
        val v = percent.coerceIn(0, 100) * 255 / 100
        Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v)
        return "brightness ${percent.coerceIn(0, 100)}% kiya"
    }

    fun brightnessStep(up: Boolean): String {
        val cur = try {
            Settings.System.getInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        } catch (e: Exception) {
            128
        }
        val pct = cur * 100 / 255
        return brightness(if (up) pct + 25 else pct - 25)
    }

    /** Service permission maang nahi sakti, isliye Tapless khol deta hai jahan popup aata hai. */
    fun askPermissionsInApp(why: String): String {
        Bus.notice("🔑 $why Tapless khol raha hoon, wahan Allow dabao.")
        launch(Intent(svc, MainActivity::class.java).putExtra("askPerms", true))
        return "permission chahiye"
    }

    fun openSettings(page: String): String {
        val action = when (page.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "nfc" -> Settings.ACTION_NFC_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "language" -> Settings.ACTION_LOCALE_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return if (launch(Intent(action))) "settings ($page) khol di" else "settings nahi khuli"
    }
}
