package com.tapless.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.InputType
import android.text.Spannable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private var night = false
    private var cBg = 0
    private var cSurface = 0
    private var cUser = 0
    private var cText = 0
    private var cSub = 0
    private var cAccent = 0
    private var cOnAccent = 0
    private var cDanger = 0

    private lateinit var empty: View
    private lateinit var chatScroll: ScrollView
    private lateinit var chatBox: LinearLayout
    private lateinit var setupCard: LinearLayout
    private var setupDismissed = false
    private lateinit var wakePill: TextView
    private lateinit var input: EditText
    private lateinit var actionBtn: ImageButton
    private lateinit var listenCard: LinearLayout
    private lateinit var listenText: TextView
    private lateinit var listenSpark: SparkleView

    private var thinkingRow: View? = null
    private var recognizer: SpeechRecognizer? = null
    private var resumeWake = false
    private val ui = Handler(Looper.getMainLooper())

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // ---------- helpers ----------

    private fun rounded(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun ripple(bg: Drawable): Drawable {
        val c = if (night) 0x33FFFFFF else 0x22000000
        return RippleDrawable(ColorStateList.valueOf(c), bg, null)
    }

    private fun lp(w: Int, h: Int, top: Int = 0, left: Int = 0, right: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom))
        return p
    }

    private fun iconBtn(res: Int, tint: Int, sizeDp: Int): ImageButton {
        val b = ImageButton(this)
        b.setImageResource(res)
        b.setColorFilter(tint)
        b.background = ripple(rounded(Color.TRANSPARENT, sizeDp / 2))
        b.scaleType = android.widget.ImageView.ScaleType.CENTER
        return b
    }

    private fun dialogTheme() =
        if (night) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    // ---------- build UI ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sysNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        night = when (Store.theme(this)) {
            1 -> false
            2 -> true
            else -> sysNight
        }
        if (night) {
            cBg = 0xFF131314.toInt(); cSurface = 0xFF1E1F20.toInt(); cUser = 0xFF303134.toInt()
            cText = 0xFFE3E3E3.toInt(); cSub = 0xFF9AA0A6.toInt(); cAccent = 0xFF8AB4F8.toInt()
            cOnAccent = 0xFF062E6F.toInt(); cDanger = 0xFFF28B82.toInt()
        } else {
            cBg = 0xFFFFFFFF.toInt(); cSurface = 0xFFF0F4F9.toInt(); cUser = 0xFFE9EEF6.toInt()
            cText = 0xFF1F1F1F.toInt(); cSub = 0xFF5F6368.toInt(); cAccent = 0xFF0B57D0.toInt()
            cOnAccent = 0xFFFFFFFF.toInt(); cDanger = 0xFFB3261E.toInt()
        }
        window.statusBarColor = cBg
        window.navigationBarColor = cBg
        window.decorView.systemUiVisibility = if (night) 0 else
            (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(cBg)

        root.addView(buildTopBar(), lp(MATCH, WRAP))

        setupCard = LinearLayout(this)
        setupCard.orientation = LinearLayout.VERTICAL
        setupCard.background = rounded(cSurface, 20)
        setupCard.setPadding(dp(16), dp(14), dp(16), dp(10))
        setupCard.visibility = View.GONE
        root.addView(setupCard, lp(MATCH, WRAP, top = 4, left = 12, right = 12, bottom = 4))

        val content = FrameLayout(this)
        empty = buildEmpty()
        chatBox = LinearLayout(this)
        chatBox.orientation = LinearLayout.VERTICAL
        chatBox.setPadding(dp(16), dp(8), dp(16), dp(16))
        chatScroll = ScrollView(this)
        chatScroll.addView(chatBox)
        chatScroll.visibility = View.GONE
        content.addView(empty, FrameLayout.LayoutParams(MATCH, MATCH))
        content.addView(chatScroll, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        listenCard = LinearLayout(this)
        listenCard.orientation = LinearLayout.HORIZONTAL
        listenCard.gravity = Gravity.CENTER_VERTICAL
        listenCard.background = rounded(cSurface, 24)
        listenCard.setPadding(dp(16), dp(14), dp(8), dp(14))
        listenCard.visibility = View.GONE
        listenSpark = SparkleView(this)
        listenCard.addView(listenSpark, lp(dp(28), dp(28)))
        listenText = TextView(this)
        listenText.textSize = 16f
        listenText.setTextColor(cText)
        listenText.text = "Sun raha hoon…"
        listenCard.addView(listenText, LinearLayout.LayoutParams(0, WRAP, 1f).also { it.leftMargin = dp(14) })
        val closeBtn = iconBtn(R.drawable.ic_close, cSub, 40)
        closeBtn.setOnClickListener { finishListening() }
        listenCard.addView(closeBtn, lp(dp(40), dp(40)))
        root.addView(listenCard, lp(MATCH, WRAP, top = 4, left = 12, right = 12))

        root.addView(buildInputBar(), lp(MATCH, WRAP, top = 8, left = 12, right = 12, bottom = 12))

        setContentView(root)
        askPermissions()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("askPerms", false)) askPermissions()
    }

    private fun buildTopBar(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(16), dp(8), dp(8), dp(8))

        bar.addView(SparkleView(this), lp(dp(24), dp(24)))
        val title = TextView(this)
        title.text = "Tapless"
        title.textSize = 20f
        title.setTextColor(cText)
        title.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        bar.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f).also { it.leftMargin = dp(10) })

        wakePill = TextView(this)
        wakePill.textSize = 13f
        wakePill.background = ripple(rounded(cSurface, 18))
        wakePill.setPadding(dp(14), dp(8), dp(14), dp(8))
        wakePill.setOnClickListener { toggleWake() }
        bar.addView(wakePill, lp(WRAP, WRAP, right = 4))

        val more = iconBtn(R.drawable.ic_more, cText, 44)
        more.setOnClickListener { showMenu(it) }
        bar.addView(more, lp(dp(44), dp(44)))
        return bar
    }

    private fun buildEmpty(): View {
        val sv = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(24), dp(48), dp(24), dp(16))

        box.addView(SparkleView(this), lp(dp(64), dp(64)))

        val hello = TextView(this)
        hello.text = "Namaste"
        hello.textSize = 34f
        hello.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        hello.setTextColor(cAccent)
        hello.paint.shader = LinearGradient(
            0f, 0f, dp(160).toFloat(), 0f,
            intArrayOf(0xFF4285F4.toInt(), 0xFF9B72CB.toInt(), 0xFFD96570.toInt()), null, Shader.TileMode.CLAMP
        )
        box.addView(hello, lp(WRAP, WRAP, top = 16))

        val sub = TextView(this)
        sub.text = "Aaj main aapke phone par kya karun?"
        sub.textSize = 18f
        sub.setTextColor(cSub)
        sub.gravity = Gravity.CENTER
        box.addView(sub, lp(WRAP, WRAP, top = 6, bottom = 20))

        val ideas = listOf(
            "Torch on karo",
            "WhatsApp kholo",
            "Subah 6 baje ka alarm lagao",
            "YouTube kholo aur gaane search karo",
            "Lucknow ka mausam kaisa hai?"
        )
        for (t in ideas) {
            val chip = TextView(this)
            chip.text = t
            chip.textSize = 15f
            chip.setTextColor(cText)
            chip.background = ripple(rounded(cSurface, 20))
            chip.setPadding(dp(18), dp(12), dp(18), dp(12))
            chip.setOnClickListener { submit(t) }
            box.addView(chip, lp(WRAP, WRAP, top = 8))
        }
        sv.addView(box, FrameLayout.LayoutParams(MATCH, WRAP))
        return sv
    }

    private fun buildInputBar(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.background = rounded(cSurface, 28)
        bar.setPadding(dp(20), dp(6), dp(6), dp(6))

        input = EditText(this)
        input.hint = "Tapless se poochho ya kaam batao"
        input.setHintTextColor(cSub)
        input.setTextColor(cText)
        input.textSize = 16f
        input.background = null
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        input.imeOptions = EditorInfo.IME_ACTION_SEND
        input.setOnEditorActionListener { _, _, _ -> sendTyped(); true }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { updateActionIcon() }
        })
        bar.addView(input, LinearLayout.LayoutParams(0, WRAP, 1f))

        actionBtn = ImageButton(this)
        actionBtn.scaleType = android.widget.ImageView.ScaleType.CENTER
        actionBtn.setOnClickListener {
            if (input.text.toString().isBlank()) startListening() else sendTyped()
        }
        bar.addView(actionBtn, lp(dp(48), dp(48)))
        updateActionIcon()
        return bar
    }

    private fun updateActionIcon() {
        val typing = input.text.toString().isNotBlank()
        if (typing) {
            actionBtn.setImageResource(R.drawable.ic_send)
            actionBtn.setColorFilter(cOnAccent)
            actionBtn.background = ripple(rounded(cAccent, 24))
        } else {
            actionBtn.setImageResource(R.drawable.ic_mic)
            actionBtn.setColorFilter(cText)
            actionBtn.background = ripple(rounded(Color.TRANSPARENT, 24))
        }
    }

    // ---------- chat rendering ----------

    private fun showChat() {
        empty.visibility = View.GONE
        chatScroll.visibility = View.VISIBLE
    }

    private fun scrollDown() {
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun removeThinking() {
        thinkingRow?.let { chatBox.removeView(it) }
        thinkingRow = null
    }

    private fun onEvent(e: Bus.Event) {
        showChat()
        removeThinking()
        when (e.kind) {
            Bus.USER -> addUser(e.text)
            Bus.ANSWER -> addAnswer(e.text)
            Bus.STEP -> addStep(e.text)
            Bus.NOTICE -> addNotice(e.text)
            Bus.THINKING -> addThinking()
        }
        scrollDown()
    }

    private fun addUser(text: String) {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 16f
        tv.setTextColor(cText)
        tv.background = rounded(cUser, 20)
        tv.setPadding(dp(16), dp(10), dp(16), dp(10))
        tv.maxWidth = (resources.displayMetrics.widthPixels * 0.78).toInt()
        val p = lp(WRAP, WRAP, top = 16)
        p.gravity = Gravity.END
        chatBox.addView(tv, p)
    }

    private fun addAnswer(text: String) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(SparkleView(this), lp(dp(20), dp(20), top = 4))
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 16f
        tv.setTextColor(cText)
        tv.setLineSpacing(dp(4).toFloat(), 1f)
        tv.setTextIsSelectable(true)
        row.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f).also { it.leftMargin = dp(12) })
        chatBox.addView(row, lp(MATCH, WRAP, top = 14))
    }

    private fun addStep(text: String) {
        val tv = TextView(this)
        tv.text = "✓  $text"
        tv.textSize = 13f
        tv.setTextColor(cSub)
        tv.background = rounded(cSurface, 14)
        tv.setPadding(dp(12), dp(6), dp(12), dp(6))
        tv.maxWidth = (resources.displayMetrics.widthPixels * 0.82).toInt()
        val p = lp(WRAP, WRAP, top = 8, left = 32)
        p.gravity = Gravity.START
        chatBox.addView(tv, p)
    }

    private fun addNotice(text: String) {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 14f
        val bad = text.startsWith("❌") || text.startsWith("⚠️") || text.startsWith("🔒")
        tv.setTextColor(if (bad) cDanger else cSub)
        chatBox.addView(tv, lp(WRAP, WRAP, top = 10, left = 32))
    }

    private fun addThinking() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val sp = SparkleView(this)
        sp.setAnimated(true)
        row.addView(sp, lp(dp(20), dp(20)))
        val tv = TextView(this)
        tv.text = "Soch raha hoon…"
        tv.textSize = 14f
        tv.setTextColor(cSub)
        row.addView(tv, lp(WRAP, WRAP, left = 12))
        chatBox.addView(row, lp(MATCH, WRAP, top = 14))
        thinkingRow = row
    }

    private fun rebuildChat() {
        chatBox.removeAllViews()
        thinkingRow = null
        val list = synchronized(Bus.events) { ArrayList(Bus.events) }
        if (list.isEmpty()) {
            empty.visibility = View.VISIBLE
            chatScroll.visibility = View.GONE
            return
        }
        for (e in list) onEvent(e)
        // purane "soch raha hoon" ko tabhi dikhao jab kaam abhi chal raha ho
        if (TaplessService.instance?.running != true) removeThinking()
    }

    // ---------- lifecycle ----------

    override fun onResume() {
        super.onResume()
        UiHook.activity = this
        refreshSetup()
        updateWakeLabel()
        rebuildChat()
        Bus.listener = { e -> onEvent(e) }
    }

    override fun onPause() {
        super.onPause()
        Bus.listener = null
        if (UiHook.activity === this) UiHook.activity = null
        finishListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        recognizer?.destroy()
        recognizer = null
    }

    // ---------- actions ----------

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun wantedPerms(): List<String> {
        val w = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= 33) w.add(Manifest.permission.POST_NOTIFICATIONS)
        return w
    }

    private fun pendingPerms() = wantedPerms().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    private fun askPermissions() {
        val need = pendingPerms()
        if (need.isEmpty()) return
        val blocked = Store.asked(this) && need.none { shouldShowRequestPermissionRationale(it) }
        if (blocked) {
            toast("Popup nahi aa raha. Ab App info → Permissions mein jaakar Allow karo.")
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } else {
            Store.setAsked(this)
            requestPermissions(need.toTypedArray(), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshSetup()
    }

    private fun batteryOk(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun askBattery() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun setupRow(label: String, ok: Boolean, action: String, onClick: () -> Unit) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val mark = TextView(this)
        mark.text = if (ok) "✅" else "⬜"
        mark.textSize = 16f
        row.addView(mark, lp(WRAP, WRAP, right = 10))
        val t = TextView(this)
        t.text = label
        t.textSize = 14f
        t.setTextColor(if (ok) cSub else cText)
        row.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (!ok) {
            val b = TextView(this)
            b.text = action
            b.textSize = 13f
            b.setTextColor(cOnAccent)
            b.background = ripple(rounded(cAccent, 16))
            b.setPadding(dp(14), dp(7), dp(14), dp(7))
            b.setOnClickListener { onClick() }
            row.addView(b)
        }
        setupCard.addView(row, lp(MATCH, WRAP, top = 8))
    }

    private fun refreshSetup() {
        val permsOk = pendingPerms().isEmpty()
        val accOk = TaplessService.instance != null
        val keyOk = Store.apiKey(this).isNotBlank()
        setupCard.removeAllViews()
        if ((permsOk && accOk && keyOk) || setupDismissed) {
            setupCard.visibility = View.GONE
            return
        }
        setupCard.visibility = View.VISIBLE
        val title = TextView(this)
        title.text = "Setup (2 minute)"
        title.textSize = 16f
        title.setTextColor(cText)
        title.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setupCard.addView(title)
        setupRow("Permissions: mic, contacts, call", permsOk, "Allow") { askPermissions() }
        setupRow("Accessibility ON (phone control)", accOk, "Chalu karo") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        if (!accOk) {
            val hint = TextView(this)
            hint.text = "Tapless grey ho ya ON na ho to: App info kholo → ⋮ → Allow restricted settings, phir dobara Accessibility mein jao."
            hint.textSize = 12f
            hint.setTextColor(cSub)
            hint.setOnClickListener {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            setupCard.addView(hint, lp(MATCH, WRAP, top = 4, left = 28))
        }
        setupRow("Gemini key (sawal-jawab ke liye)", keyOk, "Key daalo") { showSettings() }
        setupRow("Battery: background mein chalne do", batteryOk(), "Allow") { askBattery() }
        val later = TextView(this)
        later.text = "Baad mein"
        later.textSize = 13f
        later.setTextColor(cSub)
        later.gravity = Gravity.END
        later.setPadding(0, dp(8), 0, dp(4))
        later.setOnClickListener { setupDismissed = true; refreshSetup() }
        setupCard.addView(later, lp(MATCH, WRAP))
    }

    private fun sendTyped() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        submit(t)
    }

    private fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val s = TaplessService.instance
        if (s == null) {
            Bus.user(t)
            Bus.notice("⚠️ Pehle Accessibility ON karo (upar Setup card mein), phir dobara bolo.")
            return
        }
        s.run(t)
    }

    private fun updateWakeLabel() {
        val dot = if (ListenService.active) 0xFF1E8E3E.toInt() else cSub
        val sp = SpannableString("●  Hey Tapless")
        sp.setSpan(ForegroundColorSpan(dot), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        wakePill.text = sp
        wakePill.setTextColor(cText)
    }

    private fun toggleWake() {
        if (ListenService.active) {
            ListenService.stop(this)
            ListenService.active = false
            updateWakeLabel()
            toast("Hey Tapless band")
            return
        }
        if (!hasMic()) {
            askPermissions()
            toast("Pehle mic ki permission do, phir dobara dabao.")
            return
        }
        if (TaplessService.instance == null) {
            toast("Pehle Accessibility ON karo, warna Hey Tapless kaam nahi karega.")
        }
        val ok = ListenService.start(this)
        ListenService.active = ok
        updateWakeLabel()
        toast(if (ok) "Chalu. Ab \"Hey Tapless\" bolkar kaam batao." else "Hey Tapless chalu nahi ho paya. App khuli rakhkar dobara try karo.")
    }

    private fun startListening() {
        if (!hasMic()) {
            askPermissions()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Is phone par speech recognition nahi mila. Google app / Speech Services check karo.")
            return
        }
        listenText.text = "Sun raha hoon…"
        listenCard.visibility = View.VISIBLE
        listenSpark.setAnimated(true)
        var delay = 0L
        if (ListenService.active) {
            resumeWake = true
            ListenService.stop(this)
            ListenService.active = false
            updateWakeLabel()
            delay = 500L
        }
        ui.postDelayed({ beginRecognition() }, delay)
    }

    private fun beginRecognition() {
        if (listenCard.visibility != View.VISIBLE) return
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!p.isNullOrBlank()) listenText.text = p
            }

            override fun onError(error: Int) {
                ui.post { finishListening() }
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    Bus.notice("⚠️ Sun nahi paya (code $error). Dobara mic dabao.")
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                ui.post {
                    finishListening()
                    if (!text.isNullOrBlank()) submit(text)
                }
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Store.lang(this))
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        r.startListening(i)
    }

    private fun finishListening() {
        recognizer?.destroy()
        recognizer = null
        listenCard.visibility = View.GONE
        listenSpark.setAnimated(false)
        if (resumeWake) {
            resumeWake = false
            ListenService.active = ListenService.start(this)
            updateWakeLabel()
        }
    }

    private fun showMenu(anchor: View) {
        val m = PopupMenu(android.view.ContextThemeWrapper(this, if (night) android.R.style.Theme_Material else android.R.style.Theme_Material_Light), anchor)
        m.menu.add(0, 1, 0, "History")
        m.menu.add(0, 2, 1, "Settings")
        m.menu.add(0, 7, 1, "Theme: " + listOf("System", "Light", "Dark")[Store.theme(this)] + " (badlo)")
        m.menu.add(0, 3, 2, "Naya chat")
        m.menu.add(0, 4, 3, if (Store.lang(this) == "hi-IN") "Bhasha: हिन्दी → English" else "Bhasha: English → हिन्दी")
        m.menu.add(0, 5, 4, "Accessibility settings")
        m.menu.add(0, 6, 5, "App info (restricted settings)")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> showHistory()
                2 -> showSettings()
                3 -> { Bus.clear(); rebuildChat() }
                7 -> { Store.setTheme(this, (Store.theme(this) + 1) % 3); recreate() }
                4 -> Store.saveLang(this, if (Store.lang(this) == "hi-IN") "en-IN" else "hi-IN")
                5 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                6 -> startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            true
        }
        m.show()
    }

    private fun showHistory() {
        val tv = TextView(this)
        tv.text = History.text(this)
        tv.textSize = 14f
        tv.setPadding(dp(20), dp(10), dp(20), dp(10))
        val sv = ScrollView(this)
        sv.addView(tv)
        AlertDialog.Builder(this, dialogTheme())
            .setTitle("History")
            .setView(sv)
            .setPositiveButton("Theek hai", null)
            .setNeutralButton("Saaf karo") { _, _ ->
                History.clear(this)
                toast("History saaf ho gayi")
            }
            .show()
    }

    private fun showSettings() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(10), dp(20), 0)
        val key = EditText(this)
        key.hint = "Gemini API key (AIza...)"
        key.setText(Store.apiKey(this))
        key.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val model = EditText(this)
        model.hint = "Model naam"
        model.setText(Store.model(this))
        val wake = EditText(this)
        wake.hint = "Wake words (comma se alag)"
        wake.setText(Store.wake(this))
        box.addView(key)
        box.addView(model)
        box.addView(wake)
        val dlg = AlertDialog.Builder(this, dialogTheme())
            .setTitle("Settings")
            .setMessage("Key sirf is phone mein save hoti hai. Wake words mein wo likho jo phone 'Tapless' bolne par sunta hai.")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                Store.save(this, key.text.toString(), model.text.toString(), wake.text.toString())
                toast("Save ho gaya")
                refreshSetup()
            }
            .setNeutralButton("Key test karo", null)
            .setNegativeButton("Cancel", null)
            .create()
        dlg.show()
        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val k = key.text.toString().trim()
            if (k.isEmpty()) {
                toast("Pehle key paste karo")
            } else {
                toast("Check kar raha hoon…")
                Thread {
                    try {
                        val m = Gemini.findWorkingModel(k)
                        runOnUiThread { model.setText(m); toast("✅ Key sahi hai. Model: $m. Ab Save dabao.") }
                    } catch (e: Exception) {
                        runOnUiThread { toast("❌ ${e.message}") }
                    }
                }.start()
            }
        }
    }
}
