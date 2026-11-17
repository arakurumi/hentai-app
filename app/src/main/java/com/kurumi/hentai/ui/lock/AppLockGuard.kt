package com.kurumi.hentai.ui.lock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide lock state.
 *
 * Starts locked so a cold start never flashes content before the gate. [enabled] mirrors the
 * saved preference; MainActivity flips it when settings change and locks on background.
 */
object AppLockGuard {

    @Volatile
    var enabled: Boolean = false

    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /** Activities currently between onStart and onStop (MainActivity, PlayerActivity). */
    private var visibleActivities = 0

    /** Called from every activity's onStart. */
    @Synchronized
    fun activityStarted() {
        visibleActivities++
    }

    /**
     * Called from onStop. Locks only when the last activity leaves, so moving between the
     * app's own screens (for example into the player) never re-asks for the code.
     */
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
