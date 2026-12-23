package com.shivam1410.intervaltimer

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FigureApiTest {
    private val pose = """{"holdMs":400,"moveMs":900,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"hand":"none"}"""
    private val recipe = """{"anchor":"heel","wall":"none","accent":"thigh","poses":[$pose,${pose.replace("\"thigh\":-90", "\"thigh\":-60")}]}"""
    private fun reply(text: String, status: String = "completed", part: String = "output_text") = JSONObject().put("status", status).put(
        "output", JSONArray().put(JSONObject().put("type", "reasoning").put("summary", JSONArray()))
            .put(JSONObject().put("type", "message").put("content", JSONArray().put(JSONObject().put("type", part).put(if (part == "refusal") part else "text", text)))),
    ).toString()
    private fun failure(code: Int, body: String = "") = assertThrows(FigureFailed::class.java) { figureAnswer(code, body) }.message.orEmpty()
    private fun userText(request: String) = JSONObject(request).getString("input")

    @Test fun readsTheRecipePastTheThinkingAndAnyFence() {
        assertEquals(recipe, figureAnswer(200, reply(recipe)))
        assertEquals(recipe, figureAnswer(200, reply("```json\n$recipe\n```")))
    }

    @Test fun sendsOnlyTheStretch() {
        val r = figureRequest(FigureAsk("Neck roll", "Slow circles", hold = true))
        assertEquals("gpt-6-luna", JSONObject(r).getString("model"))
        assertEquals(FIGURE_PROMPT, JSONObject(r).getString("instructions"))
        assertFalse("not kept by OpenAI", JSONObject(r).getBoolean("store"))
        assertTrue(userText(r).contains("Neck roll") && userText(r).contains("Slow circles") && userText(r).contains("held"))
        assertFalse(userText(r).contains("wrong"))
    }

    @Test fun aCorrectionCarriesTheLastFigureAndWhatIsOff() {
        val t = userText(figureRequest(FigureAsk("Neck roll", "", hold = false, previous = recipe, wrong = "The arm bends back")))
        assertTrue(t.contains(recipe) && t.contains("The arm bends back"))
    }

    @Test fun everyFailureSaysWhatToDo() {
        assertTrue(failure(401).contains("Settings"))
        assertTrue(failure(429).contains("minute"))
        assertTrue(failure(529).contains("busy"))
        assertTrue(failure(500).contains("busy"))
        assertTrue(failure(429, """{"error":{"message":"You exceeded your current quota","code":"insufficient_quota"}}""").contains("credit"))
        assertTrue(failure(400, """{"error":{"message":"Unknown model"}}""").contains("Unknown model"))
        assertTrue(failure(400, "<html>").contains("400"))
    }

    @Test fun anAnswerThatIsNoFigureIsAFailureNotACrash() {
        assertTrue(failure(200, reply("No", part = "refusal")).contains("wouldn't"))
        assertTrue(failure(200, reply(recipe.take(80), "incomplete")).contains("again"))
        assertTrue(failure(200, reply("Sorry, no.")).contains("again"))
        assertTrue(failure(200, "not json").contains("again"))
        assertTrue(failure(200, reply("""{"anchor":"heel"}""")).contains("again"))
        // Its own reason is worth reading as it is.
        assertEquals("A sideways bend can't be shown from the side", failure(200, reply("""{"error":"A sideways bend can't be shown from the side"}""")))
    }

    @Test fun aKeyThatMayOnlyMakeFiguresIsKept() {
        assertEquals(null, keyRefused(200, "{}"))
        assertEquals(null, keyRefused(403, """{"error":{"message":"You have insufficient permissions. Missing scopes: api.model.read."}}"""))
        assertTrue(keyRefused(401, """{"error":{"message":"Incorrect API key provided"}}""").orEmpty().contains("not accepted"))
        assertTrue(keyRefused(500, "").orEmpty().contains("busy"))
    }

    @Test fun aKeyWithASpaceOrANewlineInsideIsNotSent() {
        assertTrue(looksLikeKey("sk-test_123"))
        listOf("", "a b", "a\nb", "ключ").forEach { assertFalse(it, looksLikeKey(it)) }
    }
}
