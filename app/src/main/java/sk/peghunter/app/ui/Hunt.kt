package sk.peghunter.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import sk.peghunter.app.*

@Composable
fun HuntScreen(vm: AppVm, ui: Ui) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val years = remember(ui.cars) { ui.cars.filter { it.rarity == Rarity.STH }.map { it.year }.distinct().sortedDescending() }
    var year by rememberSaveable { mutableIntStateOf(0) }
    val y = if (year in years) year else years.firstOrNull() ?: 0
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Chips(listOf(0 to tr("By case", "Podľa kartónu"), 1 to tr("Most valuable", "Najcennejšie"), 2 to tr("Is it a Super?", "Je to Super?"), 3 to tr("Where to search", "Kde hľadať")), tab) { tab = it }
        }
        when (tab) {
            0 -> {
                val list = ui.cars.filter { it.year == y && (it.rarity == Rarity.STH || it.rarity == Rarity.TH) }
                val supers = list.filter { it.rarity == Rarity.STH }
                val have = supers.count { it.id in ui.ownedIds }
                item { Chips(years.map { it to "$it" }, y) { year = it } }
                item {
                    Panel {
                        Text(tr("Supers of $y: you have $have of ${supers.size}", "Supery $y: máš $have z ${supers.size}"), style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator({ if (supers.isEmpty()) 0f else have.toFloat() / supers.size }, Modifier.fillMaxWidth().padding(top = 8.dp))
                        if (supers.size < 15 && y >= 2027) Text(tr("Reported by collectors so far. Mattel publishes no official list and more cases will follow.", "Zatiaľ hlásené zberateľmi. Mattel oficiálny zoznam nevydáva a ďalšie kartóny ešte prídu."), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                list.groupBy { it.case }.toSortedMap(compareBy { it.ifEmpty { "~" } }).forEach { (c, cars) ->
                    item(key = "case-$y-$c") { Heading(if (c.isEmpty()) tr("Case unknown", "Kartón neznámy") else tr("Case $c", "Kartón $c")) }
                    items(cars.sortedByDescending { it.rarity.stars }, key = { it.id }) { car -> CarRow(ui, car) { vm.open(Screen.Detail(car.id)) } }
                }
            }
            1 -> {
                val supers = ui.cars.filter { it.usd != null && it.rarity != Rarity.GRAIL }.sortedByDescending { it.usd }.take(25)
                val grails = ui.cars.filter { it.rarity == Rarity.GRAIL }.sortedByDescending { it.usd }
                item { Heading(tr("You can still find these", "Tieto sa ešte dajú nájsť")) }
                items(supers, key = { it.id }) { c -> CarRow(ui, c) { vm.open(Screen.Detail(c.id)) } }
                item { Heading(tr("Legends", "Legendy")) }
                items(grails, key = { it.id }) { c -> CarRow(ui, c) { vm.open(Screen.Detail(c.id)) } }
            }
            2 -> item { SuperCheck() }
            else -> {
                val t = Content.guide.first { it.title.en == "Where to hunt" }
                item { Panel { t.body.forEach { Bullet(it.of(LocalLang.current)) } } }
                item { OutlinedButton({ vm.open(Screen.Guide) }) { Text(tr("Open the whole guide", "Otvoriť celú príručku")) } }
            }
        }
    }
}

@Composable
private fun SuperCheck() {
    val q = listOf(
        tr("Are the tyres real rubber with a separate rim?", "Sú pneumatiky z pravej gumy so samostatným diskom?"),
        tr("Does the paint shine deep, like coloured metal?", "Má lak hlboký lesk ako farebný kov?"),
        tr("Is there a small TH in the graphics on the car?", "Je v grafike na aute malé TH?"),
        tr("Is there a flame-in-circle symbol on the car?", "Je na aute symbol plameňa v kruhu?"),
    )
    val a = remember { mutableStateListOf<Boolean?>(null, null, null, null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Panel {
            Text(tr("Hold the car and answer", "Vezmi auto do ruky a odpovedz"), style = MaterialTheme.typography.titleLarge)
            q.forEachIndexed { i, text ->
                Text(text, Modifier.padding(top = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(a[i] == true, { a[i] = true }, { Text(tr("Yes", "Áno")) })
                    FilterChip(a[i] == false, { a[i] = false }, { Text(tr("No", "Nie")) })
                }
            }
        }
        if (a.none { it == null }) {
            val v = verdict(a.map { it == true })
            val (title, body) = when (v) {
                Verdict.SUPER -> tr("Looks like a Super Treasure Hunt", "Vyzerá to na Super Treasure Hunt") to tr("Compare the toy code with the database, then take it to the till.", "Porovnaj kód hračky s databázou a choď s ním k pokladni.")
                Verdict.TH -> tr("Looks like a regular Treasure Hunt", "Vyzerá to na obyčajný Treasure Hunt") to tr("A nice find for the shop price. Resale value is usually only a few euros more.", "Pekný nález za cenu z obchodu. Pri predaji máva hodnotu len o pár eur vyššiu.")
                Verdict.PREMIUM -> tr("Probably a premium line, or swapped wheels", "Asi prémiová séria alebo vymenené kolesá") to tr("Rubber tyres without a TH are normal on Car Culture and other premium cars. On a basic card be careful.", "Guma bez TH je bežná pri Car Culture a iných prémiových autách. Na základnej karte si daj pozor.")
                Verdict.UNSURE -> tr("The signs do not agree", "Znaky si odporujú") to tr("Scan the toy code. It decides which version it is.", "Naskenuj kód hračky. Ten rozhodne, o ktorú verziu ide.")
                Verdict.PLAIN -> tr("An ordinary car", "Bežné auto") to tr("Buy it if you like it, not as an investment.", "Kúp ho, ak sa ti páči, nie ako investíciu.")
            }
            Panel { Text(title, style = MaterialTheme.typography.titleLarge); Text(body) }
            TextButton({ for (i in a.indices) a[i] = null }) { Text(tr("Start again", "Znova")) }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppVm, ui: Ui) {
    val s = ui.settings
    val ctx = LocalContext.current
    val l = LocalLang.current
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel {
                Text(tr("Language", "Jazyk"), style = MaterialTheme.typography.titleMedium)
                Chips(listOf(Lang.SK to "Slovenčina", Lang.EN to "English"), ui.lang) { v -> vm.settings { it.copy(lang = v) } }
                Text(tr("Appearance", "Vzhľad"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                Chips(listOf<Pair<Boolean?, String>>(null to tr("Like the phone", "Podľa telefónu"), false to tr("Light", "Svetlý"), true to tr("Dark", "Tmavý")), s.dark) { v -> vm.settings { it.copy(dark = v) } }
            }
        }
        item {
            Panel {
                Text(tr("Prices", "Ceny"), style = MaterialTheme.typography.titleMedium)
                Chips(listOf("EUR", "CZK", "USD").map { it to it }, s.currency) { v -> vm.settings { it.copy(currency = v) } }
                Text(
                    if (s.ratesDate.isEmpty()) tr("Using a built-in exchange rate until the app goes online.", "Kým nebude internet, používa sa vložený kurz.")
                    else tr("ECB rate of ${date(s.ratesDate, l)}: €1 = $${s.rates["USD"]}", "Kurz ECB z ${date(s.ratesDate, l)}: 1 € = ${s.rates["USD"].toString().replace('.', ',')} $"),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(tr("Trade-in: ${s.dealerPct}% of market price", "Výkup: ${s.dealerPct} % trhovej ceny"), Modifier.padding(top = 10.dp))
                var pct by remember(s.dealerPct) { mutableFloatStateOf(s.dealerPct.toFloat()) }
                Slider(pct, { pct = it }, valueRange = 20f..80f, steps = 11, onValueChangeFinished = { vm.settings { it.copy(dealerPct = (Math.round(pct / 5) * 5)) } })
            }
        }
        item { AiPanel(vm, ui) }
        item { SyncPanel(vm, ui) }
        item {
            Panel {
                Text(tr("About", "O aplikácii"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Peg Hunter ${BuildConfig.VERSION_NAME}. An independent collector's tool, not affiliated with Mattel. Hot Wheels is a trademark of Mattel.", "Peg Hunter ${BuildConfig.VERSION_NAME}. Nezávislý nástroj pre zberateľov, nie je spojený so spoločnosťou Mattel. Hot Wheels je ochranná známka Mattel."), style = MaterialTheme.typography.bodySmall)
                Text(tr("Sources", "Zdroje") + ": Hot Wheels Wiki (CC BY-SA), hotwheelstreasure.com, hotwheelshub.com, collexstash.com, luxe.digital, ECB", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                TextButton({ openUrl(ctx, "https://github.com/12prosinec-design/Hot-weels") }) { Text("GitHub") }
            }
        }
    }
}

@Composable
private fun AiPanel(vm: AppVm, ui: Ui) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf("") }
    var model by remember(ui.settings.model) { mutableStateOf(ui.settings.model) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Recognising cars from a photo", "Rozpoznávanie áut z fotky"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (ui.hasKey) tr("On", "Zapnuté") else tr("Off", "Vypnuté"), color = if (ui.hasKey) Color(0xFF1E9A50) else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            tr("Cars on a card are read by the phone itself. For loose cars the app needs your own Google Gemini key. The photo is then sent to Google. Google may charge for use above its free limit.",
                "Autá v blistri prečíta telefón sám. Na autá bez obalu potrebuje aplikácia tvoj vlastný kľúč Google Gemini. Fotka sa vtedy odošle do Google. Nad bezplatný limit si Google môže účtovať poplatok."),
            Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall,
        )
        if (ui.hasKey) OutlinedButton({ vm.setKey("") }) { Text(tr("Remove key", "Odstrániť kľúč")) }
        else {
            OutlinedButton({ openUrl(ctx, "https://aistudio.google.com/apikey") }) { Text(tr("Get a key", "Získať kľúč")) }
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text(tr("Paste the key", "Vlož kľúč")) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            Button({ vm.setKey(key); key = "" }, enabled = key.trim().length > 20) { Text(tr("Save key", "Uložiť kľúč")) }
        }
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Model") }, singleLine = true)
        val clean = model.trim().ifEmpty { Gemini.DEFAULT_MODEL }
        if (clean != ui.settings.model) TextButton({ vm.settings { it.copy(model = clean) } }, enabled = Regex("[A-Za-z0-9.\\-]+").matches(clean)) { Text(tr("Save model", "Uložiť model")) }
    }
}
