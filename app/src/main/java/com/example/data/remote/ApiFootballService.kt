package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

object ApiFootballConfig {
    const val BASE_URL = "https://v3.football.api-sports.io/"
    private const val PLACEHOLDER_KEY = "YOUR_API_FOOTBALL_KEY"

    fun resolveApiKey(): String {
        val raw = BuildConfig.API_FOOTBALL_KEY.trim()
        return if (raw.isBlank() || raw == PLACEHOLDER_KEY) "" else raw
    }

    fun hasValidKey(): Boolean = resolveApiKey().isNotEmpty()
}

object ApiFootballErrorClassifier {
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)

    fun isRetryableHttpCode(code: Int): Boolean =
        code == 408 || code == 429 || code in 500..599

    fun isRetryableEnvelopeErrors(errors: Any?): Boolean {
        val flattened = extractErrorStrings(errors).joinToString(" ").lowercase()
        if (flattened.isBlank()) return false
        return flattened.contains("ratelimit") ||
            flattened.contains("too many requests") ||
            flattened.contains("timeout") ||
            flattened.contains("temporarily")
    }

    fun extractErrorStrings(errors: Any?): List<String> {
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

    fun parseErrorDetailFromBody(rawErrorBody: String?, moshi: Moshi = ApiFootballClient.moshi): String? {
        val trimmed = rawErrorBody?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        return runCatching {
            val adapter = moshi.adapter<Map<String, Any?>>(mapType).lenient()
            val map = adapter.fromJson(trimmed) ?: return@runCatching null
            val errs = extractErrorStrings(map["errors"])
            if (errs.isNotEmpty()) {
                errs.joinToString(" | ")
            } else {
                map["message"]?.toString()?.trim()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    fun formatHttpError(code: Int, rawErrorBody: String? = null, moshi: Moshi = ApiFootballClient.moshi): String {
        val detail = parseErrorDetailFromBody(rawErrorBody, moshi)
        val base = when (code) {
            400 -> "API-Football geçersiz istek (400)."
            401, 403 -> "API-Football yetkilendirme hatası ($code). Secrets panelindeki API_FOOTBALL_KEY değerini kontrol edin."
            404 -> "API-Football uç noktası veya kayıt bulunamadı (404)."
            429 -> "API-Football istek hız/kota limiti aşıldı (429). Kısa süre sonra tekrar deneyin."
            in 500..599 -> "API-Football sunucu hatası ($code). Geçici bir servis kesintisi olabilir."
            else -> "API-Football HTTP $code hatası."
        }
        return if (!detail.isNullOrBlank()) "$base ($detail)" else base
    }

    fun formatNetworkException(throwable: Throwable): String {
        return when (throwable) {
            is SocketTimeoutException -> "API-Football zaman aşımı: Sunucu yanıt vermedi."
            is IOException -> "API-Football ağ bağlantı hatası: ${throwable.localizedMessage ?: "İnternet bağlantısını kontrol edin"}"
            else -> "API-Football beklenmeyen hata: ${throwable.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }
}

suspend fun <T> executeApiCallWithRetry(
    operationName: String,
    maxRetries: Int = 2,
    initialDelayMs: Long = 800L,
    delayFn: suspend (Long) -> Unit = { delay(it) },
    logWarning: (String) -> Unit = { msg -> runCatching { Log.w("ApiFootballClient", msg) } },
    block: suspend () -> Response<T>
): Response<T> {
    var attempt = 0
    var currentDelay = initialDelayMs
    while (true) {
        try {
            val response = block()
            val body = response.body()
            val hasRetryableEnvelope = response.isSuccessful &&
                body is ApiFootballEnvelope<*> &&
                ApiFootballErrorClassifier.isRetryableEnvelopeErrors(body.errors)

            val shouldRetry = (ApiFootballErrorClassifier.isRetryableHttpCode(response.code()) || hasRetryableEnvelope) &&
                attempt < maxRetries

            if (!shouldRetry) {
                return response
            }

            val retryAfterSec = response.headers()["Retry-After"]?.trim()?.toLongOrNull()
            val waitMs = if (retryAfterSec != null && retryAfterSec > 0L) {
                (retryAfterSec * 1000L).coerceAtMost(5_000L)
            } else {
                currentDelay
            }
            logWarning("$operationName transient limit/error (HTTP ${response.code()}), retrying in ${waitMs}ms (attempt ${attempt + 1}/$maxRetries)")
            attempt++
            delayFn(waitMs)
            currentDelay = (currentDelay * 2L).coerceAtMost(5_000L)
        } catch (io: IOException) {
            if (attempt >= maxRetries) {
                logWarning("$operationName failed after ${attempt + 1} attempts: ${io.javaClass.simpleName}")
                throw io
            }
            logWarning("$operationName network error (${io.javaClass.simpleName}), retrying in ${currentDelay}ms (attempt ${attempt + 1}/$maxRetries)")
            attempt++
            delayFn(currentDelay)
            currentDelay = (currentDelay * 2L).coerceAtMost(5_000L)
        }
    }
}

interface ApiFootballService {

    @GET("status")
    suspend fun fetchStatus(): Response<ResponseBody>

    @GET("leagues")
    suspend fun fetchLeagues(
        @Query("current") current: String? = null,
        @Query("season") season: Int? = null,
        @Query("id") id: Int? = null
    ): Response<ApiFootballEnvelope<ApiLeagueResponseDto>>

    @GET("teams")
    suspend fun fetchTeams(
        @Query("league") leagueId: Int,
        @Query("season") season: Int
    ): Response<ApiFootballEnvelope<ApiTeamInfoResponseDto>>

    @GET("teams/statistics")
    suspend fun fetchTeamStatistics(
        @Query("league") leagueId: Int,
        @Query("season") season: Int,
        @Query("team") teamId: Int
    ): Response<ResponseBody>

    @GET("standings")
    suspend fun fetchStandings(
        @Query("league") leagueId: Int,
        @Query("season") season: Int
    ): Response<ApiFootballEnvelope<ApiStandingWrapperDto>>

    @GET("fixtures")
    suspend fun fetchFixtures(
        @Query("live") live: String? = null,
        @Query("date") date: String? = null,
        @Query("league") leagueId: Int? = null,
        @Query("season") season: Int? = null,
        @Query("team") teamId: Int? = null,
        @Query("last") last: Int? = null,
        @Query("next") next: Int? = null,
        @Query("id") id: Int? = null,
        @Query("ids") ids: String? = null,
        @Query("timezone") timezone: String = "Europe/Istanbul"
    ): Response<ApiFootballEnvelope<ApiFixtureResponseDto>>

    @GET("fixtures/headtohead")
    suspend fun fetchHeadToHead(
        @Query("h2h") h2hPair: String,
        @Query("last") last: Int = 10
    ): Response<ApiFootballEnvelope<ApiFixtureResponseDto>>

    @GET("fixtures/statistics")
    suspend fun fetchFixtureStatistics(
        @Query("fixture") fixtureId: Int
    ): Response<ApiFootballEnvelope<ApiFixtureStatsResponseDto>>

    @GET("fixtures/events")
    suspend fun fetchFixtureEvents(
        @Query("fixture") fixtureId: Int
    ): Response<ApiFootballEnvelope<ApiFixtureEventResponseDto>>

    @GET("fixtures/lineups")
    suspend fun fetchFixtureLineups(
        @Query("fixture") fixtureId: Int
    ): Response<ApiFootballEnvelope<ApiLineupResponseDto>>

    @GET("injuries")
    suspend fun fetchInjuries(
        @Query("fixture") fixtureId: Int
    ): Response<ApiFootballEnvelope<ApiInjuryResponseDto>>

    @GET("predictions")
    suspend fun fetchPredictions(
        @Query("fixture") fixtureId: Int
    ): Response<ApiFootballEnvelope<ApiPredictionResponseDto>>

    @GET("odds")
    suspend fun fetchPreMatchOdds(
        @Query("fixture") fixtureId: Int? = null,
        @Query("date") date: String? = null,
        @Query("page") page: Int? = null
    ): Response<ApiFootballEnvelope<ApiOddsResponseDto>>

    @GET("odds/live")
    suspend fun fetchLiveOdds(
        @Query("fixture") fixtureId: Int? = null
    ): Response<ApiFootballEnvelope<ApiLiveOddsResponseDto>>
}

object ApiFootballClient {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun createOkHttpClient(apiKeyProvider: () -> String = { ApiFootballConfig.resolveApiKey() }): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.NONE
            redactHeader("x-apisports-key")
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val key = apiKeyProvider()
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                if (key.isNotBlank()) {
                    reqBuilder.header("x-apisports-key", key)
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()
    }

    val apiService: ApiFootballService by lazy {
        Retrofit.Builder()
            .baseUrl(ApiFootballConfig.BASE_URL)
            .client(createOkHttpClient())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ApiFootballService::class.java)
    }
}
