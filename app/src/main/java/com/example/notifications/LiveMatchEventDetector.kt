package com.example.notifications

import com.example.data.local.LiveMatchEventType
import com.example.data.local.MatchEntity
import com.example.data.local.WatchlistMatchSnapshotEntity
import com.example.data.remote.ApiFixtureEventResponseDto
import java.util.Locale

data class LiveNotificationPreferences(
    val enabled: Boolean = true,
    val notifyScoreChanges: Boolean = true,
    val notifyGoals: Boolean = true,
    val notifyRedCards: Boolean = true,
    val notifyYellowCards: Boolean = false
)

data class DetectedLiveMatchEvent(
    val eventKey: String,
    val matchId: String,
    val matchTitle: String,
    val eventType: String,
    val title: String,
    val message: String,
    val minute: Int
)

data class LiveEventDetectionResult(
    val notifications: List<DetectedLiveMatchEvent>,
    val baselineKeysToSeed: List<DetectedLiveMatchEvent>,
    val updatedSnapshots: List<WatchlistMatchSnapshotEntity>
)

/**
 * Pure Kotlin detector comparing live API-Football match scores and /fixtures/events
 * against stored snapshots strictly for user-watchlisted matches (`isWatchlisted == true`).
 *
 * Baseline seeding: on first observation of a newly watchlisted match (`prevSnapshot == null`),
 * current score and already-occurred events are recorded silently without flooding the user.
 */
object LiveMatchEventDetector {

    fun detectEvents(
        matches: List<MatchEntity>,
        previousSnapshots: Map<String, WatchlistMatchSnapshotEntity>,
        eventsByMatch: Map<String, List<ApiFixtureEventResponseDto>>,
        notifiedEventKeys: Set<String>,
        prefs: LiveNotificationPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveEventDetectionResult {
        val watchlisted = matches.filter { it.isWatchlisted }
        val notifications = mutableListOf<DetectedLiveMatchEvent>()
        val baselineToSeed = mutableListOf<DetectedLiveMatchEvent>()
        val snapshots = mutableListOf<WatchlistMatchSnapshotEntity>()

        watchlisted.forEach { match ->
            val matchTitle = "${match.homeTeamName} - ${match.awayTeamName}"
            val prev = previousSnapshots[match.id]
            val currentSnapshot = WatchlistMatchSnapshotEntity(
                matchId = match.id,
                lastHomeScore = match.homeScore,
                lastAwayScore = match.awayScore,
                lastStatusShort = match.statusShort,
                lastMinute = match.minute,
                updatedAtMillis = nowMillis
            )
            snapshots.add(currentSnapshot)

            val matchEvents = eventsByMatch[match.id].orEmpty()

            // First time observing this watchlisted match: establish baseline silently
            if (prev == null) {
                matchEvents.forEach { ev ->
                    val parsed = classifyEvent(match, matchTitle, ev) ?: return@forEach
                    if (parsed.eventKey !in notifiedEventKeys) {
                        baselineToSeed.add(parsed)
                    }
                }
                val scoreKey = "score_${match.id}_${match.homeScore}_${match.awayScore}"
                if (scoreKey !in notifiedEventKeys) {
                    baselineToSeed.add(
                        DetectedLiveMatchEvent(
                            eventKey = scoreKey,
                            matchId = match.id,
                            matchTitle = matchTitle,
                            eventType = LiveMatchEventType.SCORE_CHANGE,
                            title = "",
                            message = "",
                            minute = match.minute
                        )
                    )
                }
                return@forEach
            }

            if (!prefs.enabled) {
                return@forEach
            }

            val scoreChanged = (match.isLive || match.statusShort in setOf("FT", "AET", "PEN")) &&
                (match.homeScore != prev.lastHomeScore || match.awayScore != prev.lastAwayScore)

            val newGoalEventsForMatch = mutableListOf<DetectedLiveMatchEvent>()
            val newOtherEventsForMatch = mutableListOf<DetectedLiveMatchEvent>()

            matchEvents.forEach { ev ->
                val classified = classifyEvent(match, matchTitle, ev) ?: return@forEach
                if (classified.eventKey in notifiedEventKeys) return@forEach
                when (classified.eventType) {
                    LiveMatchEventType.GOAL -> newGoalEventsForMatch.add(classified)
                    LiveMatchEventType.RED_CARD -> if (prefs.notifyRedCards) newOtherEventsForMatch.add(classified)
                    LiveMatchEventType.YELLOW_CARD -> if (prefs.notifyYellowCards) newOtherEventsForMatch.add(classified)
                }
            }

            // Coordinate goal event vs score change so a single goal never buzzes twice
            if (newGoalEventsForMatch.isNotEmpty()) {
                if (prefs.notifyGoals || prefs.notifyScoreChanges) {
                    notifications.addAll(newGoalEventsForMatch)
                }
                if (scoreChanged) {
                    val scoreKey = "score_${match.id}_${match.homeScore}_${match.awayScore}"
                    if (scoreKey !in notifiedEventKeys) {
                        baselineToSeed.add(
                            DetectedLiveMatchEvent(
                                eventKey = scoreKey,
                                matchId = match.id,
                                matchTitle = matchTitle,
                                eventType = LiveMatchEventType.SCORE_CHANGE,
                                title = "",
                                message = "",
                                minute = match.minute
                            )
                        )
                    }
                }
            } else if (scoreChanged && prefs.notifyScoreChanges) {
                val scoreKey = "score_${match.id}_${match.homeScore}_${match.awayScore}"
                if (scoreKey !in notifiedEventKeys) {
                    val minTag = if (match.minute > 0) "${match.minute}' • " else ""
                    notifications.add(
                        DetectedLiveMatchEvent(
                            eventKey = scoreKey,
                            matchId = match.id,
                            matchTitle = matchTitle,
                            eventType = LiveMatchEventType.SCORE_CHANGE,
                            title = "Skor Değişti! ${match.homeTeamName} ${match.homeScore}-${match.awayScore} ${match.awayTeamName}",
                            message = "${minTag}${match.league} canlı skor güncellendi (${prev.lastHomeScore}-${prev.lastAwayScore} → ${match.homeScore}-${match.awayScore}).",
                            minute = match.minute
                        )
                    )
                }
            } else {
                // If user disabled goal notifications, still seed goal event keys silently to avoid delayed playback later
                if (!prefs.notifyGoals && !prefs.notifyScoreChanges) {
                    baselineToSeed.addAll(newGoalEventsForMatch)
                }
            }

            notifications.addAll(newOtherEventsForMatch)
        }

        return LiveEventDetectionResult(
            notifications = notifications,
            baselineKeysToSeed = baselineToSeed,
            updatedSnapshots = snapshots
        )
    }

    private fun classifyEvent(
        match: MatchEntity,
        matchTitle: String,
        ev: ApiFixtureEventResponseDto
    ): DetectedLiveMatchEvent? {
        val elapsed = (ev.time?.elapsed ?: match.minute).coerceAtLeast(0)
        val extra = ev.time?.extra ?: 0
        val minuteDisplay = if (extra > 0) "$elapsed+$extra'" else "$elapsed'"
        val rawType = ev.type?.trim().orEmpty()
        val rawDetail = ev.detail?.trim().orEmpty()
        val teamName = ev.team?.name?.trim().orEmpty()
        val playerName = ev.player?.name?.trim().orEmpty().ifBlank { "Oyuncu" }
        val assistName = ev.assist?.name?.trim().orEmpty()

        val normalizedType = rawType.lowercase(Locale.US)
        val normalizedDetail = rawDetail.lowercase(Locale.US)

        val eventType = when {
            normalizedType == "goal" -> LiveMatchEventType.GOAL
            normalizedType == "card" && (normalizedDetail.contains("red") || normalizedDetail.contains("second yellow")) ->
                LiveMatchEventType.RED_CARD
            normalizedType == "card" && normalizedDetail.contains("yellow") ->
                LiveMatchEventType.YELLOW_CARD
            else -> return null
        }

        val eventKey = listOf(
            match.id,
            elapsed.toString(),
            extra.toString(),
            ev.team?.id?.toString().orEmpty(),
            ev.player?.id?.toString().orEmpty(),
            playerName.lowercase(Locale.US),
            eventType,
            normalizedDetail
        ).joinToString("_")

        return when (eventType) {
            LiveMatchEventType.GOAL -> {
                val detailTr = when {
                    normalizedDetail.contains("own goal") -> "Kendi Kalesine"
                    normalizedDetail.contains("penalty") -> "Penaltı"
                    else -> "Gol"
                }
                val assistSuffix = if (assistName.isNotBlank()) " • Asist: $assistName" else ""
                DetectedLiveMatchEvent(
                    eventKey = eventKey,
                    matchId = match.id,
                    matchTitle = matchTitle,
                    eventType = eventType,
                    title = "GOL! ${match.homeTeamName} ${match.homeScore}-${match.awayScore} ${match.awayTeamName} ($minuteDisplay)",
                    message = "$playerName ($teamName) • $detailTr$assistSuffix",
                    minute = elapsed
                )
            }
            LiveMatchEventType.RED_CARD -> {
                val cardTr = if (normalizedDetail.contains("second yellow")) "İkinci Sarıdan Kırmızı Kart" else "Kırmızı Kart"
                DetectedLiveMatchEvent(
                    eventKey = eventKey,
                    matchId = match.id,
                    matchTitle = matchTitle,
                    eventType = eventType,
                    title = "Kırmızı Kart! $matchTitle ($minuteDisplay)",
                    message = "$playerName ($teamName) • $cardTr",
                    minute = elapsed
                )
            }
            LiveMatchEventType.YELLOW_CARD -> {
                DetectedLiveMatchEvent(
                    eventKey = eventKey,
                    matchId = match.id,
                    matchTitle = matchTitle,
                    eventType = eventType,
                    title = "Sarı Kart • $matchTitle ($minuteDisplay)",
                    message = "$playerName ($teamName) sarı kart gördü",
                    minute = elapsed
                )
            }
            else -> null
        }
    }
}
