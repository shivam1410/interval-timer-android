package com.shivam1410.intervaltimer

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.GeneralSecurityException

// Asking OpenAI for a figure (FigureRecipe.kt). The request and the reading of its answer are pure, unit-tested in
// FigureApiTest; FigureAi below holds your key and makes the call.

private const val MODEL = "gpt-6-luna" // the cheapest one: 12 of 14 stretches right on the first try, about $0.0005 each
private const val MAX_TOKENS = 16_000 // its thinking counts too; a figure itself is about 500

/** What is asked for; [previous] and [wrong] when a figure is being put right. */
data class FigureAsk(val name: String, val how: String, val hold: Boolean, val previous: String = "", val wrong: String = "")

/** No figure this time; the message is for you to read. */
class FigureFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

fun figureRequest(a: FigureAsk): String {
    val text = listOfNotNull(
        "Exercise: ${a.name}",
        a.how.takeIf { it.isNotBlank() }?.let { "How to do it: $it" },
        if (a.hold) "It is a stretch, held in the end position." else "It is a repeated movement, counted in repetitions.",
        a.previous.takeIf { it.isNotBlank() }?.let { "Your last answer: $it" },
        a.wrong.takeIf { it.isNotBlank() }?.let { "What is wrong with it: $it\nReply with the whole corrected JSON object." },
    ).joinToString("\n")
    return JSONObject().put("model", MODEL).put("max_output_tokens", MAX_TOKENS).put("store", false) // or OpenAI keeps the answer
        .put("instructions", FIGURE_PROMPT).put("input", text).toString()
}

private const val TRY_AGAIN = "That didn't come out as a figure. Try again."

/** The recipe in the API's answer, checked to be one that draws. @throws FigureFailed otherwise. */
fun figureAnswer(code: Int, body: String): String {
    if (code !in 200..299) throw FigureFailed(refusedBy(code, body))
    try {
        val o = JSONObject(body)
        if (o.optString("status") != "completed") throw FigureFailed(TRY_AGAIN) // cut off at the limit, mostly
        val parts = o.getJSONArray("output").objects().filter { it.optString("type") == "message" }.flatMap { it.getJSONArray("content").objects() }
        if (parts.any { it.optString("type") == "refusal" }) throw FigureFailed("OpenAI wouldn't draw this one. Try other words for it.")
        val text = parts.filter { it.optString("type") == "output_text" }.joinToString("") { it.getString("text") }
        val (from, to) = text.indexOf('{') to text.lastIndexOf('}')
        if (from < 0 || to < from) throw FigureFailed(TRY_AGAIN)
        val recipe = text.substring(from, to + 1)
        Figure(parseFigure(recipe)) // drawn once here, so nothing that can't be is ever kept
        return recipe
    } catch (e: JSONException) {
        throw FigureFailed(TRY_AGAIN, e)
    } catch (e: BadFigure) {
        throw FigureFailed(if (e.byModel) e.message ?: TRY_AGAIN else TRY_AGAIN, e)
    }
}

private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

private fun refusedBy(code: Int, body: String): String = when {
    code == 401 || code == 403 -> "OpenAI didn't accept your key. Check it in Settings › OpenAI."
    code == 429 && "insufficient_quota" in body -> "Your OpenAI account is out of credit."
    code == 429 -> "Too many tries at once. Wait a minute and try again."
    code in 500..599 -> "OpenAI is busy. Try again in a moment."
    else -> try {
        "OpenAI said no: ${JSONObject(body).getJSONObject("error").getString("message").clip(200)}"
    } catch (e: JSONException) {
        "OpenAI answered with an error ($code). Try again."
    }
}

/** Why a key being saved is no good, or null. One allowed to make figures but not to look up models is fine: "missing scopes". */
fun keyRefused(code: Int, body: String): String? = when {
    code in 200..299 || "missing scopes" in body.lowercase() -> null
    code == 401 || code == 403 -> "That key was not accepted"
    else -> refusedBy(code, body)
}

/** Printable and in one piece: anything else can't go in a header, and the error would repeat the key. */
fun looksLikeKey(key: String) = key.isNotEmpty() && key.all { it in '!'..'~' }

/** Your OpenAI API key and the calls made with it. The key stays on this phone, encrypted, and is in no log, backup or sync. */
object FigureAi {
    private const val TAG = "FigureAi"
    private const val API = "https://api.openai.com/v1"
    val hasKey = MutableStateFlow(false)
    private lateinit var secret: Secret

    fun init(ctx: Context) {
        ctx.deleteSharedPreferences("claude_secret") // 2.12.0 drew with Claude; its key is of no use now
        secret = Secret(ctx.applicationContext, "openai_secret", "openai_key")
        hasKey.value = secret.saved
    }

    /** Keeps [key] if OpenAI knows it (asking is free). Returns what went wrong, or null. Off the main thread. */
    fun saveKey(key: String): String? {
        val k = key.trim()
        if (!looksLikeKey(k)) return "That doesn't look like a key"
        return try {
            val (code, body) = call("GET", "/models/$MODEL", k)
            keyRefused(code, body) ?: run {
                secret.save(k)
                hasKey.value = true
                null
            }
        } catch (e: IOException) {
            Log.w(TAG, "Key check failed", e)
            "Couldn't reach OpenAI. Check your connection."
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "Couldn't store the key", e)
            "Couldn't store the key on this phone"
        }
    }

    fun forgetKey() {
        secret.clear()
        hasKey.value = false
    }

    /** A recipe for [ask]; takes some seconds. Off the main thread. @throws FigureFailed with a message to show. */
    fun make(ask: FigureAsk): String {
        val (code, body) = try {
            val key = secret.read() ?: throw FigureFailed("Add your key in Settings › OpenAI first.")
            call("POST", "/responses", key, figureRequest(ask))
        } catch (e: IOException) {
            throw FigureFailed("Couldn't reach OpenAI. Check your connection and try again.", e)
        } catch (e: GeneralSecurityException) {
            throw FigureFailed("Your key can't be read any more. Paste it again in Settings › OpenAI.", e)
        }
        if (code !in 200..299) Log.w(TAG, "OpenAI answered $code")
        return figureAnswer(code, body)
    }

    private fun call(method: String, path: String, key: String, body: String? = null): Pair<Int, String> {
        val c = URL(API + path).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 120_000 // it answers only when it's done
            c.requestMethod = method
            c.instanceFollowRedirects = false // the key goes to this address and no other
            c.setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to stream?.use { it.readBytes().decodeToString() }.orEmpty()
        } finally {
            c.disconnect()
        }
    }
}
