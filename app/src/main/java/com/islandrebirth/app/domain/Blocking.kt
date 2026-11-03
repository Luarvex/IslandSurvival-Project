package com.islandrebirth.app.domain

/**
 * Snapshot the blocker needs to decide, without touching the database:
 * which session is running, which packages are sealed and when the session ends.
 * Absent (null) while no session is running or while it is paused.
 */
data class BlockState(
    val sessionId: Long,
    val blocked: Set<String>,
    val elapsedEndMs: Long,
    val wallEndMs: Long,
    val bootCount: Int,
) {
    companion object {
        /** Blocking applies only while RUNNING; a pause is a permitted break. */
        fun from(session: FocusSession?, blocked: Set<String>, now: TimeReading): BlockState? {
            if (session == null || session.status != FocusStatus.RUNNING || blocked.isEmpty()) return null
            val remaining = FocusEngine.remainingMs(session, now)
            if (remaining <= 0) return null
            return BlockState(
                sessionId = session.id,
                blocked = blocked,
                elapsedEndMs = now.elapsedMs + remaining,
                wallEndMs = now.wallMs + remaining,
                bootCount = now.bootCount,
            )
        }
    }
}

object BlockPolicy {
    /** Same anchors as the timer: monotonic within one boot, wall clock after a reboot. */
    fun remainingMs(state: BlockState?, now: TimeReading): Long {
        if (state == null) return 0
        val sameBoot = state.bootCount >= 0 && state.bootCount == now.bootCount
        val left = if (sameBoot) state.elapsedEndMs - now.elapsedMs else state.wallEndMs - now.wallMs
        return left.coerceAtLeast(0)
    }

    fun isActive(state: BlockState?, now: TimeReading): Boolean = remainingMs(state, now) > 0

    /**
     * Decides whether a window that just came to the foreground must be blocked.
     * Toasts are ignored: a sealed app may show one from the background.
     */
    fun shouldBlock(
        state: BlockState?,
        packageName: String?,
        className: String?,
        ownPackage: String,
        now: TimeReading,
    ): Boolean {
        if (state == null || packageName == null) return false
        if (packageName == ownPackage) return false
        if (packageName !in state.blocked) return false
        if (className != null && className.contains("Toast")) return false
        return isActive(state, now)
    }
}
