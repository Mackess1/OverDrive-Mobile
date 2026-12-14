package com.overdrive.remote.api

import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything the dashboard and widgets show, merged from
 * /api/vehicle/state, /status and /api/surveillance/status.
 * Stored as JSON so widgets can render it without a network call.
 */
data class CarSnapshot(
    val soc: Double?,
    val rangeKm: Int?,
    val distanceUnit: String,
    val charging: Boolean,
    val chargingKw: Double,
    val chargingLabel: String,
    val lockOverall: Int,          // 1 locked, 2 unlocked, -1 unknown
    val doorsLocked: Map<String, Int>,
    val windowsPercent: Map<String, Int>,
    val insideTempC: Double?,
    val acOn: Boolean,
    val fanLevel: Int?,
    val seatHeat: List<Int>,
    val seatCool: List<Int>,
    val ventSupported: Boolean,
    val drlOn: Boolean,
    val accOn: Boolean,
    val sentryEnabled: Boolean,
    val sentryActive: Boolean,
    val sentryRecording: Boolean,
    val tyres: List<Tyre>,
    val lat: Double?,
    val lng: Double?,
    val appVersion: String,
    val updatedAt: Long,
) {
    data class Tyre(val name: String, val kPa: Double?, val psi: Double?, val tempC: Double?)

    val isLocked get() = lockOverall == 1
    val anyWindowOpen get() = windowsPercent.filterKeys { it in setOf("lf", "rf", "lr", "rr") }.values.any { it > 0 }

    fun toJson(): JSONObject = JSONObject()
        .put("soc", soc ?: JSONObject.NULL)
        .put("rangeKm", rangeKm ?: JSONObject.NULL)
        .put("distanceUnit", distanceUnit)
        .put("charging", charging).put("chargingKw", chargingKw).put("chargingLabel", chargingLabel)
        .put("lockOverall", lockOverall)
        .put("doors", JSONObject(doorsLocked as Map<*, *>))
        .put("windows", JSONObject(windowsPercent as Map<*, *>))
        .put("insideTempC", insideTempC ?: JSONObject.NULL)
        .put("acOn", acOn).put("fanLevel", fanLevel ?: JSONObject.NULL)
        .put("seatHeat", JSONArray(seatHeat)).put("seatCool", JSONArray(seatCool))
        .put("ventSupported", ventSupported).put("drlOn", drlOn).put("accOn", accOn)
        .put("sentryEnabled", sentryEnabled).put("sentryActive", sentryActive).put("sentryRecording", sentryRecording)
        .put("tyres", JSONArray().apply {
            tyres.forEach { t ->
                put(JSONObject().put("name", t.name).put("kPa", t.kPa ?: JSONObject.NULL)
                    .put("psi", t.psi ?: JSONObject.NULL).put("tempC", t.tempC ?: JSONObject.NULL))
            }
        })
        .put("lat", lat ?: JSONObject.NULL).put("lng", lng ?: JSONObject.NULL)
        .put("appVersion", appVersion).put("updatedAt", updatedAt)

    companion object {
        private fun JSONObject.dbl(k: String): Double? =
            if (has(k) && !isNull(k)) optDouble(k).takeIf { !it.isNaN() } else null
        private fun JSONObject.int(k: String): Int? =
            if (has(k) && !isNull(k)) optInt(k) else null

        private fun intMap(o: JSONObject?): Map<String, Int> {
            val m = LinkedHashMap<String, Int>()
            if (o == null) return m
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = o.opt(k)
                if (v is Number) m[k] = v.toInt()
            }
            return m
        }

        private fun intList(a: JSONArray?): List<Int> =
            if (a == null) emptyList() else (0 until a.length()).map { a.optInt(it) }

        /** Rebuild from the cached JSON written by [toJson]. */
        fun fromCache(o: JSONObject): CarSnapshot {
            val tyres = o.optJSONArray("tyres")
            return CarSnapshot(
                soc = o.dbl("soc"), rangeKm = o.int("rangeKm"),
                distanceUnit = o.optString("distanceUnit", "km"),
                charging = o.optBoolean("charging"), chargingKw = o.optDouble("chargingKw", 0.0),
                chargingLabel = o.optString("chargingLabel"),
                lockOverall = o.optInt("lockOverall", -1),
                doorsLocked = intMap(o.optJSONObject("doors")),
                windowsPercent = intMap(o.optJSONObject("windows")),
                insideTempC = o.dbl("insideTempC"), acOn = o.optBoolean("acOn"), fanLevel = o.int("fanLevel"),
                seatHeat = intList(o.optJSONArray("seatHeat")), seatCool = intList(o.optJSONArray("seatCool")),
                ventSupported = o.optBoolean("ventSupported"), drlOn = o.optBoolean("drlOn"),
                accOn = o.optBoolean("accOn"),
                sentryEnabled = o.optBoolean("sentryEnabled"), sentryActive = o.optBoolean("sentryActive"),
                sentryRecording = o.optBoolean("sentryRecording"),
                tyres = if (tyres == null) emptyList() else (0 until tyres.length()).map {
                    val t = tyres.getJSONObject(it)
                    Tyre(t.optString("name"), t.dbl("kPa"), t.dbl("psi"), t.dbl("tempC"))
                },
                lat = o.dbl("lat"), lng = o.dbl("lng"),
                appVersion = o.optString("appVersion"), updatedAt = o.optLong("updatedAt"),
            )
        }

        /** Merge the three live API responses. Any of them may be null if that call failed. */
        fun fromApi(state: JSONObject?, status: JSONObject?, sentry: JSONObject?): CarSnapshot {
            val battery = state?.optJSONObject("battery")
            val doors = state?.optJSONObject("doors")
            val climate = state?.optJSONObject("climate")
            val seats = state?.optJSONObject("seats")
            val lights = state?.optJSONObject("lights")
            val ch = status?.optJSONObject("charging")
            val socObj = status?.optJSONObject("soc")
            val rangeObj = status?.optJSONObject("range")
            val gps = status?.optJSONObject("gps")
            val sv = sentry?.optJSONObject("status")

            val chargingKw = ch?.optDouble("chargingPowerKW", 0.0)?.takeIf { !it.isNaN() } ?: 0.0
            val stateName = ch?.optString("stateName") ?: ""
            val isCharging = chargingKw > 0.05 || listOf("charging").any {
                stateName.lowercase().contains(it) && !stateName.lowercase().contains("not")
            }

            val tyreList = ArrayList<Tyre>()
            state?.optJSONObject("tyres")?.let { t ->
                val names = listOf("fl" to "Front L", "fr" to "Front R", "rl" to "Rear L", "rr" to "Rear R")
                if (t.optBoolean("available")) for ((key, label) in names) {
                    val o = t.optJSONObject(key) ?: continue
                    tyreList += Tyre(label, o.dbl("kPa"), o.dbl("psi"), o.dbl("temperatureC"))
                }
            }

            return CarSnapshot(
                soc = battery?.dbl("soc") ?: socObj?.dbl("percent"),
                rangeKm = battery?.int("rangeKm") ?: rangeObj?.int("elecRangeKm"),
                distanceUnit = status?.optString("distanceUnit", "km") ?: "km",
                charging = isCharging, chargingKw = chargingKw, chargingLabel = stateName,
                lockOverall = doors?.optInt("overall", -1) ?: -1,
                doorsLocked = intMap(doors).filterKeys { it != "overall" },
                windowsPercent = intMap(state?.optJSONObject("windows")),
                insideTempC = climate?.dbl("insideTempC"),
                acOn = climate?.optBoolean("acOn") ?: false,
                fanLevel = climate?.int("fanLevel"),
                seatHeat = intList(seats?.optJSONArray("heat")),
                seatCool = intList(seats?.optJSONArray("cool")),
                ventSupported = seats?.optBoolean("ventilatedSupported") ?: false,
                drlOn = (lights?.optInt("dayTimeLight", 0) ?: 0) > 0,
                accOn = status?.optBoolean("acc") ?: false,
                sentryEnabled = sv?.optBoolean("enabled") ?: false,
                sentryActive = sv?.optBoolean("active") ?: false,
                sentryRecording = sv?.optBoolean("recording") ?: false,
                tyres = tyreList,
                lat = gps?.dbl("lat")?.takeIf { gps.optBoolean("hasLocation", true) && it != 0.0 },
                lng = gps?.dbl("lng")?.takeIf { gps.optBoolean("hasLocation", true) && it != 0.0 },
                appVersion = status?.optString("appVersion") ?: "",
                updatedAt = System.currentTimeMillis(),
            )
        }
    }
}
