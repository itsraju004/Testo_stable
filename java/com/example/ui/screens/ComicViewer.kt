package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import com.example.data.*
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Downloads once per comic version; an admin update changes the version and so the file name. */
private suspend fun downloadPdf(dir: File, comic: Comic): File = withContext(Dispatchers.IO) {
    val file = File(dir, "comic_${(comic.pdfUrl + comic.version).hashCode()}.pdf")
    if (file.length() > 0) return@withContext file
    val part = File.createTempFile("comic", ".part", dir)
    val conn = URL(comic.pdfUrl).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
        conn.inputStream.use { input -> part.outputStream().use { out ->
            val buffer = ByteArray(65536)
            while (true) {
                ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
        } }
        check(part.renameTo(file))
        file
    } finally {
        conn.disconnect()
        part.delete()
    }
}

private class Pdf(private val file: File) {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = try { PdfRenderer(fd) } catch (e: Exception) { fd.close(); file.delete(); throw e }
    private val lock = Mutex()
    private var closed = false
    val count = renderer.pageCount

    suspend fun render(index: Int): Bitmap? = lock.withLock {
        if (closed) null else withContext(Dispatchers.Default) {
            renderer.openPage(index).use { page ->
                val width = 1440
                val bitmap = Bitmap.createBitmap(width, width * page.height / page.width, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }

    suspend fun close() = lock.withLock { closed = true; renderer.close(); fd.close() }
}

@Composable
fun ComicViewer(comic: Comic, onClaimXp: suspend () -> Boolean, onPractice: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var pdf by remember { mutableStateOf<Pdf?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(comic, attempt) {
        failed = false
        pdf = null
        try {
            val file = downloadPdf(context.cacheDir, comic)
            pdf = withContext(Dispatchers.IO) { Pdf(file) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }
    DisposableEffect(pdf) {
        val open = pdf
        onDispose {
            if (open != null) kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { open.close() }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                val list = rememberLazyListState()
                val doc = pdf
                val page by remember(doc) { derivedStateOf {
                    val info = list.layoutInfo
                    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
                    val item = info.visibleItemsInfo.lastOrNull { it.offset <= middle }?.index ?: 0
                    (item + 1).coerceAtMost(doc?.count ?: 1)
                } }
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("✕ বন্ধ") }
                    Text(comic.title, Modifier.weight(1f), maxLines = 1)
                    if (doc != null) Text("Page $page / ${doc.count}")
                }
                if (doc == null) {
                    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                        if (failed) {
                            Text("কমিক লোড করা যায়নি")
                            Button(onClick = { attempt++ }) { Text("আবার চেষ্টা করুন") }
                        } else CircularProgressIndicator()
                    }
                } else {
                    var zoom by remember { mutableFloatStateOf(1f) }
                    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF202020)).pointerInput(Unit) {
                        // Only two-finger gestures are taken here; one-finger drags stay normal scrolling.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } > 1) {
                                    zoom = (zoom * event.calculateZoom()).coerceIn(1f, 4f)
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }) {
                        val width = maxWidth * zoom
                        Box(Modifier.horizontalScroll(rememberScrollState())) {
                            LazyColumn(Modifier.width(width).fillMaxHeight(), state = list, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(doc.count) { index ->
                                    val bitmap by produceState<Bitmap?>(null, doc, index) {
                                        value = try { doc.render(index) } catch (e: Exception) { null }
                                    }
                                    val shown = bitmap
                                    if (shown == null) {
                                        Box(Modifier.fillMaxWidth().height(480.dp), Alignment.Center) { CircularProgressIndicator() }
                                    } else {
                                        Image(shown.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                                    }
                                }
                                item {
                                    var gained by remember { mutableStateOf(false) }
                                    LaunchedEffect(Unit) {
                                        try { if (onClaimXp()) gained = true } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
                                    }
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (gained) Text("🎉 +$COMIC_XP XP", color = Color.White)
                                        Button(onClick = onPractice) { Text("এই টপিকের MCQ অনুশীলন করুন") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
