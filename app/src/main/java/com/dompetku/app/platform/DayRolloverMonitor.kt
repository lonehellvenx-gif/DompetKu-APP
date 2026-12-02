package com.dompetku.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DayRolloverMonitor(
    private val appContext: Context,
    private val scope: CoroutineScope
) : DefaultLifecycleObserver {

    private val _currentDate = MutableStateFlow(LocalDate.now(ZoneId.systemDefault()))
    val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    private val _zoneId = MutableStateFlow(ZoneId.systemDefault())
    val zoneId: StateFlow<ZoneId> = _zoneId.asStateFlow()

    private var receiverRegistered = false
    private var midnightJob: Job? = null

    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_DATE_CHANGED ||
                action == Intent.ACTION_TIME_CHANGED ||
                action == Intent.ACTION_TIMEZONE_CHANGED
            ) {
                refreshNow()
                restartMidnightTicker()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        registerReceiverSafe()
        refreshNow()
        restartMidnightTicker()
    }

    override fun onResume(owner: LifecycleOwner) {
        refreshNow()
    }

    override fun onStop(owner: LifecycleOwner) {
        midnightJob?.cancel()
        midnightJob = null
        unregisterReceiverSafe()
    }

    fun refreshNow(): LocalDate {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        if (_zoneId.value != zone) _zoneId.value = zone
        if (_currentDate.value != today) _currentDate.value = today
        return today
    }

    private fun registerReceiverSafe() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext,
            timeChangeReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun unregisterReceiverSafe() {
        if (!receiverRegistered) return
        try {
            appContext.unregisterReceiver(timeChangeReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            receiverRegistered = false
        }
    }

    private fun restartMidnightTicker() {
        midnightJob?.cancel()
        midnightJob = scope.launch {
            while (isActive) {
                val zone = ZoneId.systemDefault()
                val now = ZonedDateTime.now(zone)
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
                val waitMs = (nextMidnight.toInstant().toEpochMilli() - Instant.now().toEpochMilli())
                    .coerceAtLeast(1_000L) + 500L
                delay(waitMs)
                refreshNow()
            }
        }
    }
}
