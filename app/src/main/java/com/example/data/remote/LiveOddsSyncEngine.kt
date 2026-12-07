package com.example.data.remote

import com.example.data.local.ApiCacheMetadataEntity
import com.example.data.local.ApiFootballExtrasDao
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.FootballDao
import com.example.data.local.HistoricalDataDao
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInfoDao
import com.example.data.local.OddsHistoryEntity
import com.example.data.local.StatisticsDao
import com.example.data.local.TeamEntity
import com.example.data.mapper.DataMapper
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed class SyncFeedStatus {
    data class RemoteLive(
        val eventsCount: Int,
        val timestampMillis: Long,
        val remainingQuota: Int? = null,
        val quotaLimit: Int? = null,
        val detailMessage: String = ""
    ) : SyncFeedStatus()

    data class CachedReady(
        val reason: String,
        val timestampMillis: Long,
        val remainingQuota: Int? = null,
        val quotaLimit: Int? = null
    ) : SyncFeedStatus()

    data class Unavailable(
        val reason: String,
        val timestampMillis: Long,
        val isMissingApiKey: Boolean = false,
        val remainingQuota: Int? = null,
        val quotaLimit: Int? = null
    ) : SyncFeedStatus()

    data object Syncing : SyncFeedStatus()
}

class LiveOddsSyncEngine(
    private val apiService: ApiFootballService,
    private val dao: FootballDao,
    private val matchInfoDao: MatchInfoDao,
    private val statisticsDao: StatisticsDao,
    private val historicalDataDao: HistoricalDataDao,
    private val extrasDao: ApiFootballExtrasDao,
    private val prefsRepo: UserPreferencesRepository
) {
    private val syncMutex = Mutex()

    companion object {
        private const val TTL_LIVE_FIXTURES_MS = 60_000L
        private const val TTL_DAILY_FIXTURES_MS = 15 * 60_000L
        private const val TTL_LEAGUES_MS = 12 * 60 * 60_000L
        private const val TTL_STANDINGS_MS = 6 * 60 * 60_000L
        private const val TTL_MATCH_DETAIL_LIVE_MS = 3 * 60_000L
        private const val TTL_MATCH_DETAIL_PRE_MS = 30 * 60_000L
        private const val TTL_MATCH_DETAIL_FT_MS = 12 * 60 * 60_000L
    }

    suspend fun syncLiveOdds(
        forceRefresh: Boolean = false,
        preferredSeason: Int = 0
    ): SyncFeedStatus = syncMutex.withLock {
        val now = System.currentTimeMillis()
        if (!ApiFootballConfig.hasValidKey()) {
            val msg = "API-Football anahtarı bulunamadı. AI Studio Secrets panelinden API_FOOTBALL_KEY ekleyin."
            prefsRepo.updateApiQuota(remaining = null, limit = null, lastError = msg, updatedAtMillis = now)
            return@withLock SyncFeedStatus.Unavailable(
                reason = msg,
                timestampMillis = now,
                isMissingApiKey = true
            )
        }

        val todayStr = currentDateIstanbul(now)
        var lastRemaining: Int? = null
        var lastLimit: Int? = null
        val apiWarnings = mutableListOf<String>()
        var networkCallCount = 0

        try {
            // 1. Live fixtures (TTL 60s)
            val liveCacheKey = "fixtures_live"
            if (forceRefresh || isCacheExpired(liveCacheKey, TTL_LIVE_FIXTURES_MS, now)) {
                networkCallCount++
                val resp = executeApiCallWithRetry("fixtures(live)") {
                    apiService.fetchFixtures(live = "all")
                }
                val rl = recordRateLimit(resp, now)
                lastRemaining = rl.remaining ?: lastRemaining
                lastLimit = rl.limit ?: lastLimit
                handleEnvelopeResponse(
                    response = resp,
                    cacheKey = liveCacheKey,
                    ttlMillis = TTL_LIVE_FIXTURES_MS,
                    nowMillis = now,
                    onError = { apiWarnings.add(it) }
                ) { list ->
                    persistFixturesAndStubTeams(list)
                }
            }

            // 2. Today's fixtures (TTL 15m)
            val dateCacheKey = "fixtures_date_$todayStr"
            if (forceRefresh || isCacheExpired(dateCacheKey, TTL_DAILY_FIXTURES_MS, now)) {
                networkCallCount++
                val resp = executeApiCallWithRetry("fixtures(date=$todayStr)") {
                    apiService.fetchFixtures(date = todayStr)
                }
                val rl = recordRateLimit(resp, now)
                lastRemaining = rl.remaining ?: lastRemaining
                lastLimit = rl.limit ?: lastLimit
                handleEnvelopeResponse(
                    response = resp,
                    cacheKey = dateCacheKey,
                    ttlMillis = TTL_DAILY_FIXTURES_MS,
                    nowMillis = now,
                    onError = { apiWarnings.add(it) }
                ) { list ->
                    persistFixturesAndStubTeams(list)
                }
            }

            // 3. Leagues catalog (TTL 12h)
            val leaguesCacheKey = "leagues_catalog_${preferredSeason}"
            if (isCacheExpired(leaguesCacheKey, TTL_LEAGUES_MS, now)) {
                networkCallCount++
                val resp = executeApiCallWithRetry("leagues(season=$preferredSeason)") {
                    if (preferredSeason > 0) {
                        apiService.fetchLeagues(season = preferredSeason)
                    } else {
                        apiService.fetchLeagues(current = "true")
                    }
                }
                val rl = recordRateLimit(resp, now)
                lastRemaining = rl.remaining ?: lastRemaining
                lastLimit = rl.limit ?: lastLimit
                handleEnvelopeResponse(
                    response = resp,
                    cacheKey = leaguesCacheKey,
                    ttlMillis = TTL_LEAGUES_MS,
                    nowMillis = now,
                    onError = { apiWarnings.add(it) }
                ) { list ->
                    val entities = list.mapNotNull { DataMapper.mapLeague(it, now) }
                    if (entities.isNotEmpty()) extrasDao.upsertLeagues(entities)
                }
            }

            // 4. Daily pre-match odds (TTL 15m, page 1 to conserve free quota)
            val oddsCacheKey = "odds_date_$todayStr"
            if (forceRefresh || isCacheExpired(oddsCacheKey, TTL_DAILY_FIXTURES_MS, now)) {
                networkCallCount++
                val resp = executeApiCallWithRetry("odds(date=$todayStr)") {
                    apiService.fetchPreMatchOdds(date = todayStr, page = 1)
                }
                val rl = recordRateLimit(resp, now)
                lastRemaining = rl.remaining ?: lastRemaining
                lastLimit = rl.limit ?: lastLimit
                handleEnvelopeResponse(
                    response = resp,
                    cacheKey = oddsCacheKey,
                    ttlMillis = TTL_DAILY_FIXTURES_MS,
                    nowMillis = now,
                    onError = { apiWarnings.add(it) }
                ) { list ->
                    persistPreMatchOddsBatch(list, now)
                }
            }

            // 5. Enrich standings for top 2 active leagues in cache (TTL 6h)
            val existingMatches = dao.getAllMatchesSnapshot()
            val leaguePairs = existingMatches
                .filter { it.leagueId > 0 && it.season > 0 }
                .map { it.leagueId to (if (preferredSeason > 0) preferredSeason else it.season) }
                .distinct()
                .take(2)

            leaguePairs.forEach { (leagueId, season) ->
                val stKey = "standings_${leagueId}_$season"
                if (isCacheExpired(stKey, TTL_STANDINGS_MS, now)) {
                    networkCallCount++
                    val resp = executeApiCallWithRetry("standings($leagueId/$season)") {
                        apiService.fetchStandings(leagueId = leagueId, season = season)
                    }
                    val rl = recordRateLimit(resp, now)
                    lastRemaining = rl.remaining ?: lastRemaining
                    lastLimit = rl.limit ?: lastLimit
                    handleEnvelopeResponse(
                        response = resp,
                        cacheKey = stKey,
                        ttlMillis = TTL_STANDINGS_MS,
                        nowMillis = now,
                        onError = { apiWarnings.add(it) }
                    ) { wrappers ->
                        persistStandingWrappers(leagueId, season, wrappers, now)
                    }
                }
            }

            // 6. Refresh API /status quota if we didn't get rate-limit headers yet
            if (lastRemaining == null && (forceRefresh || isCacheExpired("api_status", TTL_LIVE_FIXTURES_MS, now))) {
                val statusResp = executeApiCallWithRetry("status") {
                    apiService.fetchStatus()
                }
                val rl = recordRateLimit(statusResp, now)
                lastRemaining = rl.remaining ?: lastRemaining
                lastLimit = rl.limit ?: lastLimit
                if (statusResp.isSuccessful) {
                    val bodyStr = statusResp.body()?.string().orEmpty()
                    val (payload, errs) = DataMapper.parseStatusPayload(bodyStr)
                    if (errs.isNotEmpty()) apiWarnings.addAll(errs)
                    val req = payload?.requests
                    if (req?.limitDay != null && req.current != null) {
                        val rem = (req.limitDay - req.current).coerceAtLeast(0)
                        lastRemaining = rem
                        lastLimit = req.limitDay
                        prefsRepo.updateApiQuota(rem, req.limitDay, apiWarnings.firstOrNull().orEmpty(), now)
                    }
                    extrasDao.upsertCacheMetadata(
                        ApiCacheMetadataEntity("api_status", now, TTL_LIVE_FIXTURES_MS, 1, apiWarnings.firstOrNull())
                    )
                } else {
                    val statusErr = ApiFootballErrorClassifier.formatHttpError(
                        code = statusResp.code(),
                        rawErrorBody = runCatching { statusResp.errorBody()?.string() }.getOrNull()
                    )
                    apiWarnings.add(statusErr)
                    extrasDao.upsertCacheMetadata(
                        ApiCacheMetadataEntity("api_status", now, TTL_LIVE_FIXTURES_MS, 0, statusErr)
                    )
                }
            }

            val totalMatches = dao.getAllMatchesSnapshot().size
            val errorText = apiWarnings.distinct().joinToString(" • ")
            if (errorText.isNotBlank()) {
                prefsRepo.updateApiQuota(lastRemaining, lastLimit, errorText, now)
            } else {
                prefsRepo.updateApiQuota(lastRemaining, lastLimit, "", now)
            }

            return@withLock when {
                errorText.isNotBlank() && totalMatches == 0 -> SyncFeedStatus.Unavailable(
                    reason = errorText,
                    timestampMillis = now,
                    remainingQuota = lastRemaining,
                    quotaLimit = lastLimit
                )
                networkCallCount > 0 -> SyncFeedStatus.RemoteLive(
                    eventsCount = totalMatches,
                    timestampMillis = now,
                    remainingQuota = lastRemaining,
                    quotaLimit = lastLimit,
                    detailMessage = errorText
                )
                else -> SyncFeedStatus.CachedReady(
                    reason = "API-Football önbelleği güncel ($totalMatches maç)",
                    timestampMillis = now,
                    remainingQuota = lastRemaining,
                    quotaLimit = lastLimit
                )
            }
        } catch (e: Exception) {
            val msg = ApiFootballErrorClassifier.formatNetworkException(e)
            prefsRepo.updateApiQuota(lastRemaining, lastLimit, msg, now)
            val cachedMatches = dao.getAllMatchesSnapshot().size
            return@withLock if (cachedMatches > 0) {
                SyncFeedStatus.CachedReady(
                    reason = "Önbellek kullanılıyor ($cachedMatches maç) • $msg",
                    timestampMillis = now,
                    remainingQuota = lastRemaining,
                    quotaLimit = lastLimit
                )
            } else {
                SyncFeedStatus.Unavailable(
                    reason = msg,
                    timestampMillis = now,
                    remainingQuota = lastRemaining,
                    quotaLimit = lastLimit
                )
            }
        }
    }

    /**
     * Loads fixture detail endpoints (stats, lineups, injuries, predictions, odds, H2H, standings)
     * with TTL caching so match detail & quick analysis do not exhaust the 100/day free plan.
     */
    suspend fun syncMatchDetails(
        matchId: String,
        forceRefresh: Boolean = false
    ): String? {
        if (!ApiFootballConfig.hasValidKey()) {
            return "API-Football anahtarı tanımlı değil."
        }
        val fixtureId = matchId.toIntOrNull() ?: return "Geçersiz fikstür ID."
        val now = System.currentTimeMillis()
        val existingMatch = dao.getMatchById(matchId)
        val ttl = when {
            existingMatch == null -> TTL_MATCH_DETAIL_PRE_MS
            existingMatch.isLive -> TTL_MATCH_DETAIL_LIVE_MS
            existingMatch.statusLabel == "BİTTİ" -> TTL_MATCH_DETAIL_FT_MS
            else -> TTL_MATCH_DETAIL_PRE_MS
        }
        val cacheKey = "match_detail_$matchId"
        if (!forceRefresh && !isCacheExpired(cacheKey, ttl, now)) {
            return null
        }

        val warnings = mutableListOf<String>()
        var currentMatch = existingMatch

        try {
            // 1. Fixture core metadata & score & referee
            val fixResp = executeApiCallWithRetry("fixture($fixtureId)") {
                apiService.fetchFixtures(id = fixtureId)
            }
            recordRateLimit(fixResp, now)
            handleEnvelopeResponse(fixResp, "${cacheKey}_fix", ttl, now, { warnings.add(it) }) { list ->
                persistFixturesAndStubTeams(list)
                list.firstOrNull()?.let { dto ->
                    currentMatch = DataMapper.mapFixtureToMatch(dto, existingMatch?.isWatchlisted ?: false)
                }
            }

            val match = currentMatch ?: dao.getMatchById(matchId) ?: return warnings.firstOrNull()

            // 2. Match statistics
            val statsResp = executeApiCallWithRetry("statistics($fixtureId)") {
                apiService.fetchFixtureStatistics(fixtureId)
            }
            recordRateLimit(statsResp, now)
            handleEnvelopeResponse(statsResp, "${cacheKey}_stats", ttl, now, { warnings.add(it) }) { list ->
                val statsEntity = DataMapper.mapFixtureStatistics(match, list, now)
                if (statsEntity != null) statisticsDao.upsertMatchStatistics(statsEntity)
            }

            // 3. Lineups
            val lineupsResp = executeApiCallWithRetry("lineups($fixtureId)") {
                apiService.fetchFixtureLineups(fixtureId)
            }
            recordRateLimit(lineupsResp, now)
            handleEnvelopeResponse(lineupsResp, "${cacheKey}_lineups", ttl, now, { warnings.add(it) }) { list ->
                val entities = DataMapper.mapLineups(match, list, now)
                if (entities.isNotEmpty()) extrasDao.replaceLineupsForMatch(match.id, entities)
            }

            // 4. Injuries & suspensions
            val injuriesResp = executeApiCallWithRetry("injuries($fixtureId)") {
                apiService.fetchInjuries(fixtureId)
            }
            recordRateLimit(injuriesResp, now)
            handleEnvelopeResponse(injuriesResp, "${cacheKey}_injuries", ttl, now, { warnings.add(it) }) { list ->
                val entities = DataMapper.mapInjuries(match.id, list, now)
                extrasDao.replaceInjuriesForMatch(match.id, entities)
            }

            // 4b. Fixture match events (goals, cards, subs, VAR)
            if (match.isLive || match.statusLabel == "BİTTİ") {
                val eventsResp = executeApiCallWithRetry("events($fixtureId)") {
                    apiService.fetchFixtureEvents(fixtureId)
                }
                recordRateLimit(eventsResp, now)
                handleEnvelopeResponse(eventsResp, "${cacheKey}_events", ttl, now, { warnings.add(it) }) { list ->
                    val entities = DataMapper.mapFixtureEvents(match.id, list, now)
                    extrasDao.replaceEventsForMatch(match.id, entities)
                }
            }

            // 5. Predictions
            val predResp = executeApiCallWithRetry("predictions($fixtureId)") {
                apiService.fetchPredictions(fixtureId)
            }
            recordRateLimit(predResp, now)
            handleEnvelopeResponse(predResp, "${cacheKey}_pred", ttl, now, { warnings.add(it) }) { list ->
                list.firstOrNull()?.let { dto ->
                    DataMapper.mapPrediction(match.id, dto, now)?.let {
                        extrasDao.upsertPrediction(it)
                    }
                }
            }

            // 6. Odds (live if live, otherwise pre-match)
            val existingOdds = dao.getOddsForMatchSnapshot(match.id)
            if (match.isLive) {
                val liveOddsResp = executeApiCallWithRetry("liveOdds($fixtureId)") {
                    apiService.fetchLiveOdds(fixtureId = fixtureId)
                }
                recordRateLimit(liveOddsResp, now)
                handleEnvelopeResponse(liveOddsResp, "${cacheKey}_liveodds", ttl, now, { warnings.add(it) }) { list ->
                    val mapped = list.flatMap { DataMapper.mapLiveOdds(it, existingOdds, now) }
                    if (mapped.isNotEmpty()) {
                        saveOddsAndAppendHistory(
                            matchId = match.id,
                            newOdds = mapped,
                            existingOdds = existingOdds,
                            nowMillis = now,
                            isLiveMatch = true
                        )
                    }
                }
            } else {
                val preOddsResp = executeApiCallWithRetry("preOdds($fixtureId)") {
                    apiService.fetchPreMatchOdds(fixtureId = fixtureId)
                }
                recordRateLimit(preOddsResp, now)
                handleEnvelopeResponse(preOddsResp, "${cacheKey}_odds", ttl, now, { warnings.add(it) }) { list ->
                    persistPreMatchOddsBatch(list, now)
                }
            }

            // 7. H2H
            val h2hKey = "h2h_${match.homeTeamId}_${match.awayTeamId}"
            if (forceRefresh || isCacheExpired(h2hKey, TTL_STANDINGS_MS, now)) {
                val h2hResp = executeApiCallWithRetry("h2h(${match.homeTeamId}-${match.awayTeamId})") {
                    apiService.fetchHeadToHead("${match.homeTeamId}-${match.awayTeamId}", last = 10)
                }
                recordRateLimit(h2hResp, now)
                handleEnvelopeResponse(h2hResp, h2hKey, TTL_STANDINGS_MS, now, { warnings.add(it) }) { list ->
                    val hist = list.mapNotNull { DataMapper.mapFixtureToHistorical(it) }
                    if (hist.isNotEmpty()) {
                        dao.deleteH2HMatches(match.homeTeamId, match.awayTeamId)
                        historicalDataDao.insertHistoricalMatches(hist)
                    }
                }
            }

            // 8. Standings if team rank/stats missing
            val homeTeam = dao.getTeamById(match.homeTeamId)
            if ((homeTeam == null || homeTeam.played == 0) && match.leagueId > 0 && match.season > 0) {
                val stKey = "standings_${match.leagueId}_${match.season}"
                if (forceRefresh || isCacheExpired(stKey, TTL_STANDINGS_MS, now)) {
                    val stResp = executeApiCallWithRetry("standings(${match.leagueId}/${match.season})") {
                        apiService.fetchStandings(match.leagueId, match.season)
                    }
                    recordRateLimit(stResp, now)
                    handleEnvelopeResponse(stResp, stKey, TTL_STANDINGS_MS, now, { warnings.add(it) }) { wrappers ->
                        persistStandingWrappers(match.leagueId, match.season, wrappers, now)
                    }
                }
            }

            // 9. Team goal-minute statistics (/teams/statistics) for 0-15 min early goal potential
            if (match.leagueId > 0 && match.season > 0) {
                listOf(match.homeTeamId, match.awayTeamId).distinct().forEach { tid ->
                    val numericTid = tid.toIntOrNull() ?: return@forEach
                    val cachedTeam = dao.getTeamById(tid)
                    val tsKey = "team_stats_${match.leagueId}_${match.season}_$tid"
                    val shouldFetch = forceRefresh ||
                        cachedTeam?.hasFirst15MinuteStats != true ||
                        isCacheExpired(tsKey, TTL_LEAGUES_MS, now)
                    if (shouldFetch) {
                        val tsResp = executeApiCallWithRetry("teamStats($numericTid)") {
                            apiService.fetchTeamStatistics(match.leagueId, match.season, numericTid)
                        }
                        recordRateLimit(tsResp, now)
                        if (tsResp.isSuccessful) {
                            val rawJson = tsResp.body()?.string().orEmpty()
                            val mapped = DataMapper.mapTeamStatisticsJson(rawJson, cachedTeam)
                            if (mapped.data != null) {
                                statisticsDao.upsertTeams(listOf(mapped.data))
                            }
                            val seasonStatsMapped = DataMapper.mapTeamSeasonStatsJson(rawJson, now)
                            if (seasonStatsMapped.data != null) {
                                extrasDao.upsertTeamSeasonStats(seasonStatsMapped.data)
                            }
                            if (mapped.errors.isNotEmpty()) {
                                warnings.add(mapped.errors.first())
                            }
                            extrasDao.upsertCacheMetadata(
                                ApiCacheMetadataEntity(
                                    tsKey,
                                    now,
                                    TTL_LEAGUES_MS,
                                    if (mapped.data != null) 1 else 0,
                                    mapped.errors.firstOrNull()
                                )
                            )
                        } else {
                            val errMsg = ApiFootballErrorClassifier.formatHttpError(
                                code = tsResp.code(),
                                rawErrorBody = runCatching { tsResp.errorBody()?.string() }.getOrNull()
                            )
                            extrasDao.upsertCacheMetadata(
                                ApiCacheMetadataEntity(tsKey, now, TTL_LEAGUES_MS, 0, errMsg)
                            )
                        }
                    }
                }
            }

            extrasDao.upsertCacheMetadata(
                ApiCacheMetadataEntity(cacheKey, now, ttl, 1, warnings.firstOrNull())
            )
            return warnings.distinct().joinToString(" • ").ifBlank { null }
        } catch (e: Exception) {
            return ApiFootballErrorClassifier.formatNetworkException(e)
        }
    }

    suspend fun syncLeagueAndSeasonData(
        leagueId: Int,
        season: Int
    ): Pair<Int, String?> = syncMutex.withLock {
        if (!ApiFootballConfig.hasValidKey()) {
            return@withLock 0 to "API-Football anahtarı tanımlı değil."
        }
        val now = System.currentTimeMillis()
        val warnings = mutableListOf<String>()
        var fixturesCount = 0
        try {
            val stResp = executeApiCallWithRetry("standings($leagueId/$season)") {
                apiService.fetchStandings(leagueId = leagueId, season = season)
            }
            recordRateLimit(stResp, now)
            handleEnvelopeResponse(stResp, "standings_${leagueId}_$season", TTL_STANDINGS_MS, now, { warnings.add(it) }) { wrappers ->
                persistStandingWrappers(leagueId, season, wrappers, now)
            }

            val teamsCacheKey = "teams_${leagueId}_$season"
            if (isCacheExpired(teamsCacheKey, TTL_LEAGUES_MS, now)) {
                val teamsResp = executeApiCallWithRetry("teams($leagueId/$season)") {
                    apiService.fetchTeams(leagueId = leagueId, season = season)
                }
                recordRateLimit(teamsResp, now)
                handleEnvelopeResponse(teamsResp, teamsCacheKey, TTL_LEAGUES_MS, now, { warnings.add(it) }) { list ->
                    val leagueName = dao.getAllTeamsSnapshot().firstOrNull { it.leagueId == leagueId }?.league.orEmpty()
                    val teamInfos = list.mapNotNull {
                        DataMapper.mapTeamInfoToTeam(it, leagueName = leagueName, leagueId = leagueId, season = season)
                    }
                    mergeAndUpsertTeams(teamInfos)
                }
            }

            val fixResp = executeApiCallWithRetry("fixtures($leagueId/$season)") {
                apiService.fetchFixtures(leagueId = leagueId, season = season)
            }
            recordRateLimit(fixResp, now)
            handleEnvelopeResponse(fixResp, "fixtures_lg_${leagueId}_$season", TTL_DAILY_FIXTURES_MS, now, { warnings.add(it) }) { list ->
                val recentOrUpcoming = list.takeLast(30)
                persistFixturesAndStubTeams(recentOrUpcoming)
                val finished = list.mapNotNull { DataMapper.mapFixtureToHistorical(it) }.takeLast(40)
                if (finished.isNotEmpty()) {
                    val existingHist = dao.getAllHistoricalMatchesSnapshot()
                    val deduped = DataMapper.deduplicateHistoricalMatches(existingHist, finished)
                    if (deduped.isNotEmpty()) {
                        historicalDataDao.insertHistoricalMatches(deduped)
                    }
                    val combinedHist = existingHist + deduped
                    val leagueTeams = dao.getAllTeamsSnapshot().filter { it.leagueId == leagueId }
                    val enriched = leagueTeams.map { t -> DataMapper.enrichTeamFromHistoricalMatches(t, combinedHist) }
                    if (enriched.isNotEmpty()) statisticsDao.upsertTeams(enriched)
                }
                fixturesCount = recentOrUpcoming.size
            }

            return@withLock fixturesCount to warnings.distinct().joinToString(" • ").ifBlank { null }
        } catch (e: Exception) {
            return@withLock fixturesCount to ApiFootballErrorClassifier.formatNetworkException(e)
        }
    }

    suspend fun syncTeamRecentMatches(teamId: String): String? {
        if (!ApiFootballConfig.hasValidKey()) return "API-Football anahtarı tanımlı değil."
        val numericTeamId = teamId.toIntOrNull() ?: return null
        val now = System.currentTimeMillis()
        val cacheKey = "team_recent_$teamId"
        if (!isCacheExpired(cacheKey, TTL_STANDINGS_MS, now)) return null

        return try {
            val resp = executeApiCallWithRetry("teamRecent($numericTeamId)") {
                apiService.fetchFixtures(teamId = numericTeamId, last = 10)
            }
            recordRateLimit(resp, now)
            var err: String? = null
            handleEnvelopeResponse(resp, cacheKey, TTL_STANDINGS_MS, now, { err = it }) { list ->
                val hist = list.mapNotNull { DataMapper.mapFixtureToHistorical(it) }
                if (hist.isNotEmpty()) {
                    val existingHist = dao.getTeamRecentMatchesSnapshot(teamId, 20)
                    val deduped = DataMapper.deduplicateHistoricalMatches(existingHist, hist)
                    if (deduped.isNotEmpty()) {
                        historicalDataDao.insertHistoricalMatches(deduped)
                    }
                    val team = dao.getTeamById(teamId)
                    if (team != null) {
                        val enriched = DataMapper.enrichTeamFromHistoricalMatches(team, existingHist + deduped)
                        statisticsDao.upsertTeams(listOf(enriched))
                    }
                }
            }
            err
        } catch (e: Exception) {
            ApiFootballErrorClassifier.formatNetworkException(e)
        }
    }

    suspend fun syncFixtureResultsForIds(matchIds: List<String>): Int {
        if (!ApiFootballConfig.hasValidKey()) return 0
        val numericIds = matchIds.mapNotNull { it.toIntOrNull() }.distinct().take(20)
        if (numericIds.isEmpty()) return 0
        val now = System.currentTimeMillis()
        return try {
            val resp = executeApiCallWithRetry("fixturesByIds(${numericIds.size})") {
                apiService.fetchFixtures(ids = numericIds.joinToString("-"))
            }
            recordRateLimit(resp, now)
            var updated = 0
            handleEnvelopeResponse(resp, "batch_results", 60_000L, now, {}) { list ->
                persistFixturesAndStubTeams(list)
                updated = list.size
            }
            updated
        } catch (_: Exception) {
            0
        }
    }

    private suspend fun persistFixturesAndStubTeams(list: List<ApiFixtureResponseDto>) {
        if (list.isEmpty()) return
        val existingMatches = dao.getAllMatchesSnapshot().associateBy { it.id }

        val mappedMatches = list.mapNotNull { dto ->
            val idStr = dto.fixture?.id?.toString()
            val watchlisted = idStr != null && existingMatches[idStr]?.isWatchlisted == true
            DataMapper.mapFixtureToMatch(dto, watchlisted)
        }
        if (mappedMatches.isNotEmpty()) {
            matchInfoDao.upsertMatches(mappedMatches)
        }

        val teamStubs = list.flatMap { DataMapper.mapFixtureToTeamStubs(it) }.distinctBy { it.id }
        mergeAndUpsertTeams(teamStubs)
    }

    suspend fun syncLeagueStandings(
        leagueId: Int,
        season: Int,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> = syncMutex.withLock {
        val now = System.currentTimeMillis()
        val cached = extrasDao.getStandingsSnapshot(leagueId, season)
        if (!ApiFootballConfig.hasValidKey()) {
            return@withLock cached.size to "API-Football anahtarı tanımlı değil."
        }
        val stKey = "standings_${leagueId}_$season"
        if (!forceRefresh && cached.isNotEmpty() && !isCacheExpired(stKey, TTL_STANDINGS_MS, now)) {
            return@withLock cached.size to null
        }

        val warnings = mutableListOf<String>()
        var count = cached.size
        try {
            val stResp = executeApiCallWithRetry("standings($leagueId/$season)") {
                apiService.fetchStandings(leagueId = leagueId, season = season)
            }
            recordRateLimit(stResp, now)
            handleEnvelopeResponse(stResp, stKey, TTL_STANDINGS_MS, now, { warnings.add(it) }) { wrappers ->
                val entriesCount = persistStandingWrappers(leagueId, season, wrappers, now)
                count = entriesCount
            }
            val err = warnings.distinct().joinToString(" • ").ifBlank { null }
            return@withLock count to err
        } catch (e: Exception) {
            val msg = ApiFootballErrorClassifier.formatNetworkException(e)
            return@withLock count to msg
        }
    }

    suspend fun syncFixturesForDate(
        dateIso: String,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> = syncMutex.withLock {
        val now = System.currentTimeMillis()
        val todayIso = currentDateIstanbul(now)
        val cachedForDate = dao.getAllMatchesSnapshot().count { match ->
            formatEpochDateIstanbul(match.kickoffEpochMillis) == dateIso
        }
        if (!ApiFootballConfig.hasValidKey()) {
            return@withLock cachedForDate to "API-Football anahtarı tanımlı değil."
        }

        val ttl = if (dateIso < todayIso) TTL_STANDINGS_MS else TTL_DAILY_FIXTURES_MS
        val cacheKey = "fixtures_date_$dateIso"
        val existingMeta = extrasDao.getCacheMetadata(cacheKey)
        val hasValidFreshMeta = existingMeta != null &&
            existingMeta.errorMessage.isNullOrBlank() &&
            !isCacheExpired(cacheKey, ttl, now)
        if (!forceRefresh && hasValidFreshMeta) {
            return@withLock cachedForDate to null
        }

        val warnings = mutableListOf<String>()
        var syncedCount = cachedForDate
        try {
            val resp = executeApiCallWithRetry("fixtures($dateIso)") {
                apiService.fetchFixtures(date = dateIso)
            }
            val rl = recordRateLimit(resp, now)
            handleEnvelopeResponse(resp, cacheKey, ttl, now, { warnings.add(it) }) { list ->
                persistFixturesAndStubTeams(list)
                val finishedHist = list.mapNotNull { DataMapper.mapFixtureToHistorical(it) }
                if (finishedHist.isNotEmpty()) {
                    val existingHist = dao.getAllHistoricalMatchesSnapshot()
                    val deduped = DataMapper.deduplicateHistoricalMatches(existingHist, finishedHist)
                    if (deduped.isNotEmpty()) {
                        historicalDataDao.insertHistoricalMatches(deduped)
                    }
                }
                syncedCount = list.size
            }

            val err = warnings.distinct().joinToString(" • ").ifBlank { null }
            prefsRepo.updateApiQuota(rl.remaining, rl.limit, err.orEmpty(), now)
            return@withLock syncedCount to err
        } catch (e: Exception) {
            val msg = ApiFootballErrorClassifier.formatNetworkException(e)
            prefsRepo.updateApiQuota(null, null, msg, now)
            return@withLock syncedCount to msg
        }
    }

    suspend fun syncUpcomingFixturesWindow(
        daysAhead: Int = 5,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> = syncMutex.withLock {
        val now = System.currentTimeMillis()
        val cachedUpcomingCount = dao.getAllMatchesSnapshot().count {
            !it.isLive && it.statusLabel != "BİTTİ" && it.kickoffEpochMillis > now
        }
        if (!ApiFootballConfig.hasValidKey()) {
            return@withLock cachedUpcomingCount to "API-Football anahtarı tanımlı değil."
        }

        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul")).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val warnings = mutableListOf<String>()
        var lastRemaining: Int? = null
        var lastLimit: Int? = null
        var networkCalls = 0

        try {
            val safeDays = daysAhead.coerceIn(1, 7)
            for (offset in 0..safeDays) {
                val dateIso = formatEpochDateIstanbul(cal.timeInMillis)
                val ttl = if (offset == 0) TTL_DAILY_FIXTURES_MS else TTL_STANDINGS_MS
                val cacheKey = "fixtures_date_$dateIso"
                val existingMeta = extrasDao.getCacheMetadata(cacheKey)
                val hasValidFreshMeta = existingMeta != null &&
                    existingMeta.errorMessage.isNullOrBlank() &&
                    !isCacheExpired(cacheKey, ttl, now)

                if (forceRefresh || !hasValidFreshMeta) {
                    networkCalls++
                    val resp = executeApiCallWithRetry("fixturesWindow($dateIso)") {
                        apiService.fetchFixtures(date = dateIso)
                    }
                    val rl = recordRateLimit(resp, now)
                    lastRemaining = rl.remaining ?: lastRemaining
                    lastLimit = rl.limit ?: lastLimit
                    handleEnvelopeResponse(resp, cacheKey, ttl, now, { warnings.add(it) }) { list ->
                        persistFixturesAndStubTeams(list)
                    }
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }

            val totalUpcoming = dao.getAllMatchesSnapshot().count {
                !it.isLive && it.statusLabel != "BİTTİ" && it.kickoffEpochMillis > now
            }
            val err = warnings.distinct().joinToString(" • ").ifBlank { null }
            if (networkCalls > 0) {
                prefsRepo.updateApiQuota(lastRemaining, lastLimit, err.orEmpty(), now)
            }
            return@withLock totalUpcoming to err
        } catch (e: Exception) {
            val msg = ApiFootballErrorClassifier.formatNetworkException(e)
            prefsRepo.updateApiQuota(lastRemaining, lastLimit, msg, now)
            return@withLock cachedUpcomingCount to msg
        }
    }

    suspend fun syncMatchHistoricalPerspective(
        matchId: String,
        forceRefresh: Boolean = false
    ): String? {
        if (!ApiFootballConfig.hasValidKey()) {
            return "API-Football anahtarı tanımlı değil."
        }
        val match = dao.getMatchById(matchId) ?: return "Maç kaydı bulunamadı."
        val now = System.currentTimeMillis()
        val warnings = mutableListOf<String>()

        try {
            val h2hKey = "h2h_${match.homeTeamId}_${match.awayTeamId}"
            if (forceRefresh || isCacheExpired(h2hKey, TTL_STANDINGS_MS, now)) {
                val h2hResp = executeApiCallWithRetry("h2h(${match.homeTeamId}-${match.awayTeamId})") {
                    apiService.fetchHeadToHead("${match.homeTeamId}-${match.awayTeamId}", last = 10)
                }
                recordRateLimit(h2hResp, now)
                handleEnvelopeResponse(h2hResp, h2hKey, TTL_STANDINGS_MS, now, { warnings.add(it) }) { list ->
                    val hist = list.mapNotNull { DataMapper.mapFixtureToHistorical(it) }
                    if (hist.isNotEmpty()) {
                        dao.deleteH2HMatches(match.homeTeamId, match.awayTeamId)
                        historicalDataDao.insertHistoricalMatches(hist)
                    }
                }
            }

            val homeHist = dao.getTeamRecentMatchesSnapshot(match.homeTeamId, 5)
            if (forceRefresh || homeHist.isEmpty()) {
                syncTeamRecentMatches(match.homeTeamId)?.let { warnings.add(it) }
            }
            val awayHist = dao.getTeamRecentMatchesSnapshot(match.awayTeamId, 5)
            if (forceRefresh || awayHist.isEmpty()) {
                syncTeamRecentMatches(match.awayTeamId)?.let { warnings.add(it) }
            }

            return warnings.distinct().joinToString(" • ").ifBlank { null }
        } catch (e: Exception) {
            return ApiFootballErrorClassifier.formatNetworkException(e)
        }
    }

    private suspend fun persistStandingWrappers(
        leagueId: Int,
        season: Int,
        wrappers: List<ApiStandingWrapperDto>,
        nowMillis: Long
    ): Int {
        val incomingTeams = wrappers.flatMap { DataMapper.mapStandingsToTeams(it) }
        mergeAndUpsertTeams(incomingTeams)
        val entries = wrappers.flatMap { DataMapper.mapStandingsToEntries(it, nowMillis) }
        if (entries.isNotEmpty()) {
            val resolvedLeagueId = entries.first().leagueId.takeIf { it > 0 } ?: leagueId
            val resolvedSeason = entries.first().season.takeIf { it > 0 } ?: season
            extrasDao.replaceStandingsForLeagueSeason(resolvedLeagueId, resolvedSeason, entries)
        }
        return entries.size
    }

    private suspend fun mergeAndUpsertTeams(incoming: List<TeamEntity>) {
        if (incoming.isEmpty()) return
        val existingById = dao.getAllTeamsSnapshot().associateBy { it.id }
        val merged = incoming.distinctBy { it.id }.map { team ->
            DataMapper.mergeTeamEntity(existingById[team.id], team)
        }
        if (merged.isNotEmpty()) {
            statisticsDao.upsertTeams(merged)
        }
    }

    private suspend fun persistPreMatchOddsBatch(list: List<ApiOddsResponseDto>, nowMillis: Long) {
        if (list.isEmpty()) return
        val existingMatchIds = dao.getAllMatchesSnapshot().map { it.id }.toSet()
        list.forEach { item ->
            val mId = item.fixture?.id?.toString() ?: return@forEach
            if (mId !in existingMatchIds) return@forEach
            val existingOdds = dao.getOddsForMatchSnapshot(mId)
            val mapped = DataMapper.mapPreMatchOdds(item, existingOdds, nowMillis)
            if (mapped.isNotEmpty()) {
                saveOddsAndAppendHistory(mId, mapped, existingOdds, nowMillis)
            }
        }
    }

    private suspend fun saveOddsAndAppendHistory(
        matchId: String,
        newOdds: List<BookmakerOddsEntity>,
        existingOdds: List<BookmakerOddsEntity>,
        nowMillis: Long,
        isLiveMatch: Boolean = false
    ) {
        dao.replaceOddsForMatch(matchId, newOdds)
        val oldMap = existingOdds.associateBy { Triple(it.bookmaker, it.marketCategory, it.outcomeKey) }
        val latestHistoryTsByKey: Map<Pair<String, String>, Long> = if (isLiveMatch) {
            historicalDataDao.getOddsHistoryForMatchSnapshot(matchId)
                .groupBy { it.bookmaker to it.outcomeKey }
                .mapValues { (_, list) -> list.maxOf { it.recordedAtMillis } }
        } else {
            emptyMap()
        }
        val historyEntries = newOdds.mapNotNull { odd ->
            if (odd.outcomeKey !in setOf("1", "X", "2", "2.5 Üst", "KG Var")) return@mapNotNull null
            val prev = oldMap[Triple(odd.bookmaker, odd.marketCategory, odd.outcomeKey)]
            val lastTs = latestHistoryTsByKey[odd.bookmaker to odd.outcomeKey]
            val shouldSampleLive = isLiveMatch && (lastTs == null || (nowMillis - lastTs) >= 90_000L)
            if (prev == null || kotlin.math.abs(prev.odds - odd.odds) >= 0.005 || shouldSampleLive) {
                OddsHistoryEntity(
                    matchId = matchId,
                    bookmaker = odd.bookmaker,
                    outcomeKey = odd.outcomeKey,
                    odds = odd.odds,
                    recordedAtMillis = nowMillis
                )
            } else null
        }
        if (historyEntries.isNotEmpty()) {
            historicalDataDao.insertOddsHistory(historyEntries)
        }
    }

    private suspend fun isCacheExpired(cacheKey: String, ttlMillis: Long, nowMillis: Long): Boolean {
        val entry = extrasDao.getCacheMetadata(cacheKey) ?: return true
        if (!entry.errorMessage.isNullOrBlank()) return true
        return (nowMillis - entry.fetchedAtMillis) >= ttlMillis
    }

    private suspend fun <T> recordRateLimit(resp: Response<T>, nowMillis: Long): RateLimitInfo {
        val rl = DataMapper.extractRateLimit(resp.headers())
        if (rl.remaining != null || rl.limit != null) {
            prefsRepo.updateApiQuota(rl.remaining, rl.limit, null, nowMillis)
        }
        return rl
    }

    private suspend fun <T> handleEnvelopeResponse(
        response: Response<ApiFootballEnvelope<T>>,
        cacheKey: String,
        ttlMillis: Long,
        nowMillis: Long,
        onError: (String) -> Unit,
        onSuccess: suspend (List<T>) -> Unit
    ) {
        if (!response.isSuccessful) {
            val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
            val errMsg = ApiFootballErrorClassifier.formatHttpError(response.code(), rawErr)
            extrasDao.upsertCacheMetadata(ApiCacheMetadataEntity(cacheKey, nowMillis, ttlMillis, 0, errMsg))
            onError(errMsg)
            return
        }

        val body = response.body()
        if (body == null) {
            val errMsg = "API-Football boş yanıt döndürdü."
            extrasDao.upsertCacheMetadata(ApiCacheMetadataEntity(cacheKey, nowMillis, ttlMillis, 0, errMsg))
            onError(errMsg)
            return
        }

        val errors = DataMapper.extractErrors(body.errors)
        if (errors.isNotEmpty()) {
            val errMsg = errors.joinToString(" | ")
            extrasDao.upsertCacheMetadata(ApiCacheMetadataEntity(cacheKey, nowMillis, ttlMillis, 0, errMsg))
            onError(errMsg)
            return
        }

        extrasDao.upsertCacheMetadata(
            ApiCacheMetadataEntity(cacheKey, nowMillis, ttlMillis, body.response.size, null)
        )
        onSuccess(body.response)
    }

    private fun currentDateIstanbul(nowMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        return fmt.format(Date(nowMillis))
    }

    private fun formatEpochDateIstanbul(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        return fmt.format(Date(epochMillis))
    }
}
