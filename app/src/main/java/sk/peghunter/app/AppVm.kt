package sk.peghunter.app

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID

sealed interface Screen {
    data object Home : Screen
    data object Database : Screen
    data object Scan : Screen
    data object Garage : Screen
    data object Hunt : Screen
    data object News : Screen
    data object Guide : Screen
    data object Settings : Screen
    data class Detail(val carId: String) : Screen
}

data class DbFilter(val query: String = "", val year: Int? = null, val rarity: Rarity? = null, val sort: DbSort = DbSort.NEWEST)
enum class DbSort { NEWEST, VALUE, NAME }

data class ScanState(
    val photo: Bitmap? = null,
    val working: Boolean = false,
    val aiWorking: Boolean = false,
    val matches: List<Match> = emptyList(),
    val barcode: String? = null,
    val ai: AiResult? = null,
    val aiError: String? = null,
)

data class SyncState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val added: Int = 0, val failed: List<Int> = emptyList(), val finished: Boolean = false)

data class Ui(
    val ready: Boolean = false,
    val settings: Settings = Settings(),
    val lang: Lang = Lang.EN,
    val hasKey: Boolean = false,
    val garage: Garage = Garage(),
    val cars: List<Car> = emptyList(),
    val syncedYears: Set<Int> = emptySet(),
    val stack: List<Screen> = listOf(Screen.Home),
    val filter: DbFilter = DbFilter(),
    val scan: ScanState = ScanState(),
    val sync: SyncState = SyncState(),
    val news: List<NewsItem> = emptyList(),
    val newsLoading: Boolean = false,
    val newsFailed: Boolean = false,
    val message: String? = null,
) {
    val screen get() = stack.last()
    val byId: Map<String, Car> by lazy { cars.associateBy { it.id } }

    /** Live catalogue data if the car is still listed, otherwise the copy saved with the collection. */
    fun live(c: Car) = byId[c.id] ?: c
    fun value(o: Owned) = Pricing.of(live(o.car), o.pack, settings, o.myValueEur)
    val total by lazy { garage.owned.sumOf { value(it).mid * it.qty } }
    val paid by lazy { garage.owned.sumOf { (it.paidEur ?: 0.0) * it.qty } }
    val ownedIds: Set<String> by lazy { garage.owned.mapTo(HashSet()) { it.car.id } }
    val wishIds: Set<String> by lazy { garage.wishes.mapTo(HashSet()) { it.car.id } }
}

class AppVm(app: Application) : AndroidViewModel(app) {
    private val _ui = MutableStateFlow(Ui(lang = systemLang()))
    val ui = _ui.asStateFlow()

    private val dir = app.filesDir
    private val catDir = File(dir, "catalog").apply { mkdirs() }
    private val photoDir = File(dir, "photos").apply { mkdirs() }
    private val secret = app.getSharedPreferences("secret", Context.MODE_PRIVATE)
    private val writeLock = Mutex()
    private var bundled: List<Car> = emptyList()

    @Volatile
    private var matcher = Matcher(emptyList())
    private val textLazy = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val text by textLazy
    private val barcodesLazy = lazy { BarcodeScanning.getClient() }
    private val barcodes by barcodesLazy
    private var scanJob: Job? = null

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                bundled = Catalog.parse(app.assets.open("catalog.tsv").bufferedReader().use { it.readText() })
                val s = load("settings.json", Settings())
                val g = load("garage.json", Garage())
                val n = load("news.json", emptyList<NewsItem>())
                _ui.update {
                    it.copy(settings = s, lang = s.lang ?: systemLang(), garage = g, news = n, hasKey = key().isNotEmpty())
                }
                rebuild()
                _ui.update { it.copy(ready = true) }
            }
            refreshRates()
            refreshNews()
            // First start: fetch the newest years by itself, older ones only on request.
            if (_ui.value.syncedYears.isEmpty()) sync(WikiSync.YEARS.take(3))
        }
    }

    private fun systemLang() = if (Locale.getDefault().language in listOf("sk", "cs")) Lang.SK else Lang.EN
    private fun key() = secret.getString("gemini", "").orEmpty()
    private fun l() = _ui.value.lang

    // ---- storage ----

    private inline fun <reified T> load(name: String, default: T): T {
        val f = File(dir, name)
        if (!f.exists()) return default
        return try {
            json.decodeFromString<T>(AtomicFile(f).readFully().decodeToString())
        } catch (e: Exception) {
            // Never overwrite data that cannot be read: keep a copy aside.
            runCatching { f.copyTo(File(dir, "$name.broken"), overwrite = true) }
            default
        }
    }

    private fun write(name: String, text: String) {
        val a = AtomicFile(File(dir, name))
        val out = a.startWrite()
        try {
            out.write(text.toByteArray()); a.finishWrite(out)
        } catch (e: Exception) {
            a.failWrite(out); throw e
        }
    }

    private fun saveGarage() = viewModelScope.launch(Dispatchers.IO) {
        writeLock.withLock {
            runCatching { write("garage.json", json.encodeToString(_ui.value.garage)) }
                .onFailure { say(l().t("Saving failed. Is the storage full?", "Uloženie zlyhalo. Nie je plné úložisko?")) }
        }
    }

    private fun saveSettings() = viewModelScope.launch(Dispatchers.IO) {
        writeLock.withLock { runCatching { write("settings.json", json.encodeToString(_ui.value.settings)) } }
    }

    private fun rebuild() {
        val files = catDir.listFiles { f -> f.extension == "tsv" }.orEmpty()
        val synced = files.flatMap { f -> runCatching { Catalog.parse(f.readText()) }.getOrDefault(emptyList()) }
        val cars = Catalog.merge(bundled, synced) + _ui.value.garage.custom
        matcher = Matcher(cars)
        _ui.update { it.copy(cars = cars, syncedYears = files.mapNotNull { f -> f.nameWithoutExtension.toIntOrNull() }.toSet()) }
    }

    // ---- navigation ----

    fun open(s: Screen) = _ui.update {
        when {
            s == it.screen -> it
            s in TABS -> it.copy(stack = if (s == Screen.Home) listOf(s) else listOf(Screen.Home, s))
            else -> it.copy(stack = it.stack + s)
        }
    }

    fun back() = _ui.update { if (it.stack.size > 1) it.copy(stack = it.stack.dropLast(1)) else it }
    fun say(m: String?) = _ui.update { it.copy(message = m) }
    fun filter(f: DbFilter) = _ui.update { it.copy(filter = f) }

    // ---- settings ----

    fun settings(change: (Settings) -> Settings) {
        _ui.update { val s = change(it.settings); it.copy(settings = s, lang = s.lang ?: systemLang()) }
        saveSettings()
    }

    fun setKey(k: String) {
        secret.edit().putString("gemini", k.trim()).apply()
        _ui.update { it.copy(hasKey = k.isNotBlank()) }
    }

    // ---- collection ----

    private fun garage(change: (Garage) -> Garage) {
        _ui.update { it.copy(garage = change(it.garage)) }
        saveGarage()
    }

    fun saveOwned(o: Owned, photo: Bitmap?) = viewModelScope.launch {
        val path = photo?.let { p ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(photoDir, "${UUID.randomUUID()}.jpg")
                    f.outputStream().use { s -> p.compress(Bitmap.CompressFormat.JPEG, 85, s) }
                    f.path
                }.getOrNull()
            }
        }
        val item = if (path != null) o.copy(photo = path) else o
        garage { g ->
            if (g.owned.any { it.id == o.id }) g.copy(owned = g.owned.map { if (it.id == o.id) item else it })
            else g.copy(owned = g.owned + item)
        }
        say(l().t("Saved to your garage", "Uložené do garáže"))
    }

    fun removeOwned(o: Owned) {
        garage { g -> g.copy(owned = g.owned.filter { it.id != o.id }) }
        o.photo?.let { p -> viewModelScope.launch(Dispatchers.IO) { File(p).delete() } }
    }

    fun setWish(car: Car, on: Boolean, maxEur: Double? = null) = garage { g ->
        val rest = g.wishes.filter { it.car.id != car.id }
        g.copy(wishes = if (on) rest + Wish(car, maxEur) else rest)
    }

    fun addCustom(car: Car): Car {
        val c = car.copy(id = "custom-${UUID.randomUUID()}")
        garage { it.copy(custom = it.custom + c) }
        viewModelScope.launch(Dispatchers.IO) { rebuild() }
        _ui.update { it.copy(cars = it.cars + c) }
        return c
    }

    fun linkBarcode(code: String, car: Car) = garage { it.copy(barcodes = it.barcodes + (code to car.id)) }

    fun export(uri: Uri, csv: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        val u = _ui.value
        val body = if (csv) csv(u) else json.encodeToString(u.garage)
        runCatching {
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(body.toByteArray()) }
        }.onSuccess { say(l().t("Exported", "Exportované")) }
            .onFailure { say(l().t("Export failed", "Export zlyhal")) }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        val read = runCatching {
            val t = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            require("\"owned\"" in t)
            json.decodeFromString<Garage>(t)
        }.getOrNull()
        if (read == null) {
            say(l().t("This is not a Peg Hunter backup", "Toto nie je záloha z Peg Hunter")); return@launch
        }
        garage { g ->
            Garage(
                owned = (g.owned + read.owned).distinctBy { it.id },
                wishes = (g.wishes + read.wishes).distinctBy { it.car.id },
                custom = (g.custom + read.custom).distinctBy { it.id },
                barcodes = read.barcodes + g.barcodes,
            )
        }
        rebuild()
        say(l().t("Backup added to your garage", "Záloha pridaná do garáže"))
    }

    private fun csv(u: Ui): String {
        fun q(s: Any?): String {
            var v = s?.toString().orEmpty().replace("\"", "\"\"")
            if (v.firstOrNull() in listOf('=', '+', '-', '@')) v = "'$v"
            return "\"$v\""
        }
        val head = listOf("Year", "Name", "Rarity", "Toy", "Number", "Series", "Color", "Qty", "Condition", "Paid EUR", "Value EUR", "For trade", "Note")
        return "\uFEFF" + (listOf(head.joinToString(";") { q(it) }) + u.garage.owned.map { o ->
            val c = u.live(o.car)
            listOf(c.year, c.name, c.rarity.en, c.toy, c.number, c.series, c.color, o.qty, o.pack.en,
                o.paidEur?.let { "%.2f".format(Locale.US, it) }, "%.2f".format(Locale.US, u.value(o).mid),
                if (o.forTrade) "yes" else "", o.note).joinToString(";") { q(it) }
        }).joinToString("\r\n")
    }

    // ---- downloads ----

    fun sync(years: List<Int>) {
        if (_ui.value.sync.running) return
        viewModelScope.launch(Dispatchers.IO) {
            val before = _ui.value.cars.size
            _ui.update { it.copy(sync = SyncState(running = true, total = years.size)) }
            val failed = ArrayList<Int>()
            for (y in years) {
                try {
                    val html = WikiPage.html(Http.send(WikiSync.url(y)))
                    val cars = WikiSync.parse(y, html)
                    if (cars.size < 20) throw java.io.IOException("Only ${cars.size} cars")
                    write("catalog/$y.tsv", Catalog.write(cars))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed += y
                }
                _ui.update { it.copy(sync = it.sync.copy(done = it.sync.done + 1)) }
                delay(400)
            }
            rebuild()
            _ui.update {
                it.copy(sync = it.sync.copy(running = false, finished = true, failed = failed, added = it.cars.size - before))
            }
        }
    }

    fun refreshRates() = viewModelScope.launch(Dispatchers.IO) {
        runCatching { Rates.parse(Http.send(Rates.URL)) }.onSuccess { (d, m) ->
            settings { it.copy(rates = it.rates + m, ratesDate = d) }
        }
    }

    fun refreshNews() {
        if (_ui.value.newsLoading) return
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(newsLoading = true) }
            val res = coroutineScope {
                News.FEEDS.map { (s, u) -> async { runCatching { News.parse(s, Http.send(u)) }.getOrNull() } }.awaitAll()
            }
            val got = res.filterNotNull().flatten().distinctBy { it.link }.sortedByDescending { it.timeMs }.take(60)
            _ui.update { it.copy(newsLoading = false, newsFailed = got.isEmpty(), news = got.ifEmpty { it.news }) }
            if (got.isNotEmpty()) writeLock.withLock { runCatching { write("news.json", json.encodeToString(got)) } }
        }
    }

    // ---- scanner ----

    /** Used on live camera frames: only an exact toy code counts. */
    suspend fun liveCode(b: Bitmap): Car? = runCatching {
        matcher.byCode(text.process(InputImage.fromBitmap(b, 0)).await().text).firstOrNull()
    }.getOrNull()

    fun clearScan() {
        scanJob?.cancel()
        _ui.update { it.copy(scan = ScanState()) }
    }

    fun scan(uri: Uri) = viewModelScope.launch {
        val b = withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)) { d, info, _ ->
                    val m = maxOf(info.size.width, info.size.height)
                    if (m > 1600) d.setTargetSize(info.size.width * 1600 / m, info.size.height * 1600 / m)
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
        if (b == null) say(l().t("The photo could not be opened", "Fotku sa nepodarilo otvoriť")) else scan(b)
    }

    fun scan(b: Bitmap) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch(Dispatchers.Default) {
            _ui.update { it.copy(scan = ScanState(photo = b, working = true)) }
            val img = InputImage.fromBitmap(b, 0)
            val read = runCatching { text.process(img).await().text }.getOrDefault("")
            val code = runCatching { barcodes.process(img).await().firstNotNullOfOrNull { it.rawValue } }.getOrNull()
            val u = _ui.value
            val linked = code?.let { u.garage.barcodes[it] }?.let { u.byId[it] }
            val found = matcher.match(read)
            val matches = (listOfNotNull(linked?.let { Match(it, 1.0, true) }) + found).distinctBy { it.car.id }
            _ui.update { it.copy(scan = it.scan.copy(working = false, matches = matches, barcode = code)) }
            if (_ui.value.hasKey && matches.none { it.byCode }) runAi(b)
        }
    }

    fun askAi() {
        val b = _ui.value.scan.photo ?: return
        scanJob?.cancel()
        scanJob = viewModelScope.launch(Dispatchers.Default) { runAi(b) }
    }

    private suspend fun runAi(b: Bitmap) {
        _ui.update { it.copy(scan = it.scan.copy(aiWorking = true, aiError = null)) }
        val lang = l()
        try {
            val ai = withContext(Dispatchers.IO) {
                val out = ByteArrayOutputStream()
                shrink(b, 1280).compress(Bitmap.CompressFormat.JPEG, 88, out)
                Gemini.identify(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP), key(), _ui.value.settings.model, lang)
            }
            val fromAi = if (ai.name.isEmpty()) emptyList() else
                matcher.match("${ai.toy} ${ai.name} ${ai.number}", ai.year)
                    .sortedByDescending { it.score + if (it.car.rarity == ai.rarity) 0.1 else 0.0 }
            _ui.update {
                it.copy(scan = it.scan.copy(aiWorking = false, ai = ai, matches = (fromAi + it.scan.matches).distinctBy { m -> m.car.id }))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val m = when ((e as? HttpError)?.code) {
                400, 401, 403 -> lang.t("Google rejected the key. Check it in Settings.", "Google kľúč odmietol. Skontroluj ho v Nastaveniach.")
                429 -> lang.t("The key's limit is used up. Try again later.", "Limit kľúča je vyčerpaný. Skús to neskôr.")
                null -> lang.t("AI recognition failed. Are you online?", "AI rozpoznanie zlyhalo. Si pripojený na internet?")
                else -> lang.t("The AI service is not responding. Try again later.", "AI služba neodpovedá. Skús to neskôr.")
            }
            _ui.update { it.copy(scan = it.scan.copy(aiWorking = false, aiError = m)) }
        }
    }

    private fun shrink(b: Bitmap, max: Int): Bitmap {
        val m = maxOf(b.width, b.height)
        return if (m <= max) b else Bitmap.createScaledBitmap(b, b.width * max / m, b.height * max / m, true)
    }

    override fun onCleared() {
        if (textLazy.isInitialized()) text.close()
        if (barcodesLazy.isInitialized()) barcodes.close()
    }

    companion object {
        val TABS = listOf(Screen.Home, Screen.Database, Screen.Scan, Screen.Garage, Screen.Hunt)
    }
}
