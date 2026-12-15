package com.islandsurvival.app.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import com.islandsurvival.app.platform.CloudClient
import com.islandsurvival.app.platform.Verified
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.0.0: the server's answer about a purchase (org.json needs Robolectric). */
@RunWith(RobolectricTestRunner::class)
class VerifiedReplyTest {
    @Test
    fun readsTheSubscriptionsOrderAndEnd() {
        assertEquals(Verified(true, "GPA.12..0", 1_800_000_000_000L), CloudClient.parseVerified("""{"ok":true,"orderId":"GPA.12..0","expiresAt":1800000000000}"""))
        assertEquals(Verified(true), CloudClient.parseVerified("""{"ok":true}"""))
        assertFalse(CloudClient.parseVerified("""{"ok":false,"orderId":"x"}""").ok)
        assertFalse(CloudClient.parseVerified("oops").ok)
    }
}

/** 1.0.0: 島主月卡 is a monthly subscription: its terms up front, and 管理訂閱 once subscribed. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MembershipSubscriptionFlowTest : FlowTestBase("member_") {

    @Test
    fun subscribingShowsTheTermsThenManage() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.openShop(ShopSection.MEMBERSHIP) }
        waitTag("shop-membership")
        // 1.0.1: no first-month offer, the monthly price from the start.
        waitText("每月 NT\$250 自動續訂")
        waitText("隨時可以在 Google Play 取消")
        shot("offer")
        rule.onNodeWithTag("buy-membership").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("confirm-purchase")
        waitText("每月 NT\$250 自動續訂")
        rule.onNodeWithTag("confirm-purchase").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("checkout-success")
        rule.onNodeWithTag("checkout-done").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("manage-membership")
        waitText("下次續訂")
        waitText("每月 NT\$250 自動續訂")
        assertTrue(rule.onAllNodesWithTag("buy-membership").fetchSemanticsNodes().isEmpty())
        assertTrue(vm.memberAutoRenew)
        shot("member")
    }
}
