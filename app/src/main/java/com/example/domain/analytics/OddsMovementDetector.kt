package com.example.domain.analytics

import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.OddsHistoryEntity
import kotlin.math.abs

enum class OddsSurgeDirection {
    INCREASED,
    DECREASED
}

data class OddsMovementHighlight(
    val matchId: String,
    val bookmaker: String,
    val outcomeKey: String,
    val direction: OddsSurgeDirection,
    val baselineOdds: Double,
    val currentOdds: Double,
    val delta: Double,
    val changePct: Double,
    val windowMinutes: Int = 15
)

data class MatchMovementSummary(
    val movementsByKey: Map<Pair<String, String>, OddsMovementHighlight> = emptyMap(),
    val strongestMove: OddsMovementHighlight? = null
)

object OddsMovementDetector {
    const val DEFAULT_WINDOW_MILLIS: Long = 15 * 60_000L
    const val DEFAULT_MIN_PCT_CHANGE: Double = 5.0
    const val DEFAULT_MIN_ABSOLUTE_DELTA: Double = 0.08

    private data class OddsSample(
        val odds: Double,
        val timestampMillis: Long
    )

    fun detect15MinMovements(
        matchId: String,
        history: List<OddsHistoryEntity>,
        currentOdds: List<BookmakerOddsEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        windowMillis: Long = DEFAULT_WINDOW_MILLIS,
        minPctChange: Double = DEFAULT_MIN_PCT_CHANGE,
        minAbsoluteDelta: Double = DEFAULT_MIN_ABSOLUTE_DELTA
    ): MatchMovementSummary {
        val windowStart = nowMillis - windowMillis
        val historyByKey = history
            .filter { it.matchId == matchId && it.recordedAtMillis <= nowMillis }
            .groupBy { it.bookmaker to it.outcomeKey }
        val currentByKey = currentOdds
            .filter { it.matchId == matchId }
            .associateBy { it.bookmaker to it.outcomeKey }

        val allKeys = (historyByKey.keys + currentByKey.keys)
        val movements = LinkedHashMap<Pair<String, String>, OddsMovementHighlight>()

        allKeys.forEach { key ->
            val (bookmaker, outcomeKey) = key
            val samples = historyByKey[key]
                .orEmpty()
                .map { OddsSample(it.odds, it.recordedAtMillis) }
                .toMutableList()

            val currentEntity = currentByKey[key]
            if (currentEntity != null && currentEntity.updatedAtMillis <= nowMillis) {
                val lastHist = samples.maxByOrNull { it.timestampMillis }
                if (lastHist == null || currentEntity.updatedAtMillis > lastHist.timestampMillis) {
                    samples.add(OddsSample(currentEntity.odds, currentEntity.updatedAtMillis))
                }
            }

            if (samples.size < 2) return@forEach

            val sorted = samples.sortedBy { it.timestampMillis }
            val insideWindow = sorted.filter { it.timestampMillis in windowStart..nowMillis }
            if (insideWindow.isEmpty()) return@forEach

            val latest = insideWindow.last()
            val baselineBeforeWindow = sorted.lastOrNull { it.timestampMillis <= windowStart }
            val baseline = baselineBeforeWindow ?: insideWindow.first()

            if (baseline.timestampMillis >= latest.timestampMillis || baseline.odds <= 0.0) {
                return@forEach
            }

            val delta = latest.odds - baseline.odds
            val changePct = (delta / baseline.odds) * 100.0

            if (abs(changePct) >= minPctChange && abs(delta) >= minAbsoluteDelta) {
                val direction = if (delta > 0.0) {
                    OddsSurgeDirection.INCREASED
                } else {
                    OddsSurgeDirection.DECREASED
                }
                movements[key] = OddsMovementHighlight(
                    matchId = matchId,
                    bookmaker = bookmaker,
                    outcomeKey = outcomeKey,
                    direction = direction,
                    baselineOdds = baseline.odds,
                    currentOdds = latest.odds,
                    delta = delta,
                    changePct = changePct,
                    windowMinutes = (windowMillis / 60_000L).toInt().coerceAtLeast(1)
                )
            }
        }

        val strongest = movements.values.maxByOrNull { abs(it.changePct) }
        return MatchMovementSummary(
            movementsByKey = movements,
            strongestMove = strongest
        )
    }
}
