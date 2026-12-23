package sk.peghunter.app

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object Catalog {
    fun parse(tsv: String): List<Car> = tsv.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
        val f = line.split('\t')
        val year = f.getOrNull(1)?.toIntOrNull()
        if (f.size < 12 || year == null) return@mapNotNull null
        Car(
            id = f[0], year = year, name = f[2],
            rarity = runCatching { Rarity.valueOf(f[3]) }.getOrDefault(Rarity.MAINLINE),
            toy = f[4], number = f[5], series = f[6], seriesNo = f[7], case = f[8], color = f[9],
            usd = f[10].toDoubleOrNull(), note = f[11], image = f.getOrElse(12) { "" },
        )
    }.toList()

    fun write(cars: List<Car>): String = cars.joinToString("\n") { c ->
        listOf(
            c.id, c.year.toString(), c.name, c.rarity.name, c.toy, c.number, c.series, c.seriesNo,
            c.case, c.color, c.usd?.toString() ?: "", c.note, c.image,
        ).joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }
    }

    /**
     * Joins the bundled list (prices, rarity) with cars downloaded from the wiki.
     * Bundled ids always survive, so the collection keeps pointing at the same car.
     */
    fun merge(bundled: List<Car>, synced: List<Car>): List<Car> {
        val out = LinkedHashMap<String, Car>()
        bundled.forEach { out[it.id] = it }
        val byToy = bundled.filter { it.toy.isNotEmpty() }.associateBy { it.year to it.toy }
        fun plain(c: Car) = Matcher.fold(c.name).filter { it.isLetterOrDigit() }
        // Sources write names and codes a little differently, so number and name are tried too.
        val byNumber = bundled.filter { it.number.isNotEmpty() }.groupBy { Triple(it.year, it.number, it.rarity) }
        val byName = bundled.groupBy { Triple(it.year, plain(it), it.rarity) }
        for (s in synced) {
            val hunt = s.rarity == Rarity.STH || s.rarity == Rarity.TH
            fun List<Car>?.fitting() = this?.firstOrNull { it.toy.isEmpty() || s.toy.isEmpty() || it.toy == s.toy || hunt }
            val b = (if (s.toy.isEmpty()) null else byToy[s.year to s.toy])
                ?: (if (s.number.isEmpty()) null else byNumber[Triple(s.year, s.number, s.rarity)].fitting())
                ?: byName[Triple(s.year, plain(s), s.rarity)].fitting()
            if (b == null) {
                out[s.id] = s
            } else {
                val cur = out.getValue(b.id)
                out[b.id] = cur.copy(
                    toy = cur.toy.ifEmpty { s.toy }, number = cur.number.ifEmpty { s.number },
                    series = cur.series.ifEmpty { s.series }, seriesNo = cur.seriesNo.ifEmpty { s.seriesNo },
                    image = cur.image.ifEmpty { s.image },
                )
            }
        }
        return out.values.toList()
    }
}

/** Reads the "List of YEAR Hot Wheels" tables from the community wiki (CC BY-SA). */
object WikiSync {
    val YEARS = (2027 downTo 2000).toList()

    fun url(year: Int) =
        "https://hotwheels.fandom.com/api.php?action=parse&page=List_of_${year}_Hot_Wheels&prop=text&format=json&formatversion=2&redirects=1"

    fun page(year: Int) = "https://hotwheels.fandom.com/wiki/List_of_${year}_Hot_Wheels"

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() || it == '#' }

    fun parse(year: Int, html: String): List<Car> {
        val out = LinkedHashMap<String, Car>()
        for (table in Jsoup.parse(html).select("table")) {
            val rows = table.select("tr").filter { it.closest("table") === table }
            val headerAt = rows.indexOfFirst { r -> r.children().any { norm(it.text()).contains("model") } }
            if (headerAt < 0) continue
            val head = rows[headerAt].children().map { norm(it.text()) }
            val iToy = head.indexOfFirst { it.startsWith("toy") }
            val iNum = head.indexOfFirst { it.startsWith("col") && !it.startsWith("color") }
            val iName = head.indexOfFirst { it.contains("model") }
            val iSeries = head.indexOfFirst { it == "series" }
            val iSeriesNo = head.indexOfFirst { it.startsWith("series") && it != "series" }
            // Row- and column-spanning cells are carried down so the columns stay aligned.
            val carry = HashMap<Int, Pair<Element, Int>>()
            for (r in rows.drop(headerAt + 1)) {
                val cells = ArrayList<Element>()
                val src = ArrayDeque(r.children().toList())
                while (cells.size < head.size) {
                    val c = carry[cells.size]
                    if (c != null) {
                        if (c.second > 1) carry[cells.size] = c.first to c.second - 1 else carry.remove(cells.size)
                        cells.add(c.first); continue
                    }
                    val e = src.removeFirstOrNull() ?: break
                    val rs = e.attr("rowspan").toIntOrNull() ?: 1
                    val cs = (e.attr("colspan").toIntOrNull() ?: 1).coerceIn(1, head.size)
                    repeat(cs) {
                        if (rs > 1) carry[cells.size] = e to rs - 1
                        cells.add(e)
                    }
                }
                fun cell(i: Int) = cells.getOrNull(i)?.text()?.trim().orEmpty()
                val rawName = cell(iName)
                if (rawName.isEmpty() || norm(rawName).contains("modelname")) continue
                val toy = cell(iToy).uppercase().take(12).trim()
                val whole = r.text().lowercase()
                val rarity = when {
                    "super treasure hunt" in whole -> Rarity.STH
                    "treasure hunt" in whole -> Rarity.TH
                    else -> Rarity.MAINLINE
                }
                val name = rawName.replace(Regex("(?i)\\(?\\s*(super )?treasure hunt\\s*\\)?"), "").trim()
                if (name.isEmpty()) continue
                val number = cell(iNum).substringBefore('/').filter { it.isDigit() }.trimStart('0')
                val img = r.selectFirst("img")?.let { i ->
                    i.attr("data-src").ifEmpty { i.attr("src") }
                }?.takeIf { it.startsWith("https://static.wikia.nocookie.net/") && "not_available" !in it.lowercase() }
                    ?.replace(Regex("/scale-to-width-down/\\d+"), "/scale-to-width-down/400").orEmpty()
                val key = toy.ifEmpty { "$number-${rarity.name}-${norm(name)}" }
                val id = "$year-$key"
                if (id !in out) out[id] = Car(
                    id, year, name, rarity, toy, number,
                    cell(iSeries).replace(Regex("(?i)(super )?treasure hunt|new in mainline|\\bTBD\\b"), "").trim(),
                    cell(iSeriesNo).takeIf { c -> c.any(Char::isDigit) }.orEmpty(), image = img,
                )
            }
        }
        return out.values.toList()
    }
}

object WikiPage {
    fun html(response: String): String =
        ((json.parseToJsonElement(response) as? kotlinx.serialization.json.JsonObject)
            ?.get("parse") as? kotlinx.serialization.json.JsonObject)
            ?.get("text")?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
            ?: throw java.io.IOException("Page not found")
}
