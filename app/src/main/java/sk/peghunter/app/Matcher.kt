package sk.peghunter.app

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ln

data class Match(val car: Car, val score: Double, val byCode: Boolean)

/** Finds catalogue cars from text printed on the card or the base of the car. */
class Matcher(private val cars: List<Car>) {
    private val tokens = cars.map { c -> words(c.name).distinct() }
    private val idf: Map<String, Double>
    private val byToy = cars.filter { it.toy.isNotEmpty() }.groupBy { it.toy }

    init {
        val df = HashMap<String, Int>()
        tokens.forEach { t -> t.forEach { df.merge(it, 1, Int::plus) } }
        idf = df.mapValues { ln(1.0 + cars.size.toDouble() / it.value) }
    }

    /** Exact toy codes only. Safe enough to use on a live camera picture. */
    fun byCode(text: String): List<Car> = codeCandidates(text).flatMap { byToy[it].orEmpty() }.distinct()

    fun match(text: String, year: Int? = null, limit: Int = 8): List<Match> {
        val coded = byCode(text).map { Match(it, 1.0, true) }
        val seen = words(text).toSet()
        if (seen.isEmpty()) return coded
        val hit = idf.keys.filterTo(HashSet()) { v -> v in seen || (v.length >= 5 && seen.any { near(v, it) }) }
        val numbers = Regex("(\\d{1,3})\\s*/\\s*(250|365|400|440)").findAll(text)
            .map { it.groupValues[1].trimStart('0') }.toSet()
        val named = cars.indices.mapNotNull { i ->
            val t = tokens[i]
            if (t.none { it.length >= 3 && it in hit && it.any(Char::isLetter) }) return@mapNotNull null
            val total = t.sumOf { idf.getValue(it) }
            val got = t.filter { it in hit }.sumOf { idf.getValue(it) }
            val share = got / total
            if (share < 0.6) return@mapNotNull null
            val c = cars[i]
            // A longer name that fits fully beats a short one that also fits.
            var s = 0.55 * share + 0.15 * (got / 25.0).coerceAtMost(1.0)
            if (c.number.isNotEmpty() && c.number in numbers) s += 0.25
            if (year != null) s += if (c.year == year) 0.15 else -0.1
            Match(c, s.coerceIn(0.0, 0.97), false)
        }.sortedWith(compareByDescending<Match> { it.score }.thenByDescending { it.car.year })
        return (coded + named).distinctBy { it.car.id }.take(limit)
    }

    companion object {
        private val STOP = setOf("the", "and", "of", "hot", "wheels", "custom", "mattel")

        fun fold(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

        fun words(s: String): List<String> =
            fold(s).replace(Regex("['’‘`]"), "").split(Regex("[^a-z0-9]+"))
                .filter { it.isNotEmpty() && it !in STOP && (it.length > 1 || it[0].isDigit()) }

        /** Codes look like JJM17 (new) or V5341 (old). Common OCR mix-ups such as O and 0 are repaired. */
        fun codeCandidates(text: String): List<String> =
            text.uppercase().split(Regex("[^A-Z0-9]+")).filter { it.length == 5 && it.any(Char::isDigit) }
                .flatMap { w ->
                    val modern = w.take(3).map(::toLetter).joinToString("") + w.drop(3).map(::toDigit).joinToString("")
                    listOf(w, modern).filter { Regex("[A-Z]{3}\\d{2}|[A-Z]\\d{4}").matches(it) }
                }.distinct()

        private fun toLetter(c: Char) = when (c) { '0' -> 'O'; '1' -> 'I'; '5' -> 'S'; '8' -> 'B'; '2' -> 'Z'; else -> c }
        private fun toDigit(c: Char) = when (c) { 'O', 'Q' -> '0'; 'I', 'L' -> '1'; 'S' -> '5'; 'B' -> '8'; 'Z' -> '2'; else -> c }

        /** True when two words differ by at most one letter. */
        fun near(a: String, b: String): Boolean {
            if (a == b) return true
            if (abs(a.length - b.length) > 1 || a.any(Char::isDigit) || b.any(Char::isDigit)) return false
            var i = 0
            while (i < a.length && i < b.length && a[i] == b[i]) i++
            return when {
                a.length == b.length -> a.substring(i + 1) == b.substring(i + 1)
                a.length > b.length -> a.substring(i + 1) == b.substring(i)
                else -> a.substring(i) == b.substring(i + 1)
            }
        }
    }
}
