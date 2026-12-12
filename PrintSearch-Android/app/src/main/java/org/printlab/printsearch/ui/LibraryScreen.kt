@file:OptIn(ExperimentalMaterial3Api::class)

package org.printlab.printsearch.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.printlab.printsearch.R
import org.printlab.printsearch.data.*

private const val PAGE = 60 // cards drawn at a time, so that a large library stays fast
private val FullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** ★ My library: favorites and collections, kept on this phone. Same page as the desktop app's library. */
@Composable
fun LibraryScreen(vm: MainViewModel, onBack: () -> Unit) {
    val c = PS.colors
    val uri = LocalUriHandler.current
    val lib = vm.library
    LaunchedEffect(Unit) { vm.resetExport() }

    var tab by rememberSaveable { mutableStateOf<String?>(null) } // null = favorites
    var filter by rememberSaveable { mutableStateOf("") }
    var pickerFor by remember { mutableStateOf<Model?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) } // "new" | "rename" | "delete"

    val current = tab?.takeIf { it in lib.collections } // the selected collection may have been deleted
    var shown by rememberSaveable(current, filter) { mutableStateOf(PAGE) }
    val q = filter.trim().lowercase()
    val keys = if (current == null) lib.favorites else lib.collections[current].orEmpty()
    val items = remember(lib, current, q) {
        keys.mapNotNull { lib.models[it] }
            .filter { q.isEmpty() || "${it.title} ${it.author} ${it.site.label}".lowercase().contains(q) }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) vm.exportLibrary(u)
    }

    Scaffold(containerColor = c.bg) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            modifier = Modifier.padding(pad).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("top", span = FullWidth) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlineButton(stringResource(R.string.ps_back), Modifier.heightIn(min = 44.dp), onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    OutlineButton(stringResource(R.string.export_json), Modifier.heightIn(min = 44.dp), enabled = lib.models.isNotEmpty()) {
                        export.launch("printsearch-library.json")
                    }
                }
            }
            item("title", span = FullWidth) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("★ " + stringResource(R.string.library), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.text)
                    Text(stringResource(R.string.library_note), fontSize = 13.sp, color = c.muted)
                    vm.exportResult?.let {
                        if (it.isEmpty()) Text(stringResource(R.string.export_done), fontSize = 13.sp, color = c.ok)
                        else Text(stringResource(R.string.export_failed, it), fontSize = 13.sp, color = c.bad)
                    }
                }
            }
            item("tabs", span = FullWidth) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("★ ${stringResource(R.string.favorites)} (${lib.favorites.size})", current == null) { tab = null }
                    lib.collections.forEach { (name, list) ->
                        Pill("📁 $name (${list.size})", current == name) { tab = name }
                    }
                    Pill("＋ ${stringResource(R.string.new_collection)}", false) { dialog = "new" }
                }
            }
            if (current != null) {
                item("manage", span = FullWidth) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton(stringResource(R.string.rename), Modifier.heightIn(min = 44.dp)) { dialog = "rename" }
                        OutlineButton(stringResource(R.string.delete_collection), Modifier.heightIn(min = 44.dp)) { dialog = "delete" }
                    }
                }
            }
            item("filter", span = FullWidth) {
                OutlinedTextField(
                    value = filter, onValueChange = { filter = it.take(100) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(stringResource(R.string.filter_library)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), colors = psFieldColors(),
                )
            }
            if (items.isEmpty()) {
                item("empty", span = FullWidth) {
                    val text = when {
                        q.isNotEmpty() -> stringResource(R.string.ps_none)
                        current == null -> stringResource(R.string.empty_favorites)
                        else -> stringResource(R.string.empty_collection)
                    }
                    Text(text, color = c.muted)
                }
            }
            items(items.take(shown), key = { it.key }) { s ->
                val m = remember(s) { s.toModel() }
                ModelCard(
                    m, fav = lib.isFavorite(s.key), onFav = { vm.toggleFavorite(m) },
                    onCollections = { pickerFor = m },
                    onOpen = { runCatching { uri.openUri(m.url) } },
                    removeLabel = stringResource(if (current == null) R.string.remove_from_favorites else R.string.remove_from_collection),
                    onRemove = { if (current == null) vm.removeFromFavorites(s.key) else vm.removeFromCollection(current, s.key) },
                )
            }
            if (items.size > shown) {
                item("more", span = FullWidth) {
                    OutlineButton(stringResource(R.string.ps_loadMore), Modifier.fillMaxWidth().heightIn(min = 48.dp)) { shown += PAGE }
                }
            }
        }
    }

    when (dialog) {
        "new" -> NameDialog(R.string.new_collection, "", R.string.create, { dialog = null }) { name ->
            val r = vm.createCollection(name)
            if (r == NameResult.OK) tab = name.trim().take(LibraryData.MAX_NAME)
            r.errorRes()
        }
        "rename" -> current?.let { old ->
            NameDialog(R.string.rename, old, R.string.rename, { dialog = null }) { name ->
                val r = vm.renameCollection(old, name)
                if (r == NameResult.OK) tab = name.trim().take(LibraryData.MAX_NAME)
                r.errorRes()
            }
        }
        "delete" -> current?.let { name ->
            AlertDialog(
                onDismissRequest = { dialog = null },
                containerColor = c.card, titleContentColor = c.text, textContentColor = c.text,
                title = { Text(stringResource(R.string.delete_collection)) },
                text = { Text(stringResource(R.string.delete_confirm, name)) },
                confirmButton = {
                    TextButton(onClick = { vm.deleteCollection(name); tab = null; dialog = null }) {
                        Text(stringResource(R.string.delete), color = c.bad)
                    }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel), color = c.muted) } },
            )
        }
    }
    pickerFor?.let { CollectionsSheet(vm, it) { pickerFor = null } }
}
