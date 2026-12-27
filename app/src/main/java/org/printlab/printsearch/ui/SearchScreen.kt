@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package org.printlab.printsearch.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.printlab.printsearch.R
import org.printlab.printsearch.data.*

private val FullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** Like the desktop app: a centred "hero" first, then the search bar moves to the top with the results. */
@Composable
fun SearchScreen(vm: MainViewModel, onSettings: () -> Unit, onLibrary: () -> Unit) {
    val c = PS.colors
    Scaffold(containerColor = c.bg) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            AnimatedContent(
                targetState = vm.hasSearched,
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) },
                label = "view",
            ) { searched ->
                if (searched) ResultsView(vm, onSettings, onLibrary) else Hero(vm, onSettings, onLibrary)
            }
        }
    }
}

@Composable
private fun GearButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = PS.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.size(44.dp).clip(shape).background(c.card).border(1.dp, c.line, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.ps_settings), tint = c.text, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun LibraryButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = PS.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.size(44.dp).clip(shape).background(c.card).border(1.dp, c.line, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.library), tint = Color(0xFFFFC53D), modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun Hero(vm: MainViewModel, onSettings: () -> Unit, onLibrary: () -> Unit) {
    val c = PS.colors
    var showFilters by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🔎 PrintSearch", fontSize = 38.sp, fontWeight = FontWeight.Bold, color = c.text)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (vm.kind == Kind.LASER) R.string.tagline_laser else R.string.ps_tagline),
                color = c.muted, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            ModeSwitch(vm)
            Spacer(Modifier.height(16.dp))
            SearchBox(vm, hero = true, Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            FiltersButton(vm.filters.activeCount(vm.kind)) { showFilters = true }
        }
        // Drawn last so it sits above the full-screen column and receives the taps.
        Row(Modifier.align(Alignment.TopEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LibraryButton(onLibrary)
            GearButton(onSettings)
        }
    }
    if (showFilters) FiltersSheet(vm) { showFilters = false }
}

/** 3D printing / Laser: the same switch as the desktop app, next to the search bar. */
@Composable
private fun ModeSwitch(vm: MainViewModel) {
    val c = PS.colors
    Row(
        Modifier.clip(CircleShape).background(c.card).border(1.dp, c.line, CircleShape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(Kind.PRINT to R.string.mode_print, Kind.LASER to R.string.mode_laser).forEach { (k, label) ->
            val on = vm.kind == k
            Box(
                Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (on) c.accent else Color.Transparent)
                    .clickable { vm.changeKind(k) }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(label), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else c.text)
            }
        }
    }
}

@Composable
private fun SitePill(vm: MainViewModel, s: Site) {
    val f = vm.filters
    val on = s in f.sites
    Pill(s.label, on, leading = { SiteIcon(s, 22.dp) }) {
        vm.updateFilters(f.copy(sites = if (on) f.sites - s else f.sites + s))
    }
}

@Composable
private fun FiltersButton(count: Int, onClick: () -> Unit) {
    val c = PS.colors
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).background(c.card)
            .border(1.dp, if (count > 0) c.accent else c.line, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.filters), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(20.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Text("$count", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** All the filters of the desktop interface, in a bottom sheet (big touch targets, one hand). */
@Composable
private fun FiltersSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val c = PS.colors
    val f = vm.filters
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.card, contentColor = c.text,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.filters), fontSize = 20.sp, fontWeight = FontWeight.Bold)

            SheetLabel(stringResource(R.string.sites))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Site.of(vm.kind).forEach { SitePill(vm, it) }
            }

            SheetLabel(stringResource(R.string.ps_price))
            Choices(
                listOf(
                    PriceFilter.ALL to stringResource(R.string.ps_all),
                    PriceFilter.FREE to stringResource(R.string.ps_free),
                    PriceFilter.PAID to stringResource(R.string.ps_paid),
                ),
                f.price,
            ) { vm.updateFilters(f.copy(price = it)) }

            SheetLabel(stringResource(R.string.ps_sort))
            Choices(
                listOf(
                    Sort.RELEVANCE to stringResource(R.string.ps_relevance),
                    Sort.LIKES to stringResource(R.string.ps_likes),
                    Sort.DOWNLOADS to stringResource(R.string.ps_downloads),
                ),
                f.sort,
            ) { vm.updateFilters(f.copy(sort = it)) }

            SheetLabel(stringResource(R.string.ps_perSite))
            Choices(listOf(6, 12, 24, 50, 100).map { it to "$it" }, f.perSite) { vm.updateFilters(f.copy(perSite = it)) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MinField(Modifier.weight(1f), stringResource(R.string.ps_minLikes), f.minLikes) { vm.updateFilters(f.copy(minLikes = it)) }
                MinField(Modifier.weight(1f), stringResource(R.string.ps_minDl), f.minDownloads) { vm.updateFilters(f.copy(minDownloads = it)) }
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlineButton(stringResource(R.string.reset_filters), Modifier.heightIn(min = 48.dp), enabled = f.activeCount(vm.kind) > 0) {
                    vm.updateFilters(Filters())
                }
                PrimaryButton(stringResource(R.string.ok), Modifier.weight(1f).height(48.dp), onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, color = PS.colors.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, t) -> Pill(t, selected == v) { onSelect(v) } }
    }
}

@Composable
private fun MinField(modifier: Modifier, label: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = if (value == 0) "" else value.toString(),
        onValueChange = { onChange(it.filter(Char::isDigit).take(7).toIntOrNull() ?: 0) },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        colors = psFieldColors(),
    )
}

@Composable
private fun SearchBox(vm: MainViewModel, hero: Boolean, modifier: Modifier) {
    val c = PS.colors
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it.take(200) },
                modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                singleLine = true,
                shape = RoundedCornerShape(if (hero) 16.dp else 12.dp),
                textStyle = TextStyle(fontSize = if (hero) 17.sp else 15.sp),
                placeholder = { Text(stringResource(if (vm.kind == Kind.LASER) R.string.placeholder_laser else R.string.ps_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    if (vm.query.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close, contentDescription = null, tint = c.muted,
                            modifier = Modifier.clip(CircleShape).clickable { vm.query = "" }.padding(8.dp).size(20.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.search() }),
                colors = psFieldColors(),
            )
            PrimaryButton(
                stringResource(R.string.ps_search),
                Modifier.height(56.dp),
                loading = vm.loading.isNotEmpty(),
            ) { focus.clearFocus(); vm.search() }
        }
        AnimatedVisibility(visible = focused && vm.historyEnabled && vm.history.isNotEmpty()) {
            HistoryPanel(vm) { focus.clearFocus(); vm.search(it) }
        }
    }
}

@Composable
private fun HistoryPanel(vm: MainViewModel, onPick: (String) -> Unit) {
    val c = PS.colors
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.padding(top = 6.dp).fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.line, shape)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ps_recent), color = c.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.ps_clearAll), color = c.accent, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.clearHistory() }.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        HorizontalDivider(color = c.line)
        vm.history.forEach { h ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPick(h) }.padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(h, color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).clickable { vm.removeHistory(h) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.ps_remove), tint = c.muted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ResultsView(vm: MainViewModel, onSettings: () -> Unit, onLibrary: () -> Unit) {
    val c = PS.colors
    val uri = LocalUriHandler.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val results = vm.results
    val gridState = rememberLazyGridState()
    var stageVisible by remember { mutableStateOf(true) }
    var showFilters by remember { mutableStateOf(false) }
    var pickerFor by remember { mutableStateOf<Model?>(null) }

    // The top bar slides away while scrolling down (more room for results) and comes back when scrolling up.
    LaunchedEffect(gridState) {
        var prevI = 0
        var prevO = 0
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }.collect { (i, o) ->
            val down = i > prevI || (i == prevI && o > prevO + 24)
            val up = i < prevI || (i == prevI && o < prevO - 24)
            when {
                i == 0 && o < 24 -> stageVisible = true
                down -> stageVisible = false
                up -> stageVisible = true
            }
            if (down || up) { prevI = i; prevO = o }
        }
    }
    // Scrolling the list closes the keyboard.
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.isScrollInProgress }.collect { if (it) focus.clearFocus() }
    }
    val showTop by remember { derivedStateOf { gridState.firstVisibleItemIndex > 6 } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().imePadding()) {
            AnimatedVisibility(
                visible = stageVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Column(
                        Modifier.fillMaxWidth().background(c.bg).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "🔎 PrintSearch", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text,
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.goHome() }.wrapContentHeight(Alignment.CenterVertically),
                            )
                            LibraryButton(onLibrary)
                            Spacer(Modifier.width(8.dp))
                            GearButton(onSettings)
                        }
                        SearchBox(vm, hero = false, Modifier.fillMaxWidth())
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ModeSwitch(vm)
                            FiltersButton(vm.filters.activeCount(vm.kind)) { showFilters = true }
                        }
                    }
                    HorizontalDivider(color = c.line)
                }
            }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(160.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                notices(vm, onSettings)
                item("status", span = FullWidth) {
                    val text = when {
                        vm.loading.isNotEmpty() ->
                            stringResource(R.string.ps_loadingSites, vm.batchTotal - vm.loading.size, vm.batchTotal, results.size)
                        results.isNotEmpty() -> stringResource(R.string.ps_results, results.size)
                        else -> ""
                    }
                    if (text.isNotEmpty()) Text(text, color = c.muted, fontSize = 14.sp)
                }
                items(results, key = { "${it.site}:${it.id}" }) { m ->
                    ModelCard(
                        m, fav = vm.isFavorite(m), onFav = { vm.toggleFavorite(m) },
                        onCollections = { pickerFor = m },
                        onOpen = { runCatching { uri.openUri(m.url) } },
                    )
                }
                if (vm.loading.isNotEmpty()) {
                    items(if (results.isNotEmpty()) 3 else 8, key = { "skeleton$it" }) { Skeleton() }
                }
                if (vm.hasSearched && vm.loading.isEmpty() && results.isEmpty() && vm.errors.isEmpty() && vm.skipped.isEmpty() && !vm.pickSite) {
                    item("none", span = FullWidth) { Text(stringResource(R.string.ps_none), color = c.muted) }
                }
                if (vm.canLoadMore) {
                    item("more", span = FullWidth) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            OutlineButton(stringResource(R.string.ps_loadMore), Modifier.fillMaxWidth().heightIn(min = 48.dp)) { vm.loadMore() }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = showTop,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(c.accent)
                    .clickable { scope.launch { gridState.animateScrollToItem(0); stageVisible = true } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.scroll_top), tint = Color.White)
            }
        }
    }
    if (showFilters) FiltersSheet(vm) { showFilters = false }
    pickerFor?.let { CollectionsSheet(vm, it) { pickerFor = null } }
}

private fun LazyGridScope.notices(vm: MainViewModel, onSettings: () -> Unit) {
    if (vm.pickSite) {
        item("pick", span = FullWidth) { Msg { Text(stringResource(R.string.ps_pickSite), fontSize = 13.sp) } }
    }
    // Several sites often fail for the same reason: one message for all of them (like the desktop app).
    vm.errors.entries.groupBy({ it.value }, { it.key }).forEach { (msg, sites) ->
        item("err:$msg", span = FullWidth) {
            Msg(error = true) { Text("${sites.joinToString(", ") { it.label }} : $msg", fontSize = 13.sp, color = PS.colors.bad) }
        }
    }
    if (vm.skipped.isNotEmpty()) {
        item("skipped", span = FullWidth) {
            val names = vm.skipped.joinToString(", ") { it.label }
            Msg {
                if (vm.mode == SearchMode.SERVER) {
                    Text(stringResource(R.string.needs_key_server, names), fontSize = 13.sp)
                } else {
                    Text(stringResource(R.string.ps_needKey, names), fontSize = 13.sp)
                    Text(
                        stringResource(R.string.ps_openSettings), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        color = PS.colors.accent,
                        modifier = Modifier.heightIn(min = 40.dp).clickable(onClick = onSettings).wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
        }
    }
}
