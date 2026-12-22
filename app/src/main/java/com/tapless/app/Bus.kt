package com.tapless.app

import android.os.Handler
import android.os.Looper

/** Chat ke events: UI inhe screen par dikhata hai, overlay latest line dikhata hai. */
object Bus {
    const val USER = 0
    const val ANSWER = 1
    const val STEP = 2
    const val NOTICE = 3
    const val THINKING = 4

    class Event(val kind: Int, val text: String)

    val events = ArrayList<Event>()
    @Volatile var listener: ((Event) -> Unit)? = null
    @Volatile var mirror: ((String) -> Unit)? = null
    @Volatile var last: String = ""
    private val h = Handler(Looper.getMainLooper())

    private fun post(kind: Int, text: String) {
        if (kind != USER && kind != THINKING) last = text
        h.post {
            val e = Event(kind, text)
            synchronized(events) {
                events.add(e)
                if (events.size > 300) events.removeAt(0)
            }
            listener?.invoke(e)
            mirror?.invoke(text)
        }
    }

    fun user(t: String) = post(USER, t)
    fun answer(t: String) = post(ANSWER, t)
    fun step(t: String) = post(STEP, t)
    fun notice(t: String) = post(NOTICE, t)
    fun thinking() = post(THINKING, "Soch raha hoon…")
    fun log(s: String) = notice(s)

    fun clear() {
        synchronized(events) { events.clear() }
    }

    /** Pichli baatcheet (sirf user + jawab), AI ko context dene ke liye. */
    fun recentChat(n: Int): String {
        synchronized(events) {
            return events.filter { it.kind == USER || it.kind == ANSWER }
                .takeLast(n)
                .joinToString("\n") { (if (it.kind == USER) "User: " else "Tapless: ") + it.text.take(300) }
        }
    }
}
