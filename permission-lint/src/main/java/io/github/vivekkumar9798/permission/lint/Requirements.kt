package io.github.vivekkumar9798.permission.lint

/**
 * What each Permission constant needs in the manifest, read from requirements.txt.
 * That file is generated from the library's catalog by LintTableTest in :permission.
 */
internal object Requirements {
    sealed class Entry

    /** For each effective API level, every listed permission must be declared. */
    class Runtime(val byLevel: Map<Int, List<String>>) : Entry() {
        fun at(level: Int): List<String> = byLevel[level.coerceIn(byLevel.keys.min(), byLevel.keys.max())].orEmpty()
    }

    /** At least one of these must be declared. */
    class Special(val anyOf: List<String>) : Entry()

    class Group(val members: List<String>) : Entry()

    val entries: Map<String, Entry> by lazy { parse(load()) }

    val maxLevel: Int by lazy { entries.values.filterIsInstance<Runtime>().maxOf { it.byLevel.keys.max() } }

    private fun load(): String {
        val stream = Requirements::class.java.getResourceAsStream("requirements.txt")
            ?: error("requirements.txt is missing from the VRPermission lint jar")
        return stream.bufferedReader().use { it.readText() }
    }

    internal fun parse(text: String): Map<String, Entry> = text.lineSequence()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .associate { line ->
            val parts = line.split(' ')
            val name = parts[1]
            name to when (parts[0]) {
                "runtime" -> Runtime(
                    parts.drop(2).flatMap { range ->
                        val (levels, permissions) = range.split('=', limit = 2)
                        val (from, to) = levels.split('-').map(String::toInt)
                        val required = permissions.split(',').filter(String::isNotEmpty)
                        (from..to).map { it to required }
                    }.toMap(),
                )
                "special" -> Special(parts[2].split(','))
                "group" -> Group(parts[2].split(','))
                else -> error("Unknown requirements line: $line")
            }
        }
}
