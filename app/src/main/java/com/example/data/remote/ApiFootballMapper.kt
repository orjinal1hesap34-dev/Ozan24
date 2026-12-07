package com.example.data.remote

import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LeagueEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchEventEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.TeamEntity
import com.example.data.local.TeamSeasonStatsEntity
import com.example.data.mapper.DataMapper
import okhttp3.Headers

data class RateLimitInfo(
    val remaining: Int?,
    val limit: Int?
)

/**
 * Compatibility facade forwarding API-Football DTO mapping calls to [DataMapper].
 */
object ApiFootballMapper {

    fun extractRateLimit(headers: Headers): RateLimitInfo =
        DataMapper.extractRateLimit(headers)

    fun extractErrors(errors: Any?): List<String> =
        DataMapper.extractErrors(errors)

    fun parseStatusPayload(rawJson: String): Pair<ApiStatusPayloadDto?, List<String>> =
        DataMapper.parseStatusPayload(rawJson)

    fun mapLeague(dto: ApiLeagueResponseDto, nowMillis: Long): LeagueEntity? =
        DataMapper.mapLeague(dto, nowMillis)

    fun mapFixtureToMatch(
        dto: ApiFixtureResponseDto,
        existingWatchlisted: Boolean = false
    ): MatchEntity? = DataMapper.mapFixtureToMatch(dto, existingWatchlisted)

    fun mapFixtureToTeamStubs(dto: ApiFixtureResponseDto): List<TeamEntity> =
        DataMapper.mapFixtureToTeamStubs(dto)

    fun mapStandingsToTeams(wrapper: ApiStandingWrapperDto): List<TeamEntity> =
        DataMapper.mapStandingsToTeams(wrapper)

    fun mapFixtureToHistorical(dto: ApiFixtureResponseDto): HistoricalMatchEntity? =
        DataMapper.mapFixtureToHistorical(dto)

    fun mapFixtureStatistics(
        match: MatchEntity,
        statsList: List<ApiFixtureStatsResponseDto>,
        nowMillis: Long
    ): MatchStatisticsEntity? = DataMapper.mapFixtureStatistics(match, statsList, nowMillis)

    fun mapLineups(
        match: MatchEntity,
        dtos: List<ApiLineupResponseDto>,
        nowMillis: Long
    ): List<MatchLineupEntity> = DataMapper.mapLineups(match, dtos, nowMillis)

    fun mapInjuries(
        matchId: String,
        dtos: List<ApiInjuryResponseDto>,
        nowMillis: Long
    ): List<MatchInjuryEntity> = DataMapper.mapInjuries(matchId, dtos, nowMillis)

    fun mapPrediction(
        matchId: String,
        dto: ApiPredictionResponseDto,
        nowMillis: Long
    ): ApiPredictionEntity? = DataMapper.mapPrediction(matchId, dto, nowMillis)

    fun mapPreMatchOdds(
        responseDto: ApiOddsResponseDto,
        existingOdds: List<BookmakerOddsEntity>,
        nowMillis: Long
    ): List<BookmakerOddsEntity> = DataMapper.mapPreMatchOdds(responseDto, existingOdds, nowMillis)

    fun mapLiveOdds(
        responseDto: ApiLiveOddsResponseDto,
        existingOdds: List<BookmakerOddsEntity>,
        nowMillis: Long
    ): List<BookmakerOddsEntity> = DataMapper.mapLiveOdds(responseDto, existingOdds, nowMillis)

    fun mapFixtureEvents(
        matchId: String,
        dtos: List<ApiFixtureEventResponseDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MatchEventEntity> = DataMapper.mapFixtureEvents(matchId, dtos, nowMillis)

    fun mapTeamSeasonStats(
        dto: ApiTeamStatsResponseDto,
        nowMillis: Long = System.currentTimeMillis()
    ): TeamSeasonStatsEntity? = DataMapper.mapTeamSeasonStats(dto, nowMillis)

    fun normalizeApiForm(raw: String?): String =
        DataMapper.normalizeApiForm(raw)

    fun buildShortName(name: String): String =
        DataMapper.buildShortName(name)
}
