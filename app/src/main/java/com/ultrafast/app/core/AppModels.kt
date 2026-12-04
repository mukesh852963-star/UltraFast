package com.ultrafast.app.core

enum class TargetApp(val label: String) {
    OLA("Ola"),
    UBER("Uber"),
    RAPIDO("Rapido")
}

enum class FloatingState {
    FIX,
    TRIP,
    MONITOR,
    GO_TO,
    LIVE,
    BOOST
}

data class AreaRuleItem(
    val id: String,
    val name: String,
    val enabled: Boolean = true
)

data class RideLogEntry(
    val id: Long,
    val timestampMs: Long,
    val app: TargetApp,
    val pickupArea: String,
    val dropArea: String,
    val pickupKm: Double,
    val tripKm: Double,
    val acceptedDecision: Boolean,
    val reason: String,
    val monitorOnly: Boolean,
    val readDurationMs: Long,
    val acceptDelayMs: Long?
)

data class UltraFastState(
    val masterSwitchOn: Boolean = false,
    val monitorModeOn: Boolean = false,
    val boostModeOn: Boolean = false,
    val tripActive: Boolean = false,
    val floatingButtonOn: Boolean = true,
    val screenOffAcceptOn: Boolean = false,
    val goToModeOn: Boolean = false,
    val minTripKm: Double = 0.0,
    val maxTripKm: Double = 100.0,
    val maxPickupKm: Double = 5.0,
    val selectedApps: Set<TargetApp> = setOf(TargetApp.OLA, TargetApp.UBER, TargetApp.RAPIDO),
    val goToAreas: List<AreaRuleItem> = emptyList(),
    val noPickupAreas: List<AreaRuleItem> = emptyList(),
    val noDropAreas: List<AreaRuleItem> = emptyList(),
    val acceptedCount: Int = 0,
    val rejectedCount: Int = 0,
    val activeErrorCode: String? = null
)
