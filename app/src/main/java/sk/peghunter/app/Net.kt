package sk.peghunter.app

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.addJsonObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

class HttpError(val code: Int, body: String) : IOException("HTTP $code $body")

object Http {
    private const val MAX = 12 * 1024 * 1024

    fun send(url: String, body: String? = null, headers: Map<String, String> = emptyMap()): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            c.setRequestProperty("User-Agent", "PegHunter/1.0 (Android; diecast collector app)")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            if (code !in 200..299) {
                throw HttpError(code, c.errorStream?.use { it.readBytes().decodeToString().take(300) }.orEmpty())
            }
            return c.inputStream.use { s ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX) throw IOException("Response too large")
                }
                out.toString("UTF-8")
            }
        } finally {
            c.disconnect()
        }
    }
}

@Serializable
data class NewsItem(val title: String, val link: String, val source: String, val timeMs: Long, val summary: String = "")

object News {
    val FEEDS = listOf(
        "HW Headline" to "https://hwheadline.com/rss/",
        "Orange Track Diecast" to "https://orangetrackdiecast.com/feed/",
        "Diecast Society" to "https://diecastsociety.com/feed/",
    )

    fun parse(source: String, xml: String): List<NewsItem> =
        Jsoup.parse(xml, "", Parser.xmlParser()).select("item").mapNotNull { e ->
            val title = Parser.unescapeEntities(e.selectFirst("title")?.text().orEmpty(), false).trim()
            val link = e.selectFirst("link")?.text().orEmpty().trim()
            if (title.isEmpty() || !link.startsWith("http")) return@mapNotNull null
            NewsItem(title, link, source, date(e.selectFirst("pubDate")?.text().orEmpty()))
        }

    private fun date(s: String): Long = runCatching {
        java.time.ZonedDateTime.parse(s.trim(), java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
            .toInstant().toEpochMilli()
    }.getOrDefault(0)
}

object Rates {
    const val URL = "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"

    /** The same ECB rates as JSON. Some phones do not trust the certificate of the ECB site itself. */
    const val MIRROR = "https://api.frankfurter.dev/v1/latest?base=EUR&symbols=USD,CZK"

    fun load(): Pair<String, Map<String, Double>> =
        runCatching { parse(Http.send(URL)) }.getOrElse { parseMirror(Http.send(MIRROR)) }

    fun parseMirror(body: String): Pair<String, Map<String, Double>> {
        val o = json.parseToJsonElement(body).jsonObject
        val m = o.getValue("rates").jsonObject.mapValues { it.value.jsonPrimitive.doubleOrNull ?: 0.0 }.filterValues { it > 0 }
        if ("USD" !in m) throw IOException("No rates in response")
        return o["date"]?.jsonPrimitive?.contentOrNull.orEmpty() to m
    }

    fun parse(xml: String): Pair<String, Map<String, Double>> {
        val date = Regex("time=['\"]([0-9]{4}-[0-9]{2}-[0-9]{2})['\"]").find(xml)?.groupValues?.get(1).orEmpty()
        val m = Regex("currency=['\"]([A-Z]{3})['\"]\\s+rate=['\"]([\\d.]+)['\"]").findAll(xml)
            .associate { it.groupValues[1] to it.groupValues[2].toDouble() }
            .filterKeys { it == "USD" || it == "CZK" }.filterValues { it > 0 }
        if ("USD" !in m) throw IOException("No rates in response")
        return date to m
    }
}

data class AiResult(
    val name: String, val year: Int?, val series: String, val toy: String, val number: String,
    val color: String, val rarity: Rarity, val confidence: Int,
    val lowEur: Double?, val highEur: Double?, val reason: String,
)

/** Photo recognition with the user's own Google Gemini key. */
object Gemini {
    const val DEFAULT_MODEL = "gemini-3.8-flash"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

    private fun prompt(l: Lang) = """
        You are an expert on 1:64 Hot Wheels and other diecast cars. Identify the toy car in the photo.
        Read any printed text first: the card, the toy code (such as JJM17), the collector number (such as 63/250) and the base.
        The year on the base is the casting copyright year, not the release year.
        Call it "STH" only if you can see Spectraflame paint together with rubber Real Riders tyres, or a TH logo with them.
        Call it "TH" only if a flame-in-circle Treasure Hunt symbol is visible. If unsure, use "MAINLINE".
        If it is not a toy car or you cannot tell, use an empty name and confidence 0. Never guess a toy code you cannot read.
        Answer with one JSON object only, with these keys:
        name (casting name in English), release_year (number or null), series, toy_code, collector_number, color,
        rarity (one of MAINLINE, PREMIUM, TH, CHASE, RLC, STH, GRAIL), confidence (0-100),
        price_low_eur, price_high_eur (rough resale estimate as numbers or null),
        reason (at most two sentences on how you recognised it, in ${if (l == Lang.SK) "Slovak" else "English"}).
    """.trimIndent()

    fun request(jpegBase64: String, l: Lang): String = buildJsonObject {
        putJsonArray("contents") {
            addJsonObject {
                putJsonArray("parts") {
                    addJsonObject { put("text", prompt(l)) }
                    addJsonObject {
                        putJsonObject("inline_data") { put("mime_type", "image/jpeg"); put("data", jpegBase64) }
                    }
                }
            }
        }
        putJsonObject("generationConfig") { put("response_mime_type", "application/json") }
    }.toString()

    fun identify(jpegBase64: String, key: String, model: String, l: Lang): AiResult {
        val body = request(jpegBase64, l)
        fun call(m: String) = Http.send(
            "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent", body,
            mapOf("x-goog-api-key" to key),
        )
        val res = try {
            call(model)
        } catch (e: HttpError) {
            // Model retired, busy or over its free limit: try the lighter one once.
            if (e.code in listOf(404, 429, 500, 503) && model != FALLBACK_MODEL) call(FALLBACK_MODEL) else throw e
        }
        return parse(res)
    }

    fun parse(response: String): AiResult {
        val parts = json.parseToJsonElement(response).jsonObject["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: throw IOException("Empty answer")
        val text = parts.mapNotNull { p ->
            p.jsonObject.takeIf { it["thought"]?.jsonPrimitive?.contentOrNull != "true" }?.get("text")?.jsonPrimitive?.contentOrNull
        }.joinToString("")
        val a = text.indexOf('{')
        val b = text.lastIndexOf('}')
        if (a < 0 || b <= a) throw IOException("Unreadable answer")
        val o: JsonObject = json.parseToJsonElement(text.substring(a, b + 1)).jsonObject
        fun str(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        fun num(k: String) = (o[k] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
        return AiResult(
            name = str("name"), year = num("release_year")?.toInt()?.takeIf { it in 1968..2100 },
            series = str("series"), toy = str("toy_code").uppercase(), number = str("collector_number"),
            color = str("color"),
            rarity = runCatching { Rarity.valueOf(str("rarity").uppercase()) }.getOrDefault(Rarity.MAINLINE),
            confidence = (num("confidence") ?: 0.0).toInt().coerceIn(0, 100),
            lowEur = num("price_low_eur"), highEur = num("price_high_eur"), reason = str("reason"),
        )
    }
}
