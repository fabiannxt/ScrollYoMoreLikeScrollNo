package io.github.fabiannxt.scrollno.logic

enum class SetupStep { ALLOW_RESTRICTED, ENABLE_SERVICE, BATTERY_UNRESTRICTED, OTHER_VARIANT_ACTIVE }

/**
 * Was ScrollNo über die Einrichtung weiß.
 *
 * @param restrictedAllowed „Eingeschränkte Einstellungen“ freigegeben? null = lässt sich auf diesem
 *        Handy nicht feststellen
 * @param otherVariantActive die andere ScrollNo-Version (Test bzw. echte App) ist auch als
 *        Bedienungshilfe eingeschaltet
 */
data class SetupState(
    val serviceEnabled: Boolean,
    val restrictedAllowed: Boolean?,
    val batteryUnrestricted: Boolean,
    val otherVariantActive: Boolean,
)

data class SetupItem(val step: SetupStep, val done: Boolean)

/** Einrichtungs-Liste in der Reihenfolge, in der man sie abarbeitet. */
fun setupItems(s: SetupState): List<SetupItem> = buildList {
    // Ist der Dienst an, war die Freigabe offensichtlich erteilt (oder nicht nötig).
    add(SetupItem(SetupStep.ALLOW_RESTRICTED, s.serviceEnabled || s.restrictedAllowed == true))
    add(SetupItem(SetupStep.ENABLE_SERVICE, s.serviceEnabled))
    add(SetupItem(SetupStep.BATTERY_UNRESTRICTED, s.batteryUnrestricted))
    // Nur als Warnung, wenn es zutrifft.
    if (s.serviceEnabled && s.otherVariantActive) add(SetupItem(SetupStep.OTHER_VARIANT_ACTIVE, false))
}

fun setupComplete(s: SetupState): Boolean = setupItems(s).all { it.done }

/** Paketname der jeweils anderen Version: „….scrollno“ ↔ „….scrollno.test“. */
fun otherVariantPackage(ownPackage: String): String =
    if (ownPackage.endsWith(".test")) ownPackage.removeSuffix(".test") else "$ownPackage.test"
