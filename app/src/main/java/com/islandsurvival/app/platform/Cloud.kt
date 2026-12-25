package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.content.Context
import com.islandsurvival.app.BuildConfig
import com.islandsurvival.app.domain.AccountRules
import com.islandsurvival.app.domain.CloudSave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Where the Supabase project is (build settings; empty until it is configured). */
object CloudConfig {
    /**
     * The project's address. Unit tests (Robolectric) get one that never answers, so a CI
     * machine that can reach the internet doesn't read or write the real players' data (it
     * read live announcements, which popped up over the screens under test).
     */
    val url: String
        get() {
            val real = BuildConfig.SUPABASE_URL.trimEnd('/')
            return if (real.isNotBlank() && android.os.Build.FINGERPRINT == "robolectric") "https://offline.invalid" else real
        }
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY
    val googleClientId: String get() = BuildConfig.GOOGLE_WEB_CLIENT_ID

    val configured: Boolean get() = url.startsWith("https://") && anonKey.isNotBlank()
    val googleReady: Boolean get() = configured && googleClientId.isNotBlank()
}

/** The signed-in account, kept on this phone only (never in save files or Android backup). */
class CloudStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    var accessToken: String?
        get() = prefs.getString("access_token", null)
        set(v) = prefs.edit().putString("access_token", v).apply()
    var refreshToken: String?
        get() = prefs.getString("refresh_token", null)
        set(v) = prefs.edit().putString("refresh_token", v).apply()
    /** Wall time the access token stops working. */
    var expiresAtMs: Long
        get() = prefs.getLong("expires_at", 0)
        set(v) = prefs.edit().putLong("expires_at", v).apply()
    var userId: String?
        get() = prefs.getString("user_id", null)
        set(v) = prefs.edit().putString("user_id", v).apply()
    var email: String?
        get() = prefs.getString("email", null)
        set(v) = prefs.edit().putString("email", v).apply()
    /** "google" or "email" (username + password). */
    var provider: String?
        get() = prefs.getString("provider", null)
        set(v) = prefs.edit().putString("provider", v).apply()
    /** The cloud save revision this phone last uploaded or downloaded (0 = none). */
    var syncedRevision: Long
        get() = prefs.getLong("synced_revision", 0)
        set(v) = prefs.edit().putLong("synced_revision", v).apply()
    var lastSyncMs: Long
        get() = prefs.getLong("last_sync", 0)
        set(v) = prefs.edit().putLong("last_sync", v).apply()
    /** A stable id for this phone, sent with uploads. */
    val deviceId: String
        get() = prefs.getString("device_id", null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }

    val signedIn: Boolean get() = refreshToken != null && userId != null

    /**
     * Browser sign-in under way (BrowserAuth): the PKCE verifier and the invite code typed on the
     * login page, kept here because the app may be closed while the player is in the browser.
     */
    var pendingVerifier: String?
        get() = prefs.getString("pending_verifier", null)
        set(v) = prefs.edit().putString("pending_verifier", v).apply()
    var pendingInvite: String?
        get() = prefs.getString("pending_invite", null)
        set(v) = prefs.edit().putString("pending_invite", v).apply()

    /**
     * 先不登入 was chosen: the app opens straight on the island from then on (signing in is
     * still in 我的 → 設定 → 帳號與雲端存檔). Signing in, or out, clears it.
     */
    var playsOffline: Boolean
        get() = prefs.getBoolean("plays_offline", false)
        set(v) = prefs.edit().putBoolean("plays_offline", v).apply()

    /**
     * The account this phone's island belongs to (null: never signed in with it). Kept when
     * signing out (and deleting the account), so another account signing in on this phone never
     * takes the island over (SyncRules.foreign): that account gets its own island instead.
     *
     * It lives in its own file, "island.xml", which Android's backup and phone-to-phone transfer
     * carry along with the island's database (res/xml backup rules): an island restored by
     * reinstalling the app still knows whose it is. 0.60.23 kept it in "cloud.xml".
     */
    private val island = context.applicationContext.getSharedPreferences(ISLAND_PREFS, Context.MODE_PRIVATE)
    var islandOwner: String?
        get() = island.getString("owner", null) ?: prefs.getString("island_owner", null)
        set(v) {
            island.edit().putString("owner", v).apply()
            prefs.edit().remove("island_owner").apply()
        }

    /** The account's role (身份組) as last read from the server; kept so it works offline. */
    var role: String?
        get() = prefs.getString("role", null)
        set(v) = prefs.edit().putString("role", v).apply()

    /** The last announcements read (JSON array), shown offline too; kept across sign-outs. */
    private val shared = context.applicationContext.getSharedPreferences("announcements", Context.MODE_PRIVATE)
    var announcements: String?
        get() = shared.getString("list", null)
        set(v) = shared.edit().putString("list", v).apply()

    /** What to call the account on screen: the username, or the Google address. */
    val label: String? get() = AccountRules.usernameOf(email) ?: email

    /** Signs out here: everything goes but this phone's id (whose island this is lives apart). */
    fun clear() {
        val device = prefs.getString("device_id", null)
        val owner = islandOwner // moves a 0.60.23 owner out of cloud.xml before it's cleared
        if (owner != null) islandOwner = owner
        prefs.edit().clear().apply {
            if (device != null) putString("device_id", device)
        }.apply()
    }

    companion object {
        /** The island's owner (backed up with the island; see res/xml/backup_rules.xml). */
        const val ISLAND_PREFS = "island"
    }
}

/** A failed call: [code] is Supabase's error code or message (see [AccountRules.message]). */
class CloudException(val code: String, cause: Throwable? = null) : Exception(code, cause)

object CloudErrors {
    /** Supabase's answers to a refresh token that no longer works: the sign-in is over. */
    fun sessionGone(code: String): Boolean {
        val c = code.lowercase()
        return "refresh_token_not_found" in c || "refresh_token_already_used" in c || "invalid refresh token" in c ||
            "session_not_found" in c || "session_expired" in c
    }
}

/**
 * The few Supabase calls the game needs, over plain HTTPS (Auth and PostgREST REST APIs), so the
 * app carries no extra SDK. Everything runs on the IO dispatcher.
 */
class CloudClient(private val store: CloudStore) : ExpApi {

    // ---- Auth -----------------------------------------------------------------------

    /** [nonce] is the raw nonce whose SHA-256 went to Google. */
    /**
     * Starts a browser sign-in: keeps a new verifier (and [invite]) and returns the page to open.
     * Finished by [finishBrowserSignIn] when the browser comes back to BrowserAuth.REDIRECT.
     */
    fun startBrowserSignIn(invite: String): String {
        if (!CloudConfig.configured) throw CloudException("not_configured")
        val verifier = com.islandsurvival.app.domain.BrowserAuth.newVerifier()
        store.pendingVerifier = verifier
        store.pendingInvite = invite.trim().ifBlank { null }
        return com.islandsurvival.app.domain.BrowserAuth.authorizeUrl(CloudConfig.url, verifier)
    }

    /** Trades the browser's one-time [code] for a session; returns the invite code typed before. */
    suspend fun finishBrowserSignIn(code: String): String? {
        val verifier = store.pendingVerifier ?: throw CloudException("flow_state_not_found")
        val body = JSONObject().put("auth_code", code).put("code_verifier", verifier)
        keepSession(JSONObject(call("POST", "/auth/v1/token?grant_type=pkce", body.toString(), auth = false)), "google")
        val invite = store.pendingInvite
        store.pendingVerifier = null
        store.pendingInvite = null
        return invite
    }

    suspend fun signInWithGoogle(idToken: String, nonce: String) {
        val body = JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", nonce)
        keepSession(JSONObject(call("POST", "/auth/v1/token?grant_type=id_token", body.toString(), auth = false)), "google")
    }

    // ---- 推薦碼 -------------------------------------------------------------------------

    suspend fun setReferralCode(code: String) {
        rpc("set_referral_code", JSONObject().put("p_code", code), auth = true)
    }

    /** Only works for an account created within the last hour (the server checks). */
    suspend fun redeemReferral(code: String) {
        rpc("redeem_referral", JSONObject().put("p_code", code), auth = true)
    }

    suspend fun referralStatus(): com.islandsurvival.app.domain.ReferralStatus? {
        val text = rpc("referral_status", JSONObject(), auth = true).trim()
        if (text.isEmpty() || text == "null") return null
        val j = JSONObject(text)
        return com.islandsurvival.app.domain.ReferralStatus(
            code = j.optString("code").takeIf { it.isNotBlank() && it != "null" },
            count = j.optInt("count"),
            earned = j.optInt("earned"),
            claimed = j.optInt("claimed"),
            redeemed = j.optBoolean("redeemed"),
        )
    }

    /** Diamonds earned and not yet handed out (the server marks them handed out). */
    suspend fun claimReferralRewards(): Int =
        rpc("claim_referral_rewards", JSONObject(), auth = true).trim().toIntOrNull() ?: 0

    // ---- 玩家 ID ---------------------------------------------------------------------------

    /** 1.0.0 (glory.sql): when the role read by the last [myProfile] ends; null = it doesn't. */
    var roleUntil: String? = null
        private set
    /** When this account was made 榮譽 (the 紀念碑 count from here). */
    var glorySince: String? = null
        private set
    /** 島主月卡 months paid (會員勳章). */
    var memberMonths: Int = 0
        private set
    var hideMedal: Boolean = false
        private set

    suspend fun setHideMemberMedal(hide: Boolean): Boolean =
        rpc("set_hide_member_medal", JSONObject().put("p_hide", hide), auth = true).trim() == "true"

    /** Your 玩家 ID (null until set) and role key. */
    suspend fun myProfile(): Pair<String?, String> {
        val text = rpc("my_profile", JSONObject(), auth = true).trim()
        if (text.isEmpty() || text == "null") return null to "default"
        val j = JSONObject(text)
        roleUntil = j.optString("role_until").takeIf { it.isNotBlank() && it != "null" }
        glorySince = j.optString("glory_since").takeIf { it.isNotBlank() && it != "null" }
        memberMonths = j.optInt("member_months")
        hideMedal = j.optBoolean("hide_medal")
        return j.optString("username").takeIf { it.isNotBlank() && it != "null" } to j.optString("role", "default")
    }

    /** 1.0.0 (glory.sql): whether your 榮譽 badge is shown to others. */
    suspend fun myShowGlory(): Boolean = rpc("my_show_glory", JSONObject(), auth = true).trim() == "true"

    suspend fun setShowGlory(on: Boolean): Boolean =
        rpc("set_show_glory", JSONObject().put("p_on", on), auth = true).trim() == "true"

    /** Of [usernames], those with a mark by their name: the 榮譽 badge and the 會員勳章. */
    suspend fun nameBadges(usernames: List<String>): Map<String, com.islandsurvival.app.domain.NameBadge> =
        parseNameBadges(rpc("name_badges", JSONObject().put("p_usernames", JSONArray(usernames.take(600))), auth = store.signedIn))

    /** Sets your 玩家 ID once; it can't be changed afterwards. */
    suspend fun setUsername(name: String) {
        rpc("set_username", JSONObject().put("p_name", name), auth = true)
    }

    /** Clears the account's cloud save (and its history); the account itself stays. */
    suspend fun resetMyData() {
        rpc("reset_my_data", JSONObject(), auth = true)
        store.syncedRevision = 0
    }

    /** Deletes the signed-in account and everything stored with it on the server, then signs out here. */
    suspend fun deleteAccount() {
        rpc("delete_account", JSONObject(), auth = true)
        store.clear()
    }

    /**
     * Signs out on this phone at once; telling the server to end the session (it was always
     * best-effort) happens in the background, so a slow network never keeps the player waiting.
     */
    fun signOut() {
        val bearer = store.accessToken
        store.clear()
        // scope=local: only this phone. Supabase's default ends every session of the account, which
        // signed the player out on their other phones (and the admin website) too (0.85.4).
        if (bearer != null) background.launch { runCatching { call("POST", "/auth/v1/logout?scope=local", "{}", auth = true, bearer = bearer) } }
    }

    private fun keepSession(json: JSONObject, provider: String) {
        store.accessToken = json.getString("access_token")
        store.refreshToken = json.getString("refresh_token")
        store.expiresAtMs = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000L
        val user = json.optJSONObject("user")
        if (user != null) {
            store.userId = user.optString("id")
            store.email = user.optString("email").ifBlank { null }
        }
        store.provider = provider
        store.playsOffline = false
    }

    /** A fresh access token (refreshed a minute before it runs out). */
    private suspend fun token(): String {
        val t = store.accessToken
        if (t != null && System.currentTimeMillis() < store.expiresAtMs - 60_000) return t
        val refresh = store.refreshToken ?: throw CloudException("not_signed_in")
        val json = try {
            JSONObject(call("POST", "/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresh).toString(), auth = false))
        } catch (e: CloudException) {
            // The server ended this sign-in (signed out elsewhere, or it ran out): sign out here
            // too, so the app asks to sign in again instead of failing every call (0.85.4).
            // A network error keeps the session for the next try.
            if (CloudErrors.sessionGone(e.code)) {
                store.clear()
                throw CloudException("session_expired", e)
            }
            throw e
        }
        keepSession(json, store.provider ?: "email")
        return store.accessToken!!
    }

    // ---- The study (docs/supabase/experiment.sql) ---------------------------------------

    // No sign-in: the phone's own random key says who it is.

    override suspend fun expState(device: String): String = rpc("exp_state", JSONObject().put("p_device", device), auth = false)

    override suspend fun expJoin(device: String, code: String): String = rpc("exp_join", JSONObject().put("p_device", device).put("p_code", code), auth = false)

    override suspend fun expLeave(device: String): String = rpc("exp_leave", JSONObject().put("p_device", device), auth = false)

    override suspend fun expAnswer(device: String, kind: com.islandsurvival.app.domain.ExpSurveyKind, answers: JSONObject, atMs: Long) {
        rpc("exp_answer", JSONObject().put("p_device", device).put("p_kind", kind.name).put("p_answers", answers).put("p_at", atMs), auth = false)
    }

    override suspend fun expLog(device: String, records: List<com.islandsurvival.app.domain.ExpRecord>) {
        rpc("exp_log", JSONObject().put("p_device", device).put("p_sessions", JSONArray(com.islandsurvival.app.domain.ExpRecord.encode(records))), auth = false)
    }

    // ---- Saves ----------------------------------------------------------------------

    /** The account's cloud save, or null when there is none yet. */
    suspend fun fetchSave(): CloudSave? {
        val uid = store.userId ?: throw CloudException("not_signed_in")
        val rows = JSONArray(
            call("GET", "/rest/v1/saves?select=revision,level,island_name,updated_at,device_id,data&user_id=eq.$uid", null, auth = true),
        )
        if (rows.length() == 0) return null
        val r = rows.getJSONObject(0)
        return CloudSave(
            revision = r.getLong("revision"),
            level = r.optInt("level", 1),
            islandName = r.optString("island_name").ifBlank { null },
            updatedAt = r.optString("updated_at"),
            data = r.get("data").toString(),
            deviceId = r.optString("device_id").ifBlank { null },
        )
    }

    /** The cloud save's revision and the phone that wrote it, without the island itself. */
    suspend fun fetchSaveHead(): Pair<Long, String?>? {
        val uid = store.userId ?: throw CloudException("not_signed_in")
        val rows = JSONArray(call("GET", "/rest/v1/saves?select=revision,device_id&user_id=eq.$uid", null, auth = true))
        if (rows.length() == 0) return null
        val r = rows.getJSONObject(0)
        return r.getLong("revision") to r.optString("device_id").ifBlank { null }
    }

    /**
     * Uploads [data] (a save file's JSON). [expectedRevision] is the revision this phone last
     * saw; another phone saving in between fails with "save_conflict". Returns the new revision.
     */
    suspend fun upload(data: String, expectedRevision: Long, dbVersion: Int, appVersion: String, level: Int, focusMinutes: Long, islandName: String?): Long {
        val body = JSONObject()
            .put("p_data", JSONObject(data))
            .put("p_expected_revision", expectedRevision)
            .put("p_db_version", dbVersion)
            .put("p_app_version", appVersion)
            .put("p_device_id", store.deviceId)
            .put("p_level", level)
            .put("p_focus_minutes", focusMinutes)
            .put("p_island_name", islandName ?: JSONObject.NULL)
        return rpc("save_game", body, auth = true).trim().toLong()
    }

    // ---- Roles and announcements ------------------------------------------------------

    /** The signed-in account's role key ("admin", "glory", "default"). */
    suspend fun fetchRole(): String {
        val uid = store.userId ?: throw CloudException("not_signed_in")
        val rows = JSONArray(call("GET", "/rest/v1/profiles?select=role&id=eq.$uid", null, auth = true))
        return if (rows.length() == 0) "default" else rows.getJSONObject(0).optString("role", "default")
    }

    /** The latest announcements, newest first, as a JSON array (readable without signing in). */
    /**
     * The latest announcements players can see (admins also get the scheduled ones). A server
     * without announcements_schedule.sql has no publish_at yet: then the older query.
     */
    suspend fun fetchAnnouncements(): String {
        // Newest server first; each step back drops the columns a server without that SQL lacks.
        val queries = listOf(
            "select=id,title,body,created_at,publish_at,updated_at,retracted_at,expire_at&order=publish_at.desc&limit=30",
            "select=id,title,body,created_at,publish_at,updated_at,retracted_at&order=publish_at.desc&limit=30",
            "select=id,title,body,created_at,publish_at&order=publish_at.desc&limit=20",
            "select=id,title,body,created_at&order=created_at.desc&limit=20",
        )
        var last: CloudException? = null
        for (q in queries) {
            try {
                return call("GET", "/rest/v1/announcements?$q", null, auth = store.signedIn)
            } catch (e: CloudException) {
                if (listOf("publish_at", "updated_at", "retracted_at", "expire_at").none { it in e.code }) throw e
                last = e
            }
        }
        throw last!!
    }

    /** Ids of announcements taken back; empty when the server doesn't have announcements_admin.sql. */
    suspend fun retractedAnnouncements(): Set<Long> =
        runCatching {
            val a = JSONArray(rpc("retracted_announcements", JSONObject(), auth = store.signedIn).ifBlank { "[]" })
            (0 until a.length()).mapNotNull { i -> a.optLong(i).takeIf { it > 0 } }.toSet()
        }.getOrDefault(emptySet())

    /** The player confirmed the announcement (for the admins' 確認率). Best effort. */
    suspend fun confirmAnnouncement(id: Long) {
        runCatching { rpc("confirm_announcement", JSONObject().put("p_id", id).put("p_install_id", store.deviceId), auth = store.signedIn) }
    }

    /** An announcement's 下架時間 as sent: [None] = it stays up, [At] = it comes down then. */
    sealed interface Expire {
        data object None : Expire
        data class At(val ms: Long) : Expire
    }

    // ---- Friends (docs/supabase/friends.sql) -----------------------------------------

    /** "requested", "accepted" (they had asked you) or "already". */
    suspend fun sendFriendRequest(username: String): String =
        rpc("send_friend_request", JSONObject().put("p_username", username.trim()), auth = true).trim().trim('"')

    suspend fun respondFriendRequest(from: String, accept: Boolean) {
        rpc("respond_friend_request", JSONObject().put("p_from", from).put("p_accept", accept), auth = true)
    }

    suspend fun removeFriend(friend: String) {
        rpc("remove_friend", JSONObject().put("p_friend", friend), auth = true)
    }

    suspend fun listFriends(): List<com.islandsurvival.app.domain.Friend> =
        parseFriends(rpc("list_friends", JSONObject(), auth = true))

    suspend fun visitIsland(friend: String): com.islandsurvival.app.domain.VisitedIsland =
        parseVisit(rpc("visit_island", JSONObject().put("p_friend", friend), auth = true))

    /** Coins ([item] null) or [amount] of an item. */
    /** Sends [g] to [to]. Paid gifts carry the purchase [token] (each one can be sent once). */
    suspend fun sendGift(to: String, g: com.islandsurvival.app.domain.FriendGift, token: String? = null) {
        val items = when {
            // 儲值禮物: which top-up (gift_topup.sql checks it against the purchase).
            g.packId != null -> JSONArray().put(JSONObject().put("pack", g.packId))
            // 副本 (1.0.0): which one, from the sender's bag.
            g.raid != null -> JSONArray().put(JSONObject().put("raid", g.raid.wire))
            g.items.isEmpty() -> JSONObject.NULL
            else -> JSONArray().apply { g.items.forEach { (item, n) -> put(JSONObject().put("item", item.name).put("n", n)) } }
        }
        val body = JSONObject().put("p_to", to)
            .put("p_kind", g.kind.wire)
            .put("p_amount", g.amount.coerceAtLeast(1))
            .put("p_items", items)
            .put("p_token", token ?: JSONObject.NULL)
        rpc("send_gift", body, auth = true)
    }

    // ---- 摯友, helping build and island boards (docs/supabase/neighbors.sql) -------------

    /** "requested", "accepted" or "already". */
    suspend fun requestBestFriend(friend: String): String =
        rpc("request_best_friend", JSONObject().put("p_friend", friend), auth = true).trim().trim('"')

    suspend fun respondBestFriend(from: String, accept: Boolean) {
        rpc("respond_best_friend", JSONObject().put("p_from", from).put("p_accept", accept), auth = true)
    }

    suspend fun removeBestFriend(friend: String) {
        rpc("remove_best_friend", JSONObject().put("p_friend", friend), auth = true)
    }

    suspend fun listBestFriends(): List<com.islandsurvival.app.domain.BestFriendLink> =
        parseBestFriends(rpc("list_best_friends", JSONObject(), auth = true))

    /** Places [type] on [owner]'s island; the server's id for it (for 上一步), or null if it gave none. */
    suspend fun helpBuild(owner: String, type: com.islandsurvival.app.domain.BuildingType, x: Int, y: Int): Long? =
        rpc("help_build", JSONObject().put("p_owner", owner).put("p_building", type.name).put("p_x", x).put("p_y", y), auth = true)
            .trim().trim('"').toLongOrNull()

    /** Takes back a building placed with [helpBuild] that the owner hasn't received yet (help_build_undo.sql). */
    suspend fun undoHelpBuild(id: Long) {
        rpc("undo_help_build", JSONObject().put("p_id", id), auth = true)
    }

    suspend fun helpBuildLeft(owner: String): Int =
        rpc("help_build_left", JSONObject().put("p_owner", owner), auth = true).trim().toIntOrNull() ?: 0

    suspend fun postIslandMessage(owner: String, body: String) {
        rpc("post_island_message", JSONObject().put("p_owner", owner).put("p_body", body), auth = true)
    }

    suspend fun islandMessages(owner: String): List<com.islandsurvival.app.domain.BoardMessage> =
        parseMessages(rpc("island_messages", JSONObject().put("p_owner", owner), auth = true))

    suspend fun deleteIslandMessage(id: Long) {
        rpc("delete_island_message", JSONObject().put("p_id", id), auth = true)
    }

    // ---- 友誼等級 (docs/supabase/bonds.sql, 競賽版 0.80.10) ------------------------------

    /** Every friend's 友誼值 (the server also counts the week's 一起專注 first). */
    suspend fun myBonds(): List<com.islandsurvival.app.domain.Bond> = parseBonds(rpc("my_bonds", JSONObject(), auth = true))

    /** Looked at [friend]'s island: 友誼值 given (0 after the first time today). */
    suspend fun bondVisit(friend: String): Int =
        rpc("bond_visit", JSONObject().put("p_friend", friend), auth = true).trim().toIntOrNull() ?: 0

    /** Takes [level]'s gift from the friendship with [friend]: true when taken now, false if before. */
    suspend fun claimBondReward(friend: String, level: Int): Boolean =
        rpc("claim_bond_reward", JSONObject().put("p_friend", friend).put("p_level", level), auth = true).trim() == "true"

    // ---- 一起專注 (docs/supabase/cofocus.sql, 競賽版 0.81.7) ------------------------------

    /** Uploads this player's recent completed sessions: (start epoch ms, minutes). */
    suspend fun shareFocusSessions(sessions: List<Pair<Long, Int>>) {
        val arr = JSONArray()
        sessions.forEach { (s, m) -> arr.put(JSONObject().put("s", s).put("m", m)) }
        rpc("share_focus_sessions", JSONObject().put("p_sessions", arr), auth = true)
    }

    /** 1.0.10 免費取得 (admins): a 0-NT$ purchase the server can check, for gifts and raid tickets. */
    suspend fun adminFreePurchase(productId: String, token: String) {
        rpc("admin_free_purchase", JSONObject().put("p_product", productId).put("p_token", token), auth = true)
    }

    /** Admins only (1.0.10): what recent sessions were for, so the admin site can clear 其他・測試 focus. */
    suspend fun tagFocusSessions(tags: List<Pair<Long, String>>) {
        val arr = JSONArray()
        tags.forEach { (s, t) -> arr.put(JSONObject().put("s", s).put("t", t)) }
        rpc("tag_focus_sessions", JSONObject().put("p_sessions", arr), auth = true)
    }

    /** Overlaps with friends in the last 2 days. */
    suspend fun myCofocus(): List<com.islandsurvival.app.domain.CoFocus> = parseCofocus(rpc("my_cofocus", JSONObject(), auth = true))

    /** Takes [day]'s co-focus reward with [friend]: the minutes together, or 0. */
    suspend fun claimCofocus(friend: String, day: java.time.LocalDate): Int =
        rpc("claim_cofocus", JSONObject().put("p_friend", friend).put("p_day", day.toString()), auth = true).trim().toIntOrNull() ?: 0

    // ---- 讀書室 (docs/supabase/study_rooms.sql, 1.0.0) -------------------------------------------

    suspend fun createStudyRoom(name: String): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(rpc("create_study_room", JSONObject().put("p_name", name), auth = true))

    suspend fun joinStudyRoom(code: String): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(rpc("join_study_room", JSONObject().put("p_code", code), auth = true))

    suspend fun leaveStudyRoom() {
        rpc("leave_study_room", JSONObject(), auth = true)
    }

    /** Checks in with what this player is doing; null when they aren't in a room (any more). */
    suspend fun studyRoomBeat(state: com.islandsurvival.app.domain.RoomState, startedMs: Long?, untilMs: Long?, todayMinutes: Int): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(
            rpc(
                "study_room_beat",
                JSONObject().put("p_state", state.wire).put("p_started_ms", startedMs ?: JSONObject.NULL)
                    .put("p_until_ms", untilMs ?: JSONObject.NULL).put("p_today", todayMinutes),
                auth = true,
            ),
        )

    suspend fun kickStudyMember(userId: String): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(rpc("kick_study_member", JSONObject().put("p_user", userId), auth = true))

    // ---- 團隊與副本 (docs/supabase/teams.sql, 1.0.0) --------------------------------------------

    /** The caller's team (null: not in one). */
    suspend fun myTeam(): com.islandsurvival.app.domain.Team? = parseTeam(rpc("my_team", JSONObject(), auth = true))

    suspend fun createTeam(name: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("create_team", JSONObject().put("p_name", name), auth = true))

    suspend fun joinTeam(code: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("join_team", JSONObject().put("p_code", code), auth = true))

    suspend fun leaveTeam() {
        rpc("leave_team", JSONObject(), auth = true)
    }

    /** 1.0.1: opens another of my teams. */
    suspend fun switchTeam(code: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("switch_team", JSONObject().put("p_code", code), auth = true))

    suspend fun kickTeamMember(userId: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("kick_team_member", JSONObject().put("p_user", userId), auth = true))

    /** 1.0.5: opens one more team 讀書室 ([name] blank: the team's name) and goes in. */
    suspend fun newTeamStudyRoom(name: String): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(rpc("new_team_study_room", JSONObject().put("p_name", name), auth = true))

    /** Joins the team's open 讀書室, or opens one. */
    suspend fun openTeamStudyRoom(): com.islandsurvival.app.domain.StudyRoom? =
        parseStudyRoom(rpc("open_team_study_room", JSONObject(), auth = true))

    /** Provides a raid (paid for in the app; [member]: I'm a member, for a members-only one). It waits for [beginTeamRaid]. */
    suspend fun prepareTeamRaid(kind: com.islandsurvival.app.domain.RaidKind, member: Boolean): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("prepare_team_raid", JSONObject().put("p_kind", kind.wire).put("p_member", member), auth = true))

    /** Starts the raid I provided. */
    suspend fun beginTeamRaid(): com.islandsurvival.app.domain.Team? = parseTeam(rpc("begin_team_raid", JSONObject(), auth = true))

    /** 1.0.11: 加入 ([join] true) or 不參加 the team's raid [raidId]. */
    suspend fun joinTeamRaid(raidId: Long, join: Boolean): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("join_team_raid", JSONObject().put("p_raid", raidId).put("p_in", join), auth = true))

    /** Takes back the raid I provided before it starts; the team and what it cost (to give back). */
    suspend fun cancelTeamRaid(): Pair<com.islandsurvival.app.domain.Team?, CancelledRaid?> {
        val body = rpc("cancel_team_raid", JSONObject(), auth = true)
        val c = runCatching { JSONObject(body.trim()).optJSONObject("cancelled") }.getOrNull()
        val cancelled = c?.let { o ->
            val kind = com.islandsurvival.app.domain.RaidKind.of(o.str("kind")) ?: return@let null
            CancelledRaid(o.optLong("id"), kind, com.islandsurvival.app.domain.RaidPay.of(o.str("paid")) ?: kind.pay)
        }
        return parseTeam(body) to cancelled
    }

    data class CancelledRaid(val id: Long, val kind: com.islandsurvival.app.domain.RaidKind, val paid: com.islandsurvival.app.domain.RaidPay)

    /** A finished session hits the team's raid; the damage it did (null: no raid running). [streak]: 連續天數, for the bonus. */
    suspend fun reportRaidFocus(sessionKey: String, startedMs: Long, minutes: Int, streak: Int): RaidHit? {
        val body = rpc("report_raid_focus", JSONObject().put("p_key", sessionKey).put("p_started_ms", startedMs).put("p_minutes", minutes).put("p_streak", streak), auth = true)
        val o = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return null
        return RaidHit(o.optInt("credited"), o.optInt("hp"), o.optInt("done"), o.optBoolean("won"), o.optInt("rage"), o.optInt("rage_max"), o.optInt("pct", 100),
            joined = !o.has("joined") || o.optBoolean("joined"))
    }

    suspend fun claimRaidReward(raidId: Long): com.islandsurvival.app.domain.RaidClaim? =
        rpc("claim_raid_reward", JSONObject().put("p_raid", raidId), auth = true).let { body -> parseRaidClaim(runCatching { JSONObject(body.trim()) }.getOrNull()) }

    /** 隊長的設定 (null: unchanged). */
    suspend fun updateTeam(name: String? = null, notice: String? = null, showFocus: Boolean? = null, open: Boolean? = null,
                           raidRule: com.islandsurvival.app.domain.RaidRule? = null, emblem: Int? = null): com.islandsurvival.app.domain.Team? {
        val o = JSONObject()
        name?.let { o.put("p_name", it) }
        notice?.let { o.put("p_notice", it) }
        showFocus?.let { o.put("p_show_focus", it) }
        open?.let { o.put("p_open", it) }
        raidRule?.let { o.put("p_raid_rule", it.wire) }
        emblem?.let { o.put("p_emblem", it) }
        return parseTeam(rpc("update_team", o, auth = true))
    }

    suspend fun transferTeamLeader(userId: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("transfer_team_leader", JSONObject().put("p_user", userId), auth = true))

    suspend fun setTeamVice(userId: String, on: Boolean): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("set_team_vice", JSONObject().put("p_user", userId).put("p_on", on), auth = true))

    suspend fun newTeamCode(): com.islandsurvival.app.domain.Team? = parseTeam(rpc("new_team_code", JSONObject(), auth = true))

    /** A 群島月卡 purchase starts (or extends) the team's card. */
    suspend fun activateTeamCard(token: String): com.islandsurvival.app.domain.Team? =
        parseTeam(rpc("activate_team_card", JSONObject().put("p_token", token), auth = true))

    /** This month's 豪華通行證 from the team's card: the month ("2026-12"). */
    suspend fun claimTeamPass(): String = rpc("claim_team_pass", JSONObject(), auth = true).trim().trim('"')

    data class RaidHit(val credited: Int, val hp: Int, val done: Int, val won: Boolean, val rage: Int = 0, val rageMax: Int = 0, val pct: Int = 100,
                       /** 1.0.11: false when I haven't joined the raid (the session didn't hit it). */
                       val joined: Boolean = true)

    // ---- 幫忙蓋要先經過同意 (docs/supabase/build_requests.sql, 競賽版 0.81.9) ----------------

    /** Asks [owner] to let the caller help build; "pending" or "accepted". */
    suspend fun requestBuild(owner: String): String = rpc("request_build", JSONObject().put("p_owner", owner), auth = true).trim().trim('"')

    /** Lets [guest] help build on the caller's island. */
    suspend fun allowBuild(guest: String) {
        rpc("allow_build", JSONObject().put("p_guest", guest), auth = true)
    }

    /** Ends the ask or permission between the caller and [other], either way. */
    suspend fun revokeBuild(other: String) {
        rpc("revoke_build", JSONObject().put("p_other", other), auth = true)
    }

    suspend fun myBuildPermissions(): List<com.islandsurvival.app.domain.BuildPermission> =
        parseBuildPermissions(rpc("my_build_permissions", JSONObject(), auth = true))

    // ---- Tutorial re-issue (docs/supabase/tutorial.sql) --------------------------------

    /** The tutorial generation the server has for this player (0 when never re-issued). */
    suspend fun tutorialGeneration(): Int =
        rpc("my_tutorial_generation", JSONObject(), auth = true).trim().toIntOrNull() ?: 0

    /** Whether today's free gift is still unsent. */
    suspend fun freeGiftLeft(): Boolean = rpc("free_gift_left", JSONObject(), auth = true).trim() != "false"

    /** Gifts waiting for the player; the server marks them claimed in the same call. */
    suspend fun claimGifts(): List<com.islandsurvival.app.domain.FriendGift> =
        parseGifts(rpc("claim_gifts", JSONObject(), auth = true))

    /**
     * Asks the server (the verify-purchase Edge Function) to check a Google Play purchase with
     * Google and record it. Ok when it is a real, paid purchase of [productId] for this account;
     * for a subscription, also its latest order and when the paid month ends.
     */
    suspend fun verifyPurchase(productId: String, token: String): Verified {
        val body = JSONObject().put("productId", productId).put("purchaseToken", token)
        val reply = call("POST", "/functions/v1/verify-purchase", body.toString(), auth = true)
        return parseVerified(reply)
    }

    /** The first-purchase discount the server gives this account (schema.sql): 75, 80 or 100. */
    suspend fun discountPercent(): Int = rpc("purchase_discount_percent", JSONObject(), auth = true).trim().toIntOrNull() ?: 100
    /** The forced-update policy (app_update.sql); no sign-in needed. */
    suspend fun updatePolicy(): com.islandsurvival.app.domain.UpdatePolicy =
        parseUpdatePolicy(rpc("app_update_policy", JSONObject(), auth = false))

    /** Uses a 禮包碼 (gift_codes.sql); its reward, or a CloudException("code_not_found") etc. */
    suspend fun redeemGiftCode(code: String): com.islandsurvival.app.domain.CodeReward {
        val reply = rpc("redeem_gift_code", JSONObject().put("p_code", code), auth = true)
        val o = JSONObject(reply.trim())
        o.str("error")?.let { throw CloudException(it) }
        return parseCodeReward(code, o)
    }

    /** An anonymous crash report (crash_reports.sql); works signed in or not. */
    suspend fun reportCrash(appVersion: String, device: String, report: String) {
        val body = JSONObject()
            .put("p_install_id", store.deviceId)
            .put("p_app_version", appVersion)
            .put("p_android", android.os.Build.VERSION.SDK_INT)
            .put("p_device", device)
            .put("p_report", report.take(16_000))
        rpc("report_crash", body, auth = false)
    }

    // ---- Leaderboard and friends' focus records (social.sql) ----------------------------

    suspend fun leaderboard(by: com.islandsurvival.app.domain.LeaderBy): List<com.islandsurvival.app.domain.LeaderRow> =
        parseLeaderboard(rpc("leaderboard", JSONObject().put("p_by", by.wire), auth = true))

    suspend fun shareFocus(share: com.islandsurvival.app.domain.FocusShare) {
        rpc("share_focus", JSONObject().put("p_summary", focusShareJson(share)), auth = true)
    }

    /** A friend's focus record; null when they haven't shared one yet. */
    suspend fun friendFocus(friend: String): com.islandsurvival.app.domain.FocusShare? =
        parseFocusShare(rpc("friend_focus", JSONObject().put("p_friend", friend), auth = true))

    /** Buildings friends placed on the player's island; marked applied in the same call. */
    suspend fun claimContributions(): List<com.islandsurvival.app.domain.Contribution> =
        parseContributions(rpc("claim_contributions", JSONObject(), auth = true))

    // ---- HTTP -----------------------------------------------------------------------

    // ---- 問題回報、建議回饋 and the admin's view of them and of crashes (docs/supabase/feedback.sql) ----

    /** Signed in or not; a signed-in report carries the account so admins can see who sent it. */
    suspend fun sendFeedback(kind: com.islandsurvival.app.domain.FeedbackKind, body: String, appVersion: String, device: String, crash: String?) {
        val json = JSONObject()
            .put("p_kind", kind.wire)
            .put("p_body", body.trim().take(com.islandsurvival.app.domain.FeedbackRules.MAX))
            .put("p_install_id", store.deviceId)
            .put("p_app_version", appVersion)
            .put("p_android", android.os.Build.VERSION.SDK_INT)
            .put("p_device", device)
            .put("p_crash", crash?.take(16_000) ?: JSONObject.NULL)
        rpc("send_feedback", json, auth = store.signedIn)
    }

    /** Friends' island-owner looks (friend_avatars.sql), by user id. */
    suspend fun friendAvatars(): Map<String, String> {
        val rows = runCatching { JSONArray(rpc("friend_avatars", JSONObject(), auth = true)) }.getOrNull() ?: return emptyMap()
        return (0 until rows.length()).mapNotNull { i ->
            val r = rows.optJSONObject(i) ?: return@mapNotNull null
            val id = r.optString("user_id").ifBlank { null } ?: return@mapNotNull null
            val a = r.optString("avatar").ifBlank { null } ?: return@mapNotNull null
            id to a
        }.toMap()
    }

    // ---- 0.80.15: the daily wheel, once a day per account (daily_wheel.sql) ----------------

    suspend fun wheelSpun(day: java.time.LocalDate): Boolean =
        rpc("daily_wheel_spun", JSONObject().put("p_day", day.toString()), auth = true).trim() == "true"

    /** Registers today's spin: true the first time today, false if this account already spun. */
    suspend fun claimWheel(day: java.time.LocalDate, prize: String): Boolean =
        rpc("claim_daily_wheel", JSONObject().put("p_day", day.toString()).put("p_prize", prize), auth = true).trim() == "true"

    // ---- 0.80.3: replies, thank-yous (feedback_replies.sql) ------------------------------

    // ---- 0.85.2: 停權、系統信件、限時活動 (ops.sql) -------------------------------------------

    /** The signed-in player's ban (its text, "" for none) and whether 無限資源 is on (admins). */
    suspend fun myStatus(): Pair<String, Boolean> {
        val o = JSONObject(rpc("my_status", JSONObject(), auth = true).trim())
        return (o.optJSONObject("ban")?.toString() ?: "") to o.optBoolean("unlimited")
    }

    suspend fun myAdminMail(): List<com.islandsurvival.app.domain.AdminMail> =
        parseAdminMail(rpc("my_admin_mail", JSONObject(), auth = true))

    /** Takes letter [id]'s gift; null when there's none (taken back, expired, not yours). */
    suspend fun claimAdminMail(id: Long): com.islandsurvival.app.domain.CodeReward? {
        val t = rpc("claim_admin_mail", JSONObject().put("p_id", id), auth = true).trim()
        val o = runCatching { JSONObject(t) }.getOrNull() ?: return null
        return parseCodeReward("mail:$id", o).takeIf { !it.isEmpty }
    }

    /** 1.0.0: the 免費試用 this account can take, or took lately; null when none (or no member_trial.sql). */
    suspend fun myMemberTrial(): com.islandsurvival.app.domain.MemberTrial? =
        parseMemberTrial(rpc("my_member_trial", JSONObject(), auth = true))

    /** Takes 免費試用 [id]: its days (the same again on a retry). */
    suspend fun claimMemberTrial(id: Long): Int =
        rpc("claim_member_trial", JSONObject().put("p_id", id), auth = true).trim().toInt()

    /** The events on now or this week, as the server's text (kept on the phone for offline). */
    suspend fun liveEventsJson(): String = rpc("live_events_now", JSONObject(), auth = store.signedIn).trim()

    /** 1.0.0: questionnaires this account was drawn for and hasn't answered (surveys.sql). */
    suspend fun mySurveys(): List<com.islandsurvival.app.domain.Survey> = parseSurveys(rpc("my_surveys", JSONObject(), auth = true))

    /** Sends the answers ([com.islandsurvival.app.domain.SurveyRules.toJson]); the reward comes as mail. */
    suspend fun submitSurvey(id: Long, answersJson: String) {
        rpc("submit_survey", JSONObject().put("p_id", id).put("p_answers", JSONArray(answersJson)), auth = true)
    }

    /** 1.0.0: the last Taipei day before today this account was active (comeback.sql), or null. */
    suspend fun myLastActive(): java.time.LocalDate? =
        rpc("my_last_active", JSONObject(), auth = true).trim().trim('"').takeIf { it.isNotEmpty() && it != "null" }
            ?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }

    /** 1.0.0: passes set on the admin site (monthly rewards and rules, special passes), as the server's text. */
    suspend fun passSeasonsJson(): String = rpc("pass_seasons_now", JSONObject(), auth = store.signedIn).trim()

    /** 1.0.0: published pass themes for this month and next (pass_themes.sql), as the server's text. */
    suspend fun passThemesJson(): String = rpc("pass_themes_now", JSONObject(), auth = store.signedIn).trim()

    /** The player's replies and thank-yous (this account, or this phone for feedback sent without signing in). */
    suspend fun myFeedbackMessages(): List<com.islandsurvival.app.domain.FeedbackMessage> =
        parseFeedbackMessages(rpc("my_feedback_messages", JSONObject().put("p_install_id", store.deviceId), auth = store.signedIn))

    /** Takes the thank-you gifts not collected yet: (message id, coins, diamonds). */
    suspend fun claimFeedbackRewards(): List<Triple<Long, Int, Int>> {
        val rows = runCatching { JSONArray(rpc("claim_feedback_rewards", JSONObject().put("p_install_id", store.deviceId), auth = store.signedIn)) }.getOrNull()
            ?: return emptyList()
        return (0 until rows.length()).mapNotNull { i ->
            val r = rows.optJSONObject(i) ?: return@mapNotNull null
            Triple(r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null, r.optInt("coins").coerceIn(0, 100_000), r.optInt("diamonds").coerceIn(0, 10_000))
        }
    }

    // ---- Reports and blocks (docs/supabase/moderation.sql) ----

    suspend fun reportPlayer(username: String, reason: com.islandsurvival.app.domain.ReportReason) {
        rpc("report_player", JSONObject().put("p_username", username).put("p_reason", reason.wire), auth = true)
    }

    suspend fun blockPlayer(username: String) {
        rpc("block_player", JSONObject().put("p_username", username), auth = true)
    }

    suspend fun unblockPlayer(username: String) {
        rpc("unblock_player", JSONObject().put("p_username", username), auth = true)
    }

    suspend fun blockedPlayers(): List<com.islandsurvival.app.domain.BlockedPlayer> =
        parseBlocked(rpc("blocked_players", JSONObject(), auth = true))

    private suspend fun rpc(name: String, body: JSONObject, auth: Boolean): String =
        call("POST", "/rest/v1/rpc/$name", body.toString(), auth)

    /** [bearer]: a token to send instead of the signed-in one (the sign-out, after it's forgotten here). */
    private suspend fun call(method: String, path: String, body: String?, auth: Boolean, bearer: String? = null): String = withContext(Dispatchers.IO) {
        if (!CloudConfig.configured) throw CloudException("not_configured")
        // The research build talks to its own functions only, never to the game's data.
        if (com.islandsurvival.app.domain.Exp.on && !com.islandsurvival.app.domain.Exp.mayCall(path)) throw CloudException("off_in_study")
        // Signed-in calls carry the user's token; the rest only the project key (new
        // sb_publishable_ keys are not JWTs and must not go in Authorization).
        val bearer = bearer ?: if (auth) token() else null
        val conn = (URL(CloudConfig.url + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("apikey", CloudConfig.anonKey)
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            if (code !in 200..299) throw CloudException(errorCode(text, code))
            text
        } catch (e: IOException) {
            throw CloudException("network: ${e.message}", e)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        /** Calls that outlive the screen that started them (the server side of signing out). */
        private val background = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

        /** Announcements out of [fetchAnnouncements]' JSON. */
        /**
         * The row an admin posts; publish_at only when scheduled and expire_at only when [expire]
         * is given, so older servers still take it.
         */
        fun announcementJson(title: String, body: String, publishAtMs: Long?, expire: Expire? = null): JSONObject =
            JSONObject().put("title", title).put("body", body).apply {
                if (publishAtMs != null) put("publish_at", java.time.Instant.ofEpochMilli(publishAtMs).toString())
                when (expire) {
                    null -> Unit
                    Expire.None -> put("expire_at", JSONObject.NULL)
                    is Expire.At -> put("expire_at", java.time.Instant.ofEpochMilli(expire.ms).toString())
                }
            }

        fun parseAnnouncementStats(json: String): Map<Long, com.islandsurvival.app.domain.AnnouncementStats> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyMap()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                r.optLong("id") to com.islandsurvival.app.domain.AnnouncementStats(
                    confirmed = r.optInt("confirmed"),
                    confirmedSignedIn = r.optInt("confirmed_signed_in"),
                    activeSince = r.optInt("active_since"),
                )
            }.toMap()
        }

        fun parseAnnouncements(json: String?): List<com.islandsurvival.app.domain.Announcement> {
            val rows = runCatching { JSONArray(json ?: return emptyList()) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.Announcement(
                    id = r.optLong("id"),
                    title = r.optString("title"),
                    body = r.optString("body"),
                    createdAt = r.optString("created_at"),
                    publishAt = r.str("publish_at"),
                    updatedAt = r.str("updated_at"),
                    retracted = r.str("retracted_at") != null,
                    expireAt = r.str("expire_at"),
                )
            }
        }

        private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).ifBlank { null }

        fun parseFriends(json: String): List<com.islandsurvival.app.domain.Friend> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.Friend(
                    userId = r.optString("user_id"),
                    username = r.str("username"),
                    name = r.str("name") ?: r.str("username") ?: tr("島主", "Islander"),
                    islandName = r.str("island_name"),
                    level = r.optInt("level", 1),
                    status = r.optString("status", "pending"),
                    incoming = r.optBoolean("incoming"),
                    iCanBuild = r.optBoolean("i_can_build"),
                    theyCanBuild = r.optBoolean("they_can_build"),
                    saveUpdatedAt = r.str("save_updated_at"),
                )
            }
        }

        /** A visit: the land and buildings rows exactly as the save file has them. */
        /** Limits on a visited island (a Lv100 town has about 1,000 tiles within ±20). */
        const val VISIT_MAX_ROWS = 6000
        const val VISIT_MAX_COORD = 500

        fun parseVisit(json: String): com.islandsurvival.app.domain.VisitedIsland {
            val r = JSONObject(json)
            val tiles = r.optJSONArray("tile") ?: JSONArray()
            val buildings = r.optJSONArray("building") ?: JSONArray()
            // A friend's save is whatever their phone uploaded: an absurd one (millions of
            // tiles, coordinates off the map) must not freeze or crash the visitor's app.
            fun onMap(x: Int, y: Int) = x in -VISIT_MAX_COORD..VISIT_MAX_COORD && y in -VISIT_MAX_COORD..VISIT_MAX_COORD
            fun flag(o: JSONObject, k: String, default: Boolean) = when (val v = o.opt(k)) {
                is Boolean -> v
                is Number -> v.toInt() != 0
                else -> default
            }
            return com.islandsurvival.app.domain.VisitedIsland(
                name = r.str("name") ?: tr("島主", "Islander"),
                islandName = r.str("island_name"),
                level = r.optInt("level", 1),
                tiles = (0 until minOf(tiles.length(), VISIT_MAX_ROWS)).mapNotNull { i ->
                    val t = tiles.optJSONObject(i) ?: return@mapNotNull null
                    if (!onMap(t.optInt("x"), t.optInt("y"))) return@mapNotNull null
                    com.islandsurvival.app.domain.WorldTile(
                        x = t.optInt("x"), y = t.optInt("y"),
                        terrain = runCatching { com.islandsurvival.app.domain.Terrain.valueOf(t.optString("terrain")) }
                            .getOrDefault(com.islandsurvival.app.domain.Terrain.GRASS),
                        owned = flag(t, "owned", true),
                        damaged = flag(t, "damaged", false),
                    )
                }.filter { it.owned },
                buildings = (0 until minOf(buildings.length(), VISIT_MAX_ROWS)).mapNotNull { i ->
                    val b = buildings.optJSONObject(i) ?: return@mapNotNull null
                    if (!onMap(b.optInt("x"), b.optInt("y"))) return@mapNotNull null
                    val type = runCatching { com.islandsurvival.app.domain.BuildingType.valueOf(b.optString("type")) }.getOrNull()
                        ?: return@mapNotNull null // a building this version doesn't know
                    com.islandsurvival.app.domain.PlacedBuilding(b.optLong("id"), type, b.optInt("x"), b.optInt("y"), flag(b, "flipped", false))
                },
                canBuild = r.optBoolean("can_build"),
            )
        }

        fun parseGifts(json: String): List<com.islandsurvival.app.domain.FriendGift> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val amount = r.optInt("amount")
                val kind = com.islandsurvival.app.domain.GiftKind.fromWire(r.optString("kind")) ?: return@mapNotNull null
                fun shopItem(name: String?) = name?.let { runCatching { com.islandsurvival.app.domain.ShopItem.valueOf(it) }.getOrNull() }
                val items = when {
                    kind != com.islandsurvival.app.domain.GiftKind.PACK -> emptyList()
                    // The old one-item gift.
                    r.optString("kind") == "item" -> listOfNotNull(shopItem(r.str("item"))?.let { it to amount })
                    // A pack: what this version doesn't know is left out.
                    else -> r.optJSONArray("items")?.let { a ->
                        (0 until a.length()).mapNotNull { j ->
                            val e = a.optJSONObject(j) ?: return@mapNotNull null
                            val n = e.optInt("n")
                            shopItem(e.str("item"))?.takeIf { n > 0 }?.let { it to n }
                        }
                    }.orEmpty()
                }
                when (kind) {
                    com.islandsurvival.app.domain.GiftKind.COINS, com.islandsurvival.app.domain.GiftKind.DIAMONDS -> if (amount <= 0) return@mapNotNull null
                    com.islandsurvival.app.domain.GiftKind.PACK -> if (items.isEmpty()) return@mapNotNull null
                    else -> Unit
                }
                // A raid this version doesn't know is still listed (and marked received) as nothing.
                val raid = if (kind == com.islandsurvival.app.domain.GiftKind.RAID) {
                    com.islandsurvival.app.domain.RaidKind.of(r.optJSONArray("items")?.optJSONObject(0)?.str("raid"))
                } else {
                    null
                }
                val packId = if (kind == com.islandsurvival.app.domain.GiftKind.PAID_PACK) {
                    r.optJSONArray("items")?.optJSONObject(0)?.str("pack") ?: return@mapNotNull null
                } else {
                    null
                }
                com.islandsurvival.app.domain.FriendGift(
                    id = r.optLong("id"),
                    from = r.str("sender_name") ?: tr("好友", "Friend"),
                    kind = kind,
                    amount = if (kind == com.islandsurvival.app.domain.GiftKind.PACK) items.sumOf { it.second } else amount,
                    items = items,
                    packId = packId,
                    raid = raid,
                )
            }
        }

        fun parseUpdatePolicy(json: String): com.islandsurvival.app.domain.UpdatePolicy {
            val o = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return com.islandsurvival.app.domain.UpdatePolicy()
            return com.islandsurvival.app.domain.UpdatePolicy(
                minVersionCode = o.optInt("min_version_code").coerceAtLeast(0),
                message = o.str("message"),
            )
        }

        private fun millis(s: String?): Long? =
            s?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

        fun parseBan(json: String?): com.islandsurvival.app.domain.AccountBan? {
            val o = runCatching { JSONObject(json.orEmpty().trim()) }.getOrNull() ?: return null
            val kind = com.islandsurvival.app.domain.BanKind.of(o.optString("kind")) ?: return null
            return com.islandsurvival.app.domain.AccountBan(kind, o.str("reason").orEmpty(), millis(o.str("until")))
        }

        /**
         * Pass themes by month. A building this version doesn't know leaves its tier empty (a theme can
         * name buildings added in a later version); a row with a bad month is skipped.
         */
        fun parsePassThemes(json: String?): Map<java.time.YearMonth, com.islandsurvival.app.domain.MonthTheme> {
            val rows = runCatching { JSONArray(json.orEmpty().trim()) }.getOrNull() ?: return emptyMap()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val month = runCatching { java.time.YearMonth.parse(r.optString("month")) }.getOrNull() ?: return@mapNotNull null
                val names = r.optJSONArray("buildings") ?: JSONArray()
                val buildings = (0 until names.length()).map { j ->
                    com.islandsurvival.app.domain.BuildingType.entries.firstOrNull { it.name == names.optString(j) }
                        ?.takeIf { it in com.islandsurvival.app.domain.PassThemes.ALL }
                }
                val zh = r.optString("title_zh").ifBlank { return@mapNotNull null }
                val raid = com.islandsurvival.app.domain.RaidKind.of(r.str("raid"))?.takeIf { it.pass }
                month to com.islandsurvival.app.domain.MonthTheme(month, zh, r.optString("title_en").ifBlank { zh }, buildings.take(3), raid)
            }.toMap()
        }

        /** One tier's reward ({coins, diamonds, flags, xp, maxHp, hungerCap, items:{}, buildings:{}}); unknown things are left out. */
        fun parsePassGift(o: JSONObject?): com.islandsurvival.app.domain.PassGift {
            if (o == null) return com.islandsurvival.app.domain.PassGift()
            fun counts(key: String): List<Pair<String, Int>> {
                val m = o.optJSONObject(key) ?: return emptyList()
                return m.keys().asSequence().map { it to m.optInt(it).coerceIn(0, 999) }.filter { it.second > 0 }.toList()
            }
            return com.islandsurvival.app.domain.PassGift(
                coins = o.optInt("coins").coerceIn(0, 10_000_000),
                diamonds = o.optInt("diamonds").coerceIn(0, 100_000),
                flags = o.optInt("flags").coerceIn(0, 1_000),
                xp = o.optInt("xp").coerceIn(0, 1_000_000),
                maxHp = o.optInt("maxHp").coerceIn(0, 20),
                hungerCap = o.optInt("hungerCap").coerceIn(0, 100),
                items = counts("items").mapNotNull { (k, n) -> com.islandsurvival.app.domain.ShopItem.entries.firstOrNull { it.name == k }?.let { it to n } },
                buildings = counts("buildings").flatMap { (k, n) ->
                    com.islandsurvival.app.domain.BuildingType.entries.firstOrNull { it.name == k && it != com.islandsurvival.app.domain.BuildingType.HUT }
                        ?.let { b -> List(n.coerceAtMost(50)) { b } } ?: emptyList()
                },
                raids = counts("raids").flatMap { (k, n) ->
                    com.islandsurvival.app.domain.RaidKind.of(k)?.let { r -> List(n.coerceAtMost(10)) { r } } ?: emptyList()
                },
            )
        }

        fun parsePassRule(o: JSONObject): com.islandsurvival.app.domain.PassRule? {
            val kind = com.islandsurvival.app.domain.PassRuleKind.from(o.optString("kind")) ?: return null
            val id = o.optString("id").takeIf { Regex("^[a-z0-9]{1,12}$").matches(it) } ?: return null
            fun day(k: String) = o.optString(k).takeIf { it.length == 10 }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
            fun hour(k: String) = if (o.has(k) && !o.isNull(k)) o.optInt(k, -1).takeIf { it in 0..24 } else null
            val days = o.optJSONArray("days")?.let { a -> (0 until a.length()).mapNotNull { a.optInt(it).takeIf { d -> d in 1..7 }?.let { d -> java.time.DayOfWeek.of(d) } }.toSet() } ?: emptySet()
            return com.islandsurvival.app.domain.PassRule(
                id = id, kind = kind,
                minutes = o.optInt("minutes").coerceIn(0, 600),
                points = o.optInt("points").coerceIn(0, 10_000),
                percent = o.optInt("percent").coerceIn(0, 1_000),
                cap = o.optInt("cap").coerceIn(0, 100_000),
                from = day("from"), to = day("to"), days = days,
                fromHour = hour("from_hour"), toHour = hour("to_hour"),
                allPoints = o.optBoolean("all"),
                label = o.optString("label").takeIf { it.isNotBlank() && it != "null" }?.take(60),
            )
        }

        /** pass_seasons_now: this month's and next month's settings, and special passes (open, coming or just ended). */
        fun parsePassSeasons(json: String?, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<com.islandsurvival.app.domain.PassSeason> {
            val rows = runCatching { JSONArray(json.orEmpty().trim()) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val key = r.optString("key").ifBlank { return@mapNotNull null }
                val special = r.optString("kind") == "special"
                val tiers = r.optInt("tiers", com.islandsurvival.app.domain.MonthlyPass.TIERS).coerceIn(1, 200)
                fun gifts(k: String): List<com.islandsurvival.app.domain.PassGift>? {
                    val a = r.optJSONArray(k) ?: return null
                    return (0 until tiers).map { parsePassGift(a.optJSONObject(it)) }
                }
                val rules = r.optJSONArray("rules")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::parsePassRule) } }
                val base = if (special) null else runCatching { com.islandsurvival.app.domain.PassSeasons.monthly(java.time.YearMonth.parse(key), zone) }.getOrNull()
                if (!special && base == null) return@mapNotNull null
                fun ms(k: String) = runCatching { java.time.OffsetDateTime.parse(r.optString(k)).toInstant().toEpochMilli() }.getOrNull()
                val start = base?.startMs ?: ms("starts_at") ?: return@mapNotNull null
                val end = base?.endMs ?: ms("ends_at") ?: return@mapNotNull null
                val free = gifts("free")
                // A month with more or fewer tiers than the formula needs its own rewards.
                if (!special && free == null && tiers != com.islandsurvival.app.domain.MonthlyPass.TIERS) return@mapNotNull null
                if (special && free == null) return@mapNotNull null
                val zh = r.optString("title_zh").ifBlank { base?.titleZh ?: return@mapNotNull null }
                com.islandsurvival.app.domain.PassSeason(
                    key = key, special = special,
                    titleZh = zh, titleEn = r.optString("title_en").ifBlank { base?.titleEn ?: zh },
                    startMs = start, endMs = end, tiers = tiers,
                    pointsPerTier = r.optInt("points_per_tier", com.islandsurvival.app.domain.MonthlyPass.POINTS_PER_TIER).coerceIn(1, 100_000),
                    free = free, premium = gifts("premium"),
                    hasPremium = if (special) r.optBoolean("has_premium") else true,
                    rules = rules ?: if (special) emptyList() else com.islandsurvival.app.domain.PassSeasons.DEFAULT_RULES,
                    noteZh = r.optString("note").takeIf { it.isNotBlank() && it != "null" },
                )
            }
        }

        fun parseSurveys(json: String?): List<com.islandsurvival.app.domain.Survey> {
            val rows = runCatching { JSONArray(json.orEmpty().trim()) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null
                val qs = r.optJSONArray("questions") ?: return@mapNotNull null
                val questions = (0 until qs.length()).map { j ->
                    val q = qs.optJSONObject(j) ?: return@mapNotNull null
                    val opts = q.optJSONArray("options")
                    com.islandsurvival.app.domain.SurveyQuestion(
                        // A kind this version doesn't know: skip the whole survey (the answers must line up).
                        kind = com.islandsurvival.app.domain.SurveyKind.from(q.optString("kind")) ?: return@mapNotNull null,
                        text = q.optString("q"),
                        options = if (opts == null) emptyList() else (0 until opts.length()).map { opts.optString(it) },
                        required = q.optBoolean("required"),
                    )
                }
                if (questions.isEmpty()) return@mapNotNull null
                com.islandsurvival.app.domain.Survey(
                    id = id,
                    title = r.str("title") ?: return@mapNotNull null,
                    intro = r.str("intro").orEmpty(),
                    questions = questions,
                    reward = r.optJSONObject("reward")?.let { parseCodeReward("survey:$id", it) }?.takeIf { !it.isEmpty },
                    endsMs = millis(r.str("ends_at")) ?: return@mapNotNull null,
                )
            }
        }

        fun parseLiveEvents(json: String?): List<com.islandsurvival.app.domain.LiveEvent> {
            val rows = runCatching { JSONArray(json.orEmpty().trim()) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.LiveEvent(
                    id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null,
                    kind = com.islandsurvival.app.domain.LiveEventKind.of(r.optString("kind")) ?: return@mapNotNull null,
                    percent = r.optInt("percent").coerceIn(0, com.islandsurvival.app.domain.LiveOps.MAX_PERCENT),
                    title = r.str("title") ?: return@mapNotNull null,
                    startsMs = millis(r.str("starts_at")) ?: return@mapNotNull null,
                    endsMs = millis(r.str("ends_at")) ?: return@mapNotNull null,
                    // 1.0.0: the daily login gift (no coin multiplier or shop sale) and a note.
                    reward = r.optJSONObject("reward")?.let { parseCodeReward("live:${r.optLong("id")}", it).copy(coinMultiplier = 1.0, shopSaleHours = 0, memberDays = 0, passes = 0) }
                        ?.takeIf { !it.isEmpty },
                    note = r.str("note").orEmpty().take(100),
                )
            }
        }

        fun parseAdminMail(json: String): List<com.islandsurvival.app.domain.AdminMail> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null
                com.islandsurvival.app.domain.AdminMail(
                    id = id,
                    title = r.str("title") ?: return@mapNotNull null,
                    body = r.optString("body"),
                    reward = r.optJSONObject("reward")?.let { parseCodeReward("mail:$id", it) }?.takeIf { !it.isEmpty },
                    createdAt = r.optString("created_at"),
                    retracted = r.optBoolean("retracted"),
                )
            }
        }

        fun parseNameBadges(json: String): Map<String, com.islandsurvival.app.domain.NameBadge> {
            val a = runCatching { JSONArray(json.trim()) }.getOrNull() ?: return emptyMap()
            return (0 until a.length()).mapNotNull { i ->
                val r = a.optJSONObject(i) ?: return@mapNotNull null
                val name = r.optString("username").takeIf { it.isNotBlank() && it != "null" } ?: return@mapNotNull null
                name.lowercase() to com.islandsurvival.app.domain.NameBadge(r.optBoolean("glory"), r.optInt("medal").coerceIn(0, 5))
            }.toMap()
        }

        fun parseMemberTrial(json: String): com.islandsurvival.app.domain.MemberTrial? {
            val r = runCatching { JSONArray(json.trim()) }.getOrNull()?.optJSONObject(0) ?: return null
            val id = r.optLong("id").takeIf { it > 0 } ?: return null
            val days = r.optInt("days").takeIf { it in 1..30 } ?: return null
            return com.islandsurvival.app.domain.MemberTrial(id, days, r.optString("ends_at"), r.optBoolean("claimed"))
        }

        fun parseCodeReward(code: String, o: JSONObject): com.islandsurvival.app.domain.CodeReward {
            fun <T> pairs(key: String, of: (String) -> T?): List<Pair<T, Int>> {
                val m = o.optJSONObject(key) ?: return emptyList()
                return m.keys().asSequence().mapNotNull { k -> of(k)?.let { it to m.optInt(k) } }.filter { it.second > 0 }.toList()
            }
            return com.islandsurvival.app.domain.CodeReward(
                code = o.str("code") ?: code,
                coins = o.optInt("coins").coerceAtLeast(0),
                diamonds = o.optInt("diamonds").coerceAtLeast(0),
                flags = o.optInt("flags").coerceAtLeast(0),
                items = pairs("items") { runCatching { com.islandsurvival.app.domain.ShopItem.valueOf(it) }.getOrNull() },
                buildings = pairs("buildings") { runCatching { com.islandsurvival.app.domain.BuildingType.valueOf(it) }.getOrNull() },
                coinMultiplier = o.optDouble("coinMultiplier", 1.0).takeIf { !it.isNaN() }?.coerceIn(1.0, com.islandsurvival.app.domain.GiftCodeRules.MAX_MULTIPLIER) ?: 1.0,
                shopSaleHours = o.optInt("shopSaleHours").coerceIn(0, com.islandsurvival.app.domain.GiftCodeRules.MAX_SALE_HOURS),
                raids = pairs("raids") { com.islandsurvival.app.domain.RaidKind.of(it) }.map { (k, n) -> k to n.coerceAtMost(10) },
                memberDays = o.optInt("memberDays").coerceIn(0, com.islandsurvival.app.domain.GiftCodeRules.MAX_MEMBER_DAYS),
                passes = o.optInt("passes").coerceIn(0, com.islandsurvival.app.domain.GiftCodeRules.MAX_PASSES),
            )
        }

        fun parseFeedback(json: String): List<com.islandsurvival.app.domain.FeedbackItem> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.FeedbackItem(
                    id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null,
                    kind = com.islandsurvival.app.domain.FeedbackKind.of(r.optString("kind")) ?: return@mapNotNull null,
                    body = r.optString("body"),
                    username = r.str("username"),
                    name = r.str("name"),
                    appVersion = r.str("app_version") ?: "?",
                    android = r.optInt("android"),
                    device = r.str("device") ?: "?",
                    crash = r.str("crash"),
                    done = r.optBoolean("done"),
                    createdAt = r.optString("created_at"),
                )
            }
        }

        fun parseFeedbackMessages(json: String): List<com.islandsurvival.app.domain.FeedbackMessage> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.FeedbackMessage(
                    id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null,
                    kind = com.islandsurvival.app.domain.FeedbackMessageKind.of(r.optString("kind")) ?: return@mapNotNull null,
                    body = r.optString("body"),
                    coins = r.optInt("coins"),
                    diamonds = r.optInt("diamonds"),
                    createdAt = r.optString("created_at"),
                    retracted = r.optBoolean("retracted"),
                    feedbackKind = r.str("feedback_kind")?.let { com.islandsurvival.app.domain.FeedbackKind.of(it) },
                    feedbackBody = r.str("feedback_body"),
                )
            }
        }

        fun parseFeedbackReplies(json: String): List<com.islandsurvival.app.domain.FeedbackReply> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.FeedbackReply(
                    id = r.optLong("id").takeIf { it > 0 } ?: return@mapNotNull null,
                    feedbackId = r.optLong("feedback_id"),
                    kind = com.islandsurvival.app.domain.FeedbackMessageKind.of(r.optString("kind")) ?: return@mapNotNull null,
                    body = r.optString("body"),
                    coins = r.optInt("coins"),
                    diamonds = r.optInt("diamonds"),
                    createdAt = r.optString("created_at"),
                    retracted = r.str("retracted_at") != null,
                    claimed = r.str("claimed_at") != null,
                )
            }
        }

        fun parseCrashes(json: String): List<com.islandsurvival.app.domain.CrashGroup> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            fun strings(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { j -> if (a!!.isNull(j)) null else a.optString(j).ifBlank { null } }
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.CrashGroup(
                    signature = r.str("signature") ?: return@mapNotNull null,
                    reports = r.optInt("reports", 1),
                    installs = r.optInt("installs", 1),
                    versions = strings(r.optJSONArray("versions")),
                    devices = strings(r.optJSONArray("devices")),
                    lastAt = r.optString("last_at"),
                    sample = r.optString("sample"),
                )
            }
        }

        fun parseBlocked(json: String): List<com.islandsurvival.app.domain.BlockedPlayer> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val username = r.str("username") ?: return@mapNotNull null
                com.islandsurvival.app.domain.BlockedPlayer(username, r.str("name") ?: username)
            }
        }

        fun parseReports(json: String): List<com.islandsurvival.app.domain.ReportedPlayer> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val username = r.str("username") ?: return@mapNotNull null
                val reasons = r.optJSONArray("reasons")
                com.islandsurvival.app.domain.ReportedPlayer(
                    username = username,
                    name = r.str("name") ?: username,
                    islandName = r.str("island_name"),
                    reports = r.optInt("reports", 1),
                    reasons = (0 until (reasons?.length() ?: 0)).mapNotNull { j ->
                        com.islandsurvival.app.domain.ReportReason.of(reasons!!.optString(j))
                    },
                )
            }
        }

        fun parseLeaderboard(json: String): List<com.islandsurvival.app.domain.LeaderRow> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.LeaderRow(
                    place = r.optInt("place").takeIf { it > 0 } ?: return@mapNotNull null,
                    name = r.str("name") ?: tr("島主", "Islander"),
                    username = r.str("username"),
                    islandName = r.str("island_name"),
                    level = r.optInt("level", 1),
                    focusMinutes = r.optLong("focus_minutes"),
                    me = r.optBoolean("is_me"),
                    land = r.optInt("land"),
                    prosperity = r.optInt("prosperity"),
                    monthGain = r.optInt("month_gain"),
                )
            }.sortedWith(compareBy({ it.place }, { !it.me }))
        }

        fun focusShareJson(s: com.islandsurvival.app.domain.FocusShare): JSONObject = JSONObject()
            .put("days", JSONArray().apply { s.days.forEach { put(JSONObject().put("d", it.day.toString()).put("m", it.minutes).put("s", it.sessions)) } })
            .put("total", s.totalMinutes)
            .put("sessions", s.sessions)
            .put("streak", s.streak)
            .put("goal", s.goal)

        fun parseFocusShare(json: String): com.islandsurvival.app.domain.FocusShare? {
            val t = json.trim()
            if (t.isEmpty() || t == "null") return null
            val o = runCatching { JSONObject(t) }.getOrNull() ?: return null
            val a = o.optJSONArray("days") ?: JSONArray()
            val days = (0 until a.length()).mapNotNull { i ->
                val d = a.optJSONObject(i) ?: return@mapNotNull null
                val day = runCatching { java.time.LocalDate.parse(d.optString("d")) }.getOrNull() ?: return@mapNotNull null
                com.islandsurvival.app.domain.DayTotal(day, d.optInt("m").coerceAtLeast(0), d.optInt("s").coerceAtLeast(0))
            }.sortedBy { it.day }
            return com.islandsurvival.app.domain.FocusShare(
                days = days,
                totalMinutes = o.optInt("total"),
                sessions = o.optInt("sessions"),
                streak = o.optInt("streak"),
                goal = o.optInt("goal", com.islandsurvival.app.domain.DailyRules.DEFAULT_GOAL).takeIf { it > 0 } ?: com.islandsurvival.app.domain.DailyRules.DEFAULT_GOAL,
                updatedAt = o.str("updated_at"),
            )
        }

        fun parseContributions(json: String): List<com.islandsurvival.app.domain.Contribution> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val type = runCatching { com.islandsurvival.app.domain.BuildingType.valueOf(r.optString("building")) }.getOrNull()
                    ?: return@mapNotNull null
                com.islandsurvival.app.domain.Contribution(r.optLong("id"), r.str("builder_name") ?: tr("好友", "Friend"), type, r.optInt("x"), r.optInt("y"))
            }
        }

        fun parseBestFriends(json: String): List<com.islandsurvival.app.domain.BestFriendLink> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.str("user_id") ?: return@mapNotNull null
                com.islandsurvival.app.domain.BestFriendLink(id, r.optString("status", "pending"), r.optBoolean("incoming"))
            }
        }

        fun parseBonds(json: String): List<com.islandsurvival.app.domain.Bond> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.str("friend") ?: return@mapNotNull null
                val claimed = r.optJSONArray("claimed")?.let { a -> (0 until a.length()).map { a.optInt(it) }.toSet() } ?: emptySet()
                com.islandsurvival.app.domain.Bond(id, r.optInt("points"), r.optInt("today"), claimed)
            }
        }

        /** my_build_permissions rows: {other, mine, status}. */
        fun parseBuildPermissions(json: String): List<com.islandsurvival.app.domain.BuildPermission> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.str("other") ?: return@mapNotNull null
                com.islandsurvival.app.domain.BuildPermission(id, r.optBoolean("mine"), r.optString("status") == "accepted")
            }
        }

        /** verify-purchase's reply: {ok, orderId?, expiresAt? (ms)}; anything else is a no. */
        fun parseVerified(json: String): Verified {
            val o = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return Verified.NO
            if (!o.optBoolean("ok")) return Verified.NO
            val order = o.optString("orderId", "").takeIf { it.isNotBlank() && it != "null" }
            val until = o.optLong("expiresAt", 0L).takeIf { it > 0 }
            return Verified(true, order, until)
        }

        /** A 讀書室 out of the server's jsonb (null: "null", not in a room). */
        fun parseStudyRoom(json: String): com.islandsurvival.app.domain.StudyRoom? {
            val r = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return null
            val code = r.str("code") ?: return null
            val rows = r.optJSONArray("members") ?: JSONArray()
            val members = (0 until rows.length()).mapNotNull { i ->
                val m = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.RoomMember(
                    id = m.str("id") ?: return@mapNotNull null,
                    name = m.str("name") ?: tr("島民", "Islander"),
                    username = m.str("username"),
                    me = m.optBoolean("me"),
                    owner = m.optBoolean("owner"),
                    state = com.islandsurvival.app.domain.RoomState.of(m.str("state")),
                    startedMs = if (m.isNull("started")) null else m.optLong("started"),
                    untilMs = if (m.isNull("until")) null else m.optLong("until"),
                    todayMinutes = m.optInt("today"),
                    seenSec = m.optInt("seen"),
                )
            }
            return com.islandsurvival.app.domain.StudyRoom(
                code, r.str("name") ?: tr("讀書室", "Study room"), r.optBoolean("mine"), members,
                team = r.str("team"),
                max = r.optInt("max", com.islandsurvival.app.domain.StudyRooms.MAX_MEMBERS).takeIf { it > 0 } ?: com.islandsurvival.app.domain.StudyRooms.MAX_MEMBERS,
            )
        }

        /** A 團隊 out of the server's jsonb (null: "null", not in one). */
        fun parseTeam(json: String): com.islandsurvival.app.domain.Team? {
            val t = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return null
            val code = t.str("code") ?: return null
            val rows = t.optJSONArray("members") ?: JSONArray()
            val members = (0 until rows.length()).mapNotNull { i ->
                val m = rows.optJSONObject(i) ?: return@mapNotNull null
                com.islandsurvival.app.domain.TeamMember(
                    id = m.str("id") ?: return@mapNotNull null,
                    name = m.str("name") ?: tr("島民", "Islander"),
                    username = m.str("username"),
                    me = m.optBoolean("me"),
                    leader = m.optBoolean("leader"),
                    raidMinutes = m.optInt("raid"),
                    vice = m.optBoolean("vice"),
                    focus = m.optJSONObject("focus")?.let { f ->
                        val ss = f.optJSONArray("sessions") ?: JSONArray()
                        com.islandsurvival.app.domain.MemberFocus(
                            today = f.optInt("today"), week = f.optInt("week"),
                            month = if (f.isNull("month") || !f.has("month")) null else f.optInt("month"),
                            sessions = (0 until ss.length()).mapNotNull { j ->
                                ss.optJSONObject(j)?.let { x -> com.islandsurvival.app.domain.FocusMark(x.optLong("at"), x.optInt("minutes")) }
                            },
                        )
                    },
                )
            }
            fun teamRoom(r: JSONObject?) = r?.str("code")?.let { com.islandsurvival.app.domain.TeamRoom(it, r.str("name") ?: tr("讀書室", "Study room"), r.optInt("members"), r.optInt("focusing")) }
            val room = teamRoom(t.optJSONObject("room"))
            // 1.0.5: several rooms at once (an older server sends only "room").
            val rooms = t.optJSONArray("rooms")?.let { a -> (0 until a.length()).mapNotNull { teamRoom(a.optJSONObject(it)) } } ?: listOfNotNull(room)
            val raid = parseRaid(t.optJSONObject("raid"))
            val open = t.optJSONArray("unclaimed") ?: JSONArray()
            val unclaimed = (0 until open.length()).mapNotNull { parseRaidClaim(open.optJSONObject(it)) }
            return com.islandsurvival.app.domain.Team(
                code, t.str("name") ?: tr("團隊", "Team"), t.optBoolean("mine"), members, room, raid, unclaimed, t.optInt("tickets"),
                rooms = rooms,
                roomLimit = t.optInt("room_limit", com.islandsurvival.app.domain.Teams.ROOM_LIMIT).takeIf { it > 0 } ?: com.islandsurvival.app.domain.Teams.ROOM_LIMIT,
                notice = t.str("notice").orEmpty(),
                emblem = t.optInt("emblem").coerceIn(0, com.islandsurvival.app.domain.Teams.EMBLEMS.lastIndex),
                max = t.optInt("max", com.islandsurvival.app.domain.Teams.MAX_MEMBERS).takeIf { it > 0 } ?: com.islandsurvival.app.domain.Teams.MAX_MEMBERS,
                showFocus = t.optBoolean("show_focus", true),
                open = t.optBoolean("open", true),
                raidRule = com.islandsurvival.app.domain.RaidRule.of(t.str("raid_rule")),
                suspended = t.optJSONObject("suspended")?.let { com.islandsurvival.app.domain.TeamSuspension(it.optLong("at"), it.str("reason").orEmpty()) },
                card = t.optJSONObject("card")?.let {
                    com.islandsurvival.app.domain.TeamCardState(
                        it.optLong("until"), it.str("by") ?: tr("島民", "Islander"),
                        auto = it.optBoolean("auto", false),
                        renewsMs = it.optLong("renews", 0L).takeIf { ms -> ms > 0 },
                        payer = it.optBoolean("payer", false),
                    )
                },
                passMonth = t.str("pass_month"),
                teams = (t.optJSONArray("teams") ?: JSONArray()).let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        val x = arr.optJSONObject(i) ?: return@mapNotNull null
                        com.islandsurvival.app.domain.TeamBrief(
                            code = x.str("code") ?: return@mapNotNull null,
                            name = x.str("name") ?: tr("團隊", "Team"),
                            current = x.optBoolean("current"),
                            members = x.optInt("members"),
                            card = x.optBoolean("card"),
                            emblem = x.optInt("emblem").coerceIn(0, com.islandsurvival.app.domain.Teams.EMBLEMS.lastIndex),
                            raid = parseRaid(x.optJSONObject("raid")),
                            unclaimed = x.optBoolean("unclaimed"),
                        )
                    }
                },
                limit = t.optInt("limit", com.islandsurvival.app.domain.Teams.TEAM_LIMIT).takeIf { it > 0 } ?: com.islandsurvival.app.domain.Teams.TEAM_LIMIT,
            )
        }

        /** A raid out of the server's raid_json (null: none). */
        fun parseRaid(o: JSONObject?): com.islandsurvival.app.domain.Raid? = o?.let { r ->
                val kind = com.islandsurvival.app.domain.RaidKind.of(r.str("kind")) ?: return@let null
                val ev = r.optJSONArray("events") ?: JSONArray()
                val events = (0 until ev.length()).mapNotNull { i ->
                    val e = ev.optJSONObject(i) ?: return@mapNotNull null
                    com.islandsurvival.app.domain.RaidEvent(e.optLong("id"), e.str("kind") == "ult", e.optLong("at"))
                }
                val started = if (r.isNull("started")) null else r.optLong("started")
                com.islandsurvival.app.domain.Raid(
                    id = r.optLong("id"), kind = kind, hp = r.optInt("hp"), done = r.optInt("done"),
                    startedMs = started, endsMs = if (r.isNull("ends")) null else r.optLong("ends"), won = r.optBoolean("won"),
                    over = started != null && r.optBoolean("over"), mine = r.optInt("mine"), by = r.str("by") ?: tr("島民", "Islander"),
                    byMe = r.optBoolean("by_me"),
                    state = if (r.has("state")) com.islandsurvival.app.domain.RaidState.of(r.str("state"))
                        else if (started == null) com.islandsurvival.app.domain.RaidState.READY
                        else if (r.optBoolean("won")) com.islandsurvival.app.domain.RaidState.WON
                        else if (r.optBoolean("over")) com.islandsurvival.app.domain.RaidState.LOST else com.islandsurvival.app.domain.RaidState.RUNNING,
                    rage = r.optInt("rage"), rageMax = r.optInt("rage_max"), events = events,
                    paid = com.islandsurvival.app.domain.RaidPay.of(r.str("paid")) ?: kind.pay,
                    // 1.0.11 (raid_join.sql); an older server has no joining: everyone is in.
                    joined = !r.has("joined") || r.optBoolean("joined"),
                    declined = r.optBoolean("declined"),
                    joinedCount = r.optInt("joined_n"),
                )
            }

        fun parseRaidClaim(o: JSONObject?): com.islandsurvival.app.domain.RaidClaim? {
            if (o == null) return null
            val kind = com.islandsurvival.app.domain.RaidKind.of(o.str("kind")) ?: return null
            val won = o.optBoolean("won")
            return com.islandsurvival.app.domain.RaidClaim(
                o.optLong("id"), kind, won, o.optInt("minutes"), o.optBoolean("bonus"),
                teamWon = o.optBoolean("team_won", won), need = o.optInt("need"),
            )
        }

        fun parseCofocus(json: String): List<com.islandsurvival.app.domain.CoFocus> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val id = r.str("friend") ?: return@mapNotNull null
                val day = r.str("day")?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
                val minutes = r.optInt("minutes")
                if (minutes <= 0) return@mapNotNull null
                com.islandsurvival.app.domain.CoFocus(id, day, minutes, r.optBoolean("claimed"))
            }
        }

        fun parseMessages(json: String): List<com.islandsurvival.app.domain.BoardMessage> {
            val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until rows.length()).mapNotNull { i ->
                val r = rows.optJSONObject(i) ?: return@mapNotNull null
                val at = r.str("created_at")?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() } ?: 0L
                com.islandsurvival.app.domain.BoardMessage(
                    id = r.optLong("id"),
                    author = r.str("author_name") ?: tr("島主", "Islander"),
                    authorUsername = r.str("author_username"),
                    body = r.optString("body"),
                    atMs = at,
                    mine = r.optBoolean("mine"),
                )
            }
        }

        /** Supabase's error code or message out of an error body (Auth and PostgREST shapes). */
        fun errorCode(body: String, status: Int): String {
            val j = runCatching { JSONObject(body) }.getOrNull() ?: return "http_$status"
            return listOf("error_code", "code", "error", "message", "msg", "error_description")
                .map { j.optString(it) }
                .firstOrNull { it.isNotBlank() && !it.all(Char::isDigit) && !it.startsWith("P0") }
                ?: j.optString("message").ifBlank { "http_$status" }
        }
    }
}
