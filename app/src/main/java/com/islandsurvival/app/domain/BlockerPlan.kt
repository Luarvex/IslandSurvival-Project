package com.islandsurvival.app.domain

/**
 * Sealing apps (focus sessions and sleep mode) is done by the overlay guard only (0.22.0): a
 * foreground service that watches the foreground app through usage access and draws the shield
 * with the "display over other apps" permission. The accessibility service it replaced was
 * stopped or intercepted by several skins (ColorOS 17 for sure).
 *
 * The skin is only shown as a label: the battery and background-running steps it used to pick
 * were removed in 0.70.2 (players could not get them to show as on).
 */
enum class RomFamily(private val labelText: Txt) {
    COLOROS(Txt("ColorOS（OPPO／realme／OnePlus）", "ColorOS (OPPO / realme / OnePlus)")),
    MIUI(Txt("MIUI／HyperOS（小米／Redmi／POCO）", "MIUI / HyperOS (Xiaomi / Redmi / POCO)")),
    EMUI(Txt("EMUI／HarmonyOS／MagicOS（華為／榮耀）", "EMUI / HarmonyOS / MagicOS (Huawei / Honor)")),
    VIVO(Txt("OriginOS／Funtouch OS（vivo／iQOO）", "OriginOS / Funtouch OS (vivo / iQOO)")),
    SAMSUNG(Txt("One UI（Samsung）", "One UI (Samsung)")),
    STOCK(Txt("Android", "Android")),
    ;

    val label: String get() = labelText.toString()

    companion object {
        /**
         * Picks the skin from the build's manufacturer/brand and the system properties each skin
         * sets ([props] holds the ones that were readable, missing ones are left out).
         */
        fun detect(manufacturer: String, brand: String, props: Map<String, String> = emptyMap()): RomFamily {
            val who = "$manufacturer $brand".lowercase()
            fun has(vararg keys: String) = keys.any { !props[it].isNullOrBlank() }
            return when {
                has("ro.build.version.opporom", "ro.build.version.oplusrom", "ro.oplus.version") ||
                    listOf("oppo", "realme", "oneplus").any { it in who } -> COLOROS
                has("ro.miui.ui.version.name", "ro.mi.os.version.name") ||
                    listOf("xiaomi", "redmi", "poco").any { it in who } -> MIUI
                has("ro.build.version.emui", "ro.build.version.magic", "hw_sc.build.platform.version") ||
                    listOf("huawei", "honor").any { it in who } -> EMUI
                has("ro.vivo.os.version", "ro.vivo.os.build.display.id") ||
                    listOf("vivo", "iqoo").any { it in who } -> VIVO
                "samsung" in who -> SAMSUNG
                else -> STOCK
            }
        }
    }
}

/** One thing the user may need to switch on in system settings. */
enum class BlockerStep(private val labelText: Txt, private val whyText: Txt) {
    USAGE_ACCESS(Txt("使用情況存取", "Usage access"), Txt("知道現在是哪個 App 在前景", "Knows which app is in the foreground")),
    OVERLAY(Txt("顯示在其他應用程式上層", "Display over other apps"), Txt("蓋上封印畫面", "Shows the seal screen")),
    ;

    val label: String get() = labelText.toString()
    val why: String get() = whyText.toString()

}

/** What the user has granted right now. */
data class BlockerGrants(
    val usageAccess: Boolean = false,
    val overlay: Boolean = false,
)

data class BlockerPlan(
    val rom: RomFamily,
    /** Steps to show, in order; both must be on for sealing to work. */
    val steps: List<BlockerStep>,
    val grants: BlockerGrants,
) {
    /** Sealing works: the guard has both permissions it needs. */
    val ready: Boolean get() = grants.usageAccess && grants.overlay

    fun granted(step: BlockerStep): Boolean = when (step) {
        BlockerStep.USAGE_ACCESS -> grants.usageAccess
        BlockerStep.OVERLAY -> grants.overlay
    }
}

object BlockerPlanner {
    fun plan(rom: RomFamily, grants: BlockerGrants): BlockerPlan = BlockerPlan(
        rom,
        steps = listOf(BlockerStep.USAGE_ACCESS, BlockerStep.OVERLAY),
        grants = grants,
    )
}
