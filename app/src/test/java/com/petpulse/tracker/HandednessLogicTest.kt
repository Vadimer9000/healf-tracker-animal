package com.petpulse.tracker

import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.ui.components.HandednessLogic
import com.petpulse.tracker.core.ui.components.SwipeOutcome
import com.petpulse.tracker.core.ui.components.SwipeQuickAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandednessLogicTest {

    @Test
    fun `standard mode completes on right swipe and reveals actions on left swipe`() {
        assertEquals(
            SwipeOutcome.COMPLETE,
            HandednessLogic.resolveSwipeOutcome(72f, HandednessMode.STANDARD)
        )
        assertEquals(
            SwipeOutcome.REVEAL_ACTIONS,
            HandednessLogic.resolveSwipeOutcome(-72f, HandednessMode.STANDARD)
        )
        assertEquals(
            SwipeOutcome.NONE,
            HandednessLogic.resolveSwipeOutcome(40f, HandednessMode.STANDARD)
        )
        assertTrue(HandednessLogic.revealedActionsOffsetDp(HandednessMode.STANDARD) < 0f)
    }

    @Test
    fun `left handed mode mirrors swipe directions and resting panel offset`() {
        assertEquals(
            SwipeOutcome.COMPLETE,
            HandednessLogic.resolveSwipeOutcome(-72f, HandednessMode.LEFT_HANDED)
        )
        assertEquals(
            SwipeOutcome.REVEAL_ACTIONS,
            HandednessLogic.resolveSwipeOutcome(72f, HandednessMode.LEFT_HANDED)
        )
        assertEquals(
            SwipeOutcome.NONE,
            HandednessLogic.resolveSwipeOutcome(-71.5f, HandednessMode.LEFT_HANDED)
        )
        assertTrue(HandednessLogic.revealedActionsOffsetDp(HandednessMode.LEFT_HANDED) > 0f)
    }

    @Test
    fun `quick action order keeps snooze nearest to dominant thumb edge`() {
        assertEquals(
            listOf(SwipeQuickAction.SKIP, SwipeQuickAction.SNOOZE_1H),
            HandednessLogic.orderedQuickActions(HandednessMode.STANDARD)
        )
        assertEquals(
            listOf(SwipeQuickAction.SNOOZE_1H, SwipeQuickAction.SKIP),
            HandednessLogic.orderedQuickActions(HandednessMode.LEFT_HANDED)
        )
    }
}
