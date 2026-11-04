package com.islandrebirth.app.domain

/**
 * Android skins differ in how they treat third-party accessibility services. Some (ColorOS 17
 * confirmed) stop or intercept them, so the shield never shows. On those, sealing relies on the
 * overlay guard instead: a foreground service that watches the foreground app through usage
 * access and draws the shield with the "display over other apps" permission.
 */
enum class RomFamily(
    val label: String,
    /** Third-party accessibility services keep working reliably. */
    val accessibilityReliable: Boolean,
    /** Where the user allows background running / autostart, shown with the setup steps. */
    val backgroundTip: String,
) {
    COLOROS(
        "ColorOS（OPPO／realme／OnePlus）", false,
        "到「設定 → 應用程式 → 孤島求生 → 耗電管理」允許背景執行、允許自動啟動；在最近任務把孤島求生的卡片鎖定（下拉或點右上角選單 → 鎖定）。",
    ),
    MIUI(
        "MIUI／HyperOS（小米／Redmi／POCO）", false,
        "到「應用程式資訊 → 其他權限」開啟「後台彈出介面」與「懸浮窗」；「自啟動」打開、「省電策略」選「無限制」；在最近任務把孤島求生鎖定。",
    ),
    EMUI(
        "EMUI／HarmonyOS／MagicOS（華為／榮耀）", false,
        "到「手機管家 → 啟動管理」把孤島求生改成手動管理，並允許自動啟動、關聯啟動與背景活動。",
    ),
    VIVO(
        "OriginOS／Funtouch OS（vivo／iQOO）", false,
        "到「i 管家 → 應用程式管理 → 權限管理」允許自啟動；「電池 → 背景耗電管理」選「允許背景高耗電」。",
    ),
    SAMSUNG(
        "One UI（Samsung）", true,
        "到「設定 → 電池 → 背景使用限制」確認孤島求生不在「睡眠中」或「深度睡眠」的應用程式裡。",
    ),
    STOCK(
        "Android", true,
        "如果封印偶爾失效，到「設定 → 應用程式 → 孤島求生 → 電池」選「不受限制」。",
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

/** How sealed apps get blocked, chosen in settings. */
enum class BlockerMode(val label: String, val description: String) {
    AUTO("自動（建議）", "依手機系統自動選擇；容易擋掉無障礙服務的系統會同時開啟懸浮窗守護當備援"),
    ACCESSIBILITY("無障礙服務", "反應最快、最省電；部分系統（例如 ColorOS）會攔截，封印可能失效"),
    OVERLAY("懸浮窗守護", "不靠無障礙服務：專注時在背景每半秒看一次前景 App，用懸浮窗蓋上封印畫面"),
    ;

    companion object {
        fun fromName(name: String?): BlockerMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

/** One thing the user may need to switch on in system settings. */
enum class BlockerStep(val label: String, val why: String) {
    ACCESSIBILITY("無障礙服務", "讓孤島求生知道封印的 App 被打開"),
    USAGE_ACCESS("使用情況存取", "懸浮窗守護用來知道現在是哪個 App 在前景"),
    OVERLAY("顯示在其他應用程式上層（懸浮窗）", "懸浮窗守護用來蓋上封印畫面"),
    BATTERY("不限制背景耗電", "避免系統在專注中把守護關掉"),
    BACKGROUND("允許背景執行／自動啟動", "這類系統另有背景管理，需要手動允許"),
}

/** What the user has granted right now. */
data class BlockerGrants(
    val accessibility: Boolean = false,
    val usageAccess: Boolean = false,
    val overlay: Boolean = false,
    val batteryUnrestricted: Boolean = false,
)

data class BlockerPlan(
    val mode: BlockerMode,
    val rom: RomFamily,
    /** Let the accessibility service shield (when it is on). */
    val useAccessibility: Boolean,
    /** Run the overlay guard during focus sessions. */
    val useGuard: Boolean,
    /**
     * How long the guard waits for the accessibility shield before drawing its own, so the two
     * never show together where the accessibility service does work.
     */
    val guardGraceMs: Long,
    /** Steps to show, in order; [required] ones must be on for sealing to work. */
    val steps: List<Pair<BlockerStep, Boolean>>,
    val grants: BlockerGrants,
) {
    val guardReady: Boolean get() = useGuard && grants.usageAccess && grants.overlay
    val accessibilityReady: Boolean get() = useAccessibility && grants.accessibility

    /** Sealing works: at least one method has what it needs. */
    val ready: Boolean get() = guardReady || accessibilityReady

    fun granted(step: BlockerStep): Boolean? = when (step) {
        BlockerStep.ACCESSIBILITY -> grants.accessibility
        BlockerStep.USAGE_ACCESS -> grants.usageAccess
        BlockerStep.OVERLAY -> grants.overlay
        BlockerStep.BATTERY -> grants.batteryUnrestricted
        BlockerStep.BACKGROUND -> null // can't be read; the user checks it in system settings
    }

    /** Short summary for the settings card. */
    val summary: String
        get() = when {
            accessibilityReady && guardReady -> "無障礙服務＋懸浮窗守護（備援）"
            accessibilityReady -> "無障礙服務"
            guardReady -> "懸浮窗守護"
            else -> "尚未設定完成：封印的 App 仍打得開"
        }
}

object BlockerPlanner {
    const val GUARD_GRACE_MS = 700L

    fun plan(mode: BlockerMode, rom: RomFamily, grants: BlockerGrants): BlockerPlan {
        val guardSteps = buildList {
            add(BlockerStep.USAGE_ACCESS to true)
            add(BlockerStep.OVERLAY to true)
            add(BlockerStep.BATTERY to false)
            if (!rom.accessibilityReliable) add(BlockerStep.BACKGROUND to false)
        }
        return when (mode) {
            BlockerMode.ACCESSIBILITY -> BlockerPlan(
                mode, rom, useAccessibility = true, useGuard = false, guardGraceMs = 0,
                steps = listOf(BlockerStep.ACCESSIBILITY to true, BlockerStep.BATTERY to false),
                grants = grants,
            )
            BlockerMode.OVERLAY -> BlockerPlan(
                mode, rom, useAccessibility = false, useGuard = true, guardGraceMs = 0,
                steps = guardSteps, grants = grants,
            )
            BlockerMode.AUTO -> if (rom.accessibilityReliable) {
                // Accessibility first; the guard steps in only when that is off but the guard can run.
                val fallback = !grants.accessibility && grants.usageAccess && grants.overlay
                BlockerPlan(
                    mode, rom, useAccessibility = true, useGuard = fallback, guardGraceMs = 0,
                    steps = listOf(BlockerStep.ACCESSIBILITY to true, BlockerStep.BATTERY to false),
                    grants = grants,
                )
            } else {
                // The skin may cut the accessibility service off: always run the guard too, and give
                // the accessibility shield a moment first when it is on.
                BlockerPlan(
                    mode, rom, useAccessibility = true, useGuard = true,
                    guardGraceMs = if (grants.accessibility) GUARD_GRACE_MS else 0,
                    steps = guardSteps + (BlockerStep.ACCESSIBILITY to false),
                    grants = grants,
                )
            }
        }
    }
}
