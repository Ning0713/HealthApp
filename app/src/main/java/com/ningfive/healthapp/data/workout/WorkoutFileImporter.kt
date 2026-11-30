package com.ningfive.healthapp.data.workout

import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Parses .tcx (Training Center XML) and .gpx workout track files into
 * deduplicable [ExerciseLogEntity] records.
 */
object WorkoutFileImporter {

    fun parseWorkoutFile(
        xmlContent: String,
        fallbackWeightKg: Float,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ExerciseLogEntity> {
        val trimmed = xmlContent.trim()
        if (trimmed.isEmpty()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val doc = factory.newDocumentBuilder()
            .parse(ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8)))
        val rootTag = doc.documentElement?.tagName.orEmpty().lowercase()
        return when {
            rootTag.contains("trainingcenterdatabase") -> parseTcx(doc.documentElement, fallbackWeightKg, zoneId)
            rootTag.contains("gpx") -> parseGpx(doc.documentElement, fallbackWeightKg, zoneId)
            else -> emptyList()
        }
    }

    private fun parseTcx(
        root: Element,
        fallbackWeightKg: Float,
        zoneId: ZoneId
    ): List<ExerciseLogEntity> {
        val activities = root.getElementsByTagName("Activity")
        val list = mutableListOf<ExerciseLogEntity>()
        for (i in 0 until activities.length) {
            val activity = activities.item(i) as? Element ?: continue
            val sportAttr = activity.getAttribute("Sport").orEmpty()
            val sportName = mapSportString(sportAttr)
            val idText = firstChildText(activity, "Id")
            val startInstant = parseInstantSafe(idText) ?: Instant.now()

            var totalSeconds = 0.0
            var totalDistance = 0.0
            var totalCalories = 0.0
            val laps = activity.getElementsByTagName("Lap")
            for (j in 0 until laps.length) {
                val lap = laps.item(j) as? Element ?: continue
                totalSeconds += firstChildText(lap, "TotalTimeSeconds")?.toDoubleOrNull() ?: 0.0
                totalDistance += firstChildText(lap, "DistanceMeters")?.toDoubleOrNull() ?: 0.0
                totalCalories += firstChildText(lap, "Calories")?.toDoubleOrNull() ?: 0.0
            }

            val durationMin = max(1, (totalSeconds / 60.0).roundToInt())
            val calories = if (totalCalories > 0.0) {
                (totalCalories.toFloat() * 10f).roundToInt() / 10f
            } else {
                ExerciseAndFastingCalculator.calculateExerciseCalories(
                    metValue = metForSportString(sportAttr),
                    weightKg = fallbackWeightKg,
                    durationMinutes = durationMin
                )
            }

            val startMillis = startInstant.toEpochMilli()
            val endMillis = startMillis + (durationMin * 60_000L)
            val dateStr = startInstant.atZone(zoneId).toLocalDate().toString()
            list += ExerciseLogEntity(
                date = dateStr,
                exerciseName = sportName,
                durationMinutes = durationMin,
                caloriesBurned = calories,
                distanceMeters = totalDistance.toFloat().takeIf { it > 0f },
                startTimeMillis = startMillis,
                endTimeMillis = endMillis,
                externalSource = ExerciseSource.FILE_IMPORT,
                externalRecordId = "tcx_${startMillis}_${sportName}",
                note = "从 TCX 运动文件导入",
                createdAt = startMillis
            )
        }
        return list
    }

    private fun parseGpx(
        root: Element,
        fallbackWeightKg: Float,
        zoneId: ZoneId
    ): List<ExerciseLogEntity> {
        val tracks = root.getElementsByTagName("trk")
        val list = mutableListOf<ExerciseLogEntity>()
        for (i in 0 until tracks.length) {
            val trk = tracks.item(i) as? Element ?: continue
            val rawName = firstChildText(trk, "name") ?: firstChildText(trk, "type") ?: "户外运动"
            val sportName = mapSportString(rawName)
            val pts = trk.getElementsByTagName("trkpt")
            if (pts.length == 0) continue

            var firstTime: Instant? = null
            var lastTime: Instant? = null
            var prevLat: Double? = null
            var prevLon: Double? = null
            var distanceMeters = 0.0

            for (j in 0 until pts.length) {
                val pt = pts.item(j) as? Element ?: continue
                val lat = pt.getAttribute("lat").toDoubleOrNull()
                val lon = pt.getAttribute("lon").toDoubleOrNull()
                if (lat != null && lon != null) {
                    if (prevLat != null && prevLon != null) {
                        distanceMeters += haversineMeters(prevLat, prevLon, lat, lon)
                    }
                    prevLat = lat
                    prevLon = lon
                }
                val t = parseInstantSafe(firstChildText(pt, "time"))
                if (t != null) {
                    if (firstTime == null) firstTime = t
                    lastTime = t
                }
            }

            val startInstant = firstTime ?: Instant.now()
            val endInstant = lastTime ?: startInstant.plusSeconds(1800)
            val durationMin = max(1, Duration.between(startInstant, endInstant).toMinutes().toInt())
            val calories = ExerciseAndFastingCalculator.calculateExerciseCalories(
                metValue = metForSportString(rawName),
                weightKg = fallbackWeightKg,
                durationMinutes = durationMin
            )
            val startMillis = startInstant.toEpochMilli()
            list += ExerciseLogEntity(
                date = startInstant.atZone(zoneId).toLocalDate().toString(),
                exerciseName = sportName,
                durationMinutes = durationMin,
                caloriesBurned = calories,
                distanceMeters = distanceMeters.toFloat().takeIf { it > 0f },
                startTimeMillis = startMillis,
                endTimeMillis = endInstant.toEpochMilli(),
                externalSource = ExerciseSource.FILE_IMPORT,
                externalRecordId = "gpx_${startMillis}_${sportName}",
                note = "从 GPX 轨迹文件导入",
                createdAt = startMillis
            )
        }
        return list
    }

    private fun firstChildText(parent: Element, tag: String): String? {
        val nodes = parent.getElementsByTagName(tag)
        if (nodes.length == 0) return null
        return nodes.item(0)?.textContent?.trim()
    }

    private fun parseInstantSafe(raw: String?): Instant? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    private fun mapSportString(raw: String): String {
        val s = raw.lowercase()
        return when {
            s.contains("run") || s.contains("跑") -> "户外跑步"
            s.contains("walk") || s.contains("健走") || s.contains("步") -> "健走"
            s.contains("bik") || s.contains("cycl") || s.contains("骑") -> "户外骑行"
            s.contains("hik") || s.contains("登山") || s.contains("徒步") -> "徒步登山"
            s.contains("swim") || s.contains("泳") -> "游泳"
            raw.isNotBlank() -> raw
            else -> "户外运动"
        }
    }

    private fun metForSportString(raw: String): Float {
        val s = raw.lowercase()
        return when {
            s.contains("run") || s.contains("跑") -> 8.0f
            s.contains("walk") || s.contains("健走") || s.contains("步") -> 4.3f
            s.contains("bik") || s.contains("cycl") || s.contains("骑") -> 6.8f
            s.contains("hik") || s.contains("登山") || s.contains("徒步") -> 6.5f
            s.contains("swim") || s.contains("泳") -> 7.8f
            else -> 5.5f
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
