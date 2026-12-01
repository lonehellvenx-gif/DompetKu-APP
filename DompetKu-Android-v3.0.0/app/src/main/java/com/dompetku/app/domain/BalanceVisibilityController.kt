package com.dompetku.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory-only balance visibility controller (Work Item [1]).
 * - Defaults to HIDDEN (false) on every cold start and process recreation.
 * - Never persisted to disk/SharedPreferences/localStorage.
 * - Automatically re-hides when returning from background after [rehideTimeoutMs] (default 0ms = always hide on resume).
 */
class BalanceVisibilityController(
    private val rehideTimeoutMs: Long = 0L
) {
    private val _isVisible = MutableStateFlow(false)
    val isVisible: StateFlow<Boolean> = _isVisible.asStateFlow()

    private var lastBackgroundedAtMs: Long? = null

    fun toggle(): Boolean {
        val next = !_isVisible.value
        _isVisible.value = next
        return next
    }

    fun hide() {
        _isVisible.value = false
    }

    fun onBackgrounded(nowEpochMs: Long) {
        lastBackgroundedAtMs = nowEpochMs
    }

    fun onForegrounded(nowEpochMs: Long, wasAppLocked: Boolean = false) {
        val bgAt = lastBackgroundedAtMs
        lastBackgroundedAtMs = null
        if (wasAppLocked) {
            _isVisible.value = false
            return
        }
        if (bgAt != null) {
            val elapsed = (nowEpochMs - bgAt).coerceAtLeast(0L)
            if (elapsed >= rehideTimeoutMs) {
                _isVisible.value = false
            }
        }
    }

    fun formatDisplay(balanceAmount: Long): String {
        return CurrencyFormatter.formatBalance(balanceAmount, isVisible = _isVisible.value)
    }
}
