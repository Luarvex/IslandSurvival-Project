package com.islandsurvival.app.domain

import kotlin.random.Random

/**
 * 鄰居 (競賽版 0.80.0): the islands one swipe away from the player's own on the island page.
 * They are the player's 摯友 (best friends, a closer tie two friends both agree to; server side
 * docs/supabase/neighbors.sql), or, with none, the NPC 阿潮's island, which keeps pace with the
 * player (same level, about the same land and buildings).
 *
 * On a neighbour's island the player can help build (a building from their own bag, a few a day)
 * and write on its message board.
 */
sealed interface Neighbor {
    val key: String
    val name: String

    data class BestFriend(val friend: Friend) : Neighbor {
        override val key: String get() = "friend:${friend.userId}"
        override val name: String get() = friend.name
    }

    data object Npc : Neighbor {
        override val key: String get() = "npc"
        override val name: String get() = NpcNeighbor.name
    }
}

/**
 * 0.81.9: helping build on a friend's island needs the owner's yes (docs/supabase/build_requests.sql).
 * [mine]: the caller owns the island (the friend asks / may build on it); otherwise the caller
 * asked / may build on the friend's.
 */
data class BuildPermission(val friendId: String, val mine: Boolean, val accepted: Boolean)

/** A 摯友 tie as the server lists it ([status] "pending" or "accepted"). */
data class BestFriendLink(val userId: String, val status: String, val incoming: Boolean) {
    val accepted: Boolean get() = status == "accepted"
}

object BestFriendRules {
    /** 摯友 per player, pending requests included (the server checks the same). */
    const val MAX = 3

    /** Buildings a day the player can place on each neighbour's island. */
    const val HELP_PER_DAY = 3

    /**
     * Coins the helper gets for placing [type] on a neighbour's island (the first
     * [HELP_PER_DAY] a day): a fifth of its price, at least 10, at most 300.
     */
    fun helperCoins(type: BuildingType): Int = (type.cost / 5).coerceIn(10, 300)

    /**
     * The islands the player can visit (0.81.8: every friend; there is no 摯友 tier and no NPC
     * any more — they are visited from the Friends page). [links] is no longer used.
     */
    @Suppress("UNUSED_PARAMETER")
    fun neighbors(friends: List<Friend>, links: List<BestFriendLink>): List<Neighbor> =
        friends.filter { it.accepted }.map { Neighbor.BestFriend(it) }

    fun key(date: java.time.LocalDate, n: Int) = "help:$date:$n"
}

/** A message on an island's board. [mine]: the player wrote it. */
data class BoardMessage(
    val id: Long,
    val author: String,
    val authorUsername: String?,
    val body: String,
    val atMs: Long,
    val mine: Boolean,
)

enum class BoardCheck(private val messageText: Txt) {
    OK(Txt("OK", "OK")),
    EMPTY(Txt("先寫點什麼", "Write something first")),
    TOO_LONG(Txt("留言最多 ${BoardRules.MAX_LENGTH} 個字", "Messages are at most ${BoardRules.MAX_LENGTH} characters")),
    BAD_WORDS(Txt("留言裡有不適合的字詞，改一下再送出", "That message has words that aren’t allowed. Edit it and try again")),
    LINK(Txt("留言不能放連結或聯絡方式", "Messages can’t contain links or contact details")),
    ;

    val message: String get() = messageText.toString()
}

/** The island message board: free text, filtered here and again on the server. */
object BoardRules {
    const val MAX_LENGTH = 80
    /** Messages a day per writer (the server checks it). */
    const val PER_DAY = 20

    private val link = Regex("(https?://|www\\.|\\.com|\\.tw|\\.net|\\.org|line\\.me|t\\.me|@[a-z0-9-]+\\.)", RegexOption.IGNORE_CASE)
    // Phone numbers and LINE IDs are contact details: 8+ digits in a row (separators allowed).
    private val phone = Regex("(\\d[\\s-]?){8,}")
    private val lineId = Regex("(line\\s*(id)?\\s*[:：]|加\\s*line|賴\\s*[:：])", RegexOption.IGNORE_CASE)

    /** The text as it will be posted: trimmed, runs of spaces and new lines made one space. */
    fun clean(body: String): String = body.replace(Regex("\\s+"), " ").trim()

    fun check(body: String): BoardCheck {
        val s = clean(body)
        return when {
            s.isEmpty() -> BoardCheck.EMPTY
            s.codePointCount(0, s.length) > MAX_LENGTH -> BoardCheck.TOO_LONG
            // Links and contact details first: the word list also holds "http", "www" and "加line"
            // (0.85.9), and these should read as "no links" rather than as bad words.
            link.containsMatchIn(s) || phone.containsMatchIn(s) || lineId.containsMatchIn(s) -> BoardCheck.LINK
            !NameFilter.isClean(s) -> BoardCheck.BAD_WORDS
            else -> BoardCheck.OK
        }
    }

    /** Server error codes, worded for the player (null: not a board error). */
    fun error(code: String): String? = when {
        code.contains("bad_words") -> BoardCheck.BAD_WORDS.message
        code.contains("has_link") -> BoardCheck.LINK.message
        code.contains("message_too_long") -> BoardCheck.TOO_LONG.message
        code.contains("empty_message") -> BoardCheck.EMPTY.message
        code.contains("message_limit") -> tr("今天留言太多了，明天再來", "That’s a lot of messages today. Come back tomorrow")
        code.contains("message_not_found") -> tr("這則留言已經不在了", "That message is gone")
        code.contains("not_best_friends") -> tr("你們還不是摯友", "You aren’t best friends yet")
        code.contains("too_many_best_friends") -> tr("摯友最多 ${BestFriendRules.MAX} 位（含還沒回覆的邀請）", "You can have up to ${BestFriendRules.MAX} best friends (pending invites count)")
        code.contains("their_best_friends_full") -> tr("對方的摯友已經滿了", "Their best-friend list is full")
        code.contains("help_limit") -> tr("今天在這座島能蓋的次數用完了，明天再來", "You’ve used today’s builds on this island. Come back tomorrow")
        code.contains("help_already_taken") -> tr("對方已經收下這個建築了，不能再收回", "They’ve already received it, so it can’t be taken back")
        code.contains("help_not_found") -> tr("找不到這次幫忙蓋的紀錄，不能收回", "That build can’t be found, so it can’t be taken back")
        (code.contains("PGRST202") || code.contains("Could not find the function")) &&
            Regex("best_friend|help_build|island_message").containsMatchIn(code) ->
            tr("這個功能還沒開放（伺服器還沒更新）", "This isn’t available yet (the server needs updating)")
        else -> null
    }
}

/**
 * The NPC neighbour 阿潮 on 潮汐島. With no 摯友 his island sits beside the player's; it is the
 * player's level and grows with them, so there is always someone next door.
 */
object NpcNeighbor {
    val name: String get() = tr("汐川", "Shio")
    val islandName: String get() = tr("潮汐島", "Tide Island")

    /** 12×12 portrait, sprite palette: a straw hat, a striped shirt. */
    val art = listOf(
        "...YYYYYY...", "..YyyyyyyY..", ".YYYYYYYYYY.", "..oooooooo..",
        "..okkookko..", "..oooooooo..", "...orrrro...", "....oooo....",
        "..BWBWBWBW..", ".BWBWBWBWBW.", ".BWBWBWBWBW.", ".BBBBBBBBBB.",
    )

    /** The island: as much land as the player has (at least the first 5×5) and about as much on it. */
    fun island(level: Int, land: Int, buildings: Int, helped: List<PlacedBuilding> = emptyList()): VisitedIsland {
        val tiles = land(land.coerceAtLeast(IslandRules.SIZE * IslandRules.SIZE))
        val owned = tiles.map { it.tile }.toSet()
        val placed = mutableListOf(PlacedBuilding(-1, BuildingType.HUT, IslandRules.HUT_START.x, IslandRules.HUT_START.y))
        val pool = pool(level)
        val r = Random(SEED + level)
        val free = owned.filter { it != IslandRules.HUT_START }.shuffled(r).toMutableList()
        // A path of floors through part of the island, then things standing on the rest.
        val target = buildings.coerceIn(3, (owned.size * 2) / 3)
        var id = -2L
        while (placed.size - 1 < target && free.isNotEmpty() && pool.isNotEmpty()) {
            val t = free.removeAt(free.lastIndex)
            val type = pool[r.nextInt(pool.size)]
            placed += PlacedBuilding(id--, type, t.x, t.y)
        }
        // What the player built for him stands where it was put (if the tile is still free).
        helped.forEach { b ->
            if (IslandRules.fits(b.type, b.x, b.y, owned) && !IslandRules.occupied(b.x, b.y, placed, null, b.type)) placed += b
        }
        return VisitedIsland(name, islandName, level, tiles, placed, canBuild = true)
    }

    /** Things he builds: any non-floor, non-animal coin building up to [level], 1×1. */
    private fun pool(level: Int): List<BuildingType> = BuildingType.entries.filter {
        it.purchasable && it.season == null && it.diamondCost == 0 && it.size == 1 && it.unlockLevel <= level &&
            !it.isFloor && !it.isAnimal && BuildingCategory.of(it) != BuildingCategory.FENCE && BuildingCategory.of(it) != BuildingCategory.STALL
    }

    /** [count] tiles grown from the first 5×5 in a fixed random way, so the island only ever grows. */
    fun land(count: Int): List<WorldTile> {
        val r = Random(SEED)
        val owned = LinkedHashSet<Tile>()
        for (x in IslandRules.START_MIN..IslandRules.START_MAX) for (y in IslandRules.START_MIN..IslandRules.START_MAX) owned += Tile(x, y)
        while (owned.size < count) {
            val frontier = Territory.frontier(owned).sortedWith(compareBy({ it.x }, { it.y }))
            owned += frontier[r.nextInt(frontier.size)]
        }
        return owned.map { WorldTile(it.x, it.y, World.terrainAt(it.x, it.y), owned = true, damaged = false) }
    }

    /** What he says on his board when the player writes there (picked by the message). */
    fun reply(body: String): String {
        val lines = listOf(
            tr("哈哈，謝啦！今天的浪很適合專注。", "Ha, thanks! The waves are perfect for focusing today."),
            tr("收到！我也要去釣魚專心一下了。", "Got it! I’m off to fish and focus for a bit too."),
            tr("你的島越來越熱鬧了，我也不能輸！", "Your island’s getting lively. I can’t fall behind!"),
            tr("寫得好！放下手機的時候，記得抬頭看看海。", "Nicely put! When you put the phone down, look at the sea."),
            tr("嘿嘿，我把你的留言貼在燈塔旁邊了。", "Heh, I pinned your note up by the lighthouse."),
        )
        return lines[Math.floorMod(body.hashCode(), lines.size)]
    }

    /** What is already on his board before the player writes anything. */
    fun greetings(nowMs: Long): List<BoardMessage> = listOf(
        BoardMessage(-1, name, null, tr("歡迎來潮汐島！想幫忙蓋點什麼都可以喔。", "Welcome to Tide Island! Feel free to build something."), nowMs - 3_600_000, mine = false),
    )

    private const val SEED = 20_261_112
}

/** The player's own messages on 阿潮's board (and his replies), kept on the phone. */
object NpcBoard {
    fun encode(list: List<BoardMessage>): String = org.json.JSONArray().apply {
        list.forEach { m ->
            put(org.json.JSONObject().put("id", m.id).put("a", m.author).put("b", m.body).put("t", m.atMs).put("m", m.mine))
        }
    }.toString()

    fun decode(s: String?): List<BoardMessage> = runCatching {
        val a = org.json.JSONArray(s ?: "[]")
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            BoardMessage(o.getLong("id"), o.getString("a"), null, o.getString("b"), o.getLong("t"), o.getBoolean("m"))
        }
    }.getOrDefault(emptyList())

    /** Buildings the player put on 阿潮's island: "TYPE,x,y;…". */
    fun encodeHelped(list: List<PlacedBuilding>): String = list.joinToString(";") { "${it.type.name},${it.x},${it.y}" }

    fun decodeHelped(s: String?): List<PlacedBuilding> = (s ?: "").split(';').mapIndexedNotNull { i, part ->
        val p = part.split(',')
        if (p.size != 3) return@mapIndexedNotNull null
        val type = runCatching { BuildingType.valueOf(p[0]) }.getOrNull() ?: return@mapIndexedNotNull null
        val x = p[1].toIntOrNull() ?: return@mapIndexedNotNull null
        val y = p[2].toIntOrNull() ?: return@mapIndexedNotNull null
        PlacedBuilding(-1000L - i, type, x, y)
    }

    const val KEEP = 50
}

/**
 * Neighbours' islands on the player's own map (0.80.0): in a row to the right on screen, with
 * sea between, each centred on the player's island. Screen x follows x − y and screen y x + y,
 * so each island is shifted in those terms and turned back into tiles.
 */
object NeighborMap {
    /** Sea between two islands, in tiles across the screen. */
    const val GAP = 4

    /** The shift (dx, dy) for each island in [islands], after [home] and each other in turn. */
    fun offsets(home: Set<Tile>, islands: List<VisitedIsland>): List<Tile> {
        val start = home.ifEmpty { setOf(Tile(IslandRules.START_MIN, IslandRules.START_MIN)) }
        var edge = start.maxOf { it.x - it.y }
        val vMid = (start.minOf { it.x + it.y } + start.maxOf { it.x + it.y }) / 2
        return islands.map { isl ->
            val land = isl.tiles.filter { it.owned }.map { it.tile }.ifEmpty { listOf(Tile(0, 0)) }
            var du = edge + 2 * GAP + 1 - land.minOf { it.x - it.y }
            val dv = vMid - (land.minOf { it.x + it.y } + land.maxOf { it.x + it.y }) / 2
            if (Math.floorMod(du + dv, 2) != 0) du++
            val off = Tile((du + dv) / 2, (dv - du) / 2)
            edge = land.maxOf { it.x - it.y } + du
            off
        }
    }

    fun shiftTiles(isl: VisitedIsland, off: Tile): List<WorldTile> =
        isl.tiles.map { it.copy(x = it.x + off.x, y = it.y + off.y) }

    /** The island's buildings moved by [off], with ids that can't clash with the player's (negative, per [index]). */
    fun shiftBuildings(isl: VisitedIsland, off: Tile, index: Int): List<PlacedBuilding> =
        isl.buildings.mapIndexed { i, b -> b.copy(id = -1_000_000L * (index + 1) - i, x = b.x + off.x, y = b.y + off.y) }
}
