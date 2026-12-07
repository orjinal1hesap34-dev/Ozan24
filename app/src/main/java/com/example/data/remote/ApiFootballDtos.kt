package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiFootballEnvelope<T>(
    @Json(name = "get") val endpoint: String? = null,
    @Json(name = "parameters") val parameters: Map<String, Any?>? = null,
    @Json(name = "errors") val errors: Any? = null,
    @Json(name = "results") val results: Int = 0,
    @Json(name = "paging") val paging: ApiPagingDto? = null,
    @Json(name = "response") val response: List<T> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiPagingDto(
    @Json(name = "current") val current: Int = 1,
    @Json(name = "total") val total: Int = 1
)

// /status
@JsonClass(generateAdapter = true)
data class ApiStatusEnvelope(
    @Json(name = "get") val endpoint: String? = null,
    @Json(name = "parameters") val parameters: Map<String, Any?>? = null,
    @Json(name = "errors") val errors: Any? = null,
    @Json(name = "results") val results: Int = 0,
    @Json(name = "paging") val paging: ApiPagingDto? = null,
    @Json(name = "response") val response: Any? = null
)

@JsonClass(generateAdapter = true)
data class ApiStatusPayloadDto(
    @Json(name = "account") val account: ApiStatusAccountDto? = null,
    @Json(name = "subscription") val subscription: ApiStatusSubscriptionDto? = null,
    @Json(name = "requests") val requests: ApiStatusRequestsDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiStatusAccountDto(
    @Json(name = "firstname") val firstName: String? = null,
    @Json(name = "email") val email: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiStatusSubscriptionDto(
    @Json(name = "plan") val plan: String? = null,
    @Json(name = "active") val active: Boolean? = null,
    @Json(name = "end") val end: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiStatusRequestsDto(
    @Json(name = "current") val current: Int? = null,
    @Json(name = "limit_day") val limitDay: Int? = null
)

// /leagues
@JsonClass(generateAdapter = true)
data class ApiLeagueResponseDto(
    @Json(name = "league") val league: ApiLeagueInfoDto? = null,
    @Json(name = "country") val country: ApiCountryDto? = null,
    @Json(name = "seasons") val seasons: List<ApiSeasonDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiLeagueInfoDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "logo") val logo: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiCountryDto(
    @Json(name = "name") val name: String? = null,
    @Json(name = "code") val code: String? = null,
    @Json(name = "flag") val flag: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiSeasonDto(
    @Json(name = "year") val year: Int? = null,
    @Json(name = "start") val start: String? = null,
    @Json(name = "end") val end: String? = null,
    @Json(name = "current") val current: Boolean = false,
    @Json(name = "coverage") val coverage: ApiSeasonCoverageDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiSeasonCoverageDto(
    @Json(name = "fixtures") val fixtures: ApiSeasonFixturesCoverageDto? = null,
    @Json(name = "standings") val standings: Boolean? = null,
    @Json(name = "players") val players: Boolean? = null,
    @Json(name = "top_scorers") val topScorers: Boolean? = null,
    @Json(name = "top_assists") val topAssists: Boolean? = null,
    @Json(name = "top_cards") val topCards: Boolean? = null,
    @Json(name = "injuries") val injuries: Boolean? = null,
    @Json(name = "predictions") val predictions: Boolean? = null,
    @Json(name = "odds") val odds: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ApiSeasonFixturesCoverageDto(
    @Json(name = "events") val events: Boolean? = null,
    @Json(name = "lineups") val lineups: Boolean? = null,
    @Json(name = "statistics_fixtures") val statisticsFixtures: Boolean? = null,
    @Json(name = "statistics_players") val statisticsPlayers: Boolean? = null
)

// /teams
@JsonClass(generateAdapter = true)
data class ApiTeamInfoResponseDto(
    @Json(name = "team") val team: ApiTeamDetailDto? = null,
    @Json(name = "venue") val venue: ApiVenueDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamDetailDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "code") val code: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "founded") val founded: Int? = null,
    @Json(name = "logo") val logo: String? = null,
    @Json(name = "national") val national: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ApiVenueDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "address") val address: String? = null,
    @Json(name = "capacity") val capacity: Int? = null,
    @Json(name = "surface") val surface: String? = null,
    @Json(name = "image") val image: String? = null
)

// /teams/statistics (note: response is a JSON object, not array)
@JsonClass(generateAdapter = true)
data class ApiTeamStatsResponseDto(
    @Json(name = "league") val league: ApiFixtureLeagueDto? = null,
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "form") val form: String? = null,
    @Json(name = "fixtures") val fixtures: ApiTeamStatsFixturesDto? = null,
    @Json(name = "goals") val goals: ApiTeamStatsGoalsDto? = null,
    @Json(name = "cards") val cards: ApiTeamStatsCardsDto? = null,
    @Json(name = "clean_sheet") val cleanSheet: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "failed_to_score") val failedToScore: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "biggest") val biggest: ApiTeamStatsBiggestDto? = null,
    @Json(name = "penalty") val penalty: ApiTeamStatsPenaltyDto? = null,
    @Json(name = "lineups") val lineups: List<ApiTeamStatsLineupUsageDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsBiggestDto(
    @Json(name = "streak") val streak: ApiTeamStatsStreakDto? = null,
    @Json(name = "wins") val wins: ApiHomeAwayStringDto? = null,
    @Json(name = "loses") val loses: ApiHomeAwayStringDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsStreakDto(
    @Json(name = "wins") val wins: Int? = null,
    @Json(name = "draws") val draws: Int? = null,
    @Json(name = "loses") val loses: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiHomeAwayStringDto(
    @Json(name = "home") val home: String? = null,
    @Json(name = "away") val away: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsPenaltyDto(
    @Json(name = "scored") val scored: ApiTeamStatsMinuteBucketDto? = null,
    @Json(name = "missed") val missed: ApiTeamStatsMinuteBucketDto? = null,
    @Json(name = "total") val total: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsLineupUsageDto(
    @Json(name = "formation") val formation: String? = null,
    @Json(name = "played") val played: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsFixturesDto(
    @Json(name = "played") val played: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "wins") val wins: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "draws") val draws: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "loses") val loses: ApiHomeAwayTotalIntDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiHomeAwayTotalIntDto(
    @Json(name = "home") val home: Int? = null,
    @Json(name = "away") val away: Int? = null,
    @Json(name = "total") val total: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsGoalsDto(
    @Json(name = "for") val goalsFor: ApiTeamStatsGoalSideDto? = null,
    @Json(name = "against") val goalsAgainst: ApiTeamStatsGoalSideDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsGoalSideDto(
    @Json(name = "total") val total: ApiHomeAwayTotalIntDto? = null,
    @Json(name = "average") val average: ApiHomeAwayTotalStringDto? = null,
    @Json(name = "minute") val minute: Map<String, ApiTeamStatsMinuteBucketDto?>? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsMinuteBucketDto(
    @Json(name = "total") val total: Int? = null,
    @Json(name = "percentage") val percentage: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiHomeAwayTotalStringDto(
    @Json(name = "home") val home: String? = null,
    @Json(name = "away") val away: String? = null,
    @Json(name = "total") val total: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsCardsDto(
    @Json(name = "yellow") val yellow: Map<String, ApiTeamStatsCardBucketDto?>? = null,
    @Json(name = "red") val red: Map<String, ApiTeamStatsCardBucketDto?>? = null
)

@JsonClass(generateAdapter = true)
data class ApiTeamStatsCardBucketDto(
    @Json(name = "total") val total: Int? = null
)

// /fixtures & /fixtures/headtohead
@JsonClass(generateAdapter = true)
data class ApiFixtureResponseDto(
    @Json(name = "fixture") val fixture: ApiFixtureMetaDto? = null,
    @Json(name = "league") val league: ApiFixtureLeagueDto? = null,
    @Json(name = "teams") val teams: ApiFixtureTeamsDto? = null,
    @Json(name = "goals") val goals: ApiScorePairDto? = null,
    @Json(name = "score") val score: ApiScoreBreakdownDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixtureMetaDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "referee") val referee: String? = null,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "date") val date: String? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "periods") val periods: ApiFixturePeriodsDto? = null,
    @Json(name = "venue") val venue: ApiVenueDto? = null,
    @Json(name = "status") val status: ApiFixtureStatusDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixturePeriodsDto(
    @Json(name = "first") val first: Long? = null,
    @Json(name = "second") val second: Long? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixtureStatusDto(
    @Json(name = "long") val longName: String? = null,
    @Json(name = "short") val shortCode: String? = null,
    @Json(name = "elapsed") val elapsed: Int? = null,
    @Json(name = "extra") val extra: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixtureLeagueDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "logo") val logo: String? = null,
    @Json(name = "flag") val flag: String? = null,
    @Json(name = "season") val season: Int? = null,
    @Json(name = "round") val round: String? = null,
    @Json(name = "standings") val standings: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixtureTeamsDto(
    @Json(name = "home") val home: ApiFixtureTeamSideDto? = null,
    @Json(name = "away") val away: ApiFixtureTeamSideDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiFixtureTeamSideDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "logo") val logo: String? = null,
    @Json(name = "winner") val winner: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ApiScorePairDto(
    @Json(name = "home") val home: Int? = null,
    @Json(name = "away") val away: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiScoreBreakdownDto(
    @Json(name = "halftime") val halftime: ApiScorePairDto? = null,
    @Json(name = "fulltime") val fulltime: ApiScorePairDto? = null,
    @Json(name = "extratime") val extratime: ApiScorePairDto? = null,
    @Json(name = "penalty") val penalty: ApiScorePairDto? = null
)

// /standings
@JsonClass(generateAdapter = true)
data class ApiStandingWrapperDto(
    @Json(name = "league") val league: ApiStandingLeagueDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiStandingLeagueDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "logo") val logo: String? = null,
    @Json(name = "season") val season: Int? = null,
    @Json(name = "standings") val standings: List<List<ApiStandingRowDto>> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiStandingRowDto(
    @Json(name = "rank") val rank: Int? = null,
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "points") val points: Int? = null,
    @Json(name = "goalsDiff") val goalsDiff: Int? = null,
    @Json(name = "group") val group: String? = null,
    @Json(name = "form") val form: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "all") val all: ApiStandingRecordDto? = null,
    @Json(name = "home") val home: ApiStandingRecordDto? = null,
    @Json(name = "away") val away: ApiStandingRecordDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiStandingRecordDto(
    @Json(name = "played") val played: Int? = null,
    @Json(name = "win") val win: Int? = null,
    @Json(name = "draw") val draw: Int? = null,
    @Json(name = "lose") val lose: Int? = null,
    @Json(name = "goals") val goals: ApiStandingGoalsDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiStandingGoalsDto(
    @Json(name = "for") val goalsFor: Int? = null,
    @Json(name = "against") val goalsAgainst: Int? = null
)

// /fixtures/statistics
@JsonClass(generateAdapter = true)
data class ApiFixtureStatsResponseDto(
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "statistics") val statistics: List<ApiStatisticItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiStatisticItemDto(
    @Json(name = "type") val type: String? = null,
    @Json(name = "value") val value: Any? = null
)

// /fixtures/lineups
@JsonClass(generateAdapter = true)
data class ApiLineupResponseDto(
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "coach") val coach: ApiCoachDto? = null,
    @Json(name = "formation") val formation: String? = null,
    @Json(name = "startXI") val startXI: List<ApiLineupPlayerWrapperDto> = emptyList(),
    @Json(name = "substitutes") val substitutes: List<ApiLineupPlayerWrapperDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiCoachDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "photo") val photo: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiLineupPlayerWrapperDto(
    @Json(name = "player") val player: ApiLineupPlayerDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiLineupPlayerDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "number") val number: Int? = null,
    @Json(name = "pos") val pos: String? = null,
    @Json(name = "grid") val grid: String? = null
)

// /injuries
@JsonClass(generateAdapter = true)
data class ApiInjuryResponseDto(
    @Json(name = "player") val player: ApiInjuryPlayerDto? = null,
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "fixture") val fixture: ApiInjuryFixtureDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiInjuryPlayerDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "reason") val reason: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiInjuryFixtureDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "date") val date: String? = null
)

// /predictions
@JsonClass(generateAdapter = true)
data class ApiPredictionResponseDto(
    @Json(name = "predictions") val predictions: ApiPredictionDetailDto? = null,
    @Json(name = "league") val league: ApiFixtureLeagueDto? = null,
    @Json(name = "teams") val teams: ApiPredictionTeamsDto? = null,
    @Json(name = "comparison") val comparison: ApiPredictionComparisonDto? = null,
    @Json(name = "h2h") val h2h: List<ApiFixtureResponseDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiPredictionTeamsDto(
    @Json(name = "home") val home: ApiPredictionTeamSideDto? = null,
    @Json(name = "away") val away: ApiPredictionTeamSideDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionTeamSideDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "logo") val logo: String? = null,
    @Json(name = "last_5") val last5: ApiPredictionLast5Dto? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionLast5Dto(
    @Json(name = "form") val form: String? = null,
    @Json(name = "att") val att: String? = null,
    @Json(name = "def") val def: String? = null,
    @Json(name = "goals") val goals: ApiPredictionLast5GoalsDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionLast5GoalsDto(
    @Json(name = "for") val goalsFor: ApiPredictionLast5GoalStatDto? = null,
    @Json(name = "against") val goalsAgainst: ApiPredictionLast5GoalStatDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionLast5GoalStatDto(
    @Json(name = "total") val total: Int? = null,
    @Json(name = "average") val average: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionDetailDto(
    @Json(name = "winner") val winner: ApiPredictionWinnerDto? = null,
    @Json(name = "win_or_draw") val winOrDraw: Boolean? = null,
    @Json(name = "under_over") val underOver: String? = null,
    @Json(name = "goals") val goals: ApiPredictionGoalsDto? = null,
    @Json(name = "advice") val advice: String? = null,
    @Json(name = "percent") val percent: ApiPredictionPercentDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionWinnerDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "comment") val comment: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionGoalsDto(
    @Json(name = "home") val home: String? = null,
    @Json(name = "away") val away: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionPercentDto(
    @Json(name = "home") val home: String? = null,
    @Json(name = "draw") val draw: String? = null,
    @Json(name = "away") val away: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiPredictionComparisonDto(
    @Json(name = "form") val form: ApiComparisonPairDto? = null,
    @Json(name = "att") val att: ApiComparisonPairDto? = null,
    @Json(name = "def") val def: ApiComparisonPairDto? = null,
    @Json(name = "poisson_distribution") val poissonDistribution: ApiComparisonPairDto? = null,
    @Json(name = "h2h") val h2h: ApiComparisonPairDto? = null,
    @Json(name = "goals") val goals: ApiComparisonPairDto? = null,
    @Json(name = "total") val total: ApiComparisonPairDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiComparisonPairDto(
    @Json(name = "home") val home: String? = null,
    @Json(name = "away") val away: String? = null
)

// /odds
@JsonClass(generateAdapter = true)
data class ApiOddsResponseDto(
    @Json(name = "league") val league: ApiFixtureLeagueDto? = null,
    @Json(name = "fixture") val fixture: ApiOddsFixtureRefDto? = null,
    @Json(name = "update") val update: String? = null,
    @Json(name = "bookmakers") val bookmakers: List<ApiBookmakerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiOddsFixtureRefDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "date") val date: String? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "status") val status: ApiLiveFixtureStatusDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiLiveFixtureStatusDto(
    @Json(name = "long") val longName: String? = null,
    @Json(name = "short") val shortCode: String? = null,
    @Json(name = "elapsed") val elapsed: Int? = null,
    @Json(name = "seconds") val seconds: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiBookmakerDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "bets") val bets: List<ApiBetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiBetDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "values") val values: List<ApiBetValueDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiBetValueDto(
    @Json(name = "value") val value: Any? = null,
    @Json(name = "odd") val odd: Any? = null
)

// /odds/live
@JsonClass(generateAdapter = true)
data class ApiLiveOddsResponseDto(
    @Json(name = "fixture") val fixture: ApiOddsFixtureRefDto? = null,
    @Json(name = "league") val league: ApiFixtureLeagueDto? = null,
    @Json(name = "teams") val teams: ApiFixtureTeamsDto? = null,
    @Json(name = "status") val status: ApiLiveOddsStatusDto? = null,
    @Json(name = "update") val update: String? = null,
    @Json(name = "odds") val odds: List<ApiLiveBetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiLiveOddsStatusDto(
    @Json(name = "stopped") val stopped: Boolean? = null,
    @Json(name = "blocked") val blocked: Boolean? = null,
    @Json(name = "finished") val finished: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ApiLiveBetDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "values") val values: List<ApiLiveBetValueDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ApiLiveBetValueDto(
    @Json(name = "value") val value: String? = null,
    @Json(name = "odd") val odd: String? = null,
    @Json(name = "handicap") val handicap: String? = null,
    @Json(name = "main") val main: Boolean? = null,
    @Json(name = "suspended") val suspended: Boolean? = null
)

// /odds/bookmakers & /odds/bets catalogs
@JsonClass(generateAdapter = true)
data class ApiBookmakerCatalogDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiBetTypeCatalogDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null
)

// /fixtures/events
@JsonClass(generateAdapter = true)
data class ApiFixtureEventResponseDto(
    @Json(name = "time") val time: ApiEventTimeDto? = null,
    @Json(name = "team") val team: ApiFixtureTeamSideDto? = null,
    @Json(name = "player") val player: ApiEventPersonDto? = null,
    @Json(name = "assist") val assist: ApiEventPersonDto? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "detail") val detail: String? = null,
    @Json(name = "comments") val comments: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiEventTimeDto(
    @Json(name = "elapsed") val elapsed: Int? = null,
    @Json(name = "extra") val extra: Int? = null
)

@JsonClass(generateAdapter = true)
data class ApiEventPersonDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null
)
