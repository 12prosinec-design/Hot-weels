package sk.peghunter.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import sk.peghunter.app.*

val LocalLang = staticCompositionLocalOf { Lang.EN }

@Composable
@ReadOnlyComposable
fun tr(en: String, sk: String): String = LocalLang.current.t(en, sk)

val Gold = Color(0xFFF2B632)
val Ink = Color(0xFF14213D)

val Condensed = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Normal),
)

private val light = lightColorScheme(
    primary = Color(0xFFC93A06), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCCF), onPrimaryContainer = Color(0xFF3B1002),
    secondary = Color(0xFF1C5D85), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E6F2), onSecondaryContainer = Color(0xFF0A2A3E),
    background = Color(0xFFE6EBEF), onBackground = Ink,
    surface = Color(0xFFE6EBEF), onSurface = Ink,
    surfaceVariant = Color(0xFFD9E0E6), onSurfaceVariant = Color(0xFF47546B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFF3F6F8),
    outline = Color(0xFF7C889B), outlineVariant = Color(0xFFC5CED7),
)
private val dark = darkColorScheme(
    primary = Color(0xFFFF8A5C), onPrimary = Color(0xFF3B1002),
    primaryContainer = Color(0xFF6E2407), onPrimaryContainer = Color(0xFFFFDCCF),
    secondary = Color(0xFF8CC4E6), onSecondary = Color(0xFF0A2A3E),
    secondaryContainer = Color(0xFF1F4359), onSecondaryContainer = Color(0xFFD3E6F2),
    background = Color(0xFF0E1628), onBackground = Color(0xFFE8EDF4),
    surface = Color(0xFF0E1628), onSurface = Color(0xFFE8EDF4),
    surfaceVariant = Color(0xFF26324A), onSurfaceVariant = Color(0xFFABB8CC),
    surfaceContainerLowest = Color(0xFF18233A), surfaceContainerLow = Color(0xFF18233A),
    surfaceContainer = Color(0xFF18233A), surfaceContainerHigh = Color(0xFF1E2A44), surfaceContainerHighest = Color(0xFF26324A),
    outline = Color(0xFF7587A3), outlineVariant = Color(0xFF33415C),
)

@Composable
fun AppTheme(darkMode: Boolean, content: @Composable () -> Unit) {
    val b = Typography()
    fun TextStyle.c() = copy(fontFamily = Condensed, fontWeight = FontWeight.Bold)
    val type = b.copy(
        displaySmall = b.displaySmall.c(), headlineMedium = b.headlineMedium.c(), headlineSmall = b.headlineSmall.c(),
        titleLarge = b.titleLarge.c(), titleMedium = b.titleMedium.c().copy(fontSize = 17.sp),
    )
    MaterialTheme(if (darkMode) dark else light, typography = type, content = content)
}

/** The screen background: a shop pegboard. */
@Composable
fun Pegboard(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val hole = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Box(modifier.background(MaterialTheme.colorScheme.background)) {
        Canvas(Modifier.matchParentSize()) {
            val step = 28.dp.toPx()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) { drawCircle(hole, 2.dp.toPx(), Offset(x, y)); x += step }
                y += step
            }
        }
        content()
    }
}

fun paint(name: String): Color {
    val n = name.lowercase()
    val base = listOf(
        "olive" to 0xFF76803A, "aquamarine" to 0xFF2FB9A8, "aqua" to 0xFF22A8BF, "teal" to 0xFF12848C,
        "gunmetal" to 0xFF59636E, "graphite" to 0xFF4B535C, "magenta" to 0xFFC21F86, "maroon" to 0xFF7E1830,
        "copper" to 0xFFB9693B, "bronze" to 0xFF97683A, "brown" to 0xFF7A4A2A, "chrome" to 0xFFA9B4BF,
        "gold" to 0xFFD9A21B, "yellow" to 0xFFEBC01C, "orange" to 0xFFE96A12, "pink" to 0xFFE4508F,
        "purple" to 0xFF6B35A8, "red" to 0xFFCB1F26, "green" to 0xFF2C9148, "blue" to 0xFF1F5FBF,
        "black" to 0xFF2A2E36, "gray" to 0xFF818B95, "grey" to 0xFF818B95, "white" to 0xFFDDE3E8, "unpainted" to 0xFFB4BDC6,
    ).firstOrNull { it.first in n }?.second?.let { Color(it) } ?: Color(0xFF6C7F94)
    return when {
        "light" in n -> lerp(base, Color.White, 0.3f)
        "dark" in n || "deep" in n -> lerp(base, Color.Black, 0.25f)
        else -> base
    }
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()
private val coupe = path("M4,32C3,26 7,23 16,22L28,20C36,11 42,9 54,9C66,9 72,14 78,20L90,22C95,23 98,26 96,32L94,35H6Z")
private val coupeGlass = path("M32,20C39,13 44,12 52,12V20ZM55,12C63,12 68,15 72,20H55Z")
private val truck = path("M4,34V21L29,20L38,8H57L60,20H95C97,24 97,30 96,34Z")
private val truckGlass = path("M34,19.5L41,11H54.5L56.5,19.5Z")
private val van = path("M5,34V13C5,9 8,7 12,7H76C85,7 91,16 95,23C97,27 97,31 96,34Z")
private val vanGlass = path("M11,12H28V20H11ZM32,12H49V20H32ZM53,12H75C79,12 83,16 86,20H53Z")

/** An own drawing in the colour of the car. It stands in wherever there is no photo. */
@Composable
fun CarArt(car: Car, modifier: Modifier = Modifier) {
    val c = paint(car.color)
    val n = car.name.lowercase()
    val (body, glass) = when {
        listOf("van", "kombi", "bomb", "mystery machine", "city turbo", "hopper").any { it in n } -> van to vanGlass
        listOf("pickup", "truck", "silverado", "ram ", "f-150", "f1", "luv", "d100", "maverick custom", "c10", "el camino", "rig").any { it in n } -> truck to truckGlass
        else -> coupe to coupeGlass
    }
    val rubber = car.rarity.stars >= 4 || car.rarity == Rarity.PREMIUM
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val k = minOf(size.width / 100f, size.height / 46f)
        translate((size.width - 100 * k) / 2, (size.height - 46 * k) / 2) {
            scale(k, k, pivot = Offset.Zero) {
                drawOval(Color.Black.copy(alpha = 0.18f), Offset(6f, 38f), Size(88f, 6f))
                drawPath(body, Brush.verticalGradient(0f to lerp(c, Color.White, 0.45f), 0.45f to c, 1f to lerp(c, Color.Black, 0.4f), startY = 6f, endY = 35f))
                drawPath(body, outline.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(0.7f))
                drawPath(glass, Color(0xFF16202E))
                if (rubber) drawLine(Color.White.copy(alpha = 0.5f), Offset(12f, 24.5f), Offset(90f, 24.5f), 1f)
                for (x in listOf(23f, 77f)) {
                    drawCircle(Color(0xFF15181D), 7.6f, Offset(x, 34f))
                    drawCircle(if (rubber) Gold else Color(0xFFC9D1D9), if (rubber) 4.2f else 5.4f, Offset(x, 34f))
                    drawCircle(Color(0xFF15181D), 1.4f, Offset(x, 34f))
                }
            }
        }
    }
}

@Composable
fun CarPicture(car: Car, modifier: Modifier = Modifier, photo: String? = null) {
    val src: Any? = photo?.let { java.io.File(it) }?.takeIf { it.exists() } ?: car.image.ifEmpty { null }
    if (src == null) CarArt(car, modifier.padding(4.dp))
    else SubcomposeAsyncImage(
        model = src, contentDescription = car.name, modifier = modifier,
        contentScale = if (photo != null) ContentScale.Crop else ContentScale.Fit,
        loading = { CarArt(car, Modifier.fillMaxSize().padding(4.dp)) },
        error = { CarArt(car, Modifier.fillMaxSize().padding(4.dp)) },
    )
}

@Composable
fun RarityTag(r: Rarity, short: Boolean = false) {
    val (bg, fg) = when (r) {
        Rarity.STH -> Gold to Ink
        Rarity.GRAIL -> Ink to Gold
        Rarity.TH -> Color(0xFF1E7A44) to Color.White
        Rarity.RLC, Rarity.CHASE -> Color(0xFF8E1F3C) to Color.White
        Rarity.PREMIUM -> Color(0xFF1C5D85) to Color.White
        Rarity.MAINLINE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        if (short && r == Rarity.STH) "Super TH" else r.label(LocalLang.current), color = fg, style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold, maxLines = 1,
        modifier = Modifier.background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun Stars(n: Int) {
    val d = tr("Rarity $n of 5", "Vzácnosť $n z 5")
    Row(Modifier.semantics { contentDescription = d }) {
        repeat(5) {
            Icon(Icons.Filled.Star, null, Modifier.size(18.dp), tint = if (it < n) Gold else MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(14.dp),
        content = content,
    )
}

fun subtitle(c: Car): String = listOf(
    if (c.rarity == Rarity.GRAIL || c.number.isEmpty()) "${c.year}" else "${c.year}, ${c.number}/250".let { if (c.year >= 2013) it else "${c.year}, #${c.number}" },
    c.series, c.toy,
).filter { it.isNotEmpty() }.joinToString("  ·  ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarRow(ui: Ui, car: Car, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    val p = Pricing.of(car, Pack.CARD, ui.settings)
    Panel(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarPicture(car, Modifier.size(84.dp, 56.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(car.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle(car), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityTag(car.rarity, short = true)
                    if (car.case.isNotEmpty()) Text(tr("Case ${car.case}", "Kartón ${car.case}"), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    if (car.id in ui.ownedIds) Icon(Icons.Filled.Check, tr("Owned", "Mám"), Modifier.size(18.dp), tint = Color(0xFF1E9A50))
                    if (car.id in ui.wishIds) Icon(Icons.Filled.Favorite, tr("Wanted", "Hľadám"), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(8.dp))
            if (trailing != null) trailing() else PriceText(ui, p)
        }
    }
}

/** Sourced prices are one number. Class estimates are always shown as a range. */
@Composable
fun PriceText(ui: Ui, p: Price) {
    val l = LocalLang.current
    if (p.basis == Basis.CLASS) Column(horizontalAlignment = Alignment.End) {
        Text(tr("estimate", "odhad"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(range(p, ui.settings, l), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else Text(Pricing.format(p.mid, ui.settings, l), style = MaterialTheme.typography.titleMedium)
}

fun range(p: Price, s: Settings, l: Lang): String {
    fun n(v: Double) = Pricing.fromEur(v, s).let { if (it < 10) Math.round(it).coerceAtLeast(1) else Math.round(it) }
    val sign = if (s.currency == "USD") "$" else if (s.currency == "CZK") "Kč" else "€"
    return if (s.currency == "USD" || (s.currency == "EUR" && l == Lang.EN)) "$sign${n(p.low)}–${n(p.high)}" else "${n(p.low)}–${n(p.high)} $sign"
}

@Composable
fun Heading(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (action != null) TextButton(onAction) { Text(action) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Bar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall) },
        navigationIcon = {
            if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back", "Späť")) }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Ink, titleContentColor = Color.White,
            navigationIconContentColor = Color.White, actionIconContentColor = Color.White,
        ),
    )
}

@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            FilterChip(v == selected, { onSelect(v) }, { Text(label) })
        }
    }
}

@Composable
fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Box(Modifier.padding(top = 8.dp, end = 10.dp).size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}
