package com.tapless.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast

/**
 * "Hey Tapless" — mic hamesha sunta rehta hai (foreground service).
 * Wake word sunte hi command sunta hai ya wahi command chala deta hai.
 */
class ListenService : Service() {
    companion object {
        const val ACTION_STOP = "com.tapless.app.STOP"
        private const val CHANNEL = "tapless_listen"
        private const val NOTIF_ID = 1
        @Volatile var active = false

        fun start(c: Context): Boolean = try {
            c.startForegroundService(Intent(c, ListenService::class.java))
            true
        } catch (e: Exception) {
            false
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, ListenService::class.java))
        }
    }

    private val h = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null
    private var commandMode = false
    private var stopped = false
    private var wakeWords: List<String> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        active = true
        stopped = false
        wakeWords = Store.wake(this).split(",").map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }.sortedByDescending { it.length }
        h.removeCallbacksAndMessages(null)
        h.post { listen() }
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Tapless sun raha hai", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 1, Intent(this, ListenService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Band karo", stopPi
        ).build()
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Tapless sun raha hai")
            .setContentText("\"Hey Tapless\" bolo, phir kaam batao")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(stopAction)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun listen() {
        if (stopped) return
        rec?.destroy()
        rec = null
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Bus.log("Is phone par speech recognition nahi mila, Hey Tapless nahi chal sakta.")
            stopSelf()
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                commandMode = false
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        Bus.log("Mic ki permission nahi hai, Hey Tapless band.")
                        stopSelf()
                    }
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> restart(200)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> restart(3000)
                    else -> restart(1500)
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                if (commandMode) {
                    commandMode = false
                    if (text.isNotBlank()) dispatch(text)
                    restart(2500)
                    return
                }
                val rest = afterWake(text)
                if (rest == null) {
                    restart(150)
                } else if (rest.isNotBlank()) {
                    dispatch(rest)
                    restart(2500)
                } else {
                    beep()
                    commandMode = true
                    h.postDelayed({ listen() }, 250)
                }
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Store.lang(this))
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        r.startListening(i)
    }

    private fun restart(delayMs: Long) {
        if (stopped) return
        h.removeCallbacksAndMessages(null)
        h.postDelayed({ listen() }, delayMs)
    }

    /** Wake word na mile to null. Mile to uske baad ka text (khali bhi ho sakta hai). */
    private fun afterWake(text: String): String? {
        val t = text.lowercase()
        var bestIdx = -1
        var bestEnd = -1
        for (w in wakeWords) {
            val idx = t.indexOf(w)
            if (idx >= 0 && (bestIdx < 0 || idx < bestIdx)) {
                bestIdx = idx
                bestEnd = idx + w.length
            }
        }
        if (bestIdx < 0) return null
        return text.substring(bestEnd.coerceAtMost(text.length)).trim()
    }

    private fun dispatch(cmd: String) {
        val s = TaplessService.instance
        if (s == null) {
            Toast.makeText(this, "Pehle Tapless ka Accessibility ON karo", Toast.LENGTH_LONG).show()
            Bus.log("⚠️ Pehle Accessibility ON karo.")
            try {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
            }
            return
        }
        s.run(cmd)
    }

    private fun beep() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
            h.postDelayed({ tg.release() }, 500)
        } catch (e: Exception) {
        }
    }

    override fun onDestroy() {
        stopped = true
        active = false
        h.removeCallbacksAndMessages(null)
        rec?.destroy()
        rec = null
        super.onDestroy()
    }
}
