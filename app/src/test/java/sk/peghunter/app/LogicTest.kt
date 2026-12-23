package sk.peghunter.app

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class LogicTest {
    private val cars = Catalog.parse(File("src/main/assets/catalog.tsv").readText())
    private val matcher = Matcher(cars)

    @Test fun catalogueIsSound() {
        assertTrue(cars.size > 300)
        assertEquals(cars.size, cars.map { it.id }.toSet().size)
        assertTrue(cars.all { it.name.isNotBlank() && it.year in 1968..2027 })
        assertEquals(15, cars.count { it.year == 2026 && it.rarity == Rarity.STH })
        assertEquals(15, cars.count { it.year == 2026 && it.rarity == Rarity.TH })
        assertEquals(cars, Catalog.parse(Catalog.write(cars)))
    }

    @Test fun codeTellsSuperFromRegular() {
        assertEquals(Rarity.STH, matcher.match("HOT WHEELS '64 LINCOLN CONTINENTAL JPD26-N7C5").first().car.rarity)
        assertEquals(Rarity.MAINLINE, matcher.match("HOT WHEELS '64 LINCOLN CONTINENTAL JNY14-N7C5").first().car.rarity)
    }

    @Test fun ocrMistakesInCodeAreRepaired() {
        assertEquals("Ferrari F40 Competizione", matcher.byCode("JJMI7").single().name)
        assertTrue(matcher.byCode("HOT WHEELS SCALE COLLECT 1:64").isEmpty())
    }

    @Test fun nameAndNumber() {
        val m = matcher.match("Hot Wheels\nFERRARl\nFERRARI F40 COMPETIZIONE\n3/5  63/250").first()
        assertEquals("2026-JJM17", m.car.id)
        assertFalse(m.byCode)
        assertTrue(matcher.match("for ages 3 and up, made in Malaysia").isEmpty())
        assertEquals("Lamborghini Huracán LP 620-2 Super Trofeo", matcher.match("LAMBORGHINI HURACAN LP 620-2 SUPER TROFEO").first().car.name)
    }

    @Test fun yearHelps() {
        assertEquals(2020, matcher.match("Mazda RX-7", 2020).first().car.year)
    }

    @Test fun wikiTable() {
        val html = """<table class="wikitable"><tbody>
          <tr><th>Toy #</th><th>Col.#</th><th>Model Name</th><th>Series</th><th>Series #</th><th>Photo</th></tr>
          <tr><td>JJM17</td><td>063</td><td><a>Ferrari F40 Competizione</a><br><b>Super Treasure Hunt</b></td><td rowspan="2">TBD Ferrari Super Treasure Hunt</td><td>3/5</td>
            <td><img src="data:image/gif;base64,x" data-src="https://static.wikia.nocookie.net/hotwheels/images/a/ab/F40.jpg/revision/latest/scale-to-width-down/75?cb=1"></td></tr>
          <tr><td>JJK01</td><td>064</td><td>Some Car (2nd Color)</td><td>4/5</td><td><img src="https://static.wikia.nocookie.net/hotwheels/images/9/9a/Image_Not_Available.jpg"></td></tr>
        </tbody></table>"""
        val got = WikiSync.parse(2026, html)
        assertEquals(2, got.size)
        assertEquals("Ferrari F40 Competizione", got[0].name)
        assertEquals(Rarity.STH, got[0].rarity)
        assertEquals(Rarity.MAINLINE, got[1].rarity)
        assertEquals("63", got[0].number)
        assertTrue(got[0].image.contains("/scale-to-width-down/400?"))
        assertEquals("Ferrari", got[0].series)
        assertEquals("4/5", got[1].seriesNo)
        assertEquals("", got[1].image)

        val merged = Catalog.merge(cars, got)
        assertEquals(cars.size + 1, merged.size)
        val f40 = merged.first { it.id == "2026-JJM17" }
        assertEquals(153.0, f40.usd!!, 0.0)
        assertTrue(f40.image.isNotEmpty())
        val again = Catalog.merge(cars, listOf(Car("2026-x", 2026, "Ferrari F-40 Competizione", Rarity.STH, number = "63")))
        assertEquals(cars.size, again.size)
        assertEquals("Hi", WikiPage.html("""{"parse":{"title":"x","text":"Hi"}}"""))
    }

    @Test fun pricing() {
        val s = Settings(rates = mapOf("USD" to 1.25, "CZK" to 25.0))
        val f40 = cars.first { it.id == "2026-JJM17" }
        assertEquals(122.4, Pricing.of(f40, Pack.CARD, s).mid, 0.01)
        assertEquals(73.44, Pricing.of(f40, Pack.LOOSE, s).mid, 0.01)
        assertEquals(61.2, Pricing.dealer(Pricing.of(f40, Pack.CARD, s), s), 0.01)
        assertEquals(Basis.CLASS, Pricing.of(cars.first { it.rarity == Rarity.TH }, Pack.CARD, s).basis)
        assertEquals(10.0, Pricing.of(f40, Pack.CARD, s, 10.0).mid, 0.0)
        assertEquals("12,50 €", Pricing.format(12.5, s, Lang.SK))
        assertEquals("€12.50", Pricing.format(12.5, s, Lang.EN))
        assertEquals(4.0, Pricing.toEur(100.0, s.copy(currency = "CZK")), 0.001)
        assertEquals(12.5, parseAmount("12,50")!!, 0.0)
        assertNull(parseAmount("abc")); assertNull(parseAmount("-3")); assertNull(parseAmount("NaN"))
    }

    @Test fun checkerVerdicts() {
        assertEquals(Verdict.SUPER, verdict(listOf(true, true, true, false)))
        assertEquals(Verdict.TH, verdict(listOf(false, false, false, true)))
        assertEquals(Verdict.PREMIUM, verdict(listOf(true, false, false, false)))
        assertEquals(Verdict.PLAIN, verdict(listOf(false, false, false, false)))
        assertEquals(Verdict.UNSURE, verdict(listOf(false, true, true, false)))
    }

    @Test fun feeds() {
        val n = News.parse("X", """<?xml version="1.0"?><rss><channel><item><title><![CDATA[Cars &amp; more]]></title><link>https://a.b/c</link><pubDate>Wed, 16 Dec 2026 10:00:00 +0000</pubDate></item><item><title>No link</title></item></channel></rss>""").single()
        assertEquals("Cars & more", n.title)
        assertEquals("https://a.b/c", n.link)
        assertTrue(n.timeMs > 0)
        val (d, r) = Rates.parse("<Cube time='2026-12-22'><Cube currency='USD' rate='1.1712'/><Cube currency='CZK' rate='24.3'/><Cube currency='JPY' rate='180'/></Cube>")
        assertEquals("2026-12-22", d)
        assertEquals(mapOf("USD" to 1.1712, "CZK" to 24.3), r)
        assertEquals("2026-12-22" to mapOf("CZK" to 24.3, "USD" to 1.07),
            Rates.parseMirror("""{"amount":1.0,"base":"EUR","date":"2026-12-22","rates":{"CZK":24.3,"USD":1.07}}"""))
    }

    @Test fun aiAnswer() {
        val inner = """```json\n{\"name\":\"Porsche 935\",\"release_year\":2023,\"series\":\"x\",\"toy_code\":null,\"collector_number\":\"223/250\",\"color\":\"Blue\",\"rarity\":\"sth\",\"confidence\":88,\"price_low_eur\":40,\"price_high_eur\":null,\"reason\":\"ok\"}\n```"""
        val a = Gemini.parse("""{"candidates":[{"content":{"parts":[{"text":"$inner"}]}}]}""")
        assertEquals("Porsche 935", a.name); assertEquals(2023, a.year); assertEquals("", a.toy)
        assertEquals(Rarity.STH, a.rarity); assertEquals(88, a.confidence); assertNull(a.highEur)
        assertEquals("Porsche 935", matcher.match("${a.toy} ${a.name} ${a.number}", a.year).first().car.name)
        assertTrue(Gemini.request("QUJD", Lang.SK).contains("inline_data"))
    }

    @Test fun backupRoundTrip() {
        val g = Garage(listOf(Owned("1", cars[0], 2, Pack.LOOSE, 3.5)), listOf(Wish(cars[1], 9.0)), barcodes = mapOf("1" to "2"))
        assertEquals(g, json.decodeFromString<Garage>(json.encodeToString(g)))
    }

    /** Runs only on request: checks that the public sources still answer in the expected format. */
    @Test fun liveSources() {
        assumeTrue(System.getProperty("live") == "1")
        fun check(n: String, f: () -> String) = println("LIVE $n: " + runCatching(f).getOrElse { "FAILED ${it.message?.take(120)}" })
        check("ECB") { Rates.parse(Http.send(Rates.URL)).toString() }
        News.FEEDS.forEach { (s, u) -> check(s) { News.parse(s, Http.send(u)).let { "${it.size} items, dated ${it.count { i -> i.timeMs > 0 }}" } } }
        listOf(2027, 2026, 2025, 2014, 2012, 2007).forEach { y ->
            check("Wiki $y") { WikiSync.parse(y, WikiPage.html(Http.send(WikiSync.url(y)))).let { c -> "${c.size} cars, ${c.count { it.image.isNotEmpty() }} photos, ${c.count { it.toy.isNotEmpty() }} codes, ${c.count { it.rarity == Rarity.STH }} Supers, ${c.count { it.rarity == Rarity.TH }} hunts; after joining ${Catalog.merge(cars, c).count { it.year == y && it.rarity == Rarity.STH }} Supers, ${Catalog.merge(cars, c).count { it.year == y && it.rarity == Rarity.TH }} hunts" } }
        }
    }
}
