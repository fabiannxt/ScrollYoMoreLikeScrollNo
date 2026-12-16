package io.github.fabiannxt.scrollno.logic

enum class Decision { ALLOW, BLOCK }

/** Wie geblockt wird. */
enum class BlockAction {
    /** Zurück-Taste drücken. */
    BACK,

    /** Instagram: auf den Startseiten-Tab tippen (aus dem Reels-Tab heraus). */
    GO_HOME_TAB,

    /** Instagram: auf den Nachrichten-Tab tippen (man kam von dort). */
    GO_DIRECT_TAB,
}

/** @param urgent sofort handeln, ohne Bestätigung (z. B. Reels kommen beim Wischen ins Bild) */
data class Verdict(val decision: Decision, val action: BlockAction = BlockAction.BACK, val urgent: Boolean = false) {
    companion object {
        val ALLOW = Verdict(Decision.ALLOW)
        fun block(action: BlockAction = BlockAction.BACK, urgent: Boolean = false) = Verdict(Decision.BLOCK, action, urgent)
    }
}

/**
 * Entscheidet, ob ein Kurzvideo-Bildschirm erlaubt ist.
 *
 * Instagram: Reels sind nur erlaubt, wenn man sie **aus einem Chat** öffnet
 * (also ein Reel, das jemand geschickt hat). Wischt man im Player zum nächsten
 * Reel, ist das ein fremdes Reel → geblockt. Der Reels-Tab ist immer geblockt.
 *
 * YouTube: Der Shorts-Player ist geblockt – außer er wurde **aus einer Playlist** geöffnet.
 * Dann ist auch Weiterwischen erlaubt (das sind die nächsten Shorts der Playlist).
 *
 * Reine Logik ohne Android – deshalb mit Unit-Tests abgesichert.
 */
class ShortVideoPolicy(
    /** So lange nach dem letzten gesehenen Chat zählt ein geöffnetes Reel als „aus dem Chat“. */
    private val dmWindowMs: Long = 4_000,
    /** Scroll-Ereignisse direkt nach dem Öffnen zählen nicht als Wischen (Aufbau des Players). */
    private val openGraceMs: Long = 1_500,
) {
    private var lastDmSeenAt: Long? = null
    private var inViewer = false
    private var allowedViewerSince: Long? = null

    /** Von welchem Tab man zuletzt kam – dorthin geht es zurück, wenn Reels beim Wischen auftauchen. */
    private var lastTabAction = BlockAction.GO_HOME_TAB

    private var lastPlaylistSeenAt: Long? = null
    private var inShorts = false
    private var shortsAllowed = false

    /**
     * @param selectedIds ausgewählte Elemente (zum Merken, ob man von Startseite oder Nachrichten kommt)
     */
    fun onScreen(app: TargetApp, screen: Screen, now: Long, selectedIds: Set<String> = emptySet()): Verdict {
        if (app == TargetApp.INSTAGRAM && screen == Screen.OTHER) {
            when {
                Rules.IG_DIRECT_TAB in selectedIds -> lastTabAction = BlockAction.GO_DIRECT_TAB
                Rules.IG_FEED_TAB in selectedIds -> lastTabAction = BlockAction.GO_HOME_TAB
            }
        }
        return when (app) {
            TargetApp.YOUTUBE -> onYouTubeScreen(screen, now)
            TargetApp.INSTAGRAM -> onInstagramScreen(screen, now)
        }
    }

    private fun onYouTubeScreen(screen: Screen, now: Long): Verdict = when (screen) {
        Screen.SHORTS_PLAYER -> {
            if (!inShorts) {
                inShorts = true
                shortsAllowed = lastPlaylistSeenAt?.let { now - it <= dmWindowMs } ?: false
            }
            if (shortsAllowed) Verdict.ALLOW else Verdict.block()
        }

        Screen.YT_PLAYLIST -> {
            lastPlaylistSeenAt = now
            inShorts = false
            shortsAllowed = false
            Verdict.ALLOW
        }

        else -> {
            inShorts = false
            shortsAllowed = false
            Verdict.ALLOW
        }
    }

    private fun onInstagramScreen(screen: Screen, now: Long): Verdict = when (screen) {
        Screen.REELS_TAB -> {
            leaveViewer()
            Verdict.block(lastTabAction)
        }

        // Reels liegen beim Wischen zwischen Startseite und Nachrichten → überspringen:
        // von der Startseite weiter zu den Nachrichten, von den Nachrichten weiter zur Startseite.
        Screen.REELS_PEEK -> {
            leaveViewer()
            val skipTo = if (lastTabAction == BlockAction.GO_DIRECT_TAB) BlockAction.GO_HOME_TAB else BlockAction.GO_DIRECT_TAB
            Verdict.block(skipTo, urgent = true)
        }

        Screen.DM_THREAD -> {
            lastDmSeenAt = now
            leaveViewer()
            Verdict.ALLOW
        }

        // Absender sichtbar = sicher ein geschicktes Reel. Beim Öffnen erlauben; Wischschutz bleibt.
        Screen.REEL_FROM_CHAT -> {
            if (!inViewer) {
                inViewer = true
                allowedViewerSince = now
            }
            if (allowedViewerSince != null) Verdict.ALLOW else Verdict.block()
        }

        Screen.REEL_VIEWER -> {
            if (!inViewer) {
                inViewer = true
                val fromDm = lastDmSeenAt?.let { now - it <= dmWindowMs } ?: false
                allowedViewerSince = if (fromDm) now else null
            }
            if (allowedViewerSince != null) Verdict.ALLOW else Verdict.block()
        }

        Screen.OTHER, Screen.SHORTS_PLAYER, Screen.YT_PLAYLIST -> {
            leaveViewer()
            Verdict.ALLOW
        }
    }

    /** Instagram: im Reel-Player wurde gewischt. */
    fun onReelPagerScrolled(now: Long): Verdict {
        val since = allowedViewerSince
        if (!inViewer) return Verdict.ALLOW // Ereignis ohne erkannten Player: nichts tun
        if (since != null && now - since <= openGraceMs) return Verdict.ALLOW
        allowedViewerSince = null
        // Der Chat wurde gerade benutzt → nach dem Blocken soll wieder ein Reel aus dem Chat gehen.
        return Verdict.block()
    }

    private fun leaveViewer() {
        inViewer = false
        allowedViewerSince = null
    }
}

enum class GateResult { NOTHING, CHECK_AGAIN, ACT }

/**
 * Schutz vor Fehlalarmen beim Blocken:
 *  - Ein „blocken“ muss sich bei einer zweiten Prüfung kurz danach bestätigen
 *    (Bildschirmwechsel erzeugen kurz verwirrende Zwischenzustände).
 *  - Nach einer Aktion wird eine Weile nichts mehr gedrückt – sonst würde zweimal
 *    „Zurück“ die App schließen („Zum Beenden erneut tippen“).
 */
class BlockGate(
    private val confirmMinMs: Long = 150,
    private val confirmMaxMs: Long = 1_200,
    private val cooldownMs: Long = 2_000,
) {
    private var firstSeenAt: Long? = null
    private var lastActionAt: Long? = null

    /** Dringend (Reels kommen beim Wischen ins Bild): sofort, nur kurze Pause gegen Doppel-Aktionen. */
    fun onUrgent(now: Long, minGapMs: Long = 1_500): GateResult {
        lastActionAt?.let { if (now - it < minGapMs) return GateResult.NOTHING }
        firstSeenAt = null
        lastActionAt = now
        return GateResult.ACT
    }

    fun onVerdict(block: Boolean, now: Long): GateResult {
        if (!block) {
            firstSeenAt = null
            return GateResult.NOTHING
        }
        lastActionAt?.let { if (now - it < cooldownMs) return GateResult.NOTHING }
        val first = firstSeenAt
        if (first == null || now - first > confirmMaxMs) {
            firstSeenAt = now
            return GateResult.CHECK_AGAIN
        }
        if (now - first < confirmMinMs) return GateResult.CHECK_AGAIN
        firstSeenAt = null
        lastActionAt = now
        return GateResult.ACT
    }
}
