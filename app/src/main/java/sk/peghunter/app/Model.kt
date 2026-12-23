package sk.peghunter.app

import kotlinx.serialization.Serializable

enum class Lang { EN, SK }

fun Lang.t(en: String, sk: String) = if (this == Lang.SK) sk else en

/** Rarity classes. The USD range is only a rough class estimate, used when no sourced price exists. */
enum class Rarity(val en: String, val sk: String, val stars: Int, val low: Double, val high: Double) {
    MAINLINE("Mainline", "Bežná séria", 1, 1.25, 4.0),
    PREMIUM("Premium", "Prémiová séria", 2, 6.0, 15.0),
    TH("Treasure Hunt", "Treasure Hunt", 3, 4.0, 15.0),
    CHASE("Chase", "Chase", 4, 25.0, 80.0),
    RLC("Red Line Club", "Red Line Club", 4, 30.0, 120.0),
    STH("Super Treasure Hunt", "Super Treasure Hunt", 4, 25.0, 100.0),
    GRAIL("Grail", "Svätý grál", 5, 1000.0, 10000.0);

    fun label(l: Lang) = l.t(en, sk)
}

@Serializable
data class Car(
    val id: String,
    val year: Int,
    val name: String,
    val rarity: Rarity = Rarity.MAINLINE,
    val toy: String = "",
    val number: String = "",
    val series: String = "",
    val seriesNo: String = "",
    val case: String = "",
    val color: String = "",
    val usd: Double? = null,
    val note: String = "",
    val image: String = "",
)

enum class Pack(val en: String, val sk: String, val factor: Double) {
    CARD("On card, mint", "V blistri, ako nové", 1.0),
    CARD_WORN("On card, damaged", "V blistri, poškodený", 0.75),
    LOOSE("Loose, mint", "Bez obalu, ako nové", 0.6),
    LOOSE_WORN("Loose, played with", "Bez obalu, hrané", 0.3);

    fun label(l: Lang) = l.t(en, sk)
}

@Serializable
data class Owned(
    val id: String,
    val car: Car,
    val qty: Int = 1,
    val pack: Pack = Pack.CARD,
    val paidEur: Double? = null,
    val myValueEur: Double? = null,
    val forTrade: Boolean = false,
    val note: String = "",
    val photo: String? = null,
    val addedMs: Long = 0,
)

@Serializable
data class Wish(val car: Car, val maxEur: Double? = null)

@Serializable
data class Garage(
    val owned: List<Owned> = emptyList(),
    val wishes: List<Wish> = emptyList(),
    val custom: List<Car> = emptyList(),
    /** Barcodes the user has linked to a car. */
    val barcodes: Map<String, String> = emptyMap(),
)

@Serializable
data class Settings(
    val lang: Lang? = null,
    val currency: String = "EUR",
    /** Units of each currency for one euro. */
    val rates: Map<String, Double> = mapOf("USD" to 1.07, "CZK" to 24.5),
    val ratesDate: String = "",
    val dealerPct: Int = 50,
    val dark: Boolean? = null,
    val model: String = Gemini.DEFAULT_MODEL,
)

enum class Basis { SOURCED, CLASS, MINE }

/** All amounts in euro. */
data class Price(val mid: Double, val low: Double, val high: Double, val basis: Basis)

object Pricing {
    fun of(car: Car, pack: Pack, s: Settings, mine: Double? = null): Price {
        if (mine != null) return Price(mine, mine, mine, Basis.MINE)
        val rate = s.rates["USD"]?.takeIf { it > 0 } ?: 1.07
        val factor = if (car.rarity == Rarity.GRAIL) 1.0 else pack.factor
        car.usd?.let { val v = it * factor / rate; return Price(v, v * 0.75, v * 1.25, Basis.SOURCED) }
        val lo = car.rarity.low * factor / rate
        val hi = car.rarity.high * factor / rate
        return Price(kotlin.math.sqrt(lo * hi), lo, hi, Basis.CLASS)
    }

    /** Highest sensible price when buying from a private seller. */
    fun buyUpTo(p: Price) = p.mid * 0.8

    /** What a shop or reseller would typically pay you. */
    fun dealer(p: Price, s: Settings) = p.mid * s.dealerPct / 100.0

    fun toEur(amount: Double, s: Settings) =
        if (s.currency == "EUR") amount else amount / (s.rates[s.currency] ?: 1.0)

    fun fromEur(eur: Double, s: Settings) =
        if (s.currency == "EUR") eur else eur * (s.rates[s.currency] ?: 1.0)

    fun format(eur: Double, s: Settings, l: Lang): String {
        val v = fromEur(eur, s)
        val loc = if (l == Lang.SK) java.util.Locale("sk", "SK") else java.util.Locale.UK
        val digits = if (kotlin.math.abs(v) < 20) 2 else 0
        val n = String.format(loc, "%,.${digits}f", v)
        return when (s.currency) {
            "USD" -> "$$n"
            "CZK" -> "$n Kč"
            else -> if (l == Lang.SK) "$n €" else "€$n"
        }
    }
}

/** Accepts both 12.50 and 12,50. */
fun parseAmount(s: String): Double? =
    s.trim().replace(" ", "").replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

enum class Verdict { SUPER, TH, PREMIUM, UNSURE, PLAIN }

/** Answers in order: rubber tyres, Spectraflame paint, TH letters, flame-in-circle symbol. */
fun verdict(a: List<Boolean>): Verdict {
    val (rubber, paint, th, flame) = a
    return when {
        rubber && paint && (th || flame) -> Verdict.SUPER
        !rubber && !paint && (th || flame) -> Verdict.TH
        rubber && !th && !flame -> Verdict.PREMIUM
        !rubber && !paint -> Verdict.PLAIN
        else -> Verdict.UNSURE
    }
}
