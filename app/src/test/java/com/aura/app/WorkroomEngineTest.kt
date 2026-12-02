package com.aura.app

import com.aura.app.ai.WorkMessage
import com.aura.app.ai.WorkMode
import com.aura.app.ai.WorkroomEngine
import com.aura.app.data.AgentProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkroomEngineTest {
    private fun agent(n: String) = AgentProfile(n, n, "role", "openai", "m", "sys")
    private val noThinking: (Set<String>) -> Unit = {}

    @Test
    fun debateRunsEveryAgentEveryRoundInOrder() = runBlocking<Unit> {
        val calls = mutableListOf<String>()
        val engine = WorkroomEngine { a, _ -> calls += a.name; "reply ${a.name}" }
        val out = mutableListOf<WorkMessage>()
        engine.run("goal", listOf(agent("A"), agent("B")), WorkMode.DEBATE, 2, noThinking) { out += it }
        assertEquals(listOf("A", "B", "A", "B"), calls)
        assertEquals(4, out.size)
    }

    @Test
    fun debateLastTurnAsksForFinalDecision() = runBlocking<Unit> {
        val prompts = mutableListOf<String>()
        val engine = WorkroomEngine { _, p -> prompts += p; "x" }
        engine.run("goal", listOf(agent("A"), agent("B")), WorkMode.DEBATE, 1, noThinking) {}
        assertTrue(prompts.last().contains("chốt phương án cuối"))
        assertFalse(prompts.first().contains("chốt phương án cuối"))
    }

    @Test
    fun debateContinuesAfterAnAgentFails() = runBlocking<Unit> {
        val engine = WorkroomEngine { a, _ -> if (a.name == "A") throw IllegalStateException("boom") else "ok" }
        val out = mutableListOf<WorkMessage>()
        engine.run("goal", listOf(agent("A"), agent("B")), WorkMode.DEBATE, 1, noThinking) { out += it }
        assertEquals(2, out.size)
        assertTrue(out[0].isError)
        assertFalse(out[1].isError)
    }

    @Test
    fun pipelinePassesPreviousOutputForward() = runBlocking<Unit> {
        val prompts = mutableListOf<String>()
        val engine = WorkroomEngine { a, p -> prompts += p; "out-${a.name}" }
        engine.run("goal", listOf(agent("A"), agent("B"), agent("C")), WorkMode.PIPELINE, 1, noThinking) {}
        assertTrue(prompts[1].contains("out-A"))
        assertTrue(prompts[2].contains("out-B"))
    }

    @Test
    fun pipelineStopsOnError() = runBlocking<Unit> {
        val calls = mutableListOf<String>()
        val engine = WorkroomEngine { a, _ -> calls += a.name; if (a.name == "B") throw IllegalStateException("x") else "ok" }
        engine.run("goal", listOf(agent("A"), agent("B"), agent("C")), WorkMode.PIPELINE, 1, noThinking) {}
        assertEquals(listOf("A", "B"), calls)
    }

    @Test
    fun parallelAsksAllThenSynthesizes() = runBlocking<Unit> {
        val prompts = mutableListOf<String>()
        val engine = WorkroomEngine { a, p -> prompts += p; "ans-${a.name}" }
        val out = mutableListOf<WorkMessage>()
        engine.run("goal", listOf(agent("A"), agent("B"), agent("C")), WorkMode.PARALLEL, 1, noThinking) { out += it }
        assertEquals(4, out.size)
        assertEquals("Tổng hợp", out.last().step)
        assertTrue(prompts.last().contains("ans-A") && prompts.last().contains("ans-C"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun needsAtLeastTwoAgents() = runBlocking<Unit> {
        WorkroomEngine { _, _ -> "x" }.run("goal", listOf(agent("A")), WorkMode.DEBATE, 1, noThinking) {}
    }

    @Test
    fun thinkingIsClearedWhenFinished() = runBlocking<Unit> {
        var last: Set<String>? = null
        WorkroomEngine { _, _ -> "x" }.run("g", listOf(agent("A"), agent("B")), WorkMode.DEBATE, 1, { last = it }) {}
        assertEquals(emptySet<String>(), last)
    }
}
