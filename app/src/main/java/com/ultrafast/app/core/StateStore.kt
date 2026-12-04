package com.ultrafast.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object StateStore {
    private const val PREFS_NAME = "ultrafast_state_prefs"
    private const val KEY_STATE = "state_json"
    private const val KEY_LOGS = "logs_json"

    @Volatile
    private var currentState: UltraFastState = UltraFastState()

    @Volatile
    private var logsCache: MutableList<RideLogEntry> = mutableListOf()

    fun load(context: Context): UltraFastState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE, null)
        if (!raw.isNullOrBlank()) {
            currentState = parseState(JSONObject(raw))
        }
        val rawLogs = prefs.getString(KEY_LOGS, null)
        if (!rawLogs.isNullOrBlank()) {
            logsCache = parseLogs(JSONArray(rawLogs)).toMutableList()
        }
        return currentState
    }

    fun getState(): UltraFastState = currentState

    fun updateState(context: Context, transform: (UltraFastState) -> UltraFastState): UltraFastState {
        val updated = transform(currentState)
        currentState = updated
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, serializeState(updated).toString())
            .apply()
        return updated
    }

    fun appendLog(context: Context, entry: RideLogEntry) {
        logsCache.add(0, entry)
        if (logsCache.size > 300) {
            logsCache = logsCache.take(300).toMutableList()
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOGS, serializeLogs(logsCache).toString())
            .apply()
    }

    fun getLogs(): List<RideLogEntry> = logsCache.toList()

    private fun parseAreas(arr: JSONArray?): List<AreaRuleItem> {
        if (arr == null) return emptyList()
        val out = mutableListOf<AreaRuleItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                AreaRuleItem(
                    id = obj.optString("id", "a_$i"),
                    name = obj.optString("name", ""),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        return out
    }

    private fun serializeAreas(list: List<AreaRuleItem>): JSONArray {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.name)
                    .put("enabled", item.enabled)
            )
        }
        return arr
    }

    private fun parseState(obj: JSONObject): UltraFastState {
        val appsArray = obj.optJSONArray("selectedApps")
        val apps = mutableSetOf<TargetApp>()
        if (appsArray != null) {
            for (i in 0 until appsArray.length()) {
                runCatching { TargetApp.valueOf(appsArray.getString(i)) }.getOrNull()?.let { apps.add(it) }
            }
        }
        return UltraFastState(
            masterSwitchOn = obj.optBoolean("masterSwitchOn", false),
            monitorModeOn = obj.optBoolean("monitorModeOn", false),
            boostModeOn = obj.optBoolean("boostModeOn", false),
            tripActive = obj.optBoolean("tripActive", false),
            floatingButtonOn = obj.optBoolean("floatingButtonOn", true),
            screenOffAcceptOn = obj.optBoolean("screenOffAcceptOn", false),
            goToModeOn = obj.optBoolean("goToModeOn", false),
            minTripKm = obj.optDouble("minTripKm", 0.0),
            maxTripKm = obj.optDouble("maxTripKm", 100.0),
            maxPickupKm = obj.optDouble("maxPickupKm", 5.0),
            selectedApps = if (apps.isEmpty()) setOf(TargetApp.OLA, TargetApp.UBER, TargetApp.RAPIDO) else apps,
            goToAreas = parseAreas(obj.optJSONArray("goToAreas")),
            noPickupAreas = parseAreas(obj.optJSONArray("noPickupAreas")),
            noDropAreas = parseAreas(obj.optJSONArray("noDropAreas")),
            acceptedCount = obj.optInt("acceptedCount", 0),
            rejectedCount = obj.optInt("rejectedCount", 0),
            activeErrorCode = obj.optString("activeErrorCode", "").ifBlank { null }
        )
    }

    private fun serializeState(s: UltraFastState): JSONObject {
        val appsArr = JSONArray()
        s.selectedApps.forEach { appsArr.put(it.name) }
        return JSONObject()
            .put("masterSwitchOn", s.masterSwitchOn)
            .put("monitorModeOn", s.monitorModeOn)
            .put("boostModeOn", s.boostModeOn)
            .put("tripActive", s.tripActive)
            .put("floatingButtonOn", s.floatingButtonOn)
            .put("screenOffAcceptOn", s.screenOffAcceptOn)
            .put("goToModeOn", s.goToModeOn)
            .put("minTripKm", s.minTripKm)
            .put("maxTripKm", s.maxTripKm)
            .put("maxPickupKm", s.maxPickupKm)
            .put("selectedApps", appsArr)
            .put("goToAreas", serializeAreas(s.goToAreas))
            .put("noPickupAreas", serializeAreas(s.noPickupAreas))
            .put("noDropAreas", serializeAreas(s.noDropAreas))
            .put("acceptedCount", s.acceptedCount)
            .put("rejectedCount", s.rejectedCount)
            .put("activeErrorCode", s.activeErrorCode ?: "")
    }

    private fun parseLogs(arr: JSONArray): List<RideLogEntry> {
        val out = mutableListOf<RideLogEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val app = runCatching { TargetApp.valueOf(o.optString("app", "RAPIDO")) }.getOrDefault(TargetApp.RAPIDO)
            val delayVal = if (o.has("acceptDelayMs") && !o.isNull("acceptDelayMs")) o.optLong("acceptDelayMs") else null
            out.add(
                RideLogEntry(
                    id = o.optLong("id", i.toLong()),
                    timestampMs = o.optLong("timestampMs", 0L),
                    app = app,
                    pickupArea = o.optString("pickupArea", ""),
                    dropArea = o.optString("dropArea", ""),
                    pickupKm = o.optDouble("pickupKm", 0.0),
                    tripKm = o.optDouble("tripKm", 0.0),
                    acceptedDecision = o.optBoolean("acceptedDecision", false),
                    reason = o.optString("reason", ""),
                    monitorOnly = o.optBoolean("monitorOnly", false),
                    readDurationMs = o.optLong("readDurationMs", 0L),
                    acceptDelayMs = delayVal
                )
            )
        }
        return out
    }

    private fun serializeLogs(list: List<RideLogEntry>): JSONArray {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("timestampMs", e.timestampMs)
                    .put("app", e.app.name)
                    .put("pickupArea", e.pickupArea)
                    .put("dropArea", e.dropArea)
                    .put("pickupKm", e.pickupKm)
                    .put("tripKm", e.tripKm)
                    .put("acceptedDecision", e.acceptedDecision)
                    .put("reason", e.reason)
                    .put("monitorOnly", e.monitorOnly)
                    .put("readDurationMs", e.readDurationMs)
                    .put("acceptDelayMs", e.acceptDelayMs ?: JSONObject.NULL)
            )
        }
        return arr
    }
}
