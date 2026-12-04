package com.ultrafast.app.core

object TimingConfig {
    const val MAX_CARD_READ_MS = 5L
    const val BOOST_MIN_ACCEPT_MS = 0L
    const val BOOST_MAX_ACCEPT_MS = 15L
    const val NORMAL_MIN_ACCEPT_MS = 50L
    const val NORMAL_MAX_ACCEPT_MS = 200L
}

object MonitorGuard {
    fun canDispatchAction(state: UltraFastState, isScreenOn: Boolean): Boolean {
        if (!state.masterSwitchOn) return false
        if (state.monitorModeOn) return false
        if (state.tripActive) return false
        if (state.activeErrorCode != null) return false
        if (!isScreenOn && !state.screenOffAcceptOn) return false
        return true
    }

    fun computeTargetAcceptDelayMs(boostModeOn: Boolean): Long {
        return if (boostModeOn) {
            (TimingConfig.BOOST_MIN_ACCEPT_MS..TimingConfig.BOOST_MAX_ACCEPT_MS).random()
        } else {
            (TimingConfig.NORMAL_MIN_ACCEPT_MS..TimingConfig.NORMAL_MAX_ACCEPT_MS).random()
        }
    }

    fun isWithinReadBudget(elapsedMs: Long): Boolean {
        return elapsedMs in 0..TimingConfig.MAX_CARD_READ_MS
    }
}
