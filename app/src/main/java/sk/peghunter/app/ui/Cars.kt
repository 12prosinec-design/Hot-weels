package sk.peghunter.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import sk.peghunter.app.*
import java.util.UUID

@Composable
fun DatabaseScreen(vm: AppVm, ui: Ui) {
    val f = ui.filter
    val l = LocalLang.current
    val years = remember(ui.cars) { ui.cars.map { it.year }.distinct().sortedDescending() }
    val shown = remember(ui.cars, f, ui.settings) {
        val q = Matcher.words(f.query)
        val raw = Matcher.fold(f.query).filter { it.isLetterOrDigit() }
        ui.cars.filter { c ->
            (f.year == null || c.year == f.year) && (f.rarity == null || c.rarity == f.rarity) &&
                (raw.isEmpty() || c.toy.lowercase().startsWith(raw) || Matcher.fold("${c.name} ${c.series} ${c.year} ${c.color}")
                    .replace("'", "").let { t -> q.ifEmpty { listOf(raw) }.all { it in t } })
        }.let { list ->
            when (f.sort) {
                DbSort.NEWEST -> list.sortedWith(compareByDescending<Car> { it.year }.thenBy { it.number.toIntOrNull() ?: 999 })
                DbSort.VALUE -> list.sortedByDescending { it.usd ?: (it.rarity.low / 100) }
                DbSort.NAME -> list.sortedBy { it.name.trimStart('\'') }
            }
        }
    }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    f.query, { vm.filter(f.copy(query = it)) }, Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Name, series or code (JJM17)", "Názov, séria alebo kód (JJM17)")) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
                    trailingIcon = {
                        if (f.query.isNotEmpty()) IconButton({ vm.filter(f.copy(query = "")) }) { Icon(Icons.Filled.Close, tr("Clear", "Vymazať")) }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
                Chips(listOf<Pair<Rarity?, String>>(null to tr("All", "Všetky")) + Rarity.entries.map { it to it.label(l) }, f.rarity) { vm.filter(f.copy(rarity = it)) }
                Chips(listOf<Pair<Int?, String>>(null to tr("All years", "Všetky roky")) + years.map { it to "$it" }, f.year) { vm.filter(f.copy(year = it)) }
                Chips(listOf(DbSort.NEWEST to tr("Newest", "Najnovšie"), DbSort.VALUE to tr("Most valuable", "Najcennejšie"), DbSort.NAME to tr("By name", "Podľa mena")), f.sort) { vm.filter(f.copy(sort = it)) }
                Text(tr("${shown.size} cars", "Počet áut: ${shown.size}"), style = MaterialTheme.typography.bodySmall)
            }
        }
        items(shown, key = { it.id }) { c -> CarRow(ui, c) { vm.open(Screen.Detail(c.id)) } }
        if (shown.isEmpty()) item {
            Panel {
                Text(tr("No car matches", "Žiadne auto nevyhovuje"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Change the filter or download more years in Settings.", "Zmeň filter alebo si v Nastaveniach stiahni ďalšie ročníky."))
            }
        }
    }
}

@Composable
fun DetailScreen(vm: AppVm, ui: Ui, id: String) {
    val car = ui.byId[id] ?: ui.garage.owned.firstOrNull { it.car.id == id }?.car ?: ui.garage.wishes.firstOrNull { it.car.id == id }?.car
    if (car == null) {
        Text(tr("This car is no longer in the catalogue", "Toto auto už nie je v katalógu"), Modifier.padding(20.dp)); return
    }
    val l = LocalLang.current
    val ctx = LocalContext.current
    val s = ui.settings
    val mine = ui.garage.owned.filter { it.car.id == id }
    var edit by remember { mutableStateOf<Owned?>(null) }
    var wishOpen by remember { mutableStateOf(false) }
    val wish = ui.garage.wishes.firstOrNull { it.car.id == id }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Blister card with its hanging hole
        val shape = RoundedCornerShape(14.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.fillMaxWidth().background(paint(car.color)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(54.dp, 12.dp).background(MaterialTheme.colorScheme.background, RoundedCornerShape(6.dp)))
            }
            CarPicture(car, Modifier.fillMaxWidth().height(190.dp).padding(12.dp), mine.firstNotNullOfOrNull { it.photo })
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(car.name, style = MaterialTheme.typography.headlineMedium)
                Text(subtitle(car), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { RarityTag(car.rarity); Stars(car.rarity.stars) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ edit = Owned(UUID.randomUUID().toString(), car, addedMs = System.currentTimeMillis()) }, Modifier.weight(1f)) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("I have it", "Mám ho"))
            }
            OutlinedButton({ if (wish != null) vm.setWish(car, false) else wishOpen = true }, Modifier.weight(1f)) {
                Icon(if (wish != null) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null); Spacer(Modifier.width(6.dp))
                Text(if (wish != null) tr("Wanted", "Hľadám") else tr("Look for it", "Chcem ho"))
            }
        }
        PricePanel(ui, car)
        val facts = listOf(
            tr("Series", "Séria") to listOf(car.series, car.seriesNo).filter { it.isNotEmpty() }.joinToString(" "),
            tr("Toy code", "Kód hračky") to car.toy, tr("Colour", "Farba") to car.color, tr("Case", "Kartón") to car.case,
        ).filter { it.second.isNotEmpty() }
        if (facts.isNotEmpty()) Panel {
            facts.forEach { (k, v) ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Text(k, Modifier.width(110.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v)
                }
            }
        }
        val tip = when (car.rarity) {
            Rarity.STH -> tr("Check it in the shop: Spectraflame paint, rubber tyres and a small TH in the graphics. All three must be there.", "Over si ho v obchode: lak Spectraflame, gumené pneumatiky a malé TH v grafike. Musí mať všetky tri.")
            Rarity.TH -> tr("Look for the flame-in-circle symbol on the car. The paint and wheels are ordinary.", "Hľadaj na aute symbol plameňa v kruhu. Lak a kolesá sú bežné.")
            Rarity.GRAIL -> tr("A museum piece. Never buy one without expert authentication.", "Muzeálny kus. Nikdy ho nekupuj bez overenia odborníkom.")
            Rarity.MAINLINE -> tr("An ordinary release. Its value stays close to the shop price unless it is a sought-after casting.", "Bežné vydanie. Hodnota ostáva blízko ceny v obchode, pokiaľ nejde o vyhľadávaný odliatok.")
            else -> null
        }
        if (tip != null) Panel { Text(tr("How to recognise it", "Ako ho spoznať"), style = MaterialTheme.typography.titleMedium); Text(tip) }
        if (mine.isNotEmpty()) {
            Heading(tr("In your garage", "V tvojej garáži"))
            mine.forEach { o -> OwnedRow(ui, o) { edit = o } }
        }
        Heading(tr("Look it up", "Vyhľadať"))
        val q = Uri(listOf("hot wheels", "${car.year}", car.name, if (car.rarity == Rarity.STH) "super treasure hunt" else if (car.rarity == Rarity.TH) "treasure hunt" else "").filter { it.isNotEmpty() }.joinToString(" "))
        listOf(
            tr("Sold on eBay", "Predané na eBay") to "https://www.ebay.com/sch/i.html?_nkw=$q&LH_Sold=1&LH_Complete=1",
            tr("For sale on eBay in Europe", "V predaji na eBay v Európe") to "https://www.ebay.de/sch/i.html?_nkw=$q",
            tr("Photos on Google", "Fotky na Google") to "https://www.google.com/search?tbm=isch&q=$q",
            "Hot Wheels Wiki" to "https://hotwheels.fandom.com/wiki/Special:Search?query=${Uri(car.name)}",
        ).forEach { (t, u) -> OutlinedButton({ openUrl(ctx, u) }, Modifier.fillMaxWidth()) { Text(t) } }
    }
    edit?.let { o -> OwnedDialog(vm, ui, o, null, exists = mine.any { it.id == o.id }) { edit = null } }
    if (wishOpen) {
        var max by remember { mutableStateOf("") }
        val valid = max.isBlank() || parseAmount(max) != null
        AlertDialog(
            { wishOpen = false },
            title = { Text(tr("Look for this car", "Hľadať toto auto")) },
            text = {
                Column {
                    Text(tr("The most you want to pay (optional)", "Koľko najviac chceš zaplatiť (nepovinné)"))
                    AmountField(max, s, valid) { max = it }
                }
            },
            confirmButton = {
                TextButton({ vm.setWish(car, true, parseAmount(max)?.let { Pricing.toEur(it, s) }); wishOpen = false }, enabled = valid) { Text(tr("Save", "Uložiť")) }
            },
            dismissButton = { TextButton({ wishOpen = false }) { Text(tr("Cancel", "Zrušiť")) } },
        )
    }
}

private fun Uri(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

@Composable
fun PricePanel(ui: Ui, car: Car) {
    val l = LocalLang.current
    val s = ui.settings
    val p = Pricing.of(car, Pack.CARD, s)
    val loose = Pricing.of(car, Pack.LOOSE, s)
    Panel {
        if (car.rarity == Rarity.GRAIL) {
            Text(tr("Value", "Hodnota"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${Pricing.format(p.mid, s, l)}", style = MaterialTheme.typography.displaySmall)
            Text(
                if (car.note.startsWith("sold")) tr("Sold for this price in ${car.note.takeLast(4)}", "Za túto cenu predané v roku ${car.note.takeLast(4)}")
                else tr("Expert estimate, not a confirmed sale", "Odborný odhad, nie potvrdený predaj"),
            )
            return@Panel
        }
        if (p.basis == Basis.CLASS) {
            Text(tr("Rough range for this rarity", "Hrubý rozsah pre túto raritu"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(range(p, s, l), style = MaterialTheme.typography.displaySmall)
            Text(tr("No sale price is known for this car. Check sold listings below before you buy.", "Pre toto auto nepoznáme predajnú cenu. Pred kúpou si pozri ukončené predaje nižšie."), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(tr("Market price on card", "Trhová cena v blistri"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Pricing.format(p.mid, s, l), style = MaterialTheme.typography.displaySmall)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(tr("Buy up to", "Kúpiť do"), Pricing.format(Pricing.buyUpTo(p), s, l), Modifier.weight(1f), Color(0xFF1E9A50))
                Stat(tr("Trade-in", "Výkup"), Pricing.format(Pricing.dealer(p, s), s, l), Modifier.weight(1f))
                Stat(tr("Loose", "Bez obalu"), Pricing.format(loose.mid, s, l), Modifier.weight(1f))
            }
            Text(
                tr("Average of US eBay sales, ${date(Content.DATA_DATE, l)}. Buying, trade-in and loose prices are calculated from it.",
                    "Priemer predajov na americkom eBay, ${date(Content.DATA_DATE, l)}. Nákup, výkup a cena bez obalu sú z neho vypočítané."),
                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AmountField(v: String, s: Settings, valid: Boolean, label: String? = null, onChange: (String) -> Unit) {
    OutlinedTextField(
        v, onChange, Modifier.fillMaxWidth(), singleLine = true, isError = !valid,
        label = label?.let { { Text(it) } }, suffix = { Text(s.currency) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnedRow(ui: Ui, o: Owned, onClick: () -> Unit) {
    val l = LocalLang.current
    val c = ui.live(o.car)
    val p = ui.value(o)
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarPicture(c, Modifier.size(84.dp, 60.dp).clip(RoundedCornerShape(6.dp)), o.photo)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text((if (o.qty > 1) "${o.qty}× " else "") + c.name, style = MaterialTheme.typography.titleMedium)
                Text("${c.year}  ·  ${o.pack.label(l)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityTag(c.rarity, short = true)
                    if (o.forTrade) Text(tr("For trade", "Na výmenu"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                PriceText(ui, p)
                val paid = o.paidEur
                if (paid != null && p.basis != Basis.CLASS) {
                    val d = p.mid - paid
                    Text((if (d >= 0) "+" else "−") + Pricing.format(kotlin.math.abs(d), ui.settings, l), style = MaterialTheme.typography.labelMedium,
                        color = if (d >= 0) Color(0xFF1E9A50) else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun OwnedDialog(vm: AppVm, ui: Ui, o: Owned, photo: Bitmap?, exists: Boolean, onClose: () -> Unit) {
    val s = ui.settings
    val l = LocalLang.current
    fun show(eur: Double?) = eur?.let { "%.2f".format(java.util.Locale.US, Pricing.fromEur(it, s)) }.orEmpty()
    var qty by rememberSaveable(o.id) { mutableStateOf("${o.qty}") }
    var pack by rememberSaveable(o.id) { mutableStateOf(o.pack) }
    var paid by rememberSaveable(o.id) { mutableStateOf(show(o.paidEur)) }
    var value by rememberSaveable(o.id) { mutableStateOf(show(o.myValueEur)) }
    var trade by rememberSaveable(o.id) { mutableStateOf(o.forTrade) }
    var note by rememberSaveable(o.id) { mutableStateOf(o.note) }
    val q = qty.toIntOrNull()?.takeIf { it in 1..9999 }
    val okPaid = paid.isBlank() || parseAmount(paid) != null
    val okValue = value.isBlank() || parseAmount(value) != null
    // An unchanged field keeps the exact stored euro amount instead of a rounded round trip.
    fun back(t: String, old: Double?) = if (t == show(old)) old else parseAmount(t)?.let { Pricing.toEur(it, s) }
    AlertDialog(
        onClose,
        title = { Text(o.car.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Condition", "Stav"), style = MaterialTheme.typography.labelLarge)
                Pack.entries.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(pack == p, { pack = p }); Text(p.label(l)) }
                }
                OutlinedTextField(qty, { qty = it }, Modifier.fillMaxWidth(), label = { Text(tr("Pieces", "Počet kusov")) }, singleLine = true, isError = q == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                AmountField(paid, s, okPaid, tr("Paid per piece", "Nákupná cena za kus")) { paid = it }
                AmountField(value, s, okValue, tr("Your own value (optional)", "Vlastná hodnota (nepovinné)")) { value = it }
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(tr("Note: where, from whom", "Poznámka: kde, od koho")) })
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(trade, { trade = it }); Spacer(Modifier.width(10.dp)); Text(tr("For trade", "Na výmenu")) }
                if (exists) TextButton({ vm.removeOwned(o); onClose() }) { Text(tr("Remove from garage", "Odstrániť z garáže"), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                vm.saveOwned(o.copy(qty = q!!, pack = pack, paidEur = back(paid, o.paidEur), myValueEur = back(value, o.myValueEur), forTrade = trade, note = note.trim()), photo)
                onClose()
            }, enabled = q != null && okPaid && okValue) { Text(tr("Save", "Uložiť")) }
        },
        dismissButton = { TextButton(onClose) { Text(tr("Cancel", "Zrušiť")) } },
    )
}

@Composable
fun GarageScreen(vm: AppVm, ui: Ui) {
    val l = LocalLang.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf<Owned?>(null) }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Panel {
                Row {
                    Stat(tr("Value", "Hodnota"), Pricing.format(ui.total, ui.settings, l), Modifier.weight(1f))
                    Stat(tr("Paid", "Zaplatené"), Pricing.format(ui.paid, ui.settings, l), Modifier.weight(1f))
                    Stat(tr("Trade-in", "Výkup"), Pricing.format(ui.total * ui.settings.dealerPct / 100, ui.settings, l), Modifier.weight(1f))
                }
            }
        }
        item { Chips(listOf(0 to tr("Owned (${ui.garage.owned.size})", "Mám (${ui.garage.owned.size})"), 1 to tr("Wanted (${ui.garage.wishes.size})", "Hľadám (${ui.garage.wishes.size})"), 2 to tr("For trade", "Na výmenu")), tab) { tab = it } }
        if (tab == 1) {
            if (ui.garage.wishes.isEmpty()) item { Empty(tr("Nothing on your wanted list. Open a car and tap Look for it.", "Zoznam je prázdny. Otvor auto a ťukni na Chcem ho.")) }
            items(ui.garage.wishes, key = { it.car.id }) { w ->
                val c = ui.live(w.car)
                CarRow(ui, c, trailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        PriceText(ui, Pricing.of(c, Pack.CARD, ui.settings))
                        w.maxEur?.let { Text(tr("max ", "max. ") + Pricing.format(it, ui.settings, l), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    }
                }) { vm.open(Screen.Detail(c.id)) }
            }
        } else {
            val list = ui.garage.owned.filter { tab == 0 || it.forTrade }.let { o ->
                when (sort) { 1 -> o.sortedByDescending { ui.value(it).mid }; 2 -> o.sortedBy { it.car.name.trimStart('\'') }; else -> o.sortedByDescending { it.addedMs } }
            }
            if (list.isEmpty()) item { Empty(if (tab == 0) tr("Scan a car or find it in the database, then tap I have it.", "Naskenuj auto alebo ho nájdi v databáze a ťukni na Mám ho.") else tr("Mark a car For trade when you edit it.", "Pri úprave auta zapni voľbu Na výmenu.")) }
            else item { Chips(listOf(0 to tr("Last added", "Naposledy pridané"), 1 to tr("Most valuable", "Najcennejšie"), 2 to tr("By name", "Podľa mena")), sort) { sort = it } }
            items(list, key = { it.id }) { o -> OwnedRow(ui, o) { edit = o } }
        }
        item { ExportPanel(vm) }
    }
    edit?.let { o -> OwnedDialog(vm, ui, o, null, true) { edit = null } }
}

@Composable
fun Empty(text: String) = Panel { Text(text) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportPanel(vm: AppVm) {
    val out = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { u -> vm.export(u, false) } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let { u -> vm.export(u, true) } }
    val inp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importBackup) }
    Panel {
        Text(tr("Backup", "Záloha"), style = MaterialTheme.typography.titleMedium)
        Text(tr("The garage is stored only on this phone. Photos are not part of the backup.", "Garáž je uložená len v tomto telefóne. Fotky nie sú súčasťou zálohy."), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ out.launch("peg-hunter-garage.json") }) { Text(tr("Back up", "Zálohovať")) }
            OutlinedButton({ inp.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text(tr("Restore", "Obnoviť")) }
            OutlinedButton({ csv.launch("peg-hunter-garage.csv") }) { Text(tr("Table (CSV)", "Tabuľka (CSV)")) }
        }
    }
}
