package io.github.vivekkumar9798.permission.platform

internal object RuntimeRequestGate {
    private var owner: String? = null
    private val waiting = ArrayDeque<Pair<String, () -> Unit>>()

    fun launch(id: String, block: () -> Unit) {
        if (owner == null || owner == id) {
            owner = id
            run(id, block)
        } else {
            waiting.removeAll { it.first == id }
            waiting.addLast(id to block)
        }
    }

    fun release(id: String) {
        waiting.removeAll { it.first == id }
        if (owner != id) return
        owner = null
        val (next, block) = waiting.removeFirstOrNull() ?: return
        owner = next
        run(next, block)
    }

    fun isWaiting(id: String): Boolean = waiting.any { it.first == id }

    private fun run(id: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            release(id)
            throw e
        }
    }

    internal fun reset() {
        owner = null
        waiting.clear()
    }
}
