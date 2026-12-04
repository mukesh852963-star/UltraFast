package com.ultrafast.app.core

import android.os.SystemClock

data class RawCardSnapshot(
    val sourcePackage: String,
    val rawTexts: List<String>,
    val pickupArea: String,
    val dropArea: String,
    val pickupKm: Double,
    val tripKm: Double
)

data class CardReadResult(
    val targetApp: TargetApp?,
    val snapshot: RawCardSnapshot?,
    val readDurationMs: Long,
    val withinBudget: Boolean
)

object FastCardReader {
    private val packageToApp = mapOf(
        "com.olacabs.customer" to TargetApp.OLA,
        "com.ubercab.driver" to TargetApp.UBER,
        "com.ubercab" to TargetApp.UBER,
        "com.rapido.rider" to TargetApp.RAPIDO,
        "com.rapido.captain" to TargetApp.RAPIDO
    )

    fun resolveTargetApp(packageName: String, selectedApps: Set<TargetApp>): TargetApp? {
        val mapped = packageToApp[packageName] ?: return null
        return if (mapped in selectedApps) mapped else null
    }

    fun readSnapshotFast(
        packageName: String,
        selectedApps: Set<TargetApp>,
        texts: List<String>,
        pickupArea: String,
        dropArea: String,
        pickupKm: Double,
        tripKm: Double
    ): CardReadResult {
        val startNs = SystemClock.elapsedRealtimeNanos()
        val app = resolveTargetApp(packageName, selectedApps)
        if (app == null) {
            val elapsedMs = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L).coerceAtLeast(0L)
            return CardReadResult(
                targetApp = null,
                snapshot = null,
                readDurationMs = elapsedMs,
                withinBudget = MonitorGuard.isWithinReadBudget(elapsedMs)
            )
        }
        val snapshot = RawCardSnapshot(
            sourcePackage = packageName,
            rawTexts = texts,
            pickupArea = pickupArea.trim(),
            dropArea = dropArea.trim(),
            pickupKm = pickupKm,
            tripKm = tripKm
        )
        val elapsedMs = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L).coerceAtLeast(0L)
        return CardReadResult(
            targetApp = app,
            snapshot = snapshot,
            readDurationMs = elapsedMs,
            withinBudget = MonitorGuard.isWithinReadBudget(elapsedMs)
        )
    }
}
