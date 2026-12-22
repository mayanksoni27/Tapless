package com.tapless.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Gemini {
    class GeminiError(msg: String) : Exception(msg)

    /** Gemini ko ek sawal bhejta hai aur JSON text wapas deta hai. Blocking hai, background thread se chalao. */
    fun ask(key: String, model: String, system: String, prompt: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            .put("generationConfig", JSONObject().put("temperature", 0.2).put("responseMimeType", "application/json"))
            .toString()

        var attempt = 0
        while (true) {
            val c = url.openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 15000
                c.readTimeout = 60000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("x-goog-api-key", key)
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = c.responseCode
                val stream = if (code in 200..299) c.inputStream else c.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code in 200..299) {
                    return extractText(text)
                }
                if ((code == 429 || code == 503) && attempt < 2) {
                    attempt++
                    Thread.sleep(3000L * attempt)
                    continue
                }
                throw GeminiError(friendly(code, text))
            } finally {
                c.disconnect()
            }
        }
    }

    private fun extractText(json: String): String {
        try {
            val parts = JSONObject(json).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            return sb.toString()
        } catch (e: Exception) {
            throw GeminiError("AI ne khali ya ajeeb jawab diya. Dobara try karo.")
        }
    }

    private fun friendly(code: Int, body: String): String {
        val msg = try {
            JSONObject(body).getJSONObject("error").optString("message")
        } catch (e: Exception) {
            body
        }.take(180)
        return when (code) {
            400 -> "Request galat hai ya key/model sahi nahi ($msg)"
            401, 403 -> "API key kaam nahi kar rahi ya permission nahi hai. Key dobara check karo ($msg)"
            404 -> "Model ka naam galat hai. Settings mein model naam badlo ($msg)"
            429 -> "Free limit khatam ho gayi. Thodi der baad try karo."
            else -> "Server error $code: $msg"
        }
    }
}
