package com.example.data.mapper

import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LeagueEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchEventEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.StandingEntryEntity
import com.example.data.local.TeamEntity
import com.example.data.local.TeamSeasonStatsEntity
import com.example.data.remote.ApiFixtureEventResponseDto
import com.example.data.remote.ApiFixtureResponseDto
import com.example.data.remote.ApiFixtureStatsResponseDto
import com.example.data.remote.ApiFootballEnvelope
import com.example.data.remote.ApiInjuryResponseDto
import com.example.data.remote.ApiLeagueResponseDto
import com.example.data.remote.ApiLineupResponseDto
import com.example.data.remote.ApiLiveOddsResponseDto
import com.example.data.remote.ApiOddsResponseDto
import com.example.data.remote.ApiPredictionResponseDto
import com.example.data.remote.ApiStandingWrapperDto
import com.example.data.remote.ApiStatusEnvelope
import com.example.data.remote.ApiStatusPayloadDto
import com.example.data.remote.ApiTeamInfoResponseDto
import com.example.data.remote.ApiTeamStatsResponseDto
import com.example.data.remote.RateLimitInfo
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Headers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class DataMapperResult<T>(
    val data: T,
    val errors: List<String> = emptyList(),
    val totalResults: Int = 0,
    val isSuccess: Boolean = errors.isEmpty()
)

/**
 * Central DataMapper layer responsible for parsing raw API-Football v3 JSON responses and DTOs
 * into OranRadar Room Entity models, reconciling schema/format differences (timestamps, status codes,
 * polymorphic statistics/errors, form notation, and market taxonomy) so PoissonAnalyticsEngine and
 * ProbabilityEngine operate reliably across partial or heterogeneous API payloads.
 */
object DataMapper {

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val LIVE_STATUS_CODES = setOf("1H", "HT", "2H", "ET", "BT", "P", "SUSP", "INT", "LIVE")
    private val FINISHED_STATUS_CODES = setOf("FT", "AET", "PEN")
    private val CANCELLED_STATUS_CODES = setOf("PST", "CANC", "ABD", "AWD", "WO")

    // region Raw JSON -> Entity Mappers

    fun mapFixturesJson(
        rawJson: String,
        existingMatches: Map<String, MatchEntity> = emptyMap()
    ): DataMapperResult<List<MatchEntity>> {
        return parseEnvelopeJson<ApiFixtureResponseDto, List<MatchEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.mapNotNull { dto ->
                val id = dto.fixture?.id?.toString()
                val isWatchlisted = id != null && existingMatches[id]?.isWatchlisted == true
                mapFixtureToMatch(dto, isWatchlisted)
            }
        }
    }

    fun mapHistoricalFixturesJson(rawJson: String): DataMapperResult<List<HistoricalMatchEntity>> {
        return parseEnvelopeJson<ApiFixtureResponseDto, List<HistoricalMatchEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.mapNotNull { mapFixtureToHistorical(it) }
        }
    }

    fun mapLeaguesJson(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<LeagueEntity>> {
        return parseEnvelopeJson<ApiLeagueResponseDto, List<LeagueEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.mapNotNull { mapLeague(it, nowMillis) }
        }
    }

    fun mapStandingsJson(rawJson: String): DataMapperResult<List<TeamEntity>> {
        return parseEnvelopeJson<ApiStandingWrapperDto, List<TeamEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { wrappers ->
            wrappers.flatMap { mapStandingsToTeams(it) }
        }
    }

    fun mapStandingEntriesJson(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<StandingEntryEntity>> {
        return parseEnvelopeJson<ApiStandingWrapperDto, List<StandingEntryEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { wrappers ->
            wrappers.flatMap { mapStandingsToEntries(it, nowMillis) }
        }
    }

    fun mapTeamInfosJson(
        rawJson: String,
        leagueName: String = "",
        leagueId: Int = 0,
        season: Int = 0
    ): DataMapperResult<List<TeamEntity>> {
        return parseEnvelopeJson<ApiTeamInfoResponseDto, List<TeamEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.mapNotNull { mapTeamInfoToTeam(it, leagueName, leagueId, season) }
        }
    }

    /**
     * Parses /teams/statistics where API-Football returns `"response": { ... }` (JSON object)
     * on success or `"response": []` on errors/empty results.
     */
    fun mapTeamStatisticsJson(
        rawJson: String,
        existingTeam: TeamEntity? = null
    ): DataMapperResult<TeamEntity?> {
        if (rawJson.isBlank()) {
            return DataMapperResult(null, errors = listOf("Boş JSON yanıtı"), isSuccess = false)
        }
        return try {
            val env = moshi.adapter(ApiStatusEnvelope::class.java).lenient().fromJson(rawJson)
                ?: return DataMapperResult(null, errors = listOf("JSON ayrıştırılamadı"), isSuccess = false)
            val errors = extractErrors(env.errors)
            val resp = env.response
            if (resp is Map<*, *>) {
                val mapAdapter = moshi.adapter<Map<String, Any?>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                val payloadJson = mapAdapter.toJson(resp.entries.associate { (k, v) -> k.toString() to v })
                val dto = moshi.adapter(ApiTeamStatsResponseDto::class.java).lenient().fromJson(payloadJson)
                val mapped = dto?.let { mapTeamStatistics(it, existingTeam) }
                DataMapperResult(mapped, errors = errors, totalResults = env.results, isSuccess = errors.isEmpty())
            } else {
                DataMapperResult(null, errors = errors, totalResults = env.results, isSuccess = errors.isEmpty())
            }
        } catch (e: Exception) {
            DataMapperResult(
                data = null,
                errors = listOf("Takım istatistiği JSON eşleme hatası: ${e.localizedMessage ?: "Geçersiz format"}"),
                isSuccess = false
            )
        }
    }

    fun mapFixtureStatisticsJson(
        match: MatchEntity,
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<MatchStatisticsEntity?> {
        return parseEnvelopeJson<ApiFixtureStatsResponseDto, MatchStatisticsEntity?>(
            rawJson = rawJson,
            emptyValue = null
        ) { list ->
            mapFixtureStatistics(match, list, nowMillis)
        }
    }

    fun mapLineupsJson(
        match: MatchEntity,
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<MatchLineupEntity>> {
        return parseEnvelopeJson<ApiLineupResponseDto, List<MatchLineupEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            mapLineups(match, list, nowMillis)
        }
    }

    fun mapInjuriesJson(
        matchId: String,
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<MatchInjuryEntity>> {
        return parseEnvelopeJson<ApiInjuryResponseDto, List<MatchInjuryEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            mapInjuries(matchId, list, nowMillis)
        }
    }

    fun mapPredictionsJson(
        matchId: String,
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<ApiPredictionEntity?> {
        return parseEnvelopeJson<ApiPredictionResponseDto, ApiPredictionEntity?>(
            rawJson = rawJson,
            emptyValue = null
        ) { list ->
            list.firstOrNull()?.let { mapPrediction(matchId, it, nowMillis) }
        }
    }

    fun mapPreMatchOddsJson(
        rawJson: String,
        existingOdds: List<BookmakerOddsEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<BookmakerOddsEntity>> {
        return parseEnvelopeJson<ApiOddsResponseDto, List<BookmakerOddsEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.flatMap { mapPreMatchOdds(it, existingOdds, nowMillis) }
                .distinctBy { Triple(it.matchId, it.bookmaker, Pair(it.marketCategory, it.outcomeKey)) }
        }
    }

    fun mapLiveOddsJson(
        rawJson: String,
        existingOdds: List<BookmakerOddsEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<BookmakerOddsEntity>> {
        return parseEnvelopeJson<ApiLiveOddsResponseDto, List<BookmakerOddsEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            list.flatMap { mapLiveOdds(it, existingOdds, nowMillis) }
                .distinctBy { Triple(it.matchId, it.bookmaker, Pair(it.marketCategory, it.outcomeKey)) }
        }
    }

    fun mapFixtureEventsJson(
        matchId: String,
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<List<MatchEventEntity>> {
        return parseEnvelopeJson<ApiFixtureEventResponseDto, List<MatchEventEntity>>(
            rawJson = rawJson,
            emptyValue = emptyList()
        ) { list ->
            mapFixtureEvents(matchId, list, nowMillis)
        }
    }

    fun mapTeamSeasonStatsJson(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DataMapperResult<TeamSeasonStatsEntity?> {
        if (rawJson.isBlank()) {
            return DataMapperResult(null, errors = listOf("Boş JSON yanıtı"), isSuccess = false)
        }
        return try {
            val env = moshi.adapter(ApiStatusEnvelope::class.java).lenient().fromJson(rawJson)
                ?: return DataMapperResult(null, errors = listOf("JSON ayrıştırılamadı"), isSuccess = false)
            val errors = extractErrors(env.errors)
            val resp = env.response
            if (resp is Map<*, *>) {
                val mapAdapter = moshi.adapter<Map<String, Any?>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                val payloadJson = mapAdapter.toJson(resp.entries.associate { (k, v) -> k.toString() to v })
                val dto = moshi.adapter(ApiTeamStatsResponseDto::class.java).lenient().fromJson(payloadJson)
                val mapped = dto?.let { mapTeamSeasonStats(it, nowMillis) }
                DataMapperResult(mapped, errors = errors, totalResults = env.results, isSuccess = errors.isEmpty())
            } else {
                DataMapperResult(null, errors = errors, totalResults = env.results, isSuccess = errors.isEmpty())
            }
        } catch (e: Exception) {
            DataMapperResult(
                data = null,
                errors = listOf("Takım sezon istatistiği JSON eşleme hatası: ${e.localizedMessage ?: "Geçersiz format"}"),
                isSuccess = false
            )
        }
    }

    private inline fun <reified Dto, Out> parseEnvelopeJson(
        rawJson: String,
        emptyValue: Out,
        transform: (List<Dto>) -> Out
    ): DataMapperResult<Out> {
        if (rawJson.isBlank()) {
            return DataMapperResult(emptyValue, errors = listOf("Boş JSON yanıtı"), isSuccess = false)
        }
        return try {
            val type = Types.newParameterizedType(ApiFootballEnvelope::class.java, Dto::class.java)
            val adapter = moshi.adapter<ApiFootballEnvelope<Dto>>(type).lenient()
            val env = adapter.fromJson(rawJson)
                ?: return DataMapperResult(emptyValue, errors = listOf("JSON ayrıştırılamadı"), isSuccess = false)
            val errors = extractErrors(env.errors)
            val mapped = if (env.response.isNotEmpty()) transform(env.response) else emptyValue
            DataMapperResult(
                data = mapped,
                errors = errors,
                totalResults = env.results,
                isSuccess = errors.isEmpty()
            )
        } catch (e: Exception) {
            DataMapperResult(
                data = emptyValue,
                errors = listOf("JSON eşleme hatası: ${e.localizedMessage ?: "Geçersiz format"}"),
                isSuccess = false
            )
        }
    }

    // endregion

    // region Headers, Errors, and Status

    fun extractRateLimit(headers: Headers): RateLimitInfo {
        val rem = headers["x-ratelimit-requests-remaining"]?.trim()?.toIntOrNull()
            ?: headers["X-RateLimit-Remaining"]?.trim()?.toIntOrNull()
        val lim = headers["x-ratelimit-requests-limit"]?.trim()?.toIntOrNull()
            ?: headers["X-RateLimit-Limit"]?.trim()?.toIntOrNull()
        return RateLimitInfo(remaining = rem, limit = lim)
    }

    fun extractErrors(errors: Any?): List<String> {
        return when (errors) {
            null -> emptyList()
            is Map<*, *> -> errors.entries.mapNotNull { (k, v) ->
                val msg = v?.toString()?.trim().orEmpty()
                if (msg.isBlank()) null else if (k != null) "$k: $msg" else msg
            }
            is List<*> -> errors.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            is String -> listOf(errors.trim()).filter { it.isNotBlank() }
            else -> emptyList()
        }
    }

    fun parseStatusPayload(rawJson: String): Pair<ApiStatusPayloadDto?, List<String>> {
        if (rawJson.isBlank()) return null to emptyList()
        return try {
            val envAdapter = moshi.adapter(ApiStatusEnvelope::class.java).lenient()
            val env = envAdapter.fromJson(rawJson) ?: return null to emptyList()
            val errors = extractErrors(env.errors)
            val resp = env.response
            if (resp is Map<*, *>) {
                val mapAdapter = moshi.adapter<Map<String, Any?>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                val payloadJson = mapAdapter.toJson(
                    resp.entries.associate { (k, v) -> k.toString() to v }
                )
                val payload = moshi.adapter(ApiStatusPayloadDto::class.java).lenient().fromJson(payloadJson)
                payload to errors
            } else {
                null to errors
            }
        } catch (_: Exception) {
            null to emptyList()
        }
    }

    // endregion

    // region DTO -> Entity Mappers

    fun mapLeague(dto: ApiLeagueResponseDto, nowMillis: Long = System.currentTimeMillis()): LeagueEntity? {
        val info = dto.league ?: return null
        val id = info.id ?: return null
        val name = info.name?.trim().orEmpty().ifBlank { return null }
        val currentSeason = dto.seasons.firstOrNull { it.current }?.year
            ?: dto.seasons.maxOfOrNull { it.year ?: 0 }
            ?: 0
        val seasonsCsv = dto.seasons.mapNotNull { it.year }.distinct().sortedDescending().joinToString(",")
        return LeagueEntity(
            leagueId = id,
            name = name,
            type = info.type.orEmpty(),
            countryName = dto.country?.name.orEmpty(),
            currentSeason = currentSeason,
            availableSeasonsCsv = seasonsCsv,
            logoUrl = info.logo.orEmpty(),
            updatedAtMillis = nowMillis
        )
    }

    fun mapFixtureToMatch(
        dto: ApiFixtureResponseDto,
        existingWatchlisted: Boolean = false
    ): MatchEntity? {
        val fix = dto.fixture ?: return null
        val fixtureId = fix.id ?: return null
        val home = dto.teams?.home ?: return null
        val away = dto.teams.away ?: return null
        val homeId = home.id?.toString() ?: return null
        val awayId = away.id?.toString() ?: return null
        val homeName = home.name?.trim().orEmpty().ifBlank { return null }
        val awayName = away.name?.trim().orEmpty().ifBlank { return null }

        val short = fix.status?.shortCode?.trim()?.uppercase(Locale.US).orEmpty().ifBlank { "NS" }
        val isLive = short in LIVE_STATUS_CODES
        val isFinished = short in FINISHED_STATUS_CODES
        val statusLabel = when {
            isLive -> "CANLI"
            isFinished -> "BİTTİ"
            short in CANCELLED_STATUS_CODES -> short
            else -> "MAÇ ÖNCESİ"
        }

        val kickoffMillis = when {
            (fix.timestamp ?: 0L) > 0L -> fix.timestamp!! * 1000L
            !fix.date.isNullOrBlank() -> parseIsoDateToMillis(fix.date) ?: 0L
            else -> 0L
        }
        val leagueName = dto.league?.name?.trim().orEmpty().ifBlank { "Lig" }
        val homeGoals = dto.goals?.home ?: dto.score?.fulltime?.home ?: 0
        val awayGoals = dto.goals?.away ?: dto.score?.fulltime?.away ?: 0

        return MatchEntity(
            id = fixtureId.toString(),
            matchCode = fixtureId.toString(),
            league = leagueName,
            homeTeamId = homeId,
            awayTeamId = awayId,
            homeTeamName = homeName,
            awayTeamName = awayName,
            kickoffEpochMillis = kickoffMillis,
            isLive = isLive,
            minute = (fix.status?.elapsed ?: 0).coerceAtLeast(0),
            homeScore = homeGoals.coerceAtLeast(0),
            awayScore = awayGoals.coerceAtLeast(0),
            mbs = 1,
            statusLabel = statusLabel,
            isWatchlisted = existingWatchlisted,
            leagueId = dto.league?.id ?: 0,
            season = dto.league?.season ?: 0,
            round = dto.league?.round.orEmpty(),
            refereeName = fix.referee?.trim().orEmpty(),
            venueName = fix.venue?.name?.trim().orEmpty(),
            venueCity = fix.venue?.city?.trim().orEmpty(),
            statusShort = short,
            country = dto.league?.country?.trim().orEmpty()
        )
    }

    fun mapFixtureToTeamStubs(dto: ApiFixtureResponseDto): List<TeamEntity> {
        val home = dto.teams?.home
        val away = dto.teams?.away
        val leagueName = dto.league?.name?.trim().orEmpty().ifBlank { "Lig" }
        val leagueId = dto.league?.id ?: 0
        val season = dto.league?.season ?: 0
        val country = dto.league?.country?.trim().orEmpty()

        return listOfNotNull(home, away).mapNotNull { side ->
            val id = side.id ?: return@mapNotNull null
            val name = side.name?.trim().orEmpty().ifBlank { return@mapNotNull null }
            TeamEntity(
                id = id.toString(),
                name = name,
                shortName = buildShortName(name),
                league = leagueName,
                leagueRank = 0,
                played = 0,
                wins = 0,
                draws = 0,
                losses = 0,
                goalsFor = 0,
                goalsAgainst = 0,
                points = 0,
                homeGoalsForAvg = 0.0,
                homeGoalsAgainstAvg = 0.0,
                awayGoalsForAvg = 0.0,
                awayGoalsAgainstAvg = 0.0,
                xgForAvg = 0.0,
                xgAgainstAvg = 0.0,
                possessionAvg = 0.0,
                shotsOnTargetAvg = 0.0,
                cornersAvg = 0.0,
                cardsAvg = 0.0,
                kgVarPct = 0,
                over25Pct = 0,
                formString = "",
                country = country,
                leagueId = leagueId,
                season = season,
                logoUrl = side.logo.orEmpty()
            )
        }
    }

    fun mapTeamInfoToTeam(
        dto: ApiTeamInfoResponseDto,
        leagueName: String = "",
        leagueId: Int = 0,
        season: Int = 0
    ): TeamEntity? {
        val team = dto.team ?: return null
        val id = team.id ?: return null
        val name = team.name?.trim().orEmpty().ifBlank { return null }
        val shortCode = team.code?.trim().orEmpty().takeIf { it.isNotBlank() } ?: buildShortName(name)
        return TeamEntity(
            id = id.toString(),
            name = name,
            shortName = shortCode.uppercase(Locale.US),
            league = leagueName,
            leagueRank = 0,
            played = 0,
            wins = 0,
            draws = 0,
            losses = 0,
            goalsFor = 0,
            goalsAgainst = 0,
            points = 0,
            homeGoalsForAvg = 0.0,
            homeGoalsAgainstAvg = 0.0,
            awayGoalsForAvg = 0.0,
            awayGoalsAgainstAvg = 0.0,
            xgForAvg = 0.0,
            xgAgainstAvg = 0.0,
            possessionAvg = 0.0,
            shotsOnTargetAvg = 0.0,
            cornersAvg = 0.0,
            cardsAvg = 0.0,
            kgVarPct = 0,
            over25Pct = 0,
            formString = "",
            country = team.country?.trim().orEmpty(),
            venueName = dto.venue?.name?.trim().orEmpty(),
            venueCity = dto.venue?.city?.trim().orEmpty(),
            founded = team.founded,
            leagueId = leagueId,
            season = season,
            logoUrl = team.logo.orEmpty()
        )
    }

    fun mapTeamStatistics(
        dto: ApiTeamStatsResponseDto,
        existingTeam: TeamEntity? = null
    ): TeamEntity? {
        val teamInfo = dto.team ?: return null
        val teamId = teamInfo.id?.toString() ?: existingTeam?.id ?: return null
        val name = teamInfo.name?.trim().orEmpty().ifBlank { existingTeam?.name.orEmpty() }
        if (name.isBlank()) return null

        val played = (dto.fixtures?.played?.total ?: 0).coerceAtLeast(0)
        val wins = (dto.fixtures?.wins?.total ?: 0).coerceAtLeast(0)
        val draws = (dto.fixtures?.draws?.total ?: 0).coerceAtLeast(0)
        val losses = (dto.fixtures?.loses?.total ?: 0).coerceAtLeast(0)
        val gfTotal = dto.goals?.goalsFor?.total?.total ?: 0
        val gaTotal = dto.goals?.goalsAgainst?.total?.total ?: 0

        val overallForAvg = dto.goals?.goalsFor?.average?.total?.replace(",", ".")?.toDoubleOrNull()
            ?: if (played > 0) round2(gfTotal.toDouble() / played) else 0.0
        val overallAgAvg = dto.goals?.goalsAgainst?.average?.total?.replace(",", ".")?.toDoubleOrNull()
            ?: if (played > 0) round2(gaTotal.toDouble() / played) else 0.0
        val homeForAvg = dto.goals?.goalsFor?.average?.home?.replace(",", ".")?.toDoubleOrNull() ?: overallForAvg
        val homeAgAvg = dto.goals?.goalsAgainst?.average?.home?.replace(",", ".")?.toDoubleOrNull() ?: overallAgAvg
        val awayForAvg = dto.goals?.goalsFor?.average?.away?.replace(",", ".")?.toDoubleOrNull() ?: overallForAvg
        val awayAgAvg = dto.goals?.goalsAgainst?.average?.away?.replace(",", ".")?.toDoubleOrNull() ?: overallAgAvg

        val totalYellow = dto.cards?.yellow?.values?.sumOf { it?.total ?: 0 } ?: 0
        val totalRed = dto.cards?.red?.values?.sumOf { it?.total ?: 0 } ?: 0
        val cardsAvg = if (played > 0 && (totalYellow + totalRed) > 0) {
            round2((totalYellow + totalRed).toDouble() / played)
        } else {
            0.0
        }

        val for015Bucket = dto.goals?.goalsFor?.minute?.get("0-15")
        val against015Bucket = dto.goals?.goalsAgainst?.minute?.get("0-15")
        val hasMinuteBreakdown = dto.goals?.goalsFor?.minute != null || dto.goals?.goalsAgainst?.minute != null
        val first15ForTotal = (for015Bucket?.total ?: 0).coerceAtLeast(0)
        val first15AgainstTotal = (against015Bucket?.total ?: 0).coerceAtLeast(0)
        val first15ForPct = parsePercentToDouble(for015Bucket?.percentage)
            ?: if (gfTotal > 0 && first15ForTotal > 0) round2((first15ForTotal * 100.0) / gfTotal) else 0.0
        val first15AgainstPct = parsePercentToDouble(against015Bucket?.percentage)
            ?: if (gaTotal > 0 && first15AgainstTotal > 0) round2((first15AgainstTotal * 100.0) / gaTotal) else 0.0

        val incoming = TeamEntity(
            id = teamId,
            name = name,
            shortName = existingTeam?.shortName?.ifBlank { buildShortName(name) } ?: buildShortName(name),
            league = dto.league?.name?.trim().orEmpty(),
            leagueRank = existingTeam?.leagueRank ?: 0,
            played = played,
            wins = wins,
            draws = draws,
            losses = losses,
            goalsFor = gfTotal,
            goalsAgainst = gaTotal,
            points = existingTeam?.points ?: (wins * 3 + draws),
            homeGoalsForAvg = round2(homeForAvg),
            homeGoalsAgainstAvg = round2(homeAgAvg),
            awayGoalsForAvg = round2(awayForAvg),
            awayGoalsAgainstAvg = round2(awayAgAvg),
            xgForAvg = round2(overallForAvg),
            xgAgainstAvg = round2(overallAgAvg),
            possessionAvg = 0.0,
            shotsOnTargetAvg = 0.0,
            cornersAvg = 0.0,
            cardsAvg = cardsAvg,
            kgVarPct = 0,
            over25Pct = 0,
            formString = normalizeApiForm(dto.form),
            country = dto.league?.country?.trim().orEmpty(),
            leagueId = dto.league?.id ?: 0,
            season = dto.league?.season ?: 0,
            logoUrl = teamInfo.logo.orEmpty(),
            first15GoalsForTotal = first15ForTotal,
            first15GoalsForPct = round2(first15ForPct),
            first15GoalsAgainstTotal = first15AgainstTotal,
            first15GoalsAgainstPct = round2(first15AgainstPct),
            hasFirst15MinuteStats = hasMinuteBreakdown
        )
        return mergeTeamEntity(existingTeam, incoming)
    }

    fun mapStandingsToTeams(wrapper: ApiStandingWrapperDto): List<TeamEntity> {
        val league = wrapper.league ?: return emptyList()
        val leagueName = league.name?.trim().orEmpty().ifBlank { "Lig" }
        val leagueId = league.id ?: 0
        val season = league.season ?: 0
        val country = league.country?.trim().orEmpty()

        return league.standings.flatten().mapNotNull { row ->
            val team = row.team ?: return@mapNotNull null
            val teamId = team.id?.toString() ?: return@mapNotNull null
            val name = team.name?.trim().orEmpty().ifBlank { return@mapNotNull null }

            val allPlayed = (row.all?.played ?: 0).coerceAtLeast(0)
            val allGf = row.all?.goals?.goalsFor ?: 0
            val allGa = row.all?.goals?.goalsAgainst ?: 0

            val homePlayed = (row.home?.played ?: 0).coerceAtLeast(0)
            val homeGf = row.home?.goals?.goalsFor ?: 0
            val homeGa = row.home?.goals?.goalsAgainst ?: 0

            val awayPlayed = (row.away?.played ?: 0).coerceAtLeast(0)
            val awayGf = row.away?.goals?.goalsFor ?: 0
            val awayGa = row.away?.goals?.goalsAgainst ?: 0

            val overallForAvg = if (allPlayed > 0) round2(allGf.toDouble() / allPlayed) else 0.0
            val overallAgAvg = if (allPlayed > 0) round2(allGa.toDouble() / allPlayed) else 0.0
            val homeForAvg = if (homePlayed > 0) round2(homeGf.toDouble() / homePlayed) else overallForAvg
            val homeAgAvg = if (homePlayed > 0) round2(homeGa.toDouble() / homePlayed) else overallAgAvg
            val awayForAvg = if (awayPlayed > 0) round2(awayGf.toDouble() / awayPlayed) else overallForAvg
            val awayAgAvg = if (awayPlayed > 0) round2(awayGa.toDouble() / awayPlayed) else overallAgAvg

            TeamEntity(
                id = teamId,
                name = name,
                shortName = buildShortName(name),
                league = leagueName,
                leagueRank = row.rank ?: 0,
                played = allPlayed,
                wins = row.all?.win ?: 0,
                draws = row.all?.draw ?: 0,
                losses = row.all?.lose ?: 0,
                goalsFor = allGf,
                goalsAgainst = allGa,
                points = row.points ?: 0,
                homeGoalsForAvg = homeForAvg,
                homeGoalsAgainstAvg = homeAgAvg,
                awayGoalsForAvg = awayForAvg,
                awayGoalsAgainstAvg = awayAgAvg,
                xgForAvg = overallForAvg,
                xgAgainstAvg = overallAgAvg,
                possessionAvg = 0.0,
                shotsOnTargetAvg = 0.0,
                cornersAvg = 0.0,
                cardsAvg = 0.0,
                kgVarPct = 0,
                over25Pct = 0,
                formString = normalizeApiForm(row.form),
                country = country,
                leagueId = leagueId,
                season = season,
                logoUrl = team.logo.orEmpty()
            )
        }
    }

    fun mapStandingsToEntries(
        wrapper: ApiStandingWrapperDto,
        nowMillis: Long = System.currentTimeMillis()
    ): List<StandingEntryEntity> {
        val league = wrapper.league ?: return emptyList()
        val leagueName = league.name?.trim().orEmpty().ifBlank { "Lig" }
        val leagueId = league.id ?: 0
        val season = league.season ?: 0
        val country = league.country?.trim().orEmpty()

        return league.standings.flatten().mapNotNull { row ->
            val team = row.team ?: return@mapNotNull null
            val teamId = team.id?.toString() ?: return@mapNotNull null
            val teamName = team.name?.trim().orEmpty().ifBlank { return@mapNotNull null }
            val groupName = row.group?.trim().orEmpty().ifBlank { leagueName }

            val allPlayed = (row.all?.played ?: 0).coerceAtLeast(0)
            val allWin = (row.all?.win ?: 0).coerceAtLeast(0)
            val allDraw = (row.all?.draw ?: 0).coerceAtLeast(0)
            val allLose = (row.all?.lose ?: 0).coerceAtLeast(0)
            val allGf = (row.all?.goals?.goalsFor ?: 0).coerceAtLeast(0)
            val allGa = (row.all?.goals?.goalsAgainst ?: 0).coerceAtLeast(0)

            val homePlayed = (row.home?.played ?: 0).coerceAtLeast(0)
            val homeWin = (row.home?.win ?: 0).coerceAtLeast(0)
            val homeDraw = (row.home?.draw ?: 0).coerceAtLeast(0)
            val homeLose = (row.home?.lose ?: 0).coerceAtLeast(0)
            val homeGf = (row.home?.goals?.goalsFor ?: 0).coerceAtLeast(0)
            val homeGa = (row.home?.goals?.goalsAgainst ?: 0).coerceAtLeast(0)

            val awayPlayed = (row.away?.played ?: 0).coerceAtLeast(0)
            val awayWin = (row.away?.win ?: 0).coerceAtLeast(0)
            val awayDraw = (row.away?.draw ?: 0).coerceAtLeast(0)
            val awayLose = (row.away?.lose ?: 0).coerceAtLeast(0)
            val awayGf = (row.away?.goals?.goalsFor ?: 0).coerceAtLeast(0)
            val awayGa = (row.away?.goals?.goalsAgainst ?: 0).coerceAtLeast(0)

            val safeRank = (row.rank ?: 0).coerceAtLeast(0)
            val safePoints = row.points ?: (allWin * 3 + allDraw)
            val safeDiff = row.goalsDiff ?: (allGf - allGa)

            StandingEntryEntity(
                id = "${leagueId}_${season}_${groupName}_$teamId",
                leagueId = leagueId,
                leagueName = leagueName,
                countryName = country,
                season = season,
                groupName = groupName,
                rank = safeRank,
                teamId = teamId,
                teamName = teamName,
                teamLogoUrl = team.logo.orEmpty(),
                points = safePoints,
                goalsDiff = safeDiff,
                form = normalizeApiForm(row.form),
                statusMove = row.status?.trim()?.lowercase(Locale.US).orEmpty().ifBlank { "same" },
                description = row.description?.trim().orEmpty(),
                allPlayed = allPlayed,
                allWin = allWin,
                allDraw = allDraw,
                allLose = allLose,
                allGoalsFor = allGf,
                allGoalsAgainst = allGa,
                homePlayed = homePlayed,
                homeWin = homeWin,
                homeDraw = homeDraw,
                homeLose = homeLose,
                homeGoalsFor = homeGf,
                homeGoalsAgainst = homeGa,
                awayPlayed = awayPlayed,
                awayWin = awayWin,
                awayDraw = awayDraw,
                awayLose = awayLose,
                awayGoalsFor = awayGf,
                awayGoalsAgainst = awayGa,
                updatedAtMillis = nowMillis
            )
        }
    }

    /**
     * Merges a newly fetched partial TeamEntity (e.g. from /teams venue info, /fixtures stub,
     * or /standings) with an existing Room TeamEntity so previously loaded stats/venue/percentages
     * are never overwritten by zeroed defaults.
     */
    fun mergeTeamEntity(existing: TeamEntity?, incoming: TeamEntity): TeamEntity {
        if (existing == null) return incoming
        val resolvedShort = when {
            incoming.shortName.isNotBlank() &&
                incoming.shortName != buildShortName(incoming.name) -> incoming.shortName
            existing.shortName.isNotBlank() -> existing.shortName
            else -> incoming.shortName
        }
        return existing.copy(
            name = incoming.name.ifBlank { existing.name },
            shortName = resolvedShort,
            league = incoming.league.ifBlank { existing.league },
            leagueRank = if (incoming.leagueRank > 0) incoming.leagueRank else existing.leagueRank,
            played = if (incoming.played > 0) incoming.played else existing.played,
            wins = if (incoming.played > 0) incoming.wins else existing.wins,
            draws = if (incoming.played > 0) incoming.draws else existing.draws,
            losses = if (incoming.played > 0) incoming.losses else existing.losses,
            goalsFor = if (incoming.played > 0) incoming.goalsFor else existing.goalsFor,
            goalsAgainst = if (incoming.played > 0) incoming.goalsAgainst else existing.goalsAgainst,
            points = if (incoming.played > 0) incoming.points else existing.points,
            homeGoalsForAvg = if (incoming.homeGoalsForAvg > 0.0) incoming.homeGoalsForAvg else existing.homeGoalsForAvg,
            homeGoalsAgainstAvg = if (incoming.homeGoalsAgainstAvg > 0.0) incoming.homeGoalsAgainstAvg else existing.homeGoalsAgainstAvg,
            awayGoalsForAvg = if (incoming.awayGoalsForAvg > 0.0) incoming.awayGoalsForAvg else existing.awayGoalsForAvg,
            awayGoalsAgainstAvg = if (incoming.awayGoalsAgainstAvg > 0.0) incoming.awayGoalsAgainstAvg else existing.awayGoalsAgainstAvg,
            xgForAvg = if (incoming.xgForAvg > 0.0) incoming.xgForAvg else existing.xgForAvg,
            xgAgainstAvg = if (incoming.xgAgainstAvg > 0.0) incoming.xgAgainstAvg else existing.xgAgainstAvg,
            possessionAvg = if (incoming.possessionAvg > 0.0) incoming.possessionAvg else existing.possessionAvg,
            shotsOnTargetAvg = if (incoming.shotsOnTargetAvg > 0.0) incoming.shotsOnTargetAvg else existing.shotsOnTargetAvg,
            cornersAvg = if (incoming.cornersAvg > 0.0) incoming.cornersAvg else existing.cornersAvg,
            cardsAvg = if (incoming.cardsAvg > 0.0) incoming.cardsAvg else existing.cardsAvg,
            kgVarPct = if (incoming.kgVarPct > 0) incoming.kgVarPct else existing.kgVarPct,
            over25Pct = if (incoming.over25Pct > 0) incoming.over25Pct else existing.over25Pct,
            formString = incoming.formString.ifBlank { existing.formString },
            country = incoming.country.ifBlank { existing.country },
            venueName = incoming.venueName.ifBlank { existing.venueName },
            venueCity = incoming.venueCity.ifBlank { existing.venueCity },
            founded = incoming.founded ?: existing.founded,
            leagueId = if (incoming.leagueId > 0) incoming.leagueId else existing.leagueId,
            season = if (incoming.season > 0) incoming.season else existing.season,
            logoUrl = incoming.logoUrl.ifBlank { existing.logoUrl },
            first15GoalsForTotal = if (incoming.hasFirst15MinuteStats) incoming.first15GoalsForTotal else existing.first15GoalsForTotal,
            first15GoalsForPct = if (incoming.hasFirst15MinuteStats) incoming.first15GoalsForPct else existing.first15GoalsForPct,
            first15GoalsAgainstTotal = if (incoming.hasFirst15MinuteStats) incoming.first15GoalsAgainstTotal else existing.first15GoalsAgainstTotal,
            first15GoalsAgainstPct = if (incoming.hasFirst15MinuteStats) incoming.first15GoalsAgainstPct else existing.first15GoalsAgainstPct,
            hasFirst15MinuteStats = incoming.hasFirst15MinuteStats || existing.hasFirst15MinuteStats
        )
    }

    /**
     * Derives real KG Var %, Over 2.5 %, and (when standings are absent) W/D/L, goal averages,
     * and form strictly from actual completed HistoricalMatchEntity records of the team.
     * Never fabricates values when no historical matches exist.
     */
    fun enrichTeamFromHistoricalMatches(
        team: TeamEntity,
        recentMatches: List<HistoricalMatchEntity>
    ): TeamEntity {
        val relevant = recentMatches
            .filter { it.homeTeamId == team.id || it.awayTeamId == team.id }
            .sortedByDescending { it.matchDate }
        if (relevant.isEmpty()) return team

        val count = relevant.size
        val kgCount = relevant.count { it.homeGoals > 0 && it.awayGoals > 0 }
        val over25Count = relevant.count { (it.homeGoals + it.awayGoals) >= 3 }
        val derivedKgPct = ((kgCount * 100.0) / count).roundToInt()
        val derivedOver25Pct = ((over25Count * 100.0) / count).roundToInt()

        var totalGf = 0
        var totalGa = 0
        var homeGames = 0
        var homeGf = 0
        var homeGa = 0
        var awayGames = 0
        var awayGf = 0
        var awayGa = 0
        var wins = 0
        var draws = 0
        var losses = 0

        val formTokens = mutableListOf<String>()
        relevant.forEach { m ->
            val isHome = m.homeTeamId == team.id
            val gf = if (isHome) m.homeGoals else m.awayGoals
            val ga = if (isHome) m.awayGoals else m.homeGoals
            totalGf += gf
            totalGa += ga
            if (isHome) {
                homeGames++
                homeGf += gf
                homeGa += ga
            } else {
                awayGames++
                awayGf += gf
                awayGa += ga
            }
            when {
                gf > ga -> {
                    wins++
                    if (formTokens.size < 5) formTokens.add("G")
                }
                gf == ga -> {
                    draws++
                    if (formTokens.size < 5) formTokens.add("B")
                }
                else -> {
                    losses++
                    if (formTokens.size < 5) formTokens.add("M")
                }
            }
        }

        val overallForAvg = round2(totalGf.toDouble() / count)
        val overallAgAvg = round2(totalGa.toDouble() / count)
        val computedHomeFor = if (homeGames > 0) round2(homeGf.toDouble() / homeGames) else overallForAvg
        val computedHomeAg = if (homeGames > 0) round2(homeGa.toDouble() / homeGames) else overallAgAvg
        val computedAwayFor = if (awayGames > 0) round2(awayGf.toDouble() / awayGames) else overallForAvg
        val computedAwayAg = if (awayGames > 0) round2(awayGa.toDouble() / awayGames) else overallAgAvg
        val derivedForm = formTokens.reversed().joinToString("-")

        val hasStandings = team.played > 0
        return team.copy(
            played = if (hasStandings) team.played else count,
            wins = if (hasStandings) team.wins else wins,
            draws = if (hasStandings) team.draws else draws,
            losses = if (hasStandings) team.losses else losses,
            goalsFor = if (hasStandings) team.goalsFor else totalGf,
            goalsAgainst = if (hasStandings) team.goalsAgainst else totalGa,
            points = if (hasStandings) team.points else (wins * 3 + draws),
            homeGoalsForAvg = if (team.homeGoalsForAvg > 0.0) team.homeGoalsForAvg else computedHomeFor,
            homeGoalsAgainstAvg = if (team.homeGoalsAgainstAvg > 0.0) team.homeGoalsAgainstAvg else computedHomeAg,
            awayGoalsForAvg = if (team.awayGoalsForAvg > 0.0) team.awayGoalsForAvg else computedAwayFor,
            awayGoalsAgainstAvg = if (team.awayGoalsAgainstAvg > 0.0) team.awayGoalsAgainstAvg else computedAwayAg,
            xgForAvg = if (team.xgForAvg > 0.0) team.xgForAvg else overallForAvg,
            xgAgainstAvg = if (team.xgAgainstAvg > 0.0) team.xgAgainstAvg else overallAgAvg,
            kgVarPct = if (team.kgVarPct > 0) team.kgVarPct else derivedKgPct,
            over25Pct = if (team.over25Pct > 0) team.over25Pct else derivedOver25Pct,
            formString = team.formString.ifBlank { derivedForm }
        )
    }

    fun deduplicateHistoricalMatches(
        existing: List<HistoricalMatchEntity>,
        incoming: List<HistoricalMatchEntity>
    ): List<HistoricalMatchEntity> {
        val seenKeys = existing.map { Triple(it.homeTeamId, it.awayTeamId, it.matchDate) }.toHashSet()
        return incoming.filter { item ->
            val key = Triple(item.homeTeamId, item.awayTeamId, item.matchDate)
            seenKeys.add(key)
        }
    }

    fun mapFixtureToHistorical(dto: ApiFixtureResponseDto): HistoricalMatchEntity? {
        val fix = dto.fixture ?: return null
        val short = fix.status?.shortCode?.trim()?.uppercase(Locale.US).orEmpty()
        if (short !in FINISHED_STATUS_CODES) return null

        val home = dto.teams?.home ?: return null
        val away = dto.teams.away ?: return null
        val homeId = home.id?.toString() ?: return null
        val awayId = away.id?.toString() ?: return null
        val homeGoals = dto.goals?.home ?: dto.score?.fulltime?.home ?: return null
        val awayGoals = dto.goals?.away ?: dto.score?.fulltime?.away ?: return null

        val dateStr = fix.date?.take(10)?.takeIf { it.length == 10 }
            ?: fix.timestamp?.takeIf { it > 0L }?.let {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Europe/Istanbul")
                }.format(Date(it * 1000L))
            }
            ?: ""

        return HistoricalMatchEntity(
            league = dto.league?.name.orEmpty(),
            matchDate = dateStr,
            homeTeamId = homeId,
            awayTeamId = awayId,
            homeTeamName = home.name.orEmpty(),
            awayTeamName = away.name.orEmpty(),
            homeGoals = homeGoals,
            awayGoals = awayGoals,
            htHomeGoals = dto.score?.halftime?.home ?: 0,
            htAwayGoals = dto.score?.halftime?.away ?: 0,
            homeXg = 0.0,
            awayXg = 0.0,
            totalCorners = 0,
            totalCards = 0,
            season = dto.league?.season?.toString().orEmpty()
        )
    }

    fun mapFixtureStatistics(
        match: MatchEntity,
        statsList: List<ApiFixtureStatsResponseDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): MatchStatisticsEntity? {
        if (statsList.isEmpty()) return null
        val homeStats = statsList.find { it.team?.id?.toString() == match.homeTeamId }
            ?: statsList.getOrNull(0)
        val awayStats = statsList.find { it.team?.id?.toString() == match.awayTeamId }
            ?: statsList.getOrNull(1)

        fun extractInt(dto: ApiFixtureStatsResponseDto?, vararg typeNames: String): Int {
            val raw = dto?.statistics?.firstOrNull { stat ->
                typeNames.any { name -> stat.type.equals(name, ignoreCase = true) }
            }?.value ?: return 0
            return when (raw) {
                is Number -> raw.toInt()
                is String -> raw.replace("%", "").replace(",", ".").trim().toDoubleOrNull()?.roundToInt() ?: 0
                else -> 0
            }
        }

        fun extractDouble(dto: ApiFixtureStatsResponseDto?, vararg typeNames: String): Double {
            val raw = dto?.statistics?.firstOrNull { stat ->
                typeNames.any { name -> stat.type.equals(name, ignoreCase = true) }
            }?.value ?: return 0.0
            return when (raw) {
                is Number -> round2(raw.toDouble())
                is String -> round2(raw.replace("%", "").replace(",", ".").trim().toDoubleOrNull() ?: 0.0)
                else -> 0.0
            }
        }

        return MatchStatisticsEntity(
            matchId = match.id,
            homePossessionPct = extractInt(homeStats, "Ball Possession"),
            awayPossessionPct = extractInt(awayStats, "Ball Possession"),
            homeShots = extractInt(homeStats, "Total Shots"),
            awayShots = extractInt(awayStats, "Total Shots"),
            homeShotsOnTarget = extractInt(homeStats, "Shots on Goal"),
            awayShotsOnTarget = extractInt(awayStats, "Shots on Goal"),
            homeXg = extractDouble(homeStats, "expected_goals", "Expected Goals"),
            awayXg = extractDouble(awayStats, "expected_goals", "Expected Goals"),
            homeBigChances = extractInt(homeStats, "Shots insidebox"),
            awayBigChances = extractInt(awayStats, "Shots insidebox"),
            homeCorners = extractInt(homeStats, "Corner Kicks"),
            awayCorners = extractInt(awayStats, "Corner Kicks"),
            homeFouls = extractInt(homeStats, "Fouls"),
            awayFouls = extractInt(awayStats, "Fouls"),
            homeYellowCards = extractInt(homeStats, "Yellow Cards"),
            awayYellowCards = extractInt(awayStats, "Yellow Cards"),
            homeRedCards = extractInt(homeStats, "Red Cards"),
            awayRedCards = extractInt(awayStats, "Red Cards"),
            homeDangerousAttacks = extractInt(homeStats, "Dangerous Attacks", "Attacks", "Total passes"),
            awayDangerousAttacks = extractInt(awayStats, "Dangerous Attacks", "Attacks", "Total passes"),
            refereeName = match.refereeName,
            refereeAvgCards = 0.0,
            stadiumName = listOf(match.venueName, match.venueCity).filter { it.isNotBlank() }.joinToString(", "),
            weatherSummary = match.round.ifBlank { match.statusShort },
            updatedAtMillis = nowMillis
        )
    }

    fun mapLineups(
        match: MatchEntity,
        dtos: List<ApiLineupResponseDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MatchLineupEntity> {
        return dtos.mapNotNull { dto ->
            val team = dto.team ?: return@mapNotNull null
            val teamId = team.id?.toString() ?: return@mapNotNull null
            val startXi = dto.startXI.mapNotNull { w ->
                val p = w.player ?: return@mapNotNull null
                val pName = p.name?.trim().orEmpty().ifBlank { return@mapNotNull null }
                "${p.number ?: 0}|$pName|${p.pos.orEmpty()}"
            }.joinToString("\n")
            val subs = dto.substitutes.mapNotNull { w ->
                val p = w.player ?: return@mapNotNull null
                val pName = p.name?.trim().orEmpty().ifBlank { return@mapNotNull null }
                "${p.number ?: 0}|$pName|${p.pos.orEmpty()}"
            }.joinToString("\n")

            MatchLineupEntity(
                id = "${match.id}_$teamId",
                matchId = match.id,
                teamId = teamId,
                teamName = team.name.orEmpty(),
                isHome = teamId == match.homeTeamId,
                formation = dto.formation.orEmpty(),
                coachName = dto.coach?.name.orEmpty(),
                startXiSerialized = startXi,
                substitutesSerialized = subs,
                updatedAtMillis = nowMillis
            )
        }
    }

    fun mapInjuries(
        matchId: String,
        dtos: List<ApiInjuryResponseDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MatchInjuryEntity> {
        return dtos.mapNotNull { dto ->
            val player = dto.player ?: return@mapNotNull null
            val playerName = player.name?.trim().orEmpty().ifBlank { return@mapNotNull null }
            MatchInjuryEntity(
                matchId = matchId,
                teamId = dto.team?.id?.toString().orEmpty(),
                teamName = dto.team?.name.orEmpty(),
                playerName = playerName,
                reason = player.reason.orEmpty(),
                type = player.type.orEmpty(),
                fixtureDate = dto.fixture?.date?.take(10).orEmpty(),
                updatedAtMillis = nowMillis
            )
        }
    }

    fun mapPrediction(
        matchId: String,
        dto: ApiPredictionResponseDto,
        nowMillis: Long = System.currentTimeMillis()
    ): ApiPredictionEntity? {
        val pred = dto.predictions ?: return null
        val comp = dto.comparison
        return ApiPredictionEntity(
            matchId = matchId,
            winnerTeamName = pred.winner?.name.orEmpty(),
            winnerComment = pred.winner?.comment.orEmpty(),
            winOrDraw = pred.winOrDraw ?: false,
            underOverAdvice = pred.underOver.orEmpty(),
            goalsHomeAdvice = pred.goals?.home.orEmpty(),
            goalsAwayAdvice = pred.goals?.away.orEmpty(),
            adviceText = pred.advice.orEmpty(),
            homeWinPct = pred.percent?.home.orEmpty(),
            drawPct = pred.percent?.draw.orEmpty(),
            awayWinPct = pred.percent?.away.orEmpty(),
            formHomePct = comp?.form?.home.orEmpty(),
            formAwayPct = comp?.form?.away.orEmpty(),
            attackHomePct = comp?.att?.home.orEmpty(),
            attackAwayPct = comp?.att?.away.orEmpty(),
            defenseHomePct = comp?.def?.home.orEmpty(),
            defenseAwayPct = comp?.def?.away.orEmpty(),
            updatedAtMillis = nowMillis
        )
    }

    fun mapPreMatchOdds(
        responseDto: ApiOddsResponseDto,
        existingOdds: List<BookmakerOddsEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BookmakerOddsEntity> {
        val matchId = responseDto.fixture?.id?.toString() ?: return emptyList()
        val existingByKey = existingOdds.associateBy { Triple(it.bookmaker, it.marketCategory, it.outcomeKey) }
        val result = mutableListOf<BookmakerOddsEntity>()

        responseDto.bookmakers.take(3).forEach { bk ->
            val bookmakerName = bk.name?.trim().orEmpty().ifBlank { return@forEach }
            bk.bets.forEach { bet ->
                val betName = bet.name.orEmpty()
                bet.values.forEach { v ->
                    val rawVal = v.value?.toString()?.trim().orEmpty()
                    val oddVal = parseDoubleOdd(v.odd) ?: return@forEach
                    if (oddVal < 1.01) return@forEach

                    val mapped = mapApiBetOutcome(bet.id, betName, rawVal) ?: return@forEach
                    val (category, title, outcomeKey) = mapped
                    val prev = existingByKey[Triple(bookmakerName, category, outcomeKey)]
                    result.add(
                        BookmakerOddsEntity(
                            matchId = matchId,
                            bookmaker = bookmakerName,
                            marketCategory = category,
                            marketTitle = title,
                            outcomeKey = outcomeKey,
                            odds = round2(oddVal),
                            previousOdds = prev?.odds ?: round2(oddVal),
                            openingOdds = prev?.openingOdds ?: round2(oddVal),
                            updatedAtMillis = nowMillis
                        )
                    )
                }
            }
        }
        return result.distinctBy { Triple(it.bookmaker, it.marketCategory, it.outcomeKey) }
    }

    fun mapLiveOdds(
        responseDto: ApiLiveOddsResponseDto,
        existingOdds: List<BookmakerOddsEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BookmakerOddsEntity> {
        val matchId = responseDto.fixture?.id?.toString() ?: return emptyList()
        val sourceName = "API-Football Canlı"
        val existingByKey = existingOdds.associateBy { Triple(it.bookmaker, it.marketCategory, it.outcomeKey) }
        val result = mutableListOf<BookmakerOddsEntity>()

        responseDto.odds.forEach { bet ->
            val betName = bet.name.orEmpty()
            bet.values.forEach { v ->
                if (v.suspended == true) return@forEach
                val rawVal = if (!v.handicap.isNullOrBlank()) {
                    "${v.value.orEmpty()} ${v.handicap}".trim()
                } else {
                    v.value.orEmpty().trim()
                }
                val oddVal = parseDoubleOdd(v.odd) ?: return@forEach
                if (oddVal < 1.01) return@forEach

                val mapped = mapApiBetOutcome(bet.id, betName, rawVal) ?: return@forEach
                val (category, title, outcomeKey) = mapped
                val prev = existingByKey[Triple(sourceName, category, outcomeKey)]
                result.add(
                    BookmakerOddsEntity(
                        matchId = matchId,
                        bookmaker = sourceName,
                        marketCategory = category,
                        marketTitle = title,
                        outcomeKey = outcomeKey,
                        odds = round2(oddVal),
                        previousOdds = prev?.odds ?: round2(oddVal),
                        openingOdds = prev?.openingOdds ?: round2(oddVal),
                        updatedAtMillis = nowMillis
                    )
                )
            }
        }
        return result.distinctBy { Triple(it.bookmaker, it.marketCategory, it.outcomeKey) }
    }

    fun mapFixtureEvents(
        matchId: String,
        dtos: List<ApiFixtureEventResponseDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MatchEventEntity> {
        return dtos.mapNotNull { dto ->
            val type = dto.type?.trim().orEmpty().ifBlank { return@mapNotNull null }
            val elapsed = (dto.time?.elapsed ?: 0).coerceAtLeast(0)
            val extra = (dto.time?.extra ?: 0).coerceAtLeast(0)
            MatchEventEntity(
                matchId = matchId,
                teamId = dto.team?.id?.toString().orEmpty(),
                teamName = dto.team?.name?.trim().orEmpty(),
                playerId = dto.player?.id?.toString().orEmpty(),
                playerName = dto.player?.name?.trim().orEmpty(),
                assistId = dto.assist?.id?.toString().orEmpty(),
                assistName = dto.assist?.name?.trim().orEmpty(),
                elapsedMinute = elapsed,
                extraMinute = extra,
                eventType = type,
                detail = dto.detail?.trim().orEmpty(),
                comments = dto.comments?.trim().orEmpty(),
                updatedAtMillis = nowMillis
            )
        }
    }

    fun mapTeamSeasonStats(
        dto: ApiTeamStatsResponseDto,
        nowMillis: Long = System.currentTimeMillis()
    ): TeamSeasonStatsEntity? {
        val teamId = dto.team?.id?.toString() ?: return null
        val teamName = dto.team.name?.trim().orEmpty().ifBlank { return null }
        val leagueId = dto.league?.id ?: 0
        val season = dto.league?.season ?: 0
        if (leagueId <= 0 || season <= 0) return null

        val played = (dto.fixtures?.played?.total ?: 0).coerceAtLeast(0)
        val gfTotal = (dto.goals?.goalsFor?.total?.total ?: 0).coerceAtLeast(0)
        val gaTotal = (dto.goals?.goalsAgainst?.total?.total ?: 0).coerceAtLeast(0)
        val gfAvg = dto.goals?.goalsFor?.average?.total?.replace(",", ".")?.toDoubleOrNull()
            ?: if (played > 0) round2(gfTotal.toDouble() / played) else 0.0
        val gaAvg = dto.goals?.goalsAgainst?.average?.total?.replace(",", ".")?.toDoubleOrNull()
            ?: if (played > 0) round2(gaTotal.toDouble() / played) else 0.0

        val for015 = dto.goals?.goalsFor?.minute?.get("0-15")
        val ag015 = dto.goals?.goalsAgainst?.minute?.get("0-15")
        val f15For = (for015?.total ?: 0).coerceAtLeast(0)
        val f15Ag = (ag015?.total ?: 0).coerceAtLeast(0)
        val f15ForPct = parsePercentToDouble(for015?.percentage)
            ?: if (gfTotal > 0 && f15For > 0) round2((f15For * 100.0) / gfTotal) else 0.0
        val f15AgPct = parsePercentToDouble(ag015?.percentage)
            ?: if (gaTotal > 0 && f15Ag > 0) round2((f15Ag * 100.0) / gaTotal) else 0.0

        val yellowTotal = dto.cards?.yellow?.values?.sumOf { it?.total ?: 0 } ?: 0
        val redTotal = dto.cards?.red?.values?.sumOf { it?.total ?: 0 } ?: 0
        val preferredFormation = dto.lineups
            .maxByOrNull { it.played ?: 0 }
            ?.formation
            ?.trim()
            .orEmpty()

        return TeamSeasonStatsEntity(
            id = "${leagueId}_${season}_$teamId",
            leagueId = leagueId,
            leagueName = dto.league?.name?.trim().orEmpty(),
            season = season,
            teamId = teamId,
            teamName = teamName,
            form = normalizeApiForm(dto.form),
            playedTotal = played,
            winsTotal = (dto.fixtures?.wins?.total ?: 0).coerceAtLeast(0),
            drawsTotal = (dto.fixtures?.draws?.total ?: 0).coerceAtLeast(0),
            losesTotal = (dto.fixtures?.loses?.total ?: 0).coerceAtLeast(0),
            goalsForTotal = gfTotal,
            goalsAgainstTotal = gaTotal,
            goalsForAvgTotal = round2(gfAvg),
            goalsAgainstAvgTotal = round2(gaAvg),
            cleanSheetHome = (dto.cleanSheet?.home ?: 0).coerceAtLeast(0),
            cleanSheetAway = (dto.cleanSheet?.away ?: 0).coerceAtLeast(0),
            cleanSheetTotal = (dto.cleanSheet?.total ?: 0).coerceAtLeast(0),
            failedToScoreHome = (dto.failedToScore?.home ?: 0).coerceAtLeast(0),
            failedToScoreAway = (dto.failedToScore?.away ?: 0).coerceAtLeast(0),
            failedToScoreTotal = (dto.failedToScore?.total ?: 0).coerceAtLeast(0),
            biggestWinHome = dto.biggest?.wins?.home?.trim().orEmpty(),
            biggestWinAway = dto.biggest?.wins?.away?.trim().orEmpty(),
            biggestLoseHome = dto.biggest?.loses?.home?.trim().orEmpty(),
            biggestLoseAway = dto.biggest?.loses?.away?.trim().orEmpty(),
            winStreak = (dto.biggest?.streak?.wins ?: 0).coerceAtLeast(0),
            drawStreak = (dto.biggest?.streak?.draws ?: 0).coerceAtLeast(0),
            loseStreak = (dto.biggest?.streak?.loses ?: 0).coerceAtLeast(0),
            penaltyScoredTotal = (dto.penalty?.scored?.total ?: 0).coerceAtLeast(0),
            penaltyMissedTotal = (dto.penalty?.missed?.total ?: 0).coerceAtLeast(0),
            preferredFormation = preferredFormation,
            yellowCardsTotal = yellowTotal,
            redCardsTotal = redTotal,
            first15GoalsForTotal = f15For,
            first15GoalsForPct = round2(f15ForPct),
            first15GoalsAgainstTotal = f15Ag,
            first15GoalsAgainstPct = round2(f15AgPct),
            updatedAtMillis = nowMillis
        )
    }

    // endregion

    // region Normalization & Helpers

    private fun mapApiBetOutcome(
        betId: Int?,
        betName: String,
        rawValue: String
    ): Triple<String, String, String>? {
        val nameLower = betName.lowercase(Locale.US)
        val valLower = rawValue.lowercase(Locale.US).replace(Regex("\\s+"), " ").trim()
        val isHalfSpecific = nameLower.contains("first half") ||
            nameLower.contains("second half") ||
            nameLower.contains("1st half") ||
            nameLower.contains("2nd half")

        return when {
            !isHalfSpecific && (betId == 1 || nameLower.contains("match winner") || nameLower == "1x2") -> {
                val key = when (valLower) {
                    "home", "1" -> "1"
                    "draw", "x" -> "X"
                    "away", "2" -> "2"
                    else -> return null
                }
                Triple("MS", "Maç Sonucu (1-X-2)", key)
            }

            !isHalfSpecific && (betId == 5 || nameLower.contains("goals over/under") || nameLower.contains("over/under line")) -> {
                val key = when (valLower) {
                    "over 2.5", "2.5 over" -> "2.5 Üst"
                    "under 2.5", "2.5 under" -> "2.5 Alt"
                    "over 1.5", "1.5 over" -> "1.5 Üst"
                    "under 1.5", "1.5 under" -> "1.5 Alt"
                    "over 3.5", "3.5 over" -> "3.5 Üst"
                    "under 3.5", "3.5 under" -> "3.5 Alt"
                    else -> return null
                }
                val title = when {
                    key.startsWith("1.5") -> "Toplam Gol 1.5 Alt/Üst"
                    key.startsWith("3.5") -> "Toplam Gol 3.5 Alt/Üst"
                    else -> "Toplam Gol 2.5 Alt/Üst"
                }
                Triple("ALT_UST", title, key)
            }

            !isHalfSpecific && (betId == 8 || nameLower.contains("both teams score")) -> {
                val key = when (valLower) {
                    "yes" -> "KG Var"
                    "no" -> "KG Yok"
                    else -> return null
                }
                Triple("KG", "Karşılıklı Gol (KG)", key)
            }

            !isHalfSpecific && (betId == 12 || nameLower.contains("double chance")) -> {
                val key = when (valLower) {
                    "home/draw", "1x" -> "1X"
                    "home/away", "12" -> "12"
                    "draw/away", "x2" -> "X2"
                    else -> return null
                }
                Triple("CIFTE_SANS", "Çifte Şans", key)
            }

            betId == 7 || nameLower.contains("ht/ft") -> {
                val key = when (valLower) {
                    "home/home" -> "1/1"
                    "draw/home" -> "X/1"
                    "away/home" -> "2/1"
                    "home/draw" -> "1/X"
                    "draw/draw" -> "X/X"
                    "away/draw" -> "2/X"
                    "home/away" -> "1/2"
                    "draw/away" -> "X/2"
                    "away/away" -> "2/2"
                    else -> return null
                }
                Triple("IY_MS", "İlk Yarı / Maç Sonucu", key)
            }

            betId == 9 || nameLower.contains("european handicap") || nameLower.contains("handicap result") -> {
                val key = when {
                    valLower.startsWith("home -1") || valLower == "home (-1)" -> "H1 (-1)"
                    valLower.startsWith("draw -1") || valLower == "draw (-1)" -> "HX (-1)"
                    valLower.startsWith("away +1") || valLower == "away (+1)" -> "H2 (+1)"
                    else -> return null
                }
                Triple("HANDIKAP", "Avrupa Handikap (-1 / +1)", key)
            }

            betId == 16 || nameLower.contains("first team to score") -> {
                val key = when (valLower) {
                    "home" -> "Ev Sahibi"
                    "away" -> "Deplasman"
                    else -> return null
                }
                Triple("ILK_GOL", "İlk Golü Hangi Takım Atar", key)
            }

            betId == 14 || nameLower.contains("odd/even") -> {
                val key = when (valLower) {
                    "odd" -> "Tek"
                    "even" -> "Çift"
                    else -> return null
                }
                Triple("TEK_CIFT", "Toplam Gol Tek / Çift", key)
            }

            betId == 45 || nameLower.contains("corners over") -> {
                val key = when (valLower) {
                    "over 9.5" -> "Korner 9.5 Üst"
                    "under 9.5" -> "Korner 9.5 Alt"
                    else -> return null
                }
                Triple("KORNER", "Toplam Korner 9.5 Alt/Üst", key)
            }

            betId == 80 || nameLower.contains("cards over") -> {
                val key = when (valLower) {
                    "over 4.5" -> "Kart 4.5 Üst"
                    "under 4.5" -> "Kart 4.5 Alt"
                    else -> return null
                }
                Triple("KART", "Toplam Kart 4.5 Alt/Üst", key)
            }

            betId == 10 || nameLower.contains("exact score") -> {
                val normalized = rawValue.replace(":", "-").trim()
                if (normalized in setOf("1-0", "2-0", "2-1", "1-1", "0-0", "1-2", "2-2", "3-1")) {
                    Triple("SKOR", "Kesin Maç Skoru", normalized)
                } else null
            }

            else -> null
        }
    }

    fun normalizeApiForm(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank()) return ""
        val tokens = if (cleaned.contains("-")) {
            cleaned.split("-").map { it.trim().uppercase(Locale.US) }
        } else {
            cleaned.takeLast(5).map { it.uppercaseChar().toString() }
        }
        return tokens.mapNotNull { t ->
            when (t) {
                "W", "G" -> "G"
                "D", "B" -> "B"
                "L", "M" -> "M"
                else -> null
            }
        }.joinToString("-")
    }

    fun buildShortName(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.isEmpty() -> "TKM"
            words.size == 1 -> words[0].take(3).uppercase(Locale.US)
            else -> words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
        }
    }

    fun parsePercentToDouble(raw: String?): Double? {
        val cleaned = raw?.replace("%", "")?.replace(",", ".")?.trim().orEmpty()
        if (cleaned.isBlank()) return null
        return cleaned.toDoubleOrNull()?.coerceIn(0.0, 100.0)
    }

    private fun parseIsoDateToMillis(rawDate: String): Long? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(rawDate.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun parseDoubleOdd(raw: Any?): Double? = when (raw) {
        is Number -> raw.toDouble()
        is String -> raw.replace(",", ".").trim().toDoubleOrNull()
        else -> null
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

    // endregion
}
