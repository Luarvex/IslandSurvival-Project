package com.islandsurvival.app.platform

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * 1.0.0: Google Play's in-app review card ([com.islandsurvival.app.domain.ReviewRules] decides when).
 * It only works for an app installed from Play; anything going wrong is ignored (the player
 * never sees an error for this).
 */
object ReviewPrompt {
    fun launch(activity: Activity) {
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { request ->
                if (request.isSuccessful && !activity.isFinishing) {
                    runCatching { manager.launchReviewFlow(activity, request.result) }
                }
            }
        }
    }
}
