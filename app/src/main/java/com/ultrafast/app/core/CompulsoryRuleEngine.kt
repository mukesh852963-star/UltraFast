package com.ultrafast.app.core

data class RuleEvaluationResult(
    val accepted: Boolean,
    val reason: String
)

object CompulsoryRuleEngine {
    fun evaluateAllRules(state: UltraFastState, card: RawCardSnapshot): RuleEvaluationResult {
        if (card.tripKm < state.minTripKm) {
            return RuleEvaluationResult(
                accepted = false,
                reason = "Trip KM (${card.tripKm}) < Min (${state.minTripKm})"
            )
        }
        if (card.tripKm > state.maxTripKm) {
            return RuleEvaluationResult(
                accepted = false,
                reason = "Trip KM (${card.tripKm}) > Max (${state.maxTripKm})"
            )
        }
        if (card.pickupKm > state.maxPickupKm) {
            return RuleEvaluationResult(
                accepted = false,
                reason = "Pickup KM (${card.pickupKm}) > Max (${state.maxPickupKm})"
            )
        }

        val activeGoTo = state.goToAreas.filter { it.enabled && it.name.isNotBlank() }
        if (state.goToModeOn) {
            if (activeGoTo.isEmpty()) {
                return RuleEvaluationResult(
                    accepted = false,
                    reason = "Go-To Mode ON but no active Go-To area"
                )
            }
            val matchesGoTo = activeGoTo.any { area ->
                card.dropArea.contains(area.name, ignoreCase = true) ||
                    card.rawTexts.any { it.contains(area.name, ignoreCase = true) }
            }
            if (!matchesGoTo) {
                return RuleEvaluationResult(
                    accepted = false,
                    reason = "Outside active Go-To areas"
                )
            }
        }

        val matchedNoPickup = state.noPickupAreas.firstOrNull { area ->
            area.enabled && area.name.isNotBlank() && (
                card.pickupArea.contains(area.name, ignoreCase = true) ||
                    card.rawTexts.any { it.contains(area.name, ignoreCase = true) }
                )
        }
        if (matchedNoPickup != null) {
            return RuleEvaluationResult(
                accepted = false,
                reason = "No-Pickup area matched: ${matchedNoPickup.name}"
            )
        }

        val matchedNoDrop = state.noDropAreas.firstOrNull { area ->
            area.enabled && area.name.isNotBlank() && (
                card.dropArea.contains(area.name, ignoreCase = true) ||
                    card.rawTexts.any { it.contains(area.name, ignoreCase = true) }
                )
        }
        if (matchedNoDrop != null) {
            return RuleEvaluationResult(
                accepted = false,
                reason = "No-Drop / Blocked area matched: ${matchedNoDrop.name}"
            )
        }

        return RuleEvaluationResult(
            accepted = true,
            reason = "All compulsory rules passed"
        )
    }
}
