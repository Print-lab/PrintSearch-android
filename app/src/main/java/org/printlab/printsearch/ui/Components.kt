package org.printlab.printsearch.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.printlab.printsearch.R
import org.printlab.printsearch.data.Site

@DrawableRes
internal fun Site.iconRes(): Int = when (this) {
    Site.THINGIVERSE -> R.drawable.ic_site_thingiverse
    Site.PRINTABLES -> R.drawable.ic_site_printables
    Site.MAKERWORLD -> R.drawable.ic_site_makerworld
    Site.THANGS -> R.drawable.ic_site_thangs
    Site.CULTS -> R.drawable.ic_site_cults3d
    Site.MYMINIFACTORY -> R.drawable.ic_site_myminifactory
    // the laser sections reuse the icon of their site, like the desktop app
    Site.MAKERWORLD_LASER -> R.drawable.ic_site_makerworld
    Site.ATOMM -> R.drawable.ic_site_atomm
    Site.CULTS_LASER -> R.drawable.ic_site_cults3d
}

/** The desktop app's site icons; the white ones (MakerWorld, Thangs) sit on a dark tile, like .sico there. */
@Composable
internal fun SiteIcon(site: Site, size: Dp = 22.dp) {
    val shape = RoundedCornerShape(6.dp)
    val dark = site == Site.MAKERWORLD || site == Site.MAKERWORLD_LASER || site == Site.THANGS
    val base = Modifier.size(size).clip(shape)
    val mod = if (dark) base.background(Color(0xFF14171A)).border(1.dp, Color(0x66808080), shape).padding(3.dp) else base
    Image(painterResource(site.iconRes()), contentDescription = null, modifier = mod, contentScale = ContentScale.Fit)
}

@Composable
internal fun PSCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = PS.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
internal fun PrimaryButton(
    text: String, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false, onClick: () -> Unit,
) {
    val c = PS.colors
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.accent, contentColor = c.onAccent,
            disabledContainerColor = c.accent.copy(alpha = .5f), disabledContentColor = c.onAccent.copy(alpha = .8f),
        ),
    ) {
        Text(text, fontSize = 14.sp)
        if (loading) {
            Spacer(Modifier.width(8.dp))
            CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = c.onAccent)
        }
    }
}

@Composable
internal fun OutlineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = PS.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.alpha(if (enabled) 1f else .6f).clip(shape).background(c.card).border(1.dp, c.line, shape)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, color = c.text) }
}

@Composable
internal fun Msg(error: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = PS.colors
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, if (error) c.bad else c.line, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
internal fun StatePill(on: Boolean, text: String) {
    val c = PS.colors
    Text(
        text, fontSize = 12.sp, color = if (on) c.ok else c.muted,
        modifier = Modifier.clip(CircleShape).background(c.bg).border(1.dp, if (on) c.ok else c.line, CircleShape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

@Composable
internal fun PSCheck(on: Boolean, modifier: Modifier = Modifier) {
    val c = PS.colors
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier.size(18.dp).clip(shape).background(if (on) c.accent else c.card).border(1.dp, if (on) c.accent else c.muted, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) {
            Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                val w = size.width
                val h = size.height
                val tick = Path().apply {
                    moveTo(w * 0.08f, h * 0.52f)
                    lineTo(w * 0.40f, h * 0.84f)
                    lineTo(w * 0.94f, h * 0.18f)
                }
                drawPath(tick, c.onAccent, style = Stroke(width = size.minDimension * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** A setting that is on or off: a switch, as in PrintSearch 0.6.0 (checkboxes are kept for choosing in lists). */
@Composable
internal fun PSSwitchRow(label: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val c = PS.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), color = c.text)
        Switch(
            checked = on, onCheckedChange = null, // the whole row is the touch target
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
                uncheckedThumbColor = c.muted, uncheckedTrackColor = c.card, uncheckedBorderColor = c.line,
            ),
        )
    }
}

/** A native-looking <select>: small bordered box + dropdown menu. */
@Composable
internal fun <T> Select(label: String?, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val c = PS.colors
    val shape = RoundedCornerShape(8.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Text(label, color = c.muted, fontSize = 13.sp)
        Box {
            Row(
                Modifier.clip(shape).border(1.dp, c.line, shape).background(c.card).clickable { open = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(options.firstOrNull { it.first == selected }?.second.orEmpty(), fontSize = 13.sp, color = c.text)
                Text(" ▾", fontSize = 11.sp, color = c.muted)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false })
                }
            }
        }
    }
}

@Composable
internal fun psFieldColors(): TextFieldColors {
    val c = PS.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.card, unfocusedContainerColor = c.card, disabledContainerColor = c.card,
        focusedBorderColor = c.accent, unfocusedBorderColor = c.line,
        focusedTextColor = c.text, unfocusedTextColor = c.text, cursorColor = c.accent,
        focusedPlaceholderColor = c.muted, unfocusedPlaceholderColor = c.muted,
        focusedLabelColor = c.accent, unfocusedLabelColor = c.muted,
    )
}

/** A rounded toggle/choice chip with a 44 dp touch target (phone-friendly version of the desktop chips). */
@Composable
internal fun Pill(
    text: String, on: Boolean, modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val c = PS.colors
    Row(
        modifier.heightIn(min = 44.dp).clip(CircleShape)
            .background(if (on) c.accent.copy(alpha = .14f) else c.card)
            .border(1.dp, if (on) c.accent else c.line, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 14.sp, color = c.text, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
}
