package org.printlab.printsearch.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.printlab.printsearch.R

private class GuidePage(val emoji: String, @param:StringRes val title: Int, @param:StringRes val text: Int)

private val pages = listOf(
    GuidePage("🔎", R.string.guide_1_title, R.string.guide_1_text),
    GuidePage("🧊", R.string.guide_2_title, R.string.guide_2_text),
    GuidePage("⭐", R.string.guide_3_title, R.string.guide_3_text),
    GuidePage("⚙️", R.string.guide_4_title, R.string.guide_4_text),
)

/** First-start guide (the desktop app has one too): four short pages, then it disappears. Replayable from Settings. */
@Composable
fun GuideScreen(onDone: () -> Unit) {
    val c = PS.colors
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.size - 1
    Scaffold(containerColor = c.bg) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDone) { Text(stringResource(R.string.guide_skip), color = c.muted) }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                val p = pages[i]
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(p.emoji, fontSize = 64.sp)
                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(p.title), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(p.text), fontSize = 16.sp, color = c.muted, textAlign = TextAlign.Center, lineHeight = 24.sp)
                }
            }
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(pages.size) { i ->
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (i == pager.currentPage) c.accent else c.line))
                }
            }
            PrimaryButton(
                stringResource(if (last) R.string.guide_start else R.string.guide_next),
                Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
        }
    }
}
