package sk.peghunter.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.peghunter.app.*
import sk.peghunter.app.R

fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

@Composable
fun App(vm: AppVm) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val darkMode = ui.settings.dark ?: isSystemInDarkTheme()
    CompositionLocalProvider(LocalLang provides ui.lang) {
        AppTheme(darkMode) {
            BackHandler(ui.stack.size > 1) { vm.back() }
            val snack = remember { SnackbarHostState() }
            LaunchedEffect(ui.message) {
                ui.message?.let { vm.say(null); snack.showSnackbar(it) }
            }
            Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                topBar = { TopFor(vm, ui) },
                bottomBar = { Tabs(vm, ui) },
            ) { pad ->
                Pegboard(Modifier.fillMaxSize().padding(pad)) {
                    if (!ui.ready) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else when (val s = ui.screen) {
                        Screen.Home -> HomeScreen(vm, ui)
                        Screen.Database -> DatabaseScreen(vm, ui)
                        Screen.Scan -> ScanScreen(vm, ui)
                        Screen.Garage -> GarageScreen(vm, ui)
                        Screen.Hunt -> HuntScreen(vm, ui)
                        Screen.News -> NewsScreen(vm, ui)
                        Screen.Guide -> GuideScreen()
                        Screen.Settings -> SettingsScreen(vm, ui)
                        is Screen.Detail -> key(s.carId) { DetailScreen(vm, ui, s.carId) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopFor(vm: AppVm, ui: Ui) {
    val s = ui.screen
    val title = when (s) {
        Screen.Home -> "Peg Hunter"
        Screen.Database -> tr("Database", "Databáza")
        Screen.Scan -> tr("Scan a car", "Skenovať auto")
        Screen.Garage -> tr("My garage", "Moja garáž")
        Screen.Hunt -> tr("Hunt", "Lov")
        Screen.News -> tr("News", "Novinky")
        Screen.Guide -> tr("Collector's guide", "Príručka zberateľa")
        Screen.Settings -> tr("Settings", "Nastavenia")
        is Screen.Detail -> tr("Car detail", "Detail auta")
    }
    Bar(title, if (s in AppVm.TABS) null else vm::back) {
        TextButton({ vm.settings { it.copy(lang = if (ui.lang == Lang.SK) Lang.EN else Lang.SK) } }) {
            Text(if (ui.lang == Lang.SK) "EN" else "SK", color = Gold, style = MaterialTheme.typography.titleMedium)
        }
        if (s != Screen.Settings) IconButton({ vm.open(Screen.Settings) }) {
            Icon(Icons.Filled.Settings, tr("Settings", "Nastavenia"))
        }
    }
}

@Composable
private fun Tabs(vm: AppVm, ui: Ui) {
    val camera = ImageVector.vectorResource(R.drawable.ic_camera)
    val items = listOf(
        Triple(Screen.Home, Icons.Filled.Home, tr("Home", "Domov")),
        Triple(Screen.Database, Icons.Filled.Search, tr("Cars", "Autá")),
        Triple(Screen.Scan, camera, tr("Scan", "Sken")),
        Triple(Screen.Garage, Icons.AutoMirrored.Filled.List, tr("Garage", "Garáž")),
        Triple(Screen.Hunt, Icons.Filled.Star, tr("Hunt", "Lov")),
    )
    val current = ui.stack.lastOrNull { it in AppVm.TABS }
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        items.forEach { (s, icon, label) ->
            NavigationBarItem(
                selected = s == current, onClick = { vm.open(s) },
                icon = { Icon(icon, null) }, label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@Composable
fun HomeScreen(vm: AppVm, ui: Ui) {
    val l = LocalLang.current
    val ctx = LocalContext.current
    val hunt = remember(ui.cars) {
        val y = ui.cars.filter { it.rarity == Rarity.STH }.maxOfOrNull { it.year }
        ui.cars.filter { it.year == y && it.rarity == Rarity.STH }.sortedBy { it.case.ifEmpty { "~" } }
    }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(onClick = { vm.open(Screen.Garage) }) {
                if (ui.garage.owned.isEmpty()) {
                    Text(tr("Your garage is empty", "Tvoja garáž je prázdna"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        tr("Scan your first car or pick one from the database. The app then keeps track of its value.",
                            "Naskenuj prvé auto alebo ho vyber z databázy. Aplikácia potom sleduje jeho hodnotu."),
                        Modifier.padding(top = 4.dp),
                    )
                } else {
                    Text(tr("Value of your garage", "Hodnota tvojej garáže"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Pricing.format(ui.total, ui.settings, l), style = MaterialTheme.typography.displaySmall)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Stat(tr("Cars", "Autá"), "${ui.garage.owned.sumOf { it.qty }}")
                        Stat(tr("Paid", "Zaplatené"), Pricing.format(ui.paid, ui.settings, l))
                        Stat(tr("Wanted", "Hľadám"), "${ui.garage.wishes.size}")
                    }
                }
            }
        }
        item {
            Button({ vm.open(Screen.Scan) }, Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.medium) {
                Icon(painterResource(R.drawable.ic_camera), null)
                Spacer(Modifier.width(10.dp))
                Text(tr("Scan a car", "Skenovať auto"), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (ui.syncedYears.isEmpty() || ui.sync.running) item { SyncPanel(vm, ui) }
        item { Heading(tr("Supers to look for now", "Supery, ktoré teraz hľadať"), tr("All", "Všetky")) { vm.open(Screen.Hunt) } }
        items(hunt.take(3), key = { it.id }) { c -> CarRow(ui, c) { vm.open(Screen.Detail(c.id)) } }
        item { Heading(tr("News", "Novinky"), tr("All", "Všetky")) { vm.open(Screen.News) } }
        items(Content.digest.take(2)) { d -> DigestCard(d) { openUrl(ctx, d.url) } }
        item {
            Panel(onClick = { vm.open(Screen.Guide) }) {
                Text(tr("Collector's guide", "Príručka zberateľa"), style = MaterialTheme.typography.titleLarge)
                Text(tr("Spotting Supers, where to search, fakes, prices and storage", "Ako spoznať Super, kde hľadať, falzifikáty, ceny a uskladnenie"))
            }
        }
    }
}

@Composable
fun SyncPanel(vm: AppVm, ui: Ui) {
    var all by remember { mutableStateOf(false) }
    Panel {
        Text(tr("Full catalogue", "Celý katalóg"), style = MaterialTheme.typography.titleLarge)
        Text(
            tr("${ui.cars.size} cars in the app. Download whole years, with photos, from the Hot Wheels Wiki.",
                "V aplikácii je ${ui.cars.size} áut. Stiahni si celé ročníky aj s fotkami z Hot Wheels Wiki."),
            Modifier.padding(vertical = 4.dp),
        )
        if (ui.sync.running) {
            LinearProgressIndicator({ ui.sync.done.toFloat() / ui.sync.total.coerceAtLeast(1) }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text("${ui.sync.done} / ${ui.sync.total}")
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { all = !all }) {
                Checkbox(all, { all = it })
                Text(tr("Everything since 2000 (otherwise the last 5 years)", "Všetko od roku 2000 (inak posledných 5 rokov)"))
            }
            OutlinedButton({ vm.sync(if (all) WikiSync.YEARS else WikiSync.YEARS.take(5)) }) { Text(tr("Download", "Stiahnuť")) }
            if (ui.sync.finished) {
                Text(tr("Added ${ui.sync.added} cars.", "Pridaných áut: ${ui.sync.added}."), Modifier.padding(top = 6.dp))
                if (ui.sync.failed.isNotEmpty()) Text(
                    tr("Not downloaded: ${ui.sync.failed.joinToString()}. Try again later.", "Nestiahnuté: ${ui.sync.failed.joinToString()}. Skús to neskôr."),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun DigestCard(d: Digest, onOpen: () -> Unit) {
    val l = LocalLang.current
    Panel(onClick = onOpen) {
        Text(date(d.date, l), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(d.title.of(l), style = MaterialTheme.typography.titleMedium)
        Text(d.body.of(l), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

fun date(iso: String, l: Lang): String = runCatching {
    java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern(l.t("d MMM yyyy", "d. M. yyyy"), java.util.Locale.UK))
}.getOrDefault(iso)

@Composable
fun NewsScreen(vm: AppVm, ui: Ui) {
    val ctx = LocalContext.current
    val l = LocalLang.current
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Heading(tr("In short", "V skratke")) }
        items(Content.digest) { d -> DigestCard(d) { openUrl(ctx, d.url) } }
        item { Heading(tr("Latest from collectors' sites", "Najnovšie zo zberateľských webov"), tr("Refresh", "Obnoviť")) { vm.refreshNews() } }
        if (ui.newsLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (ui.newsFailed && !ui.newsLoading) item {
            Text(tr("The news could not be loaded. Check your internet and refresh.", "Novinky sa nepodarilo načítať. Skontroluj internet a obnov."))
        }
        if (l == Lang.SK && ui.news.isNotEmpty()) item {
            Text("Články sú v angličtine a otvoria sa v prehliadači.", style = MaterialTheme.typography.bodySmall)
        }
        items(ui.news, key = { it.link }) { n ->
            Panel(onClick = { openUrl(ctx, n.link) }) {
                val d = if (n.timeMs > 0) date(java.time.Instant.ofEpochMilli(n.timeMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString(), l) + "  ·  " else ""
                Text(d + n.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun GuideScreen() {
    val l = LocalLang.current
    var open by remember { mutableIntStateOf(0) }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(Content.guide.size) { i ->
            val t = Content.guide[i]
            Panel(onClick = { open = if (open == i) -1 else i }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.title.of(l), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    Icon(if (open == i) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null)
                }
                if (open == i) t.body.forEach { Bullet(it.of(l)) }
            }
        }
    }
}
