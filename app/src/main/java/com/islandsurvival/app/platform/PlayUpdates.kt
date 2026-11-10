package com.islandsurvival.app.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.islandsurvival.app.domain.UpdatePolicy
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Where the app was installed from. Google Play's in-app updates only work for Play installs. */
object InstallSource {
    const val PLAY_STORE = "com.android.vending"

    fun installer(context: Context): String? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    fun fromPlay(context: Context): Boolean = installer(context) == PLAY_STORE

    /** This app's page in the Play Store (the store app, else the web page). */
    fun openStorePage(context: Context) {
        val pkg = context.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/** What Google Play says about an update for this app. */
data class PlayUpdate(
    val available: Boolean,
    val versionCode: Int,
    /** In-app update priority of the release, 0–5 (set with the Play Developer API). */
    val priority: Int,
    val immediateAllowed: Boolean,
    val flexibleAllowed: Boolean,
    /** A flexible update finished downloading and waits for a restart. */
    val downloaded: Boolean,
    /** An immediate update was started and not finished (resume it). */
    val immediateInProgress: Boolean,
    internal val raw: AppUpdateInfo,
)

/** Google Play in-app updates ([AppUpdateManager]); the manager is swappable for tests. */
class PlayUpdates(private val manager: AppUpdateManager) {
    constructor(context: Context) : this(AppUpdateManagerFactory.create(context.applicationContext))

    suspend fun check(): PlayUpdate? = suspendCancellableCoroutine { cont ->
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                cont.resume(
                    PlayUpdate(
                        available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE,
                        versionCode = info.availableVersionCode(),
                        priority = info.updatePriority(),
                        immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                        flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                        downloaded = info.installStatus() == InstallStatus.DOWNLOADED,
                        immediateInProgress = info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
                        raw = info,
                    ),
                )
            }
            .addOnFailureListener { cont.resume(null) }
    }

    /** Opens Google Play's update flow ([immediate]: full screen, else a background download). */
    fun start(update: PlayUpdate, immediate: Boolean, launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean =
        runCatching {
            manager.startUpdateFlowForResult(
                update.raw,
                launcher,
                AppUpdateOptions.newBuilder(if (immediate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE).build(),
            )
        }.getOrDefault(false)

    /** Calls [onDownloaded] when a flexible update has been downloaded. Returns the listener to unregister. */
    fun onDownloaded(onDownloaded: () -> Unit): InstallStateUpdatedListener {
        val listener = InstallStateUpdatedListener { state -> if (state.installStatus() == InstallStatus.DOWNLOADED) onDownloaded() }
        manager.registerListener(listener)
        return listener
    }

    fun unregister(listener: InstallStateUpdatedListener) = manager.unregisterListener(listener)

    /** Installs a downloaded flexible update (the app restarts). */
    fun complete() {
        manager.completeUpdate()
    }
}

/** The last forced-update policy read from the server, kept for when the phone is offline. */
class UpdatePolicyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("update_policy", Context.MODE_PRIVATE)

    var policy: UpdatePolicy
        get() = UpdatePolicy(prefs.getInt("min", 0), prefs.getString("message", null))
        set(v) = prefs.edit().putInt("min", v.minVersionCode).putString("message", v.message).apply()

    /** The optional version last offered, and when (so it isn't offered on every return to the app). */
    var lastOffered: Int
        get() = prefs.getInt("offered", 0)
        set(v) = prefs.edit().putInt("offered", v).apply()
    var lastOfferedMs: Long
        get() = prefs.getLong("offered_at", 0)
        set(v) = prefs.edit().putLong("offered_at", v).apply()
}
