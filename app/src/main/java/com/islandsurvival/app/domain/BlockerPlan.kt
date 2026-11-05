package com.islandsurvival.app.domain

/**
 * Sealing apps (focus sessions and sleep mode) is done by the overlay guard only (0.22.0): a
 * foreground service that watches the foreground app through usage access and draws the shield
 * with the "display over other apps" permission. The accessibility service it replaced was
 * stopped or intercepted by several skins (ColorOS 17 for sure).
 *
 * The skin still matters for where background running and autostart are allowed.
 */
enum class RomFamily(
    val label: String,
    /** The skin has its own background manager that can stop the guard unless the app is allowed. */
    val strictBackground: Boolean,
    /** Where the user allows background running / autostart. */
    val backgroundTip: String,
) {
    COLOROS(
        "ColorOS（OPPO／realme／OnePlus）", true,
        "耗電管理允許背景執行與自動啟動，並在最近任務鎖定孤島求生",
    ),
    MIUI(
        "MIUI／HyperOS（小米／Redmi／POCO）", true,
        "其他權限開啟「後台彈出介面」，自啟動打開，省電策略選「無限制」",
    ),
    EMUI(
        "EMUI／HarmonyOS／MagicOS（華為／榮耀）", true,
        "啟動管理改成手動，允許自動啟動與背景活動",
    ),
    VIVO(
        "OriginOS／Funtouch OS（vivo／iQOO）", true,
        "允許自啟動與背景高耗電",
    ),
    SAMSUNG(
        "One UI（Samsung）", false,
        "電池的背景使用限制裡，不要把孤島求生放進睡眠清單",
    ),
    STOCK(
        "Android", false,
        "應用程式的電池設定選「不受限制」",
    ),
    ;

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
enum class BlockerStep(val label: String, val why: String) {
    USAGE_ACCESS("使用情況存取", "知道現在是哪個 App 在前景"),
    OVERLAY("顯示在其他應用程式上層", "蓋上封印畫面"),
    BATTERY("不限制背景耗電", "避免守護被系統關掉"),
    BACKGROUND("允許背景執行", "這個系統另有背景管理"),
}

/** What the user has granted right now. */
data class BlockerGrants(
    val usageAccess: Boolean = false,
    val overlay: Boolean = false,
    val batteryUnrestricted: Boolean = false,
)

data class BlockerPlan(
    val rom: RomFamily,
    /** Steps to show, in order; required ones must be on for sealing to work. */
    val steps: List<Pair<BlockerStep, Boolean>>,
    val grants: BlockerGrants,
) {
    /** Sealing works: the guard has both permissions it needs. */
    val ready: Boolean get() = grants.usageAccess && grants.overlay

    fun granted(step: BlockerStep): Boolean? = when (step) {
        BlockerStep.USAGE_ACCESS -> grants.usageAccess
        BlockerStep.OVERLAY -> grants.overlay
        BlockerStep.BATTERY -> grants.batteryUnrestricted
        BlockerStep.BACKGROUND -> null // can't be read; the user checks it in system settings
    }
}

object BlockerPlanner {
    fun plan(rom: RomFamily, grants: BlockerGrants): BlockerPlan = BlockerPlan(
        rom,
        steps = buildList {
            add(BlockerStep.USAGE_ACCESS to true)
            add(BlockerStep.OVERLAY to true)
            add(BlockerStep.BATTERY to false)
            if (rom.strictBackground) add(BlockerStep.BACKGROUND to false)
        },
        grants = grants,
    )
}
