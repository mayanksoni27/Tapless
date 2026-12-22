package com.tapless.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class TaplessService : AccessibilityService() {
    companion object {
        @Volatile var instance: TaplessService? = null
    }

    lateinit var actions: Actions
    private lateinit var overlay: Overlay
    @Volatile var cancelled = false
    @Volatile var running = false
    private var worker: Thread? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        actions = Actions(this)
        overlay = Overlay(this) { stop() }
        Bus.mirror = { overlay.setStatus(it.take(140)) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        Bus.mirror = null
        instance = null
        return super.onUnbind(intent)
    }

    fun stop() {
        cancelled = true
        worker?.interrupt()
        Bus.log("Ruk gaya.")
    }

    fun run(text: String) {
        if (running) {
            Bus.log("Pehla kaam abhi chal raha hai. Rokne ke liye STOP dabao.")
            return
        }
        running = true
        cancelled = false
        overlay.show("Soch raha hoon...")
        val t0 = System.currentTimeMillis()
        worker = Thread {
            try {
                Agent(this, actions, overlay).run(text)
            } catch (e: InterruptedException) {
                // STOP dabaya gaya
            } catch (e: Exception) {
                Bus.log("Error: ${e.message}")
            } finally {
                History.add(this, text, Bus.last, t0)
                running = false
                overlay.hideLater(4000)
            }
        }
        worker?.start()
    }
}
