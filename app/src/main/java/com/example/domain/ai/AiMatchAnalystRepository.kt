package com.example.domain.ai

import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.TeamEntity
import com.example.data.repository.MatchFullBundle
import com.example.domain.analytics.ProbabilityAssessment
import com.example.domain.analytics.ProbabilityEngine
import com.example.domain.analytics.ProbabilityEngineInput
import kotlin.math.roundToInt

data class AiAnalysisContext(
    val missingPlayersNote: String = "",
    val motivationNote: String = "",
    val refereeTempoNote: String = ""
)

data class AnalysisLayerNote(
    val layerTitle: String,
    val detail: String
)

data class RecommendedPick(
    val riskTierLabel: String,
    val selectionLabel: String,
    val oddsText: String,
    val rationale: String
)

data class RiskTieredRecommendations(
    val lowRiskHighConfidence: RecommendedPick,
    val balancedValuePick: RecommendedPick,
    val highOddsAlternative: RecommendedPick
)

data class StructuredMatchReport(
    val matchId: String,
    val matchTitle: String,
    val leagueLabel: String,
    val isPlaceholderSample: Boolean,
    val summaryAndScenario: String,
    val statisticalHighlights: List<AnalysisLayerNote>,
    val oddsAndValueComment: String,
    val recommendedOptions: RiskTieredRecommendations,
    val confidenceScore: Int,
    val confidenceRationale: String,
    val mainRiskScenario: String,
    val missingDataNotes: List<String>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

sealed interface AiAnalysisUiState {
    data object Idle : AiAnalysisUiState
    data class Loading(val matchTitle: String) : AiAnalysisUiState
    data class Success(val report: StructuredMatchReport) : AiAnalysisUiState
    data class Error(val message: String) : AiAnalysisUiState
}

/**
 * Single statistical analyst boundary powered by API-Football match data and [ProbabilityEngine].
 */
interface AiMatchAnalystRepository {
    suspend fun analyzeMatch(
        bundle: MatchFullBundle,
        recentHomeMatches: List<HistoricalMatchEntity>,
        recentAwayMatches: List<HistoricalMatchEntity>,
        context: AiAnalysisContext = AiAnalysisContext()
    ): StructuredMatchReport

    suspend fun analyzeCustomMatch(
        homeName: String,
        awayName: String,
        league: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double?,
        oddKgVar: Double?,
        context: AiAnalysisContext = AiAnalysisContext()
    ): StructuredMatchReport
}

class PlaceholderAiMatchAnalystRepository(
    private val probabilityEngine: ProbabilityEngine = ProbabilityEngine()
) : AiMatchAnalystRepository {

    override suspend fun analyzeMatch(
        bundle: MatchFullBundle,
        recentHomeMatches: List<HistoricalMatchEntity>,
        recentAwayMatches: List<HistoricalMatchEntity>,
        context: AiAnalysisContext
    ): StructuredMatchReport {
        val match = bundle.match
        val home = bundle.homeTeam
        val away = bundle.awayTeam
        val h2h = bundle.h2hMatches
        val matchTitle = "${match.homeTeamName} - ${match.awayTeamName}"

        val assessment: ProbabilityAssessment = probabilityEngine.evaluate(
            ProbabilityEngineInput(
                match = match,
                homeTeam = home,
                awayTeam = away,
                h2hMatches = h2h,
                bookmakerOdds = bundle.allOdds,
                matchStats = bundle.matchStats,
                recentHomeMatches = recentHomeMatches,
                recentAwayMatches = recentAwayMatches,
                injuries = bundle.injuries,
                lineups = bundle.lineups,
                apiPrediction = bundle.apiPrediction,
                hasMissingPlayersContext = context.missingPlayersNote.isNotBlank() ||
                    bundle.injuries.isNotEmpty() || bundle.lineups.isNotEmpty(),
                hasMotivationContext = context.motivationNote.isNotBlank(),
                hasRefereeContext = context.refereeTempoNote.isNotBlank() ||
                    match.refereeName.isNotBlank() || (bundle.matchStats?.refereeName?.isNotBlank() == true)
            )
        )
        val model = assessment.analyticalModel

        val layer1 = buildFormAndH2HNote(match.homeTeamName, match.awayTeamName, home, away, h2h, recentHomeMatches, recentAwayMatches)
        val layer2 = buildHomeAwayBalanceNote(match.homeTeamName, match.awayTeamName, home, away)
        val layer3 = buildMotivationNote(match.homeTeamName, match.awayTeamName, home, away, context.motivationNote)
        val layer4 = buildInjuriesNote(context.missingPlayersNote, bundle.injuries, bundle.lineups)
        val layer5 = buildTempoCardsNote(
            match = match,
            home = home,
            away = away,
            h2h = h2h,
            expectedCards = model.expectedTotalCards,
            expectedCorners = model.expectedTotalCorners,
            matchStats = bundle.matchStats,
            userRefereeNote = context.refereeTempoNote
        )

        val summary = buildScenarioSummary(
            homeName = match.homeTeamName,
            awayName = match.awayTeamName,
            home = home,
            away = away,
            expHome = model.expectedHomeGoals,
            expAway = model.expectedAwayGoals,
            over25Pct = model.over25ProbPct,
            kgVarPct = model.kgVarProbPct,
            isLive = match.isLive,
            minute = match.minute,
            liveScore = "${match.homeScore}-${match.awayScore}",
            apiAdvice = bundle.apiPrediction?.adviceText.orEmpty()
        )

        val picks = buildRecommendationsFromAssessment(assessment, model.topScores.firstOrNull()?.label)

        val mainRisk = buildMainRiskScenario(
            homeName = match.homeTeamName,
            awayName = match.awayTeamName,
            homeProb = model.homeWinProbPct,
            awayProb = model.awayWinProbPct,
            over25Prob = model.over25ProbPct,
            expectedCards = model.expectedTotalCards,
            context = context,
            injuriesCount = bundle.injuries.size,
            hasLineups = bundle.lineups.isNotEmpty()
        )

        return StructuredMatchReport(
            matchId = match.id,
            matchTitle = matchTitle,
            leagueLabel = "${match.league} • #${match.matchCode}",
            isPlaceholderSample = true,
            summaryAndScenario = summary,
            statisticalHighlights = listOf(layer1, layer2, layer3, layer4, layer5),
            oddsAndValueComment = assessment.valueAssessmentSummary,
            recommendedOptions = picks,
            confidenceScore = assessment.confidenceScore,
            confidenceRationale = assessment.confidenceRationale,
            mainRiskScenario = mainRisk,
            missingDataNotes = assessment.missingDataItems
        )
    }

    override suspend fun analyzeCustomMatch(
        homeName: String,
        awayName: String,
        league: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double?,
        oddKgVar: Double?,
        context: AiAnalysisContext
    ): StructuredMatchReport {
        val safeHome = homeName.trim().ifBlank { "Ev Sahibi" }
        val safeAway = awayName.trim().ifBlank { "Deplasman" }
        val safeLeague = league.trim().ifBlank { "Özel Analiz" }

        val sumInv = (1.0 / odd1.coerceAtLeast(1.02)) +
            (1.0 / oddX.coerceAtLeast(1.02)) +
            (1.0 / odd2.coerceAtLeast(1.02))

        val fairProb1 = ((1.0 / odd1) / sumInv) * 100.0
        val fairProbX = ((1.0 / oddX) / sumInv) * 100.0
        val fairProb2 = ((1.0 / odd2) / sumInv) * 100.0

        val overProbEst = oddOver25?.let { ((100.0 / it) * 0.96).coerceIn(18.0, 84.0) } ?: 51.0
        val kgProbEst = oddKgVar?.let { ((100.0 / it) * 0.96).coerceIn(18.0, 84.0) } ?: 50.0

        val favoriteSide = when {
            fairProb1 >= fairProb2 + 12.0 -> "$safeHome topa sahip olup oyunu rakip yarı sahaya yıkmaya çalışacaktır."
            fairProb2 >= fairProb1 + 12.0 -> "$safeAway kalite ve geçiş gücüyle oyunun kontrolünü elinde tutmaya yakın."
            else -> "Oranlar dengeli bir güç mücadelesine ve orta saha sertliğinin belirleyici olacağı bir maça işaret ediyor."
        }

        val summary = "Özel maç verilerine göre $favoriteSide " +
            if (overProbEst >= 55.0) {
                "Gol piyasası (%${round1(overProbEst)} 2.5 Üst beklentisi) tempolu ve karşılıklı pozisyonlu bir akış öngörüyor."
            } else {
                "Temponun kontrollü kalması ve ilk golü bulan tarafın savunma güvenliğini öne çıkarması beklenebilir."
            }

        val highlights = listOf(
            AnalysisLayerNote(
                layerTitle = "Form & H2H Katmanı",
                detail = "Takım bazlı API-Football istatistiği girilmediği için değerlendirme piyasa fiyatlaması ve girilen bağlam üzerinden yapıldı."
            ),
            AnalysisLayerNote(
                layerTitle = "İç / Dış Saha Dengesi",
                detail = "Zımni olasılık dengesi Ev %${round1(fairProb1)} | Beraberlik %${round1(fairProbX)} | Dep %${round1(fairProb2)} dağılımı gösteriyor."
            ),
            AnalysisLayerNote(
                layerTitle = "Lig Motivasyonu",
                detail = context.motivationNote.ifBlank { "Özel motivasyon/rotasyon notu girilmedi; standart lig rekabeti varsayıldı." }
            ),
            AnalysisLayerNote(
                layerTitle = "Eksikler & Cezalar",
                detail = context.missingPlayersNote.ifBlank { "Sakatlık veya ceza bilgisi belirtilmedi." }
            ),
            AnalysisLayerNote(
                layerTitle = "Kart, Tempo & Hakem",
                detail = context.refereeTempoNote.ifBlank { "Hakem ve faul ortalaması verisi girilmedi; dengeli maç başlangıç temposu öngörüldü." }
            )
        )

        val favoritePick = if (fairProb1 >= fairProb2) {
            RecommendedPick(
                riskTierLabel = "Düşük Risk / Yüksek Güven",
                selectionLabel = "Çifte Şans 1X ($safeHome Yenilmez)",
                oddsText = "Tahmini ~${format2((100.0 / (fairProb1 + fairProbX)).coerceAtLeast(1.12))}",
                rationale = "Piyasanın %${round1(fairProb1 + fairProbX)} olasılık tanıdığı ana senaryoyu kapsayarak beraberlik riskini sigortalar."
            )
        } else {
            RecommendedPick(
                riskTierLabel = "Düşük Risk / Yüksek Güven",
                selectionLabel = "Çifte Şans X2 ($safeAway Yenilmez)",
                oddsText = "Tahmini ~${format2((100.0 / (fairProb2 + fairProbX)).coerceAtLeast(1.12))}",
                rationale = "Deplasman direncini ve beraberlik ihtimalini tek seçenekte korur."
            )
        }

        val balancedPick = if (oddOver25 != null && overProbEst >= 52.0) {
            RecommendedPick(
                riskTierLabel = "Dengeli / Değerli Seçenek",
                selectionLabel = "2.5 Gol Üst",
                oddsText = format2(oddOver25),
                rationale = "Gol beklentisi ve zımni olasılık dengesi orta risk bandında makul getiri sunuyor."
            )
        } else {
            val mainTarget = if (fairProb1 >= fairProb2) "MS 1 ($safeHome)" to odd1 else "MS 2 ($safeAway)" to odd2
            RecommendedPick(
                riskTierLabel = "Dengeli / Değerli Seçenek",
                selectionLabel = mainTarget.first,
                oddsText = format2(mainTarget.second),
                rationale = "Marj arındırılmış güç dengesinde öne çıkan taraf galibiyeti."
            )
        }

        val altPick = RecommendedPick(
            riskTierLabel = "Yüksek Oran / Alternatif Senaryo",
            selectionLabel = if (oddKgVar != null && kgProbEst >= 47.0) "KG Var + 2.5 Üst" else "MS X (Beraberlik)",
            oddsText = if (oddKgVar != null && kgProbEst >= 47.0) "~${format2(oddKgVar * 1.28)}" else format2(oddX),
            rationale = "Orta saha kilitlenmesi veya karşılıklı açık oyun senaryosunda yüksek getiri potansiyeli taşır."
        )

        val assessment = probabilityEngine.evaluateCustomMatch(
            homeName = safeHome,
            awayName = safeAway,
            league = safeLeague,
            odd1 = odd1,
            oddX = oddX,
            odd2 = odd2,
            oddOver25 = oddOver25,
            oddKgVar = oddKgVar,
            hasMissingPlayersContext = context.missingPlayersNote.isNotBlank(),
            hasMotivationContext = context.motivationNote.isNotBlank(),
            hasRefereeContext = context.refereeTempoNote.isNotBlank()
        )

        return StructuredMatchReport(
            matchId = "custom",
            matchTitle = "$safeHome - $safeAway",
            leagueLabel = safeLeague,
            isPlaceholderSample = true,
            summaryAndScenario = summary,
            statisticalHighlights = highlights,
            oddsAndValueComment = assessment.valueAssessmentSummary,
            recommendedOptions = RiskTieredRecommendations(
                lowRiskHighConfidence = favoritePick,
                balancedValuePick = balancedPick,
                highOddsAlternative = altPick
            ),
            confidenceScore = assessment.confidenceScore,
            confidenceRationale = assessment.confidenceRationale,
            mainRiskScenario = "Kadro eksikleri, ilk dakikalarda gelen erken bir gol veya kırmızı kart piyasanın öngördüğü tempo dağılımını hızla tersine çevirebilir.",
            missingDataNotes = assessment.missingDataItems
        )
    }

    private fun buildScenarioSummary(
        homeName: String,
        awayName: String,
        home: TeamEntity?,
        away: TeamEntity?,
        expHome: Double,
        expAway: Double,
        over25Pct: Double,
        kgVarPct: Double,
        isLive: Boolean,
        minute: Int,
        liveScore: String,
        apiAdvice: String
    ): String {
        val homePoss = home?.takeIf { it.played > 0 }?.possessionAvg
        val tempoText = when {
            over25Pct >= 58.0 && kgVarPct >= 56.0 ->
                "İki ekibin de yüksek hücum iştahı nedeniyle açık, hızlı geçişlerin bol olduğu ve karşılıklı gol üretmeye yatkın bir maç senaryosu öne çıkıyor."
            expHome - expAway >= 0.55 ->
                if (homePoss != null && homePoss > 0) {
                    "$homeName (%${homePoss.toInt()} topa sahip olma ortalaması) baskılı başlangıçla oyunu rakip ceza sahası çevresine yığarken, $awayName savunma blokları arasında geçiş arayacaktır."
                } else {
                    "$homeName hücum beklentisinde belirgin avantajla oyunu rakip yarı sahaya taşımaya aday görünürken, $awayName kompakt kalıp geçiş arayacaktır."
                }
            expAway - expHome >= 0.45 ->
                "$awayName deplasmanda olmasına rağmen daha yüksek hücum verimliliğiyle topa ve tempoya hükmetmeye yakın görünüyor; $homeName kompakt kalıp kontratak bekleyebilir."
            else ->
                "İki takımın birbirine yakın xG değerleri ($expHome - $expAway) nedeniyle orta saha mücadelesi yüksek, sabırlı ve dengeli bir taktik satranç bekleniyor."
        }
        val adviceSuffix = if (apiAdvice.isNotBlank()) " API-Football özeti: $apiAdvice." else ""
        return if (isLive) {
            "Canlı maçta ($minute. dakika, skor $liveScore) kalan süre üzerinden güncellenen modelde $tempoText$adviceSuffix"
        } else {
            "$homeName - $awayName karşılaşmasında model beklentisi $expHome - $expAway xG yönünde. $tempoText$adviceSuffix"
        }
    }

    private fun buildFormAndH2HNote(
        homeName: String,
        awayName: String,
        home: TeamEntity?,
        away: TeamEntity?,
        h2h: List<HistoricalMatchEntity>,
        recentHome: List<HistoricalMatchEntity>,
        recentAway: List<HistoricalMatchEntity>
    ): AnalysisLayerNote {
        val homeForm = home?.formString?.takeIf { it.isNotBlank() } ?: "Veri yok"
        val awayForm = away?.formString?.takeIf { it.isNotBlank() } ?: "Veri yok"
        val h2hDetail = if (h2h.isNotEmpty()) {
            val avgGoals = h2h.map { it.homeGoals + it.awayGoals }.average()
            val overCount = h2h.count { it.homeGoals + it.awayGoals >= 3 }
            val htDraws = h2h.count { it.htHomeGoals == it.htAwayGoals }
            "Son ${h2h.size} H2H maçta ortalama ${format2(avgGoals)} gol çıktı (${overCount}/${h2h.size} maç 2.5 Üst, İY beraberlik oranı %${(htDraws * 100) / h2h.size})."
        } else {
            val extraCount = recentHome.size + recentAway.size
            if (extraCount > 0) {
                "Doğrudan H2H kaydı yok; ancak son $extraCount lig maçının gol ve tempo verisi referans alındı."
            } else {
                "API-Football'dan H2H kaydı henüz çekilmedi veya bu eşleşme için geçmiş kayıt yok."
            }
        }
        return AnalysisLayerNote(
            layerTitle = "1. Form & H2H",
            detail = "$homeName son form: [$homeForm] | $awayName son form: [$awayForm]. $h2hDetail"
        )
    }

    private fun buildHomeAwayBalanceNote(
        homeName: String,
        awayName: String,
        home: TeamEntity?,
        away: TeamEntity?
    ): AnalysisLayerNote {
        return if (home != null && away != null && home.played > 0 && away.played > 0) {
            AnalysisLayerNote(
                layerTitle = "2. İç / Dış Saha Dengesi",
                detail = "$homeName iç sahada maç başı ${home.homeGoalsForAvg} gol atıp ${home.homeGoalsAgainstAvg} gol yiyor (xG ${home.xgForAvg}). $awayName deplasmanda ${away.awayGoalsForAvg} gol üretip kalesinde ${away.awayGoalsAgainstAvg} gol görüyor."
            )
        } else {
            AnalysisLayerNote(
                layerTitle = "2. İç / Dış Saha Dengesi",
                detail = "Takım puan durumu ve iç/dış saha ortalamaları API-Football'da henüz bulunamadı; taban gol projeksiyonu uygulandı."
            )
        }
    }

    private fun buildMotivationNote(
        homeName: String,
        awayName: String,
        home: TeamEntity?,
        away: TeamEntity?,
        userMotivationNote: String
    ): AnalysisLayerNote {
        val base = if (home != null && away != null && home.played > 0 && away.played > 0 && home.leagueRank > 0 && away.leagueRank > 0) {
            val homeContext = rankMotivationText(home.leagueRank, home.points)
            val awayContext = rankMotivationText(away.leagueRank, away.points)
            "$homeName (${home.leagueRank}. sıra, ${home.points}p — $homeContext) ile $awayName (${away.leagueRank}. sıra, ${away.points}p — $awayContext) karşılaşıyor."
        } else {
            "Takım sıralama ve puan tablosu verisi bu eşleşme için henüz mevcut değil."
        }
        val extra = if (userMotivationNote.isNotBlank()) " Kullanıcı notu: $userMotivationNote" else ""
        return AnalysisLayerNote(
            layerTitle = "3. Lig Motivasyonu",
            detail = "$base$extra"
        )
    }

    private fun rankMotivationText(rank: Int, points: Int): String = when {
        rank <= 2 -> "şampiyonluk / zirve yarışında yüksek puan motivasyonu"
        rank <= 5 -> "Avrupa kupası potası hedefi"
        rank >= 15 -> "alt sıralardan uzaklaşma / ligde kalma stresi"
        else -> "orta sıra konumunu koruma ($points puan)"
    }

    private fun buildInjuriesNote(
        userMissingPlayers: String,
        injuries: List<MatchInjuryEntity>,
        lineups: List<MatchLineupEntity>
    ): AnalysisLayerNote {
        val apiInjuriesText = if (injuries.isNotEmpty()) {
            val names = injuries.take(5).joinToString(", ") {
                "${it.playerName} (${it.teamName}${if (it.reason.isNotBlank()) " - ${it.reason}" else ""})"
            }
            val suffix = if (injuries.size > 5) " (+${injuries.size - 5} diğer)" else ""
            "API-Football sakat/cezalı listesi (${injuries.size}): $names$suffix."
        } else {
            "API-Football sakat/cezalı listesinde kayıt bulunamadı."
        }
        val lineupText = if (lineups.isNotEmpty()) {
            val forms = lineups.joinToString(" | ") { "${it.teamName}: ${it.formation.ifBlank { "Açıklandı" }}" }
            " Kadro dizilişleri: $forms."
        } else ""
        val userPart = if (userMissingPlayers.isNotBlank()) {
            " Kullanıcı notu: $userMissingPlayers."
        } else ""

        return AnalysisLayerNote(
            layerTitle = "4. Eksikler, Sakatlık & İlk 11",
            detail = "$apiInjuriesText$lineupText$userPart".trim()
        )
    }

    private fun buildTempoCardsNote(
        match: MatchEntity,
        home: TeamEntity?,
        away: TeamEntity?,
        h2h: List<HistoricalMatchEntity>,
        expectedCards: Double,
        expectedCorners: Double,
        matchStats: com.example.data.local.MatchStatisticsEntity?,
        userRefereeNote: String
    ): AnalysisLayerNote {
        val h2hCards = if (h2h.isNotEmpty()) format2(h2h.map { it.totalCards }.average()) else null
        val h2hCorners = if (h2h.isNotEmpty()) format2(h2h.map { it.totalCorners }.average()) else null
        val base = "Beklenen toplam kart: ${format2(expectedCards)} | Korner projeksiyonu: ${format2(expectedCorners)}."
        val refName = matchStats?.refereeName?.ifBlank { match.refereeName } ?: match.refereeName
        val stadium = matchStats?.stadiumName?.ifBlank { match.venueName } ?: match.venueName
        val statsPart = buildString {
            if (refName.isNotBlank()) {
                append(" Hakem: $refName.")
            }
            if (stadium.isNotBlank()) {
                append(" Stadyum: $stadium.")
            }
        }
        val histPart = if (h2hCards != null && h2hCorners != null) {
            " H2H ortalaması $h2hCards kart ve $h2hCorners korner yönünde."
        } else ""
        val pressHint = if (home != null && away != null && home.played > 0 && away.played > 0 &&
            (home.shotsOnTargetAvg + away.shotsOnTargetAvg) >= 10.5
        ) {
            " İki takımın yüksek isabetli şut temposu korner ve geçiş faullerini artırıyor."
        } else ""
        val refPart = if (userRefereeNote.isNotBlank()) " Ek not: $userRefereeNote" else ""
        return AnalysisLayerNote(
            layerTitle = "5. Kart, Tempo & Hakem",
            detail = "$base$statsPart$histPart$pressHint$refPart"
        )
    }

    private fun buildRecommendationsFromAssessment(
        assessment: ProbabilityAssessment,
        topScoreLabel: String?
    ): RiskTieredRecommendations {
        val lowRisk = assessment.safestAssessment
        val balanced = assessment.bestValueAssessment
        val highOdds = assessment.highOddsAssessment

        val lowPick = if (lowRisk != null) {
            RecommendedPick(
                riskTierLabel = "Düşük Risk / Yüksek Güven (${lowRisk.outcomeConfidenceScore}/10)",
                selectionLabel = "${lowRisk.marketTitle}: ${lowRisk.outcomeKey}",
                oddsText = format2(lowRisk.bookmakerOdds),
                rationale = "Model olasılığı %${lowRisk.modelProbabilityPct} (adil oran ${format2(lowRisk.fairOdds)}, risk: ${lowRisk.riskLevel.labelTr}). Varyansı düşük, temel seçim için uygun koruma."
            )
        } else {
            RecommendedPick(
                riskTierLabel = "Düşük Risk / Yüksek Güven",
                selectionLabel = "Çifte Şans / 1.5 Üst Bandı",
                oddsText = "-",
                rationale = "API-Football üzerinden oran verisi geldiğinde olasılık bazlı düşük risk seçimi netleşir."
            )
        }

        val balPick = if (balanced != null) {
            val evSign = if (balanced.expectedValuePct >= 0) "+%${balanced.expectedValuePct}" else "%${balanced.expectedValuePct}"
            RecommendedPick(
                riskTierLabel = "Dengeli / Değerli Seçenek (${balanced.outcomeConfidenceScore}/10)",
                selectionLabel = "${balanced.marketTitle}: ${balanced.outcomeKey}",
                oddsText = format2(balanced.bookmakerOdds),
                rationale = "Oran/olasılık dengesinde $evSign EV sunuyor (Model %${balanced.modelProbabilityPct} vs Zımni %${balanced.impliedProbabilityPct})."
            )
        } else {
            RecommendedPick(
                riskTierLabel = "Dengeli / Değerli Seçenek",
                selectionLabel = "2.5 Üst / KG Dengesi",
                oddsText = "-",
                rationale = "Risk-ödül dengesi en uygun piyasa çizgisi."
            )
        }

        val altPick = if (highOdds != null) {
            RecommendedPick(
                riskTierLabel = "Yüksek Oran / Alternatif Senaryo",
                selectionLabel = "${highOdds.marketTitle}: ${highOdds.outcomeKey}",
                oddsText = format2(highOdds.bookmakerOdds),
                rationale = "Düşük stake (Kelly %${highOdds.kellyQuarterPct}) ile alternatif maç senaryosunda yüksek değer arayanlar için."
            )
        } else {
            RecommendedPick(
                riskTierLabel = "Yüksek Oran / Alternatif Senaryo",
                selectionLabel = "Kesin Skor ${topScoreLabel ?: "2-1"}",
                oddsText = "Yüksek Oran",
                rationale = "Poisson skor matrisinin en olası skor senaryolarından biri; yalnızca düşük birimle değerlendirilmeli."
            )
        }

        return RiskTieredRecommendations(
            lowRiskHighConfidence = lowPick,
            balancedValuePick = balPick,
            highOddsAlternative = altPick
        )
    }

    private fun buildMainRiskScenario(
        homeName: String,
        awayName: String,
        homeProb: Double,
        awayProb: Double,
        over25Prob: Double,
        expectedCards: Double,
        context: AiAnalysisContext,
        injuriesCount: Int,
        hasLineups: Boolean
    ): String {
        return buildString {
            when {
                homeProb >= 55.0 -> append("Favori $homeName erken gol bulamazsa $awayName'nin derin savunma bloğu ve duran top kontraları maçı kilitleyebilir. ")
                awayProb >= 52.0 -> append("Deplasman baskısına rağmen ev sahibi taraftar desteğiyle ilk golü bulursa oyun planı bozulabilir. ")
                else -> append("Güçlerin yakınlığı nedeniyle ilk yarıda kırmızı kart veya penaltı gibi tek bir hakem kararı tüm istatistiksel projeksiyonu tersine çevirebilir. ")
            }
            if (expectedCards >= 4.8) {
                append("Yüksek kart beklentisi (${format2(expectedCards)}) erken sarı kart/ihraç riskini artırıyor. ")
            } else if (over25Prob >= 56.0) {
                append("Gol beklentisi yüksek olsa da erken 1-0 sonrası skor koruma refleksi tempoyu düşürebilir. ")
            }
            if (!hasLineups && context.missingPlayersNote.isBlank() && injuriesCount == 0) {
                append("İlk 11 açıklanmadan önceki kadro sürprizleri ana ters köşe riskidir.")
            } else if (injuriesCount > 0) {
                append("Mevcut $injuriesCount eksik/sakat oyuncu rotasyon dengesini etkileyebilir.")
            }
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun format2(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)
}
