package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionStepsTest {
    private fun phase(price: Int, months: Int = 1, endless: Boolean = false) = SubscriptionSteps.Phase(price, months, endless)

    @Test
    fun anIntroOfferListsEachMonthUpToTheRegularPrice() {
        // 島主月卡: 75% the first month, 80% the second, then NT$250.
        val steps = SubscriptionSteps.months(listOf(phase(188), phase(200), phase(250, endless = true)))
        assertEquals(listOf(188, 200, 250), steps)
        assertEquals("第 1 個月 NT$188、第 2 個月 NT$200，之後每月 NT$250", SubscriptionSteps.text(steps))
        // 群島月卡: NT$300, NT$320, then NT$400.
        assertEquals(
            "第 1 個月 NT$300、第 2 個月 NT$320，之後每月 NT$400",
            SubscriptionSteps.text(SubscriptionSteps.months(listOf(phase(300), phase(320), phase(400, endless = true)))),
        )
    }

    @Test
    fun aDiscountForSeveralMonthsIsOneRange() {
        val steps = SubscriptionSteps.months(listOf(phase(200, months = 3), phase(250, endless = true)))
        assertEquals(listOf(200, 200, 200, 250), steps)
        assertEquals("第 1～3 個月 NT$200，之後每月 NT$250", SubscriptionSteps.text(steps))
    }

    @Test
    fun noOfferNoText() {
        assertNull(SubscriptionSteps.text(SubscriptionSteps.months(listOf(phase(250, endless = true)))))
        assertNull(SubscriptionSteps.text(emptyList()))
        assertNull(SubscriptionSteps.text(listOf(250, 250)))
    }
}
