package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Ochiq PDF: sahifalar kerak bo'lganda bittadan chiziladi (xotirani tejaydi). */
private class OpenPdf(private val renderer: PdfRenderer, private val pfd: ParcelFileDescriptor) {
    val pageCount: Int get() = renderer.pageCount

    // PdfRenderer bir vaqtda bitta sahifani ochishga ruxsat beradi
    private val lock = Any()

    fun renderPage(index: Int, widthPx: Int): Bitmap = synchronized(lock) {
        renderer.openPage(index).use { page ->
            val heightPx = (widthPx.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        }
    }

    fun close() {
        synchronized(lock) {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }
}

private fun openPdf(context: Context, base64: String): OpenPdf {
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    val file = File(context.cacheDir, "test_savollari.pdf")
    file.writeBytes(bytes)
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    return OpenPdf(PdfRenderer(pfd), pfd)
}

/** O'quvchi uchun: testga biriktirilgan savollar PDF'ini to'liq ekranda ko'rsatadi. */
@Composable
fun TestPdfDialog(dataBase64: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var doc by remember(dataBase64) { mutableStateOf<OpenPdf?>(null) }
    var error by remember(dataBase64) { mutableStateOf<String?>(null) }
    val holder = remember(dataBase64) { arrayOfNulls<OpenPdf>(1) }

    LaunchedEffect(dataBase64) {
        runCatching { withContext(Dispatchers.IO) { openPdf(context, dataBase64) } }
            .onSuccess { opened ->
                holder[0] = opened
                doc = opened
            }
            .onFailure { error = it.localizedMessage ?: "PDF ochilmadi." }
    }
    DisposableEffect(dataBase64) {
        onDispose {
            holder[0]?.close()
            holder[0] = null
        }
    }

    val widthPx = context.resources.displayMetrics.widthPixels
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Yopish") }
                }
                val current = doc
                val err = error
                when {
                    err != null -> Text(err, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                    current == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    else -> LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(current.pageCount) { idx -> PdfPageItem(current, idx, widthPx) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageItem(doc: OpenPdf, index: Int, widthPx: Int) {
    val bitmap by produceState<Bitmap?>(initialValue = null, doc, index) {
        value = withContext(Dispatchers.IO) { runCatching { doc.renderPage(index, widthPx) }.getOrNull() }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Sahifa ${index + 1}",
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth
        )
    } else {
        Box(modifier = Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}
