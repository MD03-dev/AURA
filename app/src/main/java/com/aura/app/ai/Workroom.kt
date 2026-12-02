package com.aura.app.ai

import com.aura.app.data.AgentProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.UUID

enum class WorkMode(val label: String, val hint: String) {
    DEBATE("Thảo luận", "Các AI lần lượt bổ sung và phản biện nhau; AI cuối chốt phương án."),
    PIPELINE("Chuỗi bước", "AI thứ nhất làm trước, kết quả chuyển cho AI kế tiếp (Planner → Writer → Critic…)."),
    PARALLEL("Song song", "Tất cả AI trả lời độc lập cùng lúc; AI đầu tiên tổng hợp.")
}

data class WorkMessage(
    val id: String,
    val agentId: String?,
    val agentName: String,
    val text: String,
    val step: String = "",
    val isError: Boolean = false
)

/**
 * Orchestrates several AI agents. [respond] performs one model call (blocking work must be moved
 * off the main thread by the caller). Pure Kotlin so it can be unit tested with fake responders.
 */
class WorkroomEngine(private val respond: suspend (AgentProfile, String) -> String) {

    suspend fun run(
        goal: String,
        agents: List<AgentProfile>,
        mode: WorkMode,
        rounds: Int,
        onThinking: (Set<String>) -> Unit,
        onMessage: (WorkMessage) -> Unit
    ) {
        require(goal.isNotBlank()) { "Hãy nhập mục tiêu cho đội AI." }
        require(agents.size >= 2) { "Cần ít nhất 2 AI trong Workroom." }
        try {
            when (mode) {
                WorkMode.DEBATE -> debate(goal, agents, rounds.coerceIn(1, 4), onThinking, onMessage)
                WorkMode.PIPELINE -> pipeline(goal, agents, onThinking, onMessage)
                WorkMode.PARALLEL -> parallel(goal, agents, onThinking, onMessage)
            }
        } finally {
            onThinking(emptySet())
        }
    }

    private suspend fun ask(agent: AgentProfile, prompt: String, step: String): WorkMessage = try {
        val text = respond(agent, prompt).trim().ifBlank { "(AI trả về nội dung rỗng)" }
        WorkMessage(UUID.randomUUID().toString(), agent.id, agent.name, text, step)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        WorkMessage(UUID.randomUUID().toString(), agent.id, agent.name, e.message ?: "Lỗi không rõ", step, isError = true)
    }

    private suspend fun debate(
        goal: String, agents: List<AgentProfile>, rounds: Int,
        onThinking: (Set<String>) -> Unit, onMessage: (WorkMessage) -> Unit
    ) {
        val transcript = mutableListOf<WorkMessage>()
        val total = rounds * agents.size
        var n = 0
        for (round in 1..rounds) {
            for (agent in agents) {
                n++
                val prompt = buildString {
                    appendLine("MỤC TIÊU CHUNG: $goal")
                    appendLine()
                    if (transcript.isEmpty()) appendLine("Bạn là người phát biểu đầu tiên.")
                    else {
                        appendLine("CÁC Ý KIẾN TRƯỚC ĐÓ:")
                        appendLine(render(transcript))
                    }
                    appendLine()
                    appendLine("Bạn là ${agent.name} (${agent.role}). Lượt $round/$rounds.")
                    append(
                        if (n == total) "Hãy tổng hợp và chốt phương án cuối cùng, rõ ràng, có thể hành động ngay."
                        else "Hãy bổ sung, phản biện hoặc cải thiện ý kiến trước. Tối đa khoảng 180 từ, không lặp lại."
                    )
                }
                onThinking(setOf(agent.id))
                val message = ask(agent, prompt, "Vòng $round")
                onMessage(message)
                if (!message.isError) transcript += message
            }
        }
    }

    private suspend fun pipeline(
        goal: String, agents: List<AgentProfile>,
        onThinking: (Set<String>) -> Unit, onMessage: (WorkMessage) -> Unit
    ) {
        var previous: String? = null
        for ((i, agent) in agents.withIndex()) {
            val prompt = buildString {
                appendLine("MỤC TIÊU: $goal")
                appendLine()
                appendLine("Bạn là bước ${i + 1}/${agents.size}: ${agent.name} (${agent.role}).")
                if (previous == null) append("Hãy bắt đầu thực hiện.")
                else {
                    appendLine("KẾT QUẢ BƯỚC TRƯỚC:")
                    appendLine(previous!!.takeLast(MAX_CONTEXT))
                    append("Hãy tiếp tục và cải thiện từ kết quả này.")
                }
            }
            onThinking(setOf(agent.id))
            val message = ask(agent, prompt, "Bước ${i + 1}")
            onMessage(message)
            if (message.isError) break // later steps depend on this one
            previous = message.text
        }
    }

    private suspend fun parallel(
        goal: String, agents: List<AgentProfile>,
        onThinking: (Set<String>) -> Unit, onMessage: (WorkMessage) -> Unit
    ) {
        val pending = agents.map { it.id }.toMutableSet()
        onThinking(pending.toSet())
        val answers = coroutineScope {
            agents.map { agent ->
                async {
                    val prompt = "MỤC TIÊU: $goal\n\nBạn là ${agent.name} (${agent.role}). Hãy trả lời độc lập, tối đa khoảng 200 từ."
                    val message = ask(agent, prompt, "Độc lập")
                    pending.remove(agent.id)
                    onThinking(pending.toSet())
                    onMessage(message)
                    message
                }
            }.awaitAll()
        }
        val good = answers.filter { !it.isError }
        if (good.isEmpty()) return
        val lead = agents.first()
        onThinking(setOf(lead.id))
        val prompt = buildString {
            appendLine("MỤC TIÊU: $goal")
            appendLine()
            appendLine("CÁC CÂU TRẢ LỜI ĐỘC LẬP:")
            appendLine(render(good))
            appendLine()
            append("Bạn là ${lead.name}. Hãy tổng hợp thành một kết quả cuối cùng tốt nhất, nêu rõ điểm đồng thuận và khác biệt.")
        }
        onMessage(ask(lead, prompt, "Tổng hợp"))
    }

    private fun render(list: List<WorkMessage>): String =
        list.joinToString("\n\n") { "[${it.agentName}] ${it.text}" }.takeLast(MAX_CONTEXT)

    private companion object {
        const val MAX_CONTEXT = 6000
    }
}
