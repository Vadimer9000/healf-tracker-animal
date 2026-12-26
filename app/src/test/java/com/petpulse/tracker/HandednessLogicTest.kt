package com.petpulse.tracker

import com.petpulse.tracker.core.ui.components.HandednessLogic
import com.petpulse.tracker.core.ui.components.SwipeOutcome
import com.petpulse.tracker.core.ui.components.SwipeQuickAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandednessLogicTest {

    @Test
    fun standardSwipeResolvesRightAsCompleteAndLeftAsActions() {
        assertEquals(SwipeOutcome.COMPLETE, HandednessLogic.resolveSwipeOutcome(72f))
        assertEquals(SwipeOutcome.REVEAL_ACTIONS, HandednessLogic.resolveSwipeOutcome(-72f))
        assertEquals(SwipeOutcome.NONE, HandednessLogic.resolveSwipeOutcome(40f))
        assertTrue(HandednessLogic.revealedActionsOffsetDp() < 0f)
        assertEquals(
            listOf(SwipeQuickAction.SKIP, SwipeQuickAction.SNOOZE_1H),
            HandednessLogic.orderedQuickActions()
        )
    }
}
