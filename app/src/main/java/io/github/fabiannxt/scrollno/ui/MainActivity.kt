package io.github.fabiannxt.scrollno.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.fabiannxt.scrollno.data.Store
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    /** Ob die App gerade sichtbar ist – Wartezeiten laufen nur dann. */
    val resumed = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = Store.get(this)
        setContent {
            ScrollNoTheme {
                MainScreen(store, resumed.value)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed.value = true
    }

    override fun onPause() {
        resumed.value = false
        super.onPause()
    }
}

private data class Page(val title: String, val infoTitle: String, val info: String)

private val pages = listOf(
    Page(
        "Status",
        "Status",
        "Hier siehst du, ob der Blocker läuft und wie viel Zeit du heute in Instagram und YouTube verbracht hast. " +
            "Die Punktreihe füllt sich bis zu deinem Tageslimit und wird orange, wenn es erreicht ist.",
    ),
    Page(
        "Regeln",
        "Regeln",
        "Hier stellst du ein, ob Reels und Shorts blockiert werden, wie lange du die Apps pro Tag nutzen willst " +
            "und was passiert, wenn das Limit erreicht ist.\n\n" +
            "Damit du Limits nicht spontan lockerst, sind die Regeln gesperrt. Zum Ändern musst du kurz warten – " +
            "danach sind sie 10 Minuten lang offen. In den ersten 15 Minuten nach dem Einschalten ist alles frei.",
    ),
    Page(
        "Diagnose",
        "Diagnose",
        "Wenn das Blockieren nicht (mehr) klappt – z. B. nach einem Instagram-Update –, kannst du hier den Aufbau " +
            "eines Bildschirms erfassen. Erfasst werden nur technische Element-Namen, keine Texte, keine Namen, " +
            "keine Nachrichten. Das Ergebnis kannst du gefahrlos weitergeben.",
    ),
)

@Composable
private fun MainScreen(store: Store, resumed: Boolean) {
    val te = LocalTe.current
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    BackHandler(enabled = pager.currentPage != 0) {
        scope.launch { pager.animateScrollToPage(0) }
    }

    DotGrid {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("SCROLL NO", style = TeType.display, color = te.text, modifier = Modifier.weight(1f))
                val p = pages[pager.currentPage]
                InfoButton(p.infoTitle, p.info)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                pages.forEachIndexed { i, p ->
                    val active = pager.currentPage == i
                    Column(
                        Modifier
                            .width(IntrinsicSize.Max)
                            .clickable(role = Role.Tab) { scope.launch { pager.animateScrollToPage(i) } },
                    ) {
                        Label(p.title, color = if (active) te.text else te.muted)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .height(2.dp)
                                .fillMaxWidth()
                                .background(if (active) te.signal else Color.Transparent),
                        )
                    }
                }
            }
            // Eigene Wisch-Erkennung: greift überall (auch über Kacheln, Schaltern, Textfeldern),
            // nicht nur auf freiem Hintergrund.
            HorizontalPager(
                state = pager,
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxSize()
                    .swipeBetweenPages { dir ->
                        val target = (pager.currentPage + dir).coerceIn(0, pages.lastIndex)
                        if (target != pager.currentPage) scope.launch { pager.animateScrollToPage(target) }
                    },
            ) { index ->
                when (index) {
                    0 -> StatusPage(store)
                    1 -> RulesPage(store, resumed)
                    else -> DiagnosePage(store)
                }
            }
        }
    }
}

/**
 * Erkennt waagerechtes Wischen schon bevor die Inhalte es bekommen (PointerEventPass.Initial).
 * Ist die Bewegung klar waagerecht und weit genug, wird geblättert; senkrechtes Scrollen und
 * Antippen bleiben unberührt.
 *
 * @param onSwipe +1 = nächste Seite (nach links gewischt), -1 = vorige Seite
 */
private fun Modifier.swipeBetweenPages(onSwipe: (Int) -> Unit): Modifier = pointerInput(Unit) {
    val distance = 48.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var dx = 0f
        var dy = 0f
        var horizontal: Boolean? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val delta = change.positionChange()
            dx += delta.x
            dy += delta.y
            if (horizontal == null && (abs(dx) > viewConfiguration.touchSlop || abs(dy) > viewConfiguration.touchSlop)) {
                horizontal = abs(dx) > abs(dy) * 1.2f
            }
            if (horizontal == false) break
            if (horizontal == true) {
                change.consume()
                if (abs(dx) > distance) {
                    onSwipe(if (dx < 0) 1 else -1)
                    // Rest der Geste schlucken, damit nichts darunter ausgelöst wird
                    while (true) {
                        val rest = awaitPointerEvent(PointerEventPass.Initial)
                        rest.changes.forEach { it.consume() }
                        if (rest.changes.none { it.pressed }) break
                    }
                    break
                }
            }
        }
    }
}
