package com.petpulse.tracker.core.ui.components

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

    fun resolveSwipeOutcome(
        offsetDp: Float,
        thresholdDp: Float = DEFAULT_THRESHOLD_DP
    ): SwipeOutcome = when {
        offsetDp >= thresholdDp -> SwipeOutcome.COMPLETE
        offsetDp <= -thresholdDp -> SwipeOutcome.REVEAL_ACTIONS
        else -> SwipeOutcome.NONE
    }

    fun revealedActionsOffsetDp(panelWidthDp: Float = 168f): Float = -panelWidthDp

    fun orderedQuickActions(): List<SwipeQuickAction> =
        listOf(SwipeQuickAction.SKIP, SwipeQuickAction.SNOOZE_1H)

    fun swipeHint(): String = "Свайп → выполнено · ← действия"
}
