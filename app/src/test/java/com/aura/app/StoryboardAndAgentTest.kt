package com.aura.app

import com.aura.app.data.AgentJson
import com.aura.app.data.AgentProfile
import com.aura.app.data.StoryboardParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryboardAndAgentTest {
    @Test
    fun parsesJsonInsideCodeFenceAndChatter() {
        val raw = "Đây là kịch bản:\n```json\n[{\"title\":\"Mở đầu\",\"visual\":\"wide shot\",\"narration\":\"Xin chào\",\"seconds\":8}]\n```\nChúc vui!"
        val scenes = StoryboardParser.parse(raw)
        assertEquals(1, scenes.size)
        assertEquals("Mở đầu", scenes[0].title)
        assertEquals(8, scenes[0].seconds)
    }

    @Test
    fun clampsSecondsAndFillsDefaultTitle() {
        val scenes = StoryboardParser.parse("[{\"visual\":\"v\",\"seconds\":999},{\"narration\":\"n\",\"seconds\":0}]")
        assertEquals(60, scenes[0].seconds)
        assertEquals(1, scenes[1].seconds)
        assertEquals("Cảnh 1", scenes[0].title)
    }

    @Test
    fun invalidInputGivesEmptyList() {
        assertTrue(StoryboardParser.parse("không có json").isEmpty())
        assertTrue(StoryboardParser.parse("[not json]").isEmpty())
        assertTrue(StoryboardParser.parse("[{\"title\":\"x\"}]").isEmpty())
    }

    @Test
    fun agentJsonRoundTrips() {
        val list = listOf(AgentProfile("1", "Planner", "Planner", "openai", "gpt", "sys", 2))
        assertEquals(list, AgentJson.decode(AgentJson.encode(list)))
    }

    @Test
    fun agentJsonToleratesGarbage() {
        assertTrue(AgentJson.decode("{oops").isEmpty())
        assertTrue(AgentJson.decode(null).isEmpty())
    }
}
