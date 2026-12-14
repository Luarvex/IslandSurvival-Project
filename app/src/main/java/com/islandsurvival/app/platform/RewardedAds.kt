package com.islandsurvival.app.platform

import android.app.Activity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.islandsurvival.app.BuildConfig

/**
 * Google AdMob rewarded ads for the 廣告禮包 (1.0.0). Used only when the build has an ad unit
 * (gradle.properties admobRewardedId; the release build). Debug builds leave it blank and show a
 * dialog in its place, so tests and test builds never load a real ad.
 */
object RewardedAds {
    val real: Boolean get() = BuildConfig.ADMOB_REWARDED_ID.isNotBlank()

    @Volatile private var started = false

    /**
     * Loads and shows one rewarded ad. [onReward] runs (on the main thread) only when the ad was
     * watched to the end; [onDone] runs once it closes, with an error text when it couldn't play.
     */
    fun show(activity: Activity, onReward: () -> Unit, onDone: (String?) -> Unit) {
        // Google's consent message first (EEA/UK and wherever AdMob → 隱私權與訊息 asks for one;
        // elsewhere it shows nothing). A failed check still plays the ad: AdMob then serves only
        // what it may without consent.
        val consent = runCatching { UserMessagingPlatform.getConsentInformation(activity) }.getOrNull()
            ?: return load(activity, onReward, onDone)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    if (consent.canRequestAds()) load(activity, onReward, onDone)
                    else onDone("no consent")
                }
            },
            { _ -> load(activity, onReward, onDone) },
        )
    }

    /** Whether this player's region needs a way to change the ad consent (設定 → 廣告隱私設定). */
    fun privacyOptionsRequired(activity: Activity): Boolean = real && runCatching {
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }.getOrDefault(false)

    /** Shows Google's form to change the ad consent. */
    fun showPrivacyOptions(activity: Activity, onDone: (String?) -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { e -> onDone(e?.message) }
    }

    private fun load(activity: Activity, onReward: () -> Unit, onDone: (String?) -> Unit) {
        if (!started) {
            MobileAds.initialize(activity.applicationContext)
            started = true
        }
        RewardedAd.load(
            activity,
            BuildConfig.ADMOB_REWARDED_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    var earned = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            if (earned) onReward()
                            onDone(null)
                        }

                        override fun onAdFailedToShowFullScreenContent(e: AdError) = onDone(e.message)
                    }
                    ad.show(activity) { earned = true }
                }

                override fun onAdFailedToLoad(e: LoadAdError) = onDone(e.message)
            },
        )
    }
}
