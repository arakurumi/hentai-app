package com.kurumi.hentai.ui.lock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppLockGuard {

    @Volatile
    var enabled: Boolean = false

    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var visibleActivities = 0

    @Synchronized
    fun activityStarted() {
        visibleActivities++
    }

    fun activityStopped() {
        val appWentToBackground = synchronized(this) {
            visibleActivities = (visibleActivities - 1).coerceAtLeast(0)
            visibleActivities == 0
        }
        if (appWentToBackground && enabled) lock()
    }

    fun lock() {
        _locked.value = true
    }

    fun unlock() {
        _locked.value = false
    }
}
