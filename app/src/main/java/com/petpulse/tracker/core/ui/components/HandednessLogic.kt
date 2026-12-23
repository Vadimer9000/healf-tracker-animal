package com.petpulse.tracker.core.ui.components

import com.petpulse.tracker.core.preferences.HandednessMode

enum class SwipeOutcome {
    NONE,
    COMPLETE,
    REVEAL_ACTIONS
}

enum class SwipeQuickAction(val labelRu: String) {
    SNOOZE_1H("+1 ч"),
    SKIP("Пропустить")
}

object HandednessLogic {

    const val DEFAULT_THRESHOLD_DP: Float = 72f

    /**
     * +1 means dragging right completes the task (standard right-handed ergonomics).
     * -1 means dragging left completes the task (mirrored left-handed ergonomics).
     */
    fun completeDirectionSign(mode: HandednessMode): Int = when (mode) {
        HandednessMode.STANDARD -> 1
        HandednessMode.LEFT_HANDED -> -1
    }

    /**
     * Resolves swipe displacement into a semantic action taking handedness mirroring into account.
     */
    fun resolveSwipeOutcome(
        offsetDp: Float,
        mode: HandednessMode,
        thresholdDp: Float = DEFAULT_THRESHOLD_DP
    ): SwipeOutcome {
        val sign = completeDirectionSign(mode)
        val directed = offsetDp * sign
        return when {
            directed >= thresholdDp -> SwipeOutcome.COMPLETE
            directed <= -thresholdDp -> SwipeOutcome.REVEAL_ACTIONS
            else -> SwipeOutcome.NONE
        }
    }

    /**
     * Resting horizontal offset for the revealed quick-action panel.
     * In STANDARD mode actions sit on the right (card shifts left, negative offset).
     * In LEFT_HANDED mode actions sit on the left (card shifts right, positive offset).
     */
    fun revealedActionsOffsetDp(mode: HandednessMode, panelWidthDp: Float = 168f): Float {
        return -completeDirectionSign(mode) * panelWidthDp
    }

    /**
     * Returns quick action buttons ordered so the most frequent action ("+1 ч")
     * stays nearest to the user's primary thumb edge.
     */
    fun orderedQuickActions(mode: HandednessMode): List<SwipeQuickAction> = when (mode) {
        HandednessMode.STANDARD -> listOf(SwipeQuickAction.SKIP, SwipeQuickAction.SNOOZE_1H)
        HandednessMode.LEFT_HANDED -> listOf(SwipeQuickAction.SNOOZE_1H, SwipeQuickAction.SKIP)
    }

    /**
     * Human-readable hint describing which side completes the task for the selected mode.
     */
    fun swipeHint(mode: HandednessMode): String = when (mode) {
        HandednessMode.STANDARD -> "Свайп → выполнено · ← действия"
        HandednessMode.LEFT_HANDED -> "Свайп ← выполнено · → действия"
    }
}
