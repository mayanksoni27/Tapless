package com.tapless.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Gemini {
    class GeminiError(msg: String, val code: Int = 0) : Exception(msg)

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
                throw GeminiError(friendly(code, text), code)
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

    private fun listModels(key: String): List<String> {
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("x-goog-api-key", key)
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw GeminiError(friendly(code, text), code)
            val arr = JSONObject(text).optJSONArray("models") ?: throw GeminiError("Models ki list khali aayi.")
            val re = Regex("gemini-(\\d+(?:\\.\\d+)?)")
            val bad = listOf("image", "tts", "audio", "live", "embedding", "robotics", "computer-use", "vision", "aqa")
            val scored = ArrayList<Pair<String, Double>>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name").removePrefix("models/")
                val methods = o.optJSONArray("supportedGenerationMethods") ?: continue
                var ok = false
                for (j in 0 until methods.length()) if (methods.getString(j) == "generateContent") ok = true
                if (!ok || !name.startsWith("gemini") || !name.contains("flash") || bad.any { name.contains(it) }) continue
                var score = (re.find(name)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0) * 1000
                if (name.contains("lite")) score -= 1
                if (name.contains("preview") || name.contains("exp")) score -= 0.5
                scored.add(name to score)
            }
            return scored.sortedByDescending { it.second }.map { it.first }
        } finally {
            c.disconnect()
        }
    }

    /** Key se available flash models dekhkar pehla wo model chunta hai jo asal mein chal jaye (free tier mein). */
    fun findWorkingModel(key: String): String {
        val names = listModels(key).take(5)
        if (names.isEmpty()) throw GeminiError("Is key se koi Gemini flash model nahi mila.")
        var lastErr: GeminiError? = null
        for (m in names) {
            try {
                ask(key, m, "Reply with the JSON {\"ok\":true}", "ping")
                return m
            } catch (e: GeminiError) {
                if (e.code == 400 && e.message?.contains("key", ignoreCase = true) == true) throw e
                lastErr = e
            }
        }
        throw lastErr ?: GeminiError("Koi model chal nahi paya.")
    }
}
