@file:OptIn(ExperimentalMaterial3Api::class)

package org.printlab.printsearch.ui

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import org.printlab.printsearch.R
import org.printlab.printsearch.data.*

private fun formatPrice(p: Double): String = if (p % 1.0 == 0.0) p.toLong().toString() else p.toString()

@StringRes
internal fun NameResult.errorRes(): Int? = when (this) {
    NameResult.OK -> null
    NameResult.EMPTY -> R.string.collection_empty
    NameResult.EXISTS -> R.string.collection_exists
    NameResult.LIMIT -> R.string.collection_limit
}

/**
 * A result card (search results and library). ★ keeps the model in the favorites, the folder button opens
 * the collections; [onRemove] adds a "remove from this list" button (library page).
 */
@Composable
internal fun ModelCard(
    m: Model, fav: Boolean, onFav: () -> Unit, onCollections: () -> Unit, onOpen: () -> Unit,
    removeLabel: String? = null, onRemove: (() -> Unit)? = null,
) {
    val c = PS.colors
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.line, shape).clickable(onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(c.line), contentAlignment = Alignment.Center) {
            Text("🧊", fontSize = 34.sp) // visible until the picture is loaded (or when there is none)
            if (m.thumb != null) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(m.thumb).crossfade(true).build(),
                    contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(44.dp).clip(CircleShape)
                    .background(Color(0x99000000)).clickable(onClick = onFav),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (fav) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = stringResource(if (fav) R.string.remove_from_favorites else R.string.add_favorite),
                    tint = if (fav) Color(0xFFFFC53D) else Color.White, modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.clip(CircleShape).background(c.bg).border(1.dp, c.line, CircleShape)
                    .padding(start = 4.dp, end = 11.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiteIcon(m.site, 22.dp)
                Spacer(Modifier.width(7.dp))
                Text(m.site.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            }
            Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = c.text)
            val stats = listOfNotNull(m.likes?.let { "♥ $it" }, m.downloads?.let { "⬇ $it" }).joinToString("  ")
            val meta = listOf(m.author.orEmpty(), stats).filter { it.isNotEmpty() }.joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, color = c.muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            m.price?.let { p ->
                Text(
                    if (p > 0) stringResource(R.string.ps_paidP, formatPrice(p)) else stringResource(R.string.ps_free),
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text,
                )
            }
            // Three icon buttons of equal width (a text "Open" button got squeezed in a two-column grid).
            val share: () -> Unit = {
                runCatching {
                    // Share (PrintSearch 0.6.0): the system share sheet with the title and the link
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, m.title)
                        putExtra(Intent.EXTRA_TEXT, "${m.title}\n${m.url}")
                    }
                    ctx.startActivity(Intent.createChooser(send, null))
                }
            }
            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardAction(onOpen) {
                    Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = stringResource(R.string.ps_open), tint = c.accent, modifier = Modifier.size(22.dp))
                }
                CardAction(onCollections) { Text("📁", fontSize = 18.sp) }
                CardAction(share) {
                    Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share), tint = c.text, modifier = Modifier.size(20.dp))
                }
            }
            if (removeLabel != null && onRemove != null) {
                OutlineButton(removeLabel, Modifier.fillMaxWidth().heightIn(min = 44.dp), onClick = onRemove)
            }
        }
    }
}

/** One of the equal-width icon buttons under a card. */
@Composable
private fun RowScope.CardAction(onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val c = PS.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.weight(1f).height(44.dp).clip(shape).background(c.card).border(1.dp, c.line, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
internal fun Skeleton() {
    val c = PS.colors
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f / 4.1f).clip(shape).border(1.dp, c.line, shape)
            .background(Brush.horizontalGradient(listOf(c.card, c.line, c.card), startX = t * 900f - 300f, endX = t * 900f + 300f)),
    )
}

/** Name entry (new / rename collection). [onConfirm] returns an error message resource, or null when done. */
@Composable
internal fun NameDialog(
    @StringRes title: Int, initial: String, @StringRes confirm: Int,
    onDismiss: () -> Unit, onConfirm: (String) -> Int?,
) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<Int?>(null) }
    val c = PS.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card, titleContentColor = c.text, textContentColor = c.text,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(LibraryData.MAX_NAME); error = null }, singleLine = true,
                label = { Text(stringResource(R.string.collection_name)) },
                isError = error != null,
                supportingText = { error?.let { Text(stringResource(it)) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                shape = RoundedCornerShape(12.dp), colors = psFieldColors(),
            )
        },
        confirmButton = {
            TextButton(onClick = { val e = onConfirm(text); if (e == null) onDismiss() else error = e }) {
                Text(stringResource(confirm), color = c.accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.muted) } },
    )
}

/** Puts a model in one or several collections (and lets you create one on the spot). */
@Composable
internal fun CollectionsSheet(vm: MainViewModel, model: Model, onDismiss: () -> Unit) {
    val c = PS.colors
    val lib = vm.library
    val key = Saved.keyOf(model.site, model.id)
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.card, contentColor = c.text,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.my_collections), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(model.title, color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (lib.collections.isEmpty()) Text(stringResource(R.string.no_collections), color = c.muted, fontSize = 14.sp)
            lib.collections.forEach { (name, keys) ->
                val on = key in keys
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                        .clickable { vm.toggleInCollection(name, model, !on) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PSCheck(on)
                    Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${keys.size}", color = c.muted, fontSize = 13.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName, onValueChange = { newName = it.take(LibraryData.MAX_NAME); error = null },
                    modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.new_collection)) }, colors = psFieldColors(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                )
                PrimaryButton(stringResource(R.string.create), Modifier.height(56.dp), enabled = newName.isNotBlank()) {
                    val r = vm.createCollection(newName, add = model)
                    error = r.errorRes()
                    if (r == NameResult.OK) newName = ""
                }
            }
            error?.let { Text(stringResource(it), color = c.bad, fontSize = 13.sp) }
            PrimaryButton(stringResource(R.string.ok), Modifier.fillMaxWidth().height(48.dp), onClick = onDismiss)
        }
    }
}
