package com.islandsurvival.app.domain

/**
 * Snapshot the blocker needs to decide, without touching the database:
 * which session is active, which packages are sealed, when the session ends and
 * — if it is paused — until when the pause lasts (a pause auto-resumes when its
 * budget runs out, so blocking resumes by itself even if the app is not running).
 */
data class BlockState(
    val sessionId: Long,
    val blocked: Set<String>,
    val elapsedEndMs: Long,
    val wallEndMs: Long,
    val bootCount: Int,
    val targetMs: Long = 0,
    val pausedUntilElapsedMs: Long = 0,
    val pausedUntilWallMs: Long = 0,
    /** A pause is still allowed (the focus notification's 暫停 button). */
    val canPause: Boolean = false,
) {
    companion object {
        fun from(session: FocusSession?, blocked: Set<String>, now: TimeReading): BlockState? {
            if (session == null || !session.status.isActive || blocked.isEmpty()) return null
            val remaining = FocusEngine.remainingMs(session, now)
            if (remaining <= 0) return null
            val pauseLeft = FocusEngine.pauseLeftNowMs(session, now)
            return BlockState(
                sessionId = session.id,
                blocked = blocked,
                elapsedEndMs = now.elapsedMs + pauseLeft + remaining,
                wallEndMs = now.wallMs + pauseLeft + remaining,
                bootCount = now.bootCount,
                targetMs = session.targetMs,
                pausedUntilElapsedMs = if (pauseLeft > 0) now.elapsedMs + pauseLeft else 0,
                pausedUntilWallMs = if (pauseLeft > 0) now.wallMs + pauseLeft else 0,
                canPause = FocusEngine.canPause(FocusEngine.normalize(session, now)),
            )
        }
    }
}

object BlockPolicy {
    private fun sameBoot(state: BlockState, now: TimeReading) =
        state.bootCount >= 0 && state.bootCount == now.bootCount

    /** Time until the session ends, pauses included. */
    fun remainingMs(state: BlockState?, now: TimeReading): Long {
        if (state == null) return 0
        val left = if (sameBoot(state, now)) state.elapsedEndMs - now.elapsedMs else state.wallEndMs - now.wallMs
        return left.coerceAtLeast(0)
    }

    fun pauseLeftMs(state: BlockState?, now: TimeReading): Long {
        if (state == null || state.pausedUntilWallMs == 0L) return 0
        val left = if (sameBoot(state, now)) state.pausedUntilElapsedMs - now.elapsedMs else state.pausedUntilWallMs - now.wallMs
        return left.coerceAtLeast(0)
    }

    /** Focus time still to go (the remaining pause is not focus time). */
    fun focusRemainingMs(state: BlockState?, now: TimeReading): Long =
        (remainingMs(state, now) - pauseLeftMs(state, now)).coerceAtLeast(0)

    /** Blocking is on while the session runs and is not in a pause. */
    fun isActive(state: BlockState?, now: TimeReading): Boolean =
        remainingMs(state, now) > 0 && pauseLeftMs(state, now) == 0L

    /**
     * Decides whether a window that just came to the foreground must be shielded.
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
