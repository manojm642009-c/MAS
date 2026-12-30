package ai.antigem.data.context

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Native multi-thread context, intent classification, and open-task tracker for MAS.
 *
 * Implements the 7 continuity behaviors locally per conversation:
 * 1. Every message is interpreted in context (history, saved memory, active threads, standing rules).
 * 2. Subjects are separated into distinct threads with their own pending details.
 * 3. Every message is classified as CONTINUATION, CORRECTION, NEW_TASK, or QUESTION.
 * 4. Parallel/background work runs without blocking the chat and reports back separately.
 * 5. Important facts, niches, preferences, and pending decisions persist via Agent Memory.
 * 6. Open tasks stay tracked until an actual result (link/file/numbers/blocker) reaches the user.
 * 7. Interruptions adjust direction or spawn parallel work instead of silently cancelling open tasks.
 */
object MasContextOrchestrator {

    enum class MessageIntent(val label: String) {
        CONTINUATION("Continuation"),
        CORRECTION("Correction"),
        NEW_TASK("New task"),
        QUESTION("Question"),
    }

    enum class TrackStatus { OPEN, RUNNING, BLOCKED, DONE }

    data class SubjectThread(
        val id: String = UUID.randomUUID().toString().take(8),
        val topic: String,
        val lastMessage: String,
        val pendingNote: String = "",
        val status: TrackStatus = TrackStatus.OPEN,
        val updatedAtMs: Long = System.currentTimeMillis(),
    )

    data class OpenTask(
        val id: String = UUID.randomUUID().toString().take(8),
        val threadId: String,
        val title: String,
        val status: TrackStatus = TrackStatus.OPEN,
        val startedAtMs: Long = System.currentTimeMillis(),
        val updatedAtMs: Long = System.currentTimeMillis(),
    )

    data class ChatLedger(
        val threads: List<SubjectThread> = emptyList(),
        val tasks: List<OpenTask> = emptyList(),
        val activeThreadId: String? = null,
    )

    private const val PREF_NAME = "mas_orchestrator"
    private const val KEY_LEDGERS = "ledgers"
    private const val MAX_CHATS = 120
    private const val MAX_THREADS_PER_CHAT = 12
    private const val MAX_TASKS_PER_CHAT = 16

    private val lock = Any()
    private var prefs: SharedPreferences? = null
    private val ledgers = LinkedHashMap<String, ChatLedger>()

    private val _activeTaskCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    /** Map of chatId -> count of open/running/blocked tasks awaiting delivery. */
    val activeTaskCounts: StateFlow<Map<String, Int>> = _activeTaskCounts.asStateFlow()

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "this", "that", "from", "have", "what", "when", "where",
        "your", "about", "into", "then", "also", "just", "make", "need", "want", "please",
        "can", "you", "will", "should", "could", "would", "there", "here", "some", "more",
        "it", "is", "are", "was", "were", "be", "to", "of", "in", "on", "at", "by", "as", "or",
        "my", "me", "we", "our", "all", "any", "not", "but", "how", "why", "who", "did", "does"
    )

    private val CORRECTION_CUES = listOf(
        "instead", "actually", "change ", "wrong", "make it ", "switch to", "replace ",
        "not like that", "don't ", "do not ", "should be ", "better to", "rather than",
        "move it", "moving ", "fix the ", "update the ", "modify ", "adjust ", "wait,"
    )

    private val CONTINUATION_CUES = setOf(
        "continue", "go ahead", "proceed", "keep going", "next", "resume", "do it", "post it",
        "send it", "build it", "run it", "finish", "yes", "yep", "yeah", "ok", "okay", "sure",
        "approved", "retry", "carry on", "start it", "go on", "done"
    )

    private val QUESTION_STARTERS = listOf(
        "what ", "what's ", "whats ", "how ", "why ", "when ", "where ", "who ", "which ",
        "is ", "are ", "did ", "does ", "do ", "can ", "could ", "would ", "status", "check if",
        "show me ", "tell me ", "explain "
    )

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            runCatching {
                val root = JSONObject(p.getString(KEY_LEDGERS, "{}") ?: "{}")
                root.keys().forEach { chatId ->
                    val o = root.optJSONObject(chatId) ?: return@forEach
                    val threads = parseThreads(o.optJSONArray("threads"))
                    val tasks = parseTasks(o.optJSONArray("tasks"))
                    val active = o.optString("activeThreadId").ifBlank { null }
                    ledgers[chatId] = ChatLedger(threads, tasks, active)
                }
            }
            prefs = p
            publishCountsLocked()
        }
    }

    /**
     * Compact standing rules injected via GlobalContext into every chat (once per chat/update).
     */
    fun standingRulesBlock(h: String = "##"): String = buildString {
        append("$h Context, threads, parallel work & memory rules\n")
        append("1. **Read every message in context**: interpret short follow-ups (like \"post it\" or \"continue\") using conversation history, saved memory, active threads, goals, and user preferences.\n")
        append("2. **Separate subjects into threads**: when the user discusses multiple subjects, keep each subject's names, numbers, links, decisions, and pending items separate. A new topic never erases an old one.\n")
        append("3. **Classify every message before acting**:\n")
        append("   - **Continuation**: keep progressing the same open task.\n")
        append("   - **Correction**: adjust the running/open task (time, style, target, rules) without restarting everything.\n")
        append("   - **New task**: start it separately without dropping open work.\n")
        append("   - **Question**: answer concisely, then return to open work.\n")
        append("4. **Run parallel work in the background**: long-running jobs must not block chat replies. Report each background job's result back in this chat even if the user moved to another topic.\n")
        append("5. **Persist what matters in memory**: save durable facts (niches, standing rules, preferences, pending decisions, important IDs/links) outside chat using memory blocks so details survive long chats, compaction, and restarts.\n")
        append("6. **Track open work until delivered**: a task is NOT DONE merely because it started or a tool ran. Keep it open until the actual deliverable (link, file, numbers, or honest blocker) reaches the user. Send separate **DONE** / **BLOCKED** updates for each parallel task.\n")
        append("7. **Interruptions don't cancel anything**: treat messages sent while work is running as direction or parallel requests—adjust active work if changed, or run alongside it. Never silently drop an earlier request.")
    }

    fun classify(text: String, hasOpenWork: Boolean, isRunning: Boolean): MessageIntent {
        val clean = text.trim()
        if (clean.isEmpty()) return MessageIntent.CONTINUATION
        val lower = clean.lowercase(Locale.ROOT)
        val bare = lower.trimEnd('.', '!', '?', ' ')

        if (bare in CONTINUATION_CUES || (clean.length <= 28 && hasOpenWork &&
                CONTINUATION_CUES.any { bare == it || bare.startsWith("$it ") })) {
            return MessageIntent.CONTINUATION
        }
        if (CORRECTION_CUES.any { lower.contains(it) }) {
            return if (hasOpenWork || isRunning) MessageIntent.CORRECTION else MessageIntent.NEW_TASK
        }
        if (clean.endsWith("?") || QUESTION_STARTERS.any { lower.startsWith(it) }) {
            return MessageIntent.QUESTION
        }
        val words = keywordsOf(lower)
        if (isRunning && words.size <= 12) return MessageIntent.CORRECTION
        return if (hasOpenWork && words.size <= 4) MessageIntent.CONTINUATION else MessageIntent.NEW_TASK
    }

    /**
     * Records an outgoing user message into the chat's thread & task ledger and returns
     * a concise hidden context note for the agent (never shown as user text).
     */
    fun recordAndBuildNote(
        chatId: String?,
        userText: String,
        isRunning: Boolean,
        backgroundRunningCount: Int,
    ): String? {
        val key = chatId?.takeIf { it.isNotBlank() } ?: return null
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("/")) return null
        val now = System.currentTimeMillis()

        val (intent, ledger, activeThread) = synchronized(lock) {
            val current = ledgers[key] ?: ChatLedger()
            val openOrRunning = current.tasks.any { it.status != TrackStatus.DONE } || current.threads.any { it.status != TrackStatus.DONE }
            val detected = classify(trimmed, openOrRunning, isRunning || backgroundRunningCount > 0)

            val threads = current.threads.toMutableList()
            val tasks = current.tasks.toMutableList()
            var activeId = current.activeThreadId

            val msgKeywords = keywordsOf(trimmed)
            val matchedThread = findMatchingThread(threads, msgKeywords)
            val snippet = trimmed.replace(Regex("\\s+"), " ").take(96)

            val chosenThread: SubjectThread = when (detected) {
                MessageIntent.CONTINUATION -> {
                    val base = threads.firstOrNull { it.id == activeId } ?: matchedThread ?: threads.maxByOrNull { it.updatedAtMs }
                    if (base != null) {
                        val updated = base.copy(
                            lastMessage = snippet,
                            status = if (isRunning || backgroundRunningCount > 0) TrackStatus.RUNNING else TrackStatus.OPEN,
                            updatedAtMs = now
                        )
                        replaceThread(threads, updated)
                        updated
                    } else {
                        val created = SubjectThread(topic = makeTopic(trimmed), lastMessage = snippet, status = TrackStatus.OPEN, updatedAtMs = now)
                        threads += created
                        created
                    }
                }
                MessageIntent.CORRECTION -> {
                    val base = matchedThread ?: threads.firstOrNull { it.id == activeId } ?: threads.maxByOrNull { it.updatedAtMs }
                    if (base != null) {
                        val updated = base.copy(
                            lastMessage = snippet,
                            pendingNote = "Adjusted: $snippet",
                            status = if (isRunning || backgroundRunningCount > 0) TrackStatus.RUNNING else TrackStatus.OPEN,
                            updatedAtMs = now
                        )
                        replaceThread(threads, updated)
                        updated
                    } else {
                        val created = SubjectThread(topic = makeTopic(trimmed), lastMessage = snippet, pendingNote = "Adjustment", status = TrackStatus.OPEN, updatedAtMs = now)
                        threads += created
                        created
                    }
                }
                MessageIntent.QUESTION -> {
                    matchedThread ?: threads.firstOrNull { it.id == activeId } ?: SubjectThread(
                        topic = makeTopic(trimmed),
                        lastMessage = snippet,
                        status = TrackStatus.OPEN,
                        updatedAtMs = now
                    ).also { threads += it }
                }
                MessageIntent.NEW_TASK -> {
                    if (matchedThread != null && overlapRatio(msgKeywords, keywordsOf(matchedThread.topic + " " + matchedThread.lastMessage)) >= 0.45f) {
                        val updated = matchedThread.copy(lastMessage = snippet, status = TrackStatus.OPEN, updatedAtMs = now)
                        replaceThread(threads, updated)
                        updated
                    } else {
                        val created = SubjectThread(
                            topic = makeTopic(trimmed),
                            lastMessage = snippet,
                            status = TrackStatus.OPEN,
                            updatedAtMs = now
                        )
                        threads += created
                        created
                    }
                }
            }
            activeId = chosenThread.id

            // Track open/parallel tasks without dropping prior ones
            when (detected) {
                MessageIntent.NEW_TASK -> {
                    val title = makeTopic(trimmed)
                    if (tasks.none { it.status != TrackStatus.DONE && it.title.equals(title, ignoreCase = true) }) {
                        tasks += OpenTask(
                            threadId = chosenThread.id,
                            title = title,
                            status = if (isRunning) TrackStatus.RUNNING else TrackStatus.OPEN,
                            startedAtMs = now,
                            updatedAtMs = now
                        )
                    }
                }
                MessageIntent.CORRECTION -> {
                    val idx = tasks.indexOfLast { it.threadId == chosenThread.id && it.status != TrackStatus.DONE }
                    if (idx >= 0) {
                        val old = tasks[idx]
                        tasks[idx] = old.copy(updatedAtMs = now, status = if (isRunning) TrackStatus.RUNNING else TrackStatus.OPEN)
                    }
                }
                MessageIntent.CONTINUATION -> {
                    val idx = tasks.indexOfLast { it.threadId == chosenThread.id && it.status != TrackStatus.DONE }
                    if (idx >= 0) {
                        val old = tasks[idx]
                        tasks[idx] = old.copy(updatedAtMs = now, status = if (isRunning) TrackStatus.RUNNING else TrackStatus.OPEN)
                    }
                }
                MessageIntent.QUESTION -> Unit
            }

            // Trim cleanly while prioritizing active/open items
            val trimmedThreads = threads.sortedByDescending { it.updatedAtMs }.take(MAX_THREADS_PER_CHAT)
            val trimmedTasks = tasks
                .sortedWith(compareBy<OpenTask> { it.status == TrackStatus.DONE }.thenByDescending { it.updatedAtMs })
                .take(MAX_TASKS_PER_CHAT)

            val updatedLedger = ChatLedger(trimmedThreads, trimmedTasks, activeId)
            ledgers.remove(key)
            ledgers[key] = updatedLedger
            while (ledgers.size > MAX_CHATS) ledgers.remove(ledgers.keys.first())
            persistLocked()
            publishCountsLocked()
            Triple(detected, updatedLedger, chosenThread)
        }

        val openTasks = ledger.tasks.filter { it.status != TrackStatus.DONE }
        val otherThreads = ledger.threads.filter { it.id != activeThread.id && it.status != TrackStatus.DONE }.take(4)

        // Only emit concise tracking metadata when helpful (always brief so tokens stay low)
        return buildString {
            append("[MAS turn context: intent=${intent.label}")
            append(" | active_thread=\"${activeThread.topic}\"")
            if (isRunning || backgroundRunningCount > 0) {
                append(" | interruption=true (do not cancel prior open work; background_jobs=$backgroundRunningCount)")
            }
            if (openTasks.isNotEmpty()) {
                append(" | open_tasks=")
                append(openTasks.take(6).joinToString("; ") { "\"${it.title}\" (${it.status.name.lowercase(Locale.ROOT)})" })
            }
            if (otherThreads.isNotEmpty()) {
                append(" | other_threads=")
                append(otherThreads.joinToString("; ") { "\"${it.topic}\"" })
            }
            append("]")
        }
    }

    /** Mark a conversation's running tasks back to OPEN (awaiting delivery) or DONE when finished cleanly. */
    fun onTurnFinished(chatId: String?, stillRunningBackground: Boolean) {
        val key = chatId?.takeIf { it.isNotBlank() } ?: return
        synchronized(lock) {
            val current = ledgers[key] ?: return
            if (stillRunningBackground) return
            val now = System.currentTimeMillis()
            val updatedTasks = current.tasks.map { t ->
                if (t.status == TrackStatus.RUNNING) t.copy(status = TrackStatus.OPEN, updatedAtMs = now) else t
            }
            val updatedThreads = current.threads.map { th ->
                if (th.status == TrackStatus.RUNNING) th.copy(status = TrackStatus.OPEN, updatedAtMs = now) else th
            }
            ledgers[key] = current.copy(threads = updatedThreads, tasks = updatedTasks)
            persistLocked()
            publishCountsLocked()
        }
    }

    fun markTaskDone(chatId: String, taskId: String) {
        synchronized(lock) {
            val current = ledgers[chatId] ?: return
            val now = System.currentTimeMillis()
            ledgers[chatId] = current.copy(
                tasks = current.tasks.map { if (it.id == taskId) it.copy(status = TrackStatus.DONE, updatedAtMs = now) else it }
            )
            persistLocked()
            publishCountsLocked()
        }
    }

    fun clearChat(chatId: String) {
        synchronized(lock) {
            if (ledgers.remove(chatId) != null) {
                persistLocked()
                publishCountsLocked()
            }
        }
    }

    private fun makeTopic(text: String): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim().trimEnd('.', ',', '!', '?')
        val words = cleaned.split(' ').filter { it.isNotBlank() }.take(7).joinToString(" ")
        return words.take(48).ifBlank { "General" }
    }

    private fun keywordsOf(text: String): Set<String> =
        text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9_]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()

    private fun overlapRatio(a: Set<String>, b: Set<String>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val hit = a.count { it in b }
        return hit.toFloat() / minOf(a.size, b.size).toFloat()
    }

    private fun findMatchingThread(threads: List<SubjectThread>, msgWords: Set<String>): SubjectThread? {
        if (msgWords.isEmpty()) return null
        return threads
            .map { th -> th to overlapRatio(msgWords, keywordsOf(th.topic + " " + th.lastMessage)) }
            .filter { it.second >= 0.4f }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun replaceThread(list: MutableList<SubjectThread>, updated: SubjectThread) {
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx >= 0) list[idx] = updated else list += updated
    }

    private fun publishCountsLocked() {
        _activeTaskCounts.value = ledgers.mapValues { (_, ledger) ->
            ledger.tasks.count { it.status == TrackStatus.RUNNING }
        }.filterValues { it > 0 }
    }

    private fun persistLocked() {
        val root = JSONObject()
        ledgers.forEach { (chatId, ledger) ->
            val o = JSONObject()
            o.put("activeThreadId", ledger.activeThreadId ?: "")
            val tArr = JSONArray()
            ledger.threads.forEach { th ->
                tArr.put(
                    JSONObject()
                        .put("id", th.id)
                        .put("topic", th.topic)
                        .put("lastMessage", th.lastMessage)
                        .put("pendingNote", th.pendingNote)
                        .put("status", th.status.name)
                        .put("updatedAtMs", th.updatedAtMs)
                )
            }
            val kArr = JSONArray()
            ledger.tasks.forEach { tk ->
                kArr.put(
                    JSONObject()
                        .put("id", tk.id)
                        .put("threadId", tk.threadId)
                        .put("title", tk.title)
                        .put("status", tk.status.name)
                        .put("startedAtMs", tk.startedAtMs)
                        .put("updatedAtMs", tk.updatedAtMs)
                )
            }
            o.put("threads", tArr)
            o.put("tasks", kArr)
            root.put(chatId, o)
        }
        prefs?.edit()?.putString(KEY_LEDGERS, root.toString())?.apply()
    }

    private fun parseThreads(arr: JSONArray?): List<SubjectThread> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            SubjectThread(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                topic = o.optString("topic").ifBlank { "General" },
                lastMessage = o.optString("lastMessage"),
                pendingNote = o.optString("pendingNote"),
                status = runCatching { TrackStatus.valueOf(o.optString("status")) }.getOrDefault(TrackStatus.OPEN),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }
    }

    private fun parseTasks(arr: JSONArray?): List<OpenTask> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            OpenTask(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                threadId = o.optString("threadId"),
                title = o.optString("title").ifBlank { "Task" },
                status = runCatching { TrackStatus.valueOf(o.optString("status")) }.getOrDefault(TrackStatus.OPEN),
                startedAtMs = o.optLong("startedAtMs", 0L),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }
    }
}
