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
    private fun reply(text: String, stop: String = "end_turn") = JSONObject().put("stop_reason", stop).put(
        "content", JSONArray().put(JSONObject().put("type", "thinking").put("thinking", "")).put(JSONObject().put("type", "text").put("text", text)),
    ).toString()
    private fun failure(code: Int, body: String = "") = assertThrows(FigureFailed::class.java) { figureAnswer(code, body) }.message.orEmpty()
    private fun userText(request: String) = JSONObject(request).getJSONArray("messages").getJSONObject(0).getString("content")

    @Test fun readsTheRecipePastTheThinkingAndAnyFence() {
        assertEquals(recipe, figureAnswer(200, reply(recipe)))
        assertEquals(recipe, figureAnswer(200, reply("```json\n$recipe\n```")))
    }

    @Test fun sendsOnlyTheStretch() {
        val r = figureRequest(FigureAsk("Neck roll", "Slow circles", hold = true))
        assertEquals("claude-haiku-5-5", JSONObject(r).getString("model"))
        assertEquals(FIGURE_PROMPT, JSONObject(r).getString("system"))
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
        val credit = """{"type":"error","error":{"type":"invalid_request_error","message":"Your credit balance is too low"}}"""
        assertTrue(failure(400, credit).contains("Your credit balance is too low"))
        assertTrue(failure(400, "<html>").contains("400"))
    }

    @Test fun anAnswerThatIsNoFigureIsAFailureNotACrash() {
        assertTrue(failure(200, reply("", "refusal")).contains("wouldn't"))
        assertTrue(failure(200, reply(recipe.take(80), "max_tokens")).contains("again"))
        assertTrue(failure(200, reply("Sorry, no.")).contains("again"))
        assertTrue(failure(200, "not json").contains("again"))
        assertTrue(failure(200, reply("""{"anchor":"heel"}""")).contains("again"))
        // Its own reason is worth reading as it is.
        assertEquals("A sideways bend can't be shown from the side", failure(200, reply("""{"error":"A sideways bend can't be shown from the side"}""")))
    }

    @Test fun aKeyWithASpaceOrANewlineInsideIsNotSent() {
        assertTrue(looksLikeKey("sk-test_123"))
        listOf("", "a b", "a\nb", "ключ").forEach { assertFalse(it, looksLikeKey(it)) }
    }
}
