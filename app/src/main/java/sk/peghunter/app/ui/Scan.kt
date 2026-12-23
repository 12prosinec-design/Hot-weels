package sk.peghunter.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.runBlocking
import sk.peghunter.app.*
import java.util.UUID
import java.util.concurrent.Executors

@Composable
fun ScanScreen(vm: AppVm, ui: Ui) {
    if (ui.scan.photo != null) {
        ScanResult(vm, ui); return
    }
    val ctx = LocalContext.current
    fun granted() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var ok by remember { mutableStateOf(granted()) }
    var asked by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ok = granted() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok = it; asked = true }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::scan) }
    fun gallery() = pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    if (ok) Camera(vm, ui, ::gallery)
    else Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Text(tr("Point the camera at the card or the car", "Namier fotoaparát na kartu alebo auto"), style = MaterialTheme.typography.titleLarge)
            Bullet(tr("On a card: the app reads the name, number and toy code.", "V blistri: aplikácia prečíta názov, číslo a kód hračky."))
            Bullet(tr("Loose: it recognises the car from its shape, with your Gemini key.", "Bez obalu: rozpozná auto podľa tvaru, s tvojím kľúčom Gemini."))
            Button({
                if (asked) ctx.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else ask.launch(Manifest.permission.CAMERA)
            }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(if (asked) tr("Allow the camera in phone settings", "Povoliť fotoaparát v nastaveniach") else tr("Turn on the camera", "Zapnúť fotoaparát"))
            }
            OutlinedButton(::gallery, Modifier.fillMaxWidth()) { Text(tr("Choose a photo", "Vybrať fotku")) }
        }
    }
}

private fun ImageProxy.upright(max: Int): Bitmap {
    val b = toBitmap()
    val m = Matrix().apply {
        postRotate(imageInfo.rotationDegrees.toFloat())
        val s = max.toFloat() / maxOf(b.width, b.height)
        if (s < 1f) postScale(s, s)
    }
    return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
}

@Composable
private fun Camera(vm: AppVm, ui: Ui, gallery: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val lang = LocalLang.current
    val view = remember { PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    val worker = remember { Executors.newSingleThreadExecutor() }
    val main = remember { ContextCompat.getMainExecutor(ctx) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<Car?>(null) }

    DisposableEffect(owner) {
        var provider: ProcessCameraProvider? = null
        var gone = false
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        val useCase = capture
        val future = ProcessCameraProvider.getInstance(ctx)
        var last = 0L
        analysis.setAnalyzer(worker) { p ->
            p.use {
                val now = System.currentTimeMillis()
                if (now - last < 700) return@use
                last = now
                // Runs on its own thread, so waiting here only skips camera frames.
                val car = runCatching { runBlocking { vm.liveCode(p.upright(1280)) } }.getOrNull()
                if (car != null) main.execute { found = car }
            }
        }
        future.addListener({
            if (gone) return@addListener
            try {
                val pr = future.get().also { provider = it }
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                pr.unbindAll()
                camera = pr.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, useCase, analysis)
            } catch (e: Exception) {
                failed = true
            }
        }, main)
        onDispose {
            gone = true
            provider?.unbindAll()
            analysis.clearAnalyzer()
            worker.shutdown()
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView({ view }, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.Center).fillMaxWidth(0.82f).aspectRatio(1.15f).border(3.dp, Gold, RoundedCornerShape(18.dp)))
            Text(
                if (failed) tr("The camera is not available. Choose a photo instead.", "Fotoaparát nie je dostupný. Vyber radšej fotku.")
                else tr("Fit the card or car in the frame. A toy code is found by itself.", "Zmesti kartu alebo auto do rámu. Kód hračky sa nájde sám."),
                Modifier.align(Alignment.TopCenter).padding(12.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                color = Color.White,
            )
            found?.let { c ->
                Box(Modifier.align(Alignment.BottomCenter).padding(12.dp)) { CarRow(ui, c) { vm.open(Screen.Detail(c.id)) } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(gallery, Modifier.width(100.dp)) { Text(tr("Photo", "Fotka"), color = Color.White) }
            val label = tr("Take a picture", "Odfotiť")
            Button({
                busy = true
                capture.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val b = runCatching { image.use { it.upright(2000) } }.getOrNull()
                        main.execute { busy = false; if (b != null) vm.scan(b) else vm.say(lang.t("Try again", "Skús znova")) }
                    }

                    override fun onError(e: ImageCaptureException) {
                        main.execute { busy = false; vm.say(lang.t("The picture failed. Try again.", "Fotka sa nepodarila. Skús znova.")) }
                    }
                })
            }, Modifier.size(76.dp).semantics { contentDescription = label }, enabled = !busy && camera != null, shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(28.dp), color = Color.White)
                else Box(Modifier.size(54.dp).border(3.dp, Color.White, CircleShape))
            }
            TextButton({ torch = !torch; camera?.cameraControl?.enableTorch(torch) }, Modifier.width(100.dp), enabled = camera?.cameraInfo?.hasFlashUnit() == true) {
                Text(if (torch) tr("Light off", "Zhasnúť") else tr("Light", "Svetlo"), color = Color.White)
            }
        }
    }
}

@Composable
private fun ScanResult(vm: AppVm, ui: Ui) {
    val s = ui.scan
    val l = LocalLang.current
    var add by remember { mutableStateOf<Car?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        s.photo?.let {
            Image(it.asImageBitmap(), tr("Your photo", "Tvoja fotka"), Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        }
        OutlinedButton(vm::clearScan, Modifier.fillMaxWidth()) { Text(tr("Scan another", "Skenovať ďalšie")) }
        if (s.working) Working(tr("Reading the card…", "Čítam kartu…"))
        if (s.aiWorking) Working(tr("Recognising the car…", "Rozpoznávam auto…"))
        s.aiError?.let { Panel { Text(it, color = MaterialTheme.colorScheme.error); TextButton(vm::askAi) { Text(tr("Try again", "Skúsiť znova")) } } }
        s.ai?.let { a ->
            Panel {
                if (a.name.isEmpty()) Text(tr("The AI did not recognise a car. Try a sharper photo from the side.", "AI auto nerozpoznala. Skús ostrejšiu fotku zboku."))
                else {
                    Text(tr("AI recognition, ${a.confidence}% sure", "AI rozpoznanie, istota ${a.confidence} %"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(a.name, style = MaterialTheme.typography.headlineSmall)
                    Text(listOfNotNull(a.year?.toString(), a.series.ifEmpty { null }, a.color.ifEmpty { null }).joinToString("  ·  "))
                    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RarityTag(a.rarity)
                        if (a.lowEur != null && a.highEur != null) Text(tr("AI estimate ", "Odhad AI ") + range(Price(a.lowEur, a.lowEur, a.highEur, Basis.CLASS), ui.settings, l))
                    }
                    Text(a.reason, style = MaterialTheme.typography.bodyMedium)
                    if (a.rarity == Rarity.STH) Text(tr("Check the tyres, paint and TH yourself. AI can be wrong.", "Over si gumy, lak a TH sám. AI sa môže mýliť."), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (s.matches.isNotEmpty()) {
            Heading(if (s.matches.first().byCode) tr("Found by code", "Nájdené podľa kódu") else tr("Which one is it?", "Ktoré to je?"))
            s.matches.take(8).forEach { m ->
                CarRow(ui, m.car) { vm.open(Screen.Detail(m.car.id)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ add = m.car }) { Text(tr("Add with this photo", "Pridať s touto fotkou")) }
                    if (s.barcode != null && ui.garage.barcodes[s.barcode] != m.car.id) TextButton({
                        vm.linkBarcode(s.barcode, m.car)
                        vm.say(l.t("Barcode remembered", "Čiarový kód zapamätaný"))
                    }) { Text(tr("Remember barcode", "Zapamätať čiarový kód")) }
                }
            }
        } else if (!s.working && !s.aiWorking && s.ai == null) Panel {
            Text(tr("No car found in the text", "V texte sa auto nenašlo"), style = MaterialTheme.typography.titleLarge)
            Text(tr("Photograph the front of the card straight on, or the small print with the code.", "Odfoť prednú stranu karty kolmo alebo drobný text s kódom."))
            if (ui.syncedYears.isEmpty()) Text(tr("Ordinary cars older than 2027 appear after you download the full catalogue in Settings.", "Bežné autá staršie ako 2027 pribudnú, keď si v Nastaveniach stiahneš celý katalóg."), Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.open(Screen.Database) }) { Text(tr("Search by name", "Hľadať podľa názvu")) }
                if (!ui.hasKey) OutlinedButton({ vm.open(Screen.Settings) }) { Text(tr("Turn on AI", "Zapnúť AI")) }
            }
        }
        if (ui.hasKey && s.ai == null && !s.aiWorking && !s.working && s.aiError == null) OutlinedButton(vm::askAi, Modifier.fillMaxWidth()) { Text(tr("Ask the AI", "Opýtať sa AI")) }
        if (!s.working && !s.aiWorking) OutlinedButton({
            val a = s.ai
            add = Car("", a?.year ?: java.time.LocalDate.now().year, a?.name.orEmpty(), a?.rarity ?: Rarity.MAINLINE, a?.toy.orEmpty(), a?.number?.substringBefore('/').orEmpty(), a?.series.orEmpty(), color = a?.color.orEmpty())
        }, Modifier.fillMaxWidth()) { Text(tr("None of these: add my own", "Žiadne z nich: pridať vlastné")) }
    }
    val c = add
    if (c != null && c.id.isEmpty()) CustomDialog(c, { add = null }) { add = vm.addCustom(it) }
    else if (c != null) {
        val o = remember(c.id) { Owned(UUID.randomUUID().toString(), c, pack = if (s.ai != null && s.barcode == null) Pack.LOOSE else Pack.CARD, addedMs = System.currentTimeMillis()) }
        OwnedDialog(vm, ui, o, s.photo, false) { add = null }
    }
}

@Composable
private fun Working(text: String) = Panel {
    Text(text); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
}

@Composable
private fun CustomDialog(c: Car, onClose: () -> Unit, onSave: (Car) -> Unit) {
    val l = LocalLang.current
    var name by remember { mutableStateOf(c.name) }
    var year by remember { mutableStateOf("${c.year}") }
    var rarity by remember { mutableStateOf(c.rarity) }
    val y = year.toIntOrNull()?.takeIf { it in 1968..2100 }
    AlertDialog(
        onClose, title = { Text(tr("Own car", "Vlastné auto")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Name", "Názov")) }, singleLine = true)
                OutlinedTextField(year, { year = it }, label = { Text(tr("Year", "Rok")) }, singleLine = true, isError = y == null)
                Chips(Rarity.entries.map { it to it.label(l) }, rarity) { rarity = it }
            }
        },
        confirmButton = { TextButton({ onSave(c.copy(name = name.trim(), year = y!!, rarity = rarity)) }, enabled = name.isNotBlank() && y != null) { Text(tr("Next", "Ďalej")) } },
        dismissButton = { TextButton(onClose) { Text(tr("Cancel", "Zrušiť")) } },
    )
}
