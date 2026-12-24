
package com.zora.sports

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.JsonParser

object FootballRepository {

    private fun today(): String {
        val formatter = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        formatter.timeZone =
            TimeZone.getTimeZone("Asia/Jakarta")

        return formatter.format(Date())
    }

    private fun checkApiError(errors: Any?) {
        if (errors == null) return

        val message = errors.toString()

        if (
            message != "[]" &&
            message != "{}" &&
            message.isNotBlank()
        ) {
            throw IllegalStateException(
                "Kesalahan API: $message"
            )
        }
    }

    private fun validMatches(
        response: FootballResponse<FixtureItem>
    ): List<FixtureItem> {
        checkApiError(response.errors)

        return response.response.orEmpty().filter { match ->
            match.fixture?.status?.short != null &&
            match.league?.name != null &&
            match.teams?.home?.name != null &&
            match.teams?.away?.name != null
        }
    }

    suspend fun getTodayMatches(): List<FixtureItem> {
        val result = FootballApiClient.api.getFixtures(today())
        return validMatches(result)
    }

    suspend fun getLiveMatches(): List<FixtureItem> {
        val result = FootballApiClient.api.getLiveFixtures()
        return validMatches(result)
    }

    suspend fun getStandings(
        leagueId: Int,
        season: Int
    ): List<StandingTeam> {

        val result = FootballApiClient.api.getStandings(
            leagueId,
            season
        )

        checkApiError(result.errors)

        val league = result.response.orEmpty().firstOrNull()
            ?: return emptyList()

        return league.league
            ?.standings
            ?.firstOrNull()
            .orEmpty()
    }

    suspend fun getLineups(
        fixtureId: Int
    ): List<FixtureLineup> {
        val result =
            FootballApiClient.api.getLineups(fixtureId)

        checkApiError(result.errors)

        return result.response.orEmpty()
    }


    // ESPN public standings endpoint; independent from the API-Sports key.
    suspend fun getEspnStandings(leagueSlug: String): List<StandingTeam> =
        withContext(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .callTimeout(18, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val hosts = listOf("site.api.espn.com", "site.web.api.espn.com")
            var lastFailure: Exception? = null

            for (host in hosts) {
                try {
                    val url = "https://$host/apis/v2/sports/soccer/$leagueSlug/standings"
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Android) ZORASPORTS/1.8.2")
                        .header("Accept", "application/json")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("Sumber klasemen membalas HTTP ${response.code}")
                        }
                        val body = response.body?.string()
                            ?: throw IllegalStateException("Respons klasemen kosong")
                        val root = JsonParser.parseString(body).asJsonObject
                        val groups = root.getAsJsonArray("children")
                            ?: throw IllegalStateException("Format klasemen tidak dikenali")
                        val rows = mutableListOf<StandingTeam>()

                        groups.forEach { groupElement ->
                            val group = groupElement.asJsonObject
                            val entries = group.getAsJsonObject("standings")
                                ?.getAsJsonArray("entries") ?: return@forEach

                            entries.forEach { entryElement ->
                                val entry = entryElement.asJsonObject
                                val team = entry.getAsJsonObject("team")
                                val stats = entry.getAsJsonArray("stats")
                                val values = mutableMapOf<String, Int>()

                                stats?.forEach { statElement ->
                                    val stat = statElement.asJsonObject
                                    val key = stat.get("name")?.asString ?: return@forEach
                                    val value = stat.get("value")
                                        ?.takeUnless { it.isJsonNull }
                                        ?.let { runCatching { it.asDouble.toInt() }.getOrNull() }
                                    if (value != null) values[key] = value
                                }

                                val name = team?.get("displayName")?.asString
                                    ?: team?.get("name")?.asString
                                    ?: "Klub"
                                val rank = values["rank"] ?: (rows.size + 1)

                                rows.add(
                                    StandingTeam(
                                        rank = rank,
                                        team = TeamInfo(name = name),
                                        points = values["points"] ?: 0,
                                        goalsDiff = values["pointDifferential"] ?: 0,
                                        all = StandingStats(
                                            played = values["gamesPlayed"] ?: 0,
                                            win = values["wins"] ?: 0,
                                            draw = values["ties"] ?: 0,
                                            lose = values["losses"] ?: 0
                                        )
                                    )
                                )
                            }
                        }

                        if (rows.isNotEmpty()) return@withContext rows
                        throw IllegalStateException("Belum ada data klasemen untuk liga ini")
                    }
                } catch (e: Exception) {
                    lastFailure = e
                }
            }
            throw lastFailure ?: IllegalStateException("Gagal mengambil klasemen")
        }
}
