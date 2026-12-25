package ru.r3xed.qsolog.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.toComposeImageBitmap
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.LatLon
import ru.r3xed.qsolog.data.Place
import ru.r3xed.qsolog.tr

/**
 * "QTH на карте": when the callbooks gave no QTH, the town is searched by name (OpenStreetMap) and the point picked
 * on the map; [onPick] gets the town's name for QTH and the point (its 6-character locator goes into the card).
 */
@Composable
fun QthPickerDialog(
    initial: String,
    start: LatLon?,
    search: suspend (String) -> List<Place>,
    onPick: (name: String, point: LatLon) -> Unit,
    onDismiss: () -> Unit,
) {
    val x = LocalExtra.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initial) }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf(initial) }
    var point by remember { mutableStateOf<LatLon?>(null) }
    // Bumped when a found place is chosen: the map flies there.
    var flyTo by remember { mutableStateOf<Pair<LatLon, Int>?>(null) }

    fun runSearch() {
        val q = query.trim()
        if (q.length < 2 || busy) return
        busy = true; problem = null
        scope.launch {
            try {
                results = search(q)
                if (results.isEmpty()) problem = tr("Ничего не найдено: попробуйте добавить область или страну")
            } catch (e: Exception) {
                problem = tr("Поиск не удался: %s", e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) { if (initial.trim().length >= 2) runSearch() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 900.dp).fillMaxSize().padding(40.dp), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("QTH на карте"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Закрыть")) }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Населённый пункт")) },
                    singleLine = true,
                    trailingIcon = {
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        else IconButton(onClick = ::runSearch) { Icon(Icons.Filled.Search, tr("Найти")) }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    shape = RoundedCornerShape(12.dp),
                )
                problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                if (results.isNotEmpty()) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(12.dp)).background(x.field)) {
                    items(results) { p ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                name = p.name; point = p.point; flyTo = p.point to ((flyTo?.second ?: 0) + 1)
                            }.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(p.name + "  " + p.locator, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(p.full, style = MaterialTheme.typography.bodyMedium, color = x.muted, maxLines = 2)
                        }
                        HorizontalDivider(color = x.line)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
                    val primary = MaterialTheme.colorScheme.primary
                    val markers = remember(point, name) { listOfNotNull(point?.let { MapMarker(it, name.ifBlank { Geo.latLonToLocator(it) }, primary) }) }
                    // The view moves only when a found place is chosen; a click just moves the marker.
                    val fit = remember(flyTo) { listOf(flyTo?.first ?: start ?: LatLon(55.75, 37.6)) }
                    MarkerMap(
                        markers, null, interactive = true, filledLabels = true, fitHint = tr("Показать точку"),
                        modifier = Modifier.fillMaxSize(), fitTo = fit, onTapMap = { point = it },
                    )
                }
                Text(
                    point?.let { tr("Локатор %s · %s", Geo.latLonToLocator(it), name.ifBlank { tr("без названия") }) }
                        ?: tr("Найдите населённый пункт или нажмите на карту"),
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text(tr("Отмена")) }
                    Button(onClick = { point?.let { onPick(name.ifBlank { query.trim() }, it) } }, enabled = point != null) { Text(tr("Применить")) }
                }
            }
        }
    }
}

/** The station's photo: from QRZ.ru / QRZ.com while the card is filled, or kept on this device ("file:…"). */
@Composable
fun CallPhoto(url: String, modifier: Modifier = Modifier, name: String = "", corner: androidx.compose.ui.unit.Dp = 12.dp) {
    // The file as downloaded (kept for "Сохранить" in full size) and the picture made of it.
    val loaded by produceState<Pair<ByteArray, androidx.compose.ui.graphics.ImageBitmap>?>(null, url) {
        value = withContext(Dispatchers.IO) {
            try {
                // "file:…" — the photo this device kept with a contact or a history entry.
                val bytes = if (url.startsWith("file:")) java.io.File(java.net.URI(url)).readBytes()
                else ru.r3xed.qsolog.data.QsoPhotos.download(url)
                bytes?.let { it to org.jetbrains.skia.Image.makeFromEncoded(it).toComposeImageBitmap() }
            } catch (e: Exception) {
                null
            }
        }
    }
    val (bytes, b) = loaded ?: return
    var big by remember { mutableStateOf(false) }
    Image(
        b, tr("Фото корреспондента"),
        modifier = modifier.clip(RoundedCornerShape(corner)).clickable(onClickLabel = tr("Открыть фото крупно")) { big = true },
        contentScale = ContentScale.Crop,
    )
    if (big) PhotoViewer(b, onSave = { savePhotoFile(bytes, name) }) { big = false }
}

/** "Из файла": a picture of the user's own as the station's photo; null — the dialog was closed. */
internal fun pickPhotoFile(): java.io.File? {
    val d = java.awt.FileDialog(null as java.awt.Frame?, tr("Фото корреспондента"), java.awt.FileDialog.LOAD)
    val kinds = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
    d.setFilenameFilter { _, n -> n.substringAfterLast('.').lowercase() in kinds }
    // Windows has no filename filter in this dialog, it takes a mask.
    if (System.getProperty("os.name").startsWith("Windows")) d.file = kinds.joinToString(";") { "*.$it" }
    ru.r3xed.qsolog.FileDirs.show(d)
    return d.file?.let { java.io.File(d.directory, it) }
}

/** The picture of [f], no larger than 1600 px a side (a camera's is many megabytes); null when it is not a picture. */
internal fun ownPhotoBytes(f: java.io.File): ByteArray? {
    if (f.length() !in 1..60_000_000L) return null
    val bytes = f.readBytes()
    val img = runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
    val k = 1600f / maxOf(img.width, img.height)
    if (k >= 1f && bytes.size <= 2_000_000) return bytes
    val w = (img.width * minOf(k, 1f)).toInt().coerceAtLeast(1)
    val h = (img.height * minOf(k, 1f)).toInt().coerceAtLeast(1)
    val to = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
    // JPEG has no transparency: a transparent PNG goes on white.
    to.canvas.clear(org.jetbrains.skia.Color.WHITE)
    to.canvas.drawImageRect(
        img, org.jetbrains.skia.Rect.makeWH(img.width.toFloat(), img.height.toFloat()), org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
        org.jetbrains.skia.SamplingMode.MITCHELL, null, true,
    )
    return to.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 88)?.bytes
}

/** "Сохранить фото": the file as it came from the callbook (full size), to a place the user picks. */
internal fun savePhotoFile(bytes: ByteArray, name: String) {
    val ext = ru.r3xed.qsolog.data.QsoPhotos.extension(bytes)
    val d = java.awt.FileDialog(null as java.awt.Frame?, tr("Сохранить фото"), java.awt.FileDialog.SAVE)
    d.file = (name.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "photo" }) + "." + ext
    ru.r3xed.qsolog.FileDirs.show(d)
    val file = d.file ?: return
    val out = java.io.File(d.directory, if (file.contains('.')) file else "$file.$ext")
    runCatching { out.writeBytes(bytes) }
}

/**
 * The photo large over the window: the mouse wheel zooms towards the pointer, dragging moves it, a double click zooms
 * in (or back), Esc or ✕ closes it.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun PhotoViewer(img: androidx.compose.ui.graphics.ImageBitmap, onSave: (() -> Unit)? = null, onClose: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var boxSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    fun zoomAt(factor: Float, at: androidx.compose.ui.geometry.Offset) {
        val s = (scale * factor).coerceIn(1f, 10f)
        if (s == 1f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero; return }
        // The point under the pointer stays where it is.
        val c = androidx.compose.ui.geometry.Offset(boxSize.width / 2f, boxSize.height / 2f)
        offset = (offset - (at - c)) * (s / scale) + (at - c)
        scale = s
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val focus = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        Box(
            Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.94f).clip(RoundedCornerShape(16.dp))
                .background(androidx.compose.ui.graphics.Color.Black)
                .onSizeChanged { boxSize = it }
                .focusRequester(focus).focusable()
                .onPreviewKeyEvent { e ->
                    if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val c = androidx.compose.ui.geometry.Offset(boxSize.width / 2f, boxSize.height / 2f)
                    when (e.key) {
                        androidx.compose.ui.input.key.Key.Escape -> { onClose(); true }
                        androidx.compose.ui.input.key.Key.Plus, androidx.compose.ui.input.key.Key.Equals, androidx.compose.ui.input.key.Key.NumPadAdd -> { zoomAt(1.25f, c); true }
                        androidx.compose.ui.input.key.Key.Minus, androidx.compose.ui.input.key.Key.NumPadSubtract -> { zoomAt(0.8f, c); true }
                        androidx.compose.ui.input.key.Key.Zero, androidx.compose.ui.input.key.Key.NumPad0 -> { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero; true }
                        else -> false
                    }
                }
                .onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll) { ev ->
                    val ch = ev.changes.firstOrNull() ?: return@onPointerEvent
                    zoomAt(if (ch.scrollDelta.y < 0) 1.15f else 1 / 1.15f, ch.position)
                    ev.changes.forEach { it.consume() }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag -> change.consume(); if (scale > 1f) offset += drag }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { p -> if (scale > 1f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero } else zoomAt(2.5f, p) })
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                img, tr("Фото корреспондента"),
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                contentScale = ContentScale.Fit,
            )
            if (onSave != null) androidx.compose.material3.TextButton(
                onClick = onSave,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
            ) {
                Icon(Icons.Filled.FileDownload, null, tint = androidx.compose.ui.graphics.Color.White)
                Text(tr("Сохранить фото"), color = androidx.compose.ui.graphics.Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp))
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape)) {
                Icon(Icons.Filled.Close, tr("Закрыть (Esc)"), tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(28.dp))
            }
            Text(
                tr("Колесо мыши или + и − — масштаб, перетаскивание — сдвиг, двойной щелчок — крупнее или обратно"),
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
