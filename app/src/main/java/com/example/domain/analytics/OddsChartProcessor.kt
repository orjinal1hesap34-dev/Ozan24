package com.example.domain.analytics

import com.example.data.local.OddsHistoryEntity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

enum class OddsTimeWindow(val label: String, val durationMillis: Long?) {
    LAST_15M("15 dk", 15 * 60_000L),
    LAST_1H("1 sa", 60 * 60_000L),
    SINCE_KICKOFF("Maç Başından", null),
    ALL("Tümü", null)
}

data class OddsPoint(
    val timestampMillis: Long,
    val odds: Double
)

data class BookmakerOddsSeries(
    val bookmaker: String,
    val points: List<OddsPoint>,
    val openingOdds: Double,
    val latestOdds: Double,
    val deltaFromOpen: Double,
    val minOdds: Double,
    val maxOdds: Double,
    val deltaPctFromOpen: Double = 0.0
)

data class CubicBezierSegment(
    val x0: Float,
    val y0: Float,
    val cx1: Float,
    val cy1: Float,
    val cx2: Float,
    val cy2: Float,
    val x1: Float,
    val y1: Float
)

data class OddsChartSnapshot(
    val outcomeKey: String,
    val seriesByBookmaker: Map<String, BookmakerOddsSeries>,
    val timelineMillis: List<Long>,
    val domainMin: Double,
    val domainMax: Double,
    val usedFallbackAllWindow: Boolean = false,
    val kickoffReferenceMillis: Long? = null,
    val kickoffMarkerFraction: Float? = null,
    val usedKickoffWindowFallback: Boolean = false
)

/**
 * Pure Kotlin Fritsch–Carlson monotone cubic spline solver matching D3's `d3.curveMonotoneX`.
 * Preserves local monotonicity between consecutive odds ticks without overshoot.
 */
object MonotoneSplineSolver {

    fun computeSegments(xs: FloatArray, ys: FloatArray): List<CubicBezierSegment> {
        val n = xs.size.coerceAtMost(ys.size)
        if (n < 2) return emptyList()
        if (n == 2) {
            return listOf(
                CubicBezierSegment(
                    x0 = xs[0],
                    y0 = ys[0],
                    cx1 = (xs[0] + xs[1]) / 2f,
                    cy1 = ys[0],
                    cx2 = (xs[0] + xs[1]) / 2f,
                    cy2 = ys[1],
                    x1 = xs[1],
                    y1 = ys[1]
                )
            )
        }

        val dx = FloatArray(n - 1)
        val slopes = FloatArray(n - 1)
        for (i in 0 until n - 1) {
            val h = (xs[i + 1] - xs[i]).coerceAtLeast(1e-4f)
            dx[i] = h
            slopes[i] = (ys[i + 1] - ys[i]) / h
        }

        val tangents = FloatArray(n)
        tangents[0] = slopes[0]
        tangents[n - 1] = slopes[n - 2]

        for (i in 1 until n - 1) {
            val sPrev = slopes[i - 1]
            val sNext = slopes[i]
            if (sPrev * sNext <= 0f || sPrev == 0f || sNext == 0f) {
                tangents[i] = 0f
            } else {
                // Harmonic-weighted Fritsch–Carlson tangent preserving monotonicity
                val w1 = dx[i] + 2f * dx[i - 1]
                val w2 = 2f * dx[i] + dx[i - 1]
                tangents[i] = (w1 + w2) / (w1 / sPrev + w2 / sNext)
            }
        }

        // Clamp slopes so cubic Hermite curve never overshoots extrema
        for (i in 0 until n - 1) {
            val secant = slopes[i]
            if (abs(secant) < 1e-6f) {
                tangents[i] = 0f
                tangents[i + 1] = 0f
            } else {
                val alpha = tangents[i] / secant
                val beta = tangents[i + 1] / secant
                val norm = hypot(alpha, beta)
                if (norm > 3f) {
                    val scale = 3f / norm
                    tangents[i] = scale * alpha * secant
                    tangents[i + 1] = scale * beta * secant
                }
            }
        }

        val segments = ArrayList<CubicBezierSegment>(n - 1)
        for (i in 0 until n - 1) {
            val hThird = dx[i] / 3f
            segments.add(
                CubicBezierSegment(
                    x0 = xs[i],
                    y0 = ys[i],
                    cx1 = xs[i] + hThird,
                    cy1 = ys[i] + hThird * tangents[i],
                    cx2 = xs[i + 1] - hThird,
                    cy2 = ys[i + 1] - hThird * tangents[i + 1],
                    x1 = xs[i + 1],
                    y1 = ys[i + 1]
                )
            )
        }
        return segments
    }
}

object OddsChartProcessor {

    fun buildSnapshot(
        history: List<OddsHistoryEntity>,
        outcomeKey: String,
        visibleBookmakers: Set<String>? = null,
        timeWindow: OddsTimeWindow = OddsTimeWindow.ALL,
        kickoffEpochMillis: Long? = null
    ): OddsChartSnapshot {
        val availableBookmakers = history
            .filter { it.outcomeKey == outcomeKey }
            .map { it.bookmaker }
            .distinct()

        val activeBookmakers = if (visibleBookmakers == null) {
            availableBookmakers
        } else {
            availableBookmakers.filter { it in visibleBookmakers }
        }

        val outcomeHistory = history
            .filter { it.outcomeKey == outcomeKey && it.bookmaker in activeBookmakers }
            .sortedBy { it.recordedAtMillis }

        if (outcomeHistory.isEmpty()) {
            return OddsChartSnapshot(
                outcomeKey = outcomeKey,
                seriesByBookmaker = emptyMap(),
                timelineMillis = emptyList(),
                domainMin = 1.0,
                domainMax = 3.0,
                kickoffReferenceMillis = kickoffEpochMillis
            )
        }

        val maxTime = outcomeHistory.maxOf { it.recordedAtMillis }
        val duration = timeWindow.durationMillis
        var usedKickoffFallback = false
        var usedFallback = false

        val effectiveHistory: List<OddsHistoryEntity> = when {
            timeWindow == OddsTimeWindow.SINCE_KICKOFF -> {
                val kickoffMs = kickoffEpochMillis?.takeIf { it > 0L }
                if (kickoffMs == null) {
                    outcomeHistory
                } else {
                    // Keep the closest pre-kickoff opening baseline per bookmaker + all in-play points from kickoff onward
                    val postKickoff = outcomeHistory.filter { it.recordedAtMillis >= kickoffMs }
                    val preKickoffBaselines = outcomeHistory
                        .filter { it.recordedAtMillis < kickoffMs }
                        .groupBy { it.bookmaker }
                        .mapNotNull { (_, pts) -> pts.maxByOrNull { it.recordedAtMillis } }

                    val combined = (preKickoffBaselines + postKickoff)
                        .distinctBy { Triple(it.bookmaker, it.recordedAtMillis, it.odds) }
                        .sortedBy { it.recordedAtMillis }

                    if (combined.size >= 2) {
                        combined
                    } else if (outcomeHistory.size >= 2) {
                        usedKickoffFallback = true
                        outcomeHistory
                    } else {
                        combined.ifEmpty { outcomeHistory }
                    }
                }
            }
            duration != null -> {
                val cutoff = maxTime - duration
                val windowed = outcomeHistory.filter { it.recordedAtMillis >= cutoff }
                if (windowed.size < 2 && outcomeHistory.size >= 2) {
                    usedFallback = true
                    outcomeHistory
                } else {
                    windowed
                }
            }
            else -> outcomeHistory
        }

        val seriesMap = linkedMapOf<String, BookmakerOddsSeries>()
        activeBookmakers.forEach { bookie ->
            val rawPts = effectiveHistory
                .filter { it.bookmaker == bookie }
                .sortedBy { it.recordedAtMillis }
                .map { OddsPoint(timestampMillis = it.recordedAtMillis, odds = it.odds) }

            if (rawPts.isNotEmpty()) {
                val opening = rawPts.first().odds
                val latest = rawPts.last().odds
                val delta = round2(latest - opening)
                val deltaPct = if (opening > 0.01) round1(((latest - opening) / opening) * 100.0) else 0.0
                seriesMap[bookie] = BookmakerOddsSeries(
                    bookmaker = bookie,
                    points = rawPts,
                    openingOdds = opening,
                    latestOdds = latest,
                    deltaFromOpen = delta,
                    minOdds = rawPts.minOf { it.odds },
                    maxOdds = rawPts.maxOf { it.odds },
                    deltaPctFromOpen = deltaPct
                )
            }
        }

        val allValues = seriesMap.values.flatMap { series -> series.points.map { it.odds } }
        val rawMin = allValues.minOrNull() ?: 1.2
        val rawMax = allValues.maxOrNull() ?: 2.8
        val span = (rawMax - rawMin).coerceAtLeast(0.08)
        val padding = (span * 0.18).coerceAtLeast(0.03)
        val domainMin = round2((rawMin - padding).coerceAtLeast(1.01))
        val domainMax = round2(rawMax + padding)

        val timeline = effectiveHistory.map { it.recordedAtMillis }.distinct().sorted()
        val kickoffRef = kickoffEpochMillis?.takeIf { it > 0L }
        val kickoffFrac = if (kickoffRef != null && timeline.size >= 2) {
            val first = timeline.first()
            val last = timeline.last()
            if (kickoffRef in first..last && last > first) {
                ((kickoffRef - first).toDouble() / (last - first).toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                null
            }
        } else {
            null
        }

        return OddsChartSnapshot(
            outcomeKey = outcomeKey,
            seriesByBookmaker = seriesMap,
            timelineMillis = timeline,
            domainMin = domainMin,
            domainMax = domainMax,
            usedFallbackAllWindow = usedFallback || usedKickoffFallback,
            kickoffReferenceMillis = kickoffRef,
            kickoffMarkerFraction = kickoffFrac,
            usedKickoffWindowFallback = usedKickoffFallback
        )
    }

    fun formatMatchElapsedTag(
        timestampMillis: Long,
        kickoffEpochMillis: Long?
    ): String {
        val kickoff = kickoffEpochMillis?.takeIf { it > 0L } ?: return ""
        val diffMin = ((timestampMillis - kickoff) / 60_000L).toInt()
        return when {
            diffMin < -60 -> "Maç Öncesi"
            diffMin < -1 -> "${diffMin} dk"
            diffMin in -1..0 -> "Başlangıç"
            diffMin in 1..45 -> "${diffMin}'"
            diffMin in 46..60 -> "45+' / İY"
            diffMin in 61..105 -> "${(diffMin - 15).coerceAtLeast(46)}'"
            else -> "Uzt."
        }
    }

    fun findNearestPointIndex(points: List<OddsPoint>, targetTimestampMillis: Long): Int {
        if (points.isEmpty()) return -1
        var bestIdx = 0
        var bestDiff = abs(points[0].timestampMillis - targetTimestampMillis)
        for (i in 1 until points.size) {
            val diff = abs(points[i].timestampMillis - targetTimestampMillis)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun findNearestTimelineIndex(timelineMillis: List<Long>, fraction: Float): Int {
        if (timelineMillis.isEmpty()) return -1
        if (timelineMillis.size == 1) return 0
        val clamped = fraction.coerceIn(0f, 1f)
        val first = timelineMillis.first()
        val last = timelineMillis.last()
        val span = (last - first).coerceAtLeast(1L)
        val targetTs = first + (span * clamped).toLong()
        var bestIdx = 0
        var bestDiff = abs(timelineMillis[0] - targetTs)
        for (i in 1 until timelineMillis.size) {
            val diff = abs(timelineMillis[i] - targetTs)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
