package com.islandsurvival.app.domain

/** 1.0.0: 讀書室 (docs/supabase/study_rooms.sql): up to 8 players who see each other focus. */
enum class RoomState(val wire: String) {
    IDLE("idle"), FOCUS("focus"), PAUSED("paused");

    companion object {
        fun of(wire: String?): RoomState = entries.firstOrNull { it.wire == wire } ?: IDLE
    }
}

data class RoomMember(
    val id: String,
    val name: String,
    val username: String?,
    val me: Boolean,
    val owner: Boolean,
    val state: RoomState,
    val startedMs: Long?,
    val untilMs: Long?,
    val todayMinutes: Int,
    /** Seconds since this player's app last checked in. */
    val seenSec: Int,
) {
    /**
     * The app hasn't checked in for a while (closed, or no network). A player focusing with the
     * screen off doesn't check in either: until their session's end they still show as focusing.
     */
    val away: Boolean get() = !me && seenSec > StudyRooms.AWAY_SEC && state == RoomState.IDLE

    /** Focusing now (a session that hasn't run out, and not away). */
    fun focusing(nowMs: Long): Boolean = state == RoomState.FOCUS && (untilMs ?: 0) > nowMs

    /** "專注中・剩 12 分", "暫停中", "休息中", "離開了". */
    fun status(nowMs: Long): String = when {
        away -> tr("離開了", "Away")
        focusing(nowMs) -> tr("專注中・剩 ${StudyRooms.minutesLeft(untilMs!!, nowMs)} 分", "Focusing · ${StudyRooms.minutesLeft(untilMs!!, nowMs)} min left")
        state == RoomState.PAUSED -> tr("暫停中", "Paused")
        else -> tr("休息中", "Resting")
    }
}

data class StudyRoom(
    val code: String,
    val name: String,
    /** I opened it (I can remove members). */
    val mine: Boolean,
    val members: List<RoomMember>,
    /** 1.0.1: a team's room (its name): members come in from the team page, no code. */
    val team: String? = null,
    /** How many fit: 8, a team's room as many as the team. */
    val max: Int = StudyRooms.MAX_MEMBERS,
) {
    fun focusingCount(nowMs: Long): Int = members.count { it.focusing(nowMs) }

    /** Someone other than me is focusing now. */
    fun othersFocusing(nowMs: Long): Boolean = members.any { !it.me && it.focusing(nowMs) }
}

object StudyRooms {
    const val MAX_MEMBERS = 8

    /** The app checks in this often while it is open (on the room's page, more often). */
    const val BEAT_MS = 30_000L
    const val FAST_BEAT_MS = 10_000L

    /** Not checked in for this long: shown as away. */
    const val AWAY_SEC = 120

    /** 讀書室加成: XP +10% for a finished session with others focusing at least half of it. */
    const val XP_PERCENT = 10

    /** 6 letters and digits without look-alikes (no I, O, 0, 1). */
    private val CODE = Regex("^[A-HJ-NP-Z2-9]{6}$")

    fun normalize(code: String): String = code.trim().uppercase().filter { !it.isWhitespace() && it != '-' }

    fun isCode(code: String): Boolean = CODE.matches(normalize(code))

    fun minutesLeft(untilMs: Long, nowMs: Long): Int = ((untilMs - nowMs + 59_999) / 60_000).toInt().coerceAtLeast(0)

    /** How long, within [startMs, endMs), at least one of the others' sessions [others] ran. */
    fun togetherMs(others: List<Pair<Long, Long>>, startMs: Long, endMs: Long): Long {
        val clipped = others.map { (a, b) -> maxOf(a, startMs) to minOf(b, endMs) }.filter { it.second > it.first }.sortedBy { it.first }
        var total = 0L
        var curStart = -1L
        var curEnd = -1L
        for ((a, b) in clipped) {
            if (a > curEnd) {
                if (curEnd > curStart) total += curEnd - curStart
                curStart = a
                curEnd = b
            } else if (b > curEnd) {
                curEnd = b
            }
        }
        if (curEnd > curStart) total += curEnd - curStart
        return total
    }

    /** 讀書室加成 for a session of [startMs, endMs): others focused at least half of it. */
    fun earned(others: List<Pair<Long, Long>>, startMs: Long, endMs: Long): Boolean =
        endMs > startMs && togetherMs(others, startMs, endMs) * 2 >= endMs - startMs

    /** The server's error codes in words. */
    fun error(code: String): String? = when {
        "room_not_found" in code -> tr("找不到這個讀書室，確認一下代碼", "No study room with that code. Check it and try again")
        "room_full" in code -> tr("讀書室滿了", "The study room is full")
        "team_room_only" in code -> tr("這是團隊讀書室，只有隊員能進（從團隊頁進去）", "This is a team's study room: members come in from the team page")
        "too_many_rooms" in code -> tr("今天開太多讀書室了，明天再來", "You’ve opened too many study rooms today. Try again tomorrow")
        "bad_room_name" in code -> tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
        "room_closed" in code -> tr("這間讀書室已經被關閉了", "This study room was closed")
        "not_owner" in code -> tr("只有開房的人可以請別人離開", "Only the person who opened the room can remove someone")
        else -> null
    }
}

/**
 * 1.0.0: what an invite link asks for: join a 讀書室 or a 團隊, or add a friend. The link is
 * https://islandsurvival.luarvex.com/join/… ([WEB]): an Android App Link that opens the app when
 * it's installed (the site's /.well-known/assetlinks.json), and otherwise a page that sends the
 * player on to it ([APP_SCHEME]) or to Google Play. Links shared before (luarvex.com/products/
 * islandsurvival/join/) still work.
 */
sealed interface JoinLink {
    data class Room(val code: String) : JoinLink
    data class Friend(val username: String) : JoinLink
    /** 1.0.0: join a 團隊 (domain/Teams.kt). */
    data class Team(val code: String) : JoinLink

    companion object {
        const val HOST = "islandsurvival.luarvex.com"
        const val WEB = "https://$HOST/join/"
        private const val OLD_WEB = "https://luarvex.com/products/islandsurvival/join"
        const val APP_SCHEME = "islandsurvival"
        const val APP_HOST = "join"

        fun roomUrl(code: String) = "$WEB?room=${StudyRooms.normalize(code)}"
        fun friendUrl(username: String) = "$WEB?friend=${username.lowercase()}"
        fun teamUrl(code: String) = "$WEB?team=${StudyRooms.normalize(code)}"

        private val USERNAME = Regex("^[a-z0-9_]+(\\.[a-z0-9_]+)*$")

        /** Reads a scanned code or an opened link; a bare room code works too. Null: not ours. */
        fun parse(text: String): JoinLink? {
            val t = text.trim()
            if (StudyRooms.isCode(t) && t.length <= 8) return Room(StudyRooms.normalize(t))
            val ours = t.startsWith(WEB.removeSuffix("/")) || t.startsWith("http://$HOST/join") ||
                t.startsWith(OLD_WEB) || t.startsWith("http://luarvex.com/products/islandsurvival/join") ||
                t.startsWith("$APP_SCHEME://$APP_HOST")
            if (!ours) return null
            val query = t.substringAfter('?', "").substringBefore('#')
            val params = query.split('&').mapNotNull { kv ->
                val k = kv.substringBefore('=', "")
                if (k.isEmpty()) null else k to java.net.URLDecoder.decode(kv.substringAfter('='), "UTF-8")
            }.toMap()
            params["room"]?.let { if (StudyRooms.isCode(it)) return Room(StudyRooms.normalize(it)) }
            params["team"]?.let { if (StudyRooms.isCode(it)) return Team(StudyRooms.normalize(it)) }
            params["friend"]?.trim()?.lowercase()?.let { if (it.length in 3..20 && USERNAME.matches(it)) return Friend(it) }
            return null
        }
    }
}
