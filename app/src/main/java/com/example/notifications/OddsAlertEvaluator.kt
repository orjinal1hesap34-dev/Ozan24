package com.example.notifications

import android.content.Context
import com.example.data.local.AlertRuleType
import com.example.data.local.AlertTriggerLogEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.FootballDao
import com.example.data.local.OddsAlertEntity
import java.util.Locale
import kotlin.math.abs

data class TriggeredAlertEvent(
    val alertId: Long,
    val matchId: String,
    val title: String,
    val message: String,
    val pushSent: Boolean
)

class OddsAlertEvaluator(
    private val context: Context,
    private val dao: FootballDao
) {
    suspend fun evaluateAlerts(): List<TriggeredAlertEvent> {
        val activeAlerts = dao.getActiveAlertsSnapshot()
        if (activeAlerts.isEmpty()) return emptyList()

        val allOdds = dao.getAllOddsSnapshot()
        val oddsByMatch = allOdds.groupBy { it.matchId }
        val now = System.currentTimeMillis()
        val triggered = mutableListOf<TriggeredAlertEvent>()

        activeAlerts.forEach { alert ->
            val matchOdds = oddsByMatch[alert.matchId].orEmpty()
            val matchingOdd = selectBestMatchingOdd(alert, matchOdds) ?: return@forEach
            val currentOdd = matchingOdd.odds
            val prevObserved = alert.lastObservedOdds

            val evalResult = checkAlertCondition(alert, matchingOdd, prevObserved)
            if (evalResult != null) {
                val (title, reason) = evalResult
                dao.recordAlertTriggered(alert.id, currentOdd, now)
                dao.insertAlertLog(
                    AlertTriggerLogEntity(
                        alertId = alert.id,
                        matchId = alert.matchId,
                        matchTitle = alert.matchTitle,
                        bookmaker = matchingOdd.bookmaker,
                        outcomeKey = alert.outcomeKey,
                        oldOdds = prevObserved,
                        newOdds = currentOdd,
                        reasonText = reason,
                        triggeredAtMillis = now
                    )
                )

                val pushSent = OddsNotificationHelper.sendOddsAlertNotification(
                    context = context,
                    notificationId = (alert.id.toInt() * 1000) + ((now % 999).toInt()),
                    matchId = alert.matchId,
                    title = title,
                    body = reason
                )

                triggered.add(
                    TriggeredAlertEvent(
                        alertId = alert.id,
                        matchId = alert.matchId,
                        title = title,
                        message = reason,
                        pushSent = pushSent
                    )
                )
            } else if (abs(currentOdd - prevObserved) >= 0.009) {
                // Keep lastObservedOdds synchronized even when threshold wasn't crossed yet
                dao.updateAlertLastObservedOdds(alert.id, currentOdd)
            }
        }

        return triggered
    }

    private fun selectBestMatchingOdd(
        alert: OddsAlertEntity,
        matchOdds: List<BookmakerOddsEntity>
    ): BookmakerOddsEntity? {
        val outcomeMatches = matchOdds.filter {
            it.outcomeKey == alert.outcomeKey &&
                (alert.marketCategory == "ANY" || it.marketCategory == alert.marketCategory)
        }
        if (outcomeMatches.isEmpty()) return null

        return if (alert.bookmaker == "Tümü") {
            // For threshold drops, monitor the lowest odd across bookmakers; for general change, prefer first changed
            if (alert.alertType == AlertRuleType.BELOW_THRESHOLD) {
                outcomeMatches.minByOrNull { it.odds }
            } else {
                outcomeMatches.firstOrNull { abs(it.odds - alert.lastObservedOdds) >= 0.01 }
                    ?: outcomeMatches.minByOrNull { it.odds }
            }
        } else {
            outcomeMatches.firstOrNull { it.bookmaker == alert.bookmaker }
        }
    }

    private fun checkAlertCondition(
        alert: OddsAlertEntity,
        odd: BookmakerOddsEntity,
        prevObserved: Double
    ): Pair<String, String>? {
        val current = odd.odds
        val changed = abs(current - prevObserved) >= 0.01
        val droppedBelowThreshold = current <= alert.thresholdOdds &&
            (prevObserved > alert.thresholdOdds || current < prevObserved - 0.005)

        val fmtOld = String.format(Locale.US, "%.2f", prevObserved)
        val fmtNew = String.format(Locale.US, "%.2f", current)
        val fmtThresh = String.format(Locale.US, "%.2f", alert.thresholdOdds)

        return when (alert.alertType) {
            AlertRuleType.BELOW_THRESHOLD -> {
                if (droppedBelowThreshold) {
                    val title = "Oran Eşik Altına Düştü • ${alert.matchTitle}"
                    val reason = "${odd.bookmaker} '${alert.outcomeKey}' oranı $fmtOld → $fmtNew oldu (Hedef ≤ $fmtThresh)."
                    title to reason
                } else null
            }

            AlertRuleType.ANY_CHANGE -> {
                if (changed) {
                    val direction = if (current > prevObserved) "yükseldi ▲" else "düştü ▼"
                    val title = "Oran Değişti • ${alert.matchTitle}"
                    val reason = "${odd.bookmaker} '${alert.outcomeKey}' oranı $fmtOld → $fmtNew olarak $direction."
                    title to reason
                } else null
            }

            AlertRuleType.DROP_OR_CHANGE -> {
                when {
                    droppedBelowThreshold -> {
                        val title = "Hedef Oran Uyarısı • ${alert.matchTitle}"
                        val reason = "${odd.bookmaker} '${alert.outcomeKey}' oranı $fmtOld → $fmtNew oldu (Hedef ≤ $fmtThresh)."
                        title to reason
                    }
                    changed -> {
                        val direction = if (current > prevObserved) "yükseldi ▲" else "düştü ▼"
                        val title = "Oran Hareketi • ${alert.matchTitle}"
                        val reason = "${odd.bookmaker} '${alert.outcomeKey}' oranı $fmtOld → $fmtNew olarak $direction."
                        title to reason
                    }
                    else -> null
                }
            }

            else -> null
        }
    }
}
