package com.example.data.preferences

import com.example.data.local.MatchEntity

object FavoriteLeaguesCodec {
    private const val DELIMITER = "||"

    fun encode(leagues: List<String>): String =
        leagues.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(DELIMITER)

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun toggle(current: List<String>, league: String): List<String> {
        val clean = league.trim()
        if (clean.isBlank()) return current
        return if (clean in current) {
            current.filterNot { it == clean }
        } else {
            current + clean
        }
    }

    fun <T> sortByFavoriteLeagues(
        items: List<T>,
        favoriteLeagues: List<String>,
        leagueSelector: (T) -> String,
        matchSelector: (T) -> MatchEntity
    ): List<T> {
        if (favoriteLeagues.isEmpty()) return items
        val rankMap = favoriteLeagues.withIndex().associate { (idx, name) -> name to idx }
        return items.sortedWith(
            compareBy<T>(
                { rankMap[leagueSelector(it)] ?: Int.MAX_VALUE },
                { if (matchSelector(it).isLive) 0 else 1 },
                { matchSelector(it).kickoffEpochMillis }
            )
        )
    }
}
