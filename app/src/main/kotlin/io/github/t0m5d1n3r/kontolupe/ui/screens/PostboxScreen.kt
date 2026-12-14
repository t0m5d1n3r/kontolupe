@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.t0m5d1n3r.kontolupe.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.createBitmap
import io.github.t0m5d1n3r.kontolupe.AppViewModel
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.insights.docType
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import io.github.t0m5d1n3r.kontolupe.data.SharedFiles
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.uiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Postbox: Dokumentliste direkt von comdirect (nur mit bestehender Sitzung, ohne neue TAN), Filter wie in der
 * Finance Console, PDF in der App ansehen oder über das Teilen-Menü/eine andere App weitergeben.
 */
@Composable
fun PostboxScreen(state: UiState, vm: AppViewModel, modifier: Modifier = Modifier) {
    val available = vm.postboxAvailable
    LaunchedEffect(available) {
        if (available && state.documents == null) vm.loadDocuments()
    }
    val docs = state.documents
    if (docs == null && !available) {
        Column(modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.postbox_offline), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = vm::connect, Modifier.padding(top = 16.dp)) { Text(stringResource(R.string.status_connect)) }
        }
        return
    }

    var query by rememberSaveable { mutableStateOf("") }
    var hideAds by rememberSaveable { mutableStateOf(true) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Pair<PostboxDocument, File>?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fmt = rememberFmt()
    val shareTitle = stringResource(R.string.action_share)

    val shown = remember(docs, query, hideAds, unreadOnly) {
        val q = query.trim().lowercase()
        docs.orEmpty().filter { d ->
            (!hideAds || !d.advertisement) && (!unreadOnly || d.unread) &&
                (q.isEmpty() || d.name.lowercase().contains(q) || docType(d).lowercase().contains(q))
        }
    }

    LazyColumn(modifier.testTag("postbox-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item(key = "filter") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text(stringResource(R.string.postbox_search)) },
                modifier = Modifier.fillMaxWidth(),
            )
            // FlowRow: bei großer Schrift rutschen Chips und Knopf in die nächste Zeile statt abgeschnitten zu werden
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = hideAds, onClick = { hideAds = !hideAds }, label = { Text(stringResource(R.string.postbox_hide_ads)) })
                FilterChip(selected = unreadOnly, onClick = { unreadOnly = !unreadOnly }, label = { Text(stringResource(R.string.postbox_unread_only)) })
                TextButton(onClick = vm::loadDocuments, enabled = available && !state.documentsLoading) { Text(stringResource(R.string.action_refresh)) }
            }
            if (state.documentsLoading || state.busy) {
                if (state.documentsLoading) Hint(stringResource(R.string.postbox_loading))
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
            }
            if (docs != null) Hint(stringResource(R.string.postbox_count, shown.size.toString()))
            if (docs != null && shown.isEmpty()) Hint(stringResource(R.string.postbox_empty))
        }
        items(shown, key = { "d-" + it.id }) { d ->
            Column(
                Modifier.fillMaxWidth().clickable(enabled = available && !state.busy) {
                    scope.launch {
                        val file = vm.documentFile(d) ?: return@launch
                        if (d.isHtml) {
                            if (!SharedFiles.open(context, file, "text/html")) vm.showError(uiText(R.string.open_no_app))
                        } else {
                            viewing = d to file
                        }
                    }
                }.padding(vertical = 10.dp),
            ) {
                Text(
                    d.name.ifEmpty { "–" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (d.unread) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val tags = listOfNotNull(
                    d.created?.let(fmt::date),
                    docType(d).takeIf { it.isNotEmpty() && it != d.name },
                    stringResource(R.string.postbox_unread).takeIf { d.unread },
                    stringResource(R.string.postbox_ad).takeIf { d.advertisement },
                )
                Text(tags.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
        }
    }

    viewing?.let { (doc, file) ->
        Dialog(onDismissRequest = { viewing = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(doc.name, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { SharedFiles.share(context, file, doc.mimeType.ifEmpty { "application/pdf" }, shareTitle) }) {
                            Text(stringResource(R.string.action_share))
                        }
                        TextButton(onClick = { if (!SharedFiles.open(context, file, "application/pdf")) vm.showError(uiText(R.string.open_no_app)) }) {
                            Text(stringResource(R.string.action_open))
                        }
                        TextButton(onClick = { viewing = null }) { Text(stringResource(R.string.action_back)) }
                    }
                    PdfPages(file, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Zeigt die Seiten einer PDF mit dem PdfRenderer des Systems (ohne zusätzliche Bibliothek). */
@Composable
private fun PdfPages(file: File, modifier: Modifier = Modifier) {
    val doc = remember(file) { PdfPagesSource.open(file) }
    DisposableEffect(doc) { onDispose { doc?.close() } }
    if (doc == null) {
        PlaceholderScreen(stringResource(R.string.open_no_app), modifier)
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val widthPx = constraints.maxWidth.coerceIn(200, 1600)
        LazyColumn(contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(doc.pageCount) { i ->
                val bitmap by produceState<Bitmap?>(null, doc, i, widthPx) {
                    value = withContext(Dispatchers.IO) { doc.render(i, widthPx) }
                }
                val label = stringResource(R.string.pdf_page, (i + 1).toString(), doc.pageCount.toString())
                val b = bitmap
                if (b != null) {
                    Image(b.asImageBitmap(), contentDescription = label, modifier = Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height))
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(MaterialTheme.colorScheme.surface))
                }
            }
        }
    }
}

/** PdfRenderer ist nicht threadsicher: Seiten nacheinander rendern, Schließen erst danach. */
private class PdfPagesSource(private val fd: ParcelFileDescriptor, private val renderer: PdfRenderer) {
    private var closed = false
    val pageCount: Int = renderer.pageCount

    @Synchronized
    fun render(index: Int, widthPx: Int): Bitmap? {
        if (closed) return null
        return renderer.openPage(index).use { page ->
            val height = (widthPx.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, 4 * widthPx)
            createBitmap(widthPx, height).also {
                it.eraseColor(Color.WHITE)
                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        renderer.close()
        fd.close()
    }

    companion object {
        fun open(file: File): PdfPagesSource? = try {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                PdfPagesSource(fd, PdfRenderer(fd))
            } catch (e: Exception) {
                fd.close()
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
