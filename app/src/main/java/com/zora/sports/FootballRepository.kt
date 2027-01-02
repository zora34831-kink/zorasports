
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
        require(BuildConfig.FOOTBALL_API_KEY.isNotBlank()) {
            "API sepak bola belum dikonfigurasi. Tambahkan secret FOOTBALL_API_KEY di GitHub Actions."
        }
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

 suspend fun getFixturePlayerPhotos(fixtureId: Int): Map<Int, String> =
    withContext(Dispatchers.IO) {
        if (BuildConfig.FOOTBALL_API_KEY.isBlank()) return@withContext emptyMap()
        val request = Request.Builder()
            .url("https://v3.football.api-sports.io/fixtures/players?fixture=$fixtureId")
            .header("x-apisports-key", BuildConfig.FOOTBALL_API_KEY)
            .header("Accept", "application/json")
            .build()
        val client = OkHttpClient.Builder()
            .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyMap()
            val body = response.body?.string() ?: return@withContext emptyMap()
            val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
                ?: return@withContext emptyMap()
            val teams = root.getAsJsonArray("response") ?: return@withContext emptyMap()
            buildMap {
                teams.forEach { teamElement ->
                    val players = teamElement.asJsonObject.getAsJsonArray("players") ?: return@forEach
                    players.forEach { playerElement ->
                        val player = playerElement.asJsonObject.getAsJsonObject("player") ?: return@forEach
                        val playerId = player.get("id")?.takeUnless { it.isJsonNull }?.asInt
                        val photo = player.get("photo")?.takeUnless { it.isJsonNull }?.asString
                        if (playerId != null && !photo.isNullOrBlank()) put(playerId, photo)
                    }
                }
            }
        }
    }

data class PlayerMatchRating(
    val playerId: Int?,
    val playerName: String,
    val photo: String?,
    val teamName: String,
    val teamLogo: String?,
    val position: String?,
    val minutes: Int,
    val rating: Double?,
    val goals: Int,
    val assists: Int,
    val shotsOnTarget: Int,
    val keyPasses: Int,
    val tackles: Int,
    val interceptions: Int,
    val saves: Int
)

suspend fun FootballRepository_getFixturePlayerRatings(fixtureId: Int): List<PlayerMatchRating> =
    withContext(Dispatchers.IO) {
        require(BuildConfig.FOOTBALL_API_KEY.isNotBlank()) {
            "API sepak bola belum dikonfigurasi."
        }
        val client = OkHttpClient.Builder()
            .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url("https://v3.football.api-sports.io/fixtures/players?fixture=$fixtureId")
            .header("x-apisports-key", BuildConfig.FOOTBALL_API_KEY)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Sumber rating membalas HTTP ${response.code}")
            }
            val body = response.body?.string()
                ?: throw IllegalStateException("Respons rating pemain kosong.")
            val root = JsonParser.parseString(body).asJsonObject
            val errors = root.get("errors")
            if (errors != null && !errors.isJsonNull &&
                errors.toString() !in listOf("[]", "{}", "\"\"")) {
                throw IllegalStateException("Data rating tidak tersedia: $errors")
            }
            val teams = root.getAsJsonArray("response") ?: return@withContext emptyList()
            val output = mutableListOf<PlayerMatchRating>()
            teams.forEach { teamElement ->
                val teamObject = teamElement.asJsonObject
                val team = teamObject.getAsJsonObject("team")
                val players = teamObject.getAsJsonArray("players") ?: return@forEach
                players.forEach playerLoop@{ playerElement ->
                    val playerObject = playerElement.asJsonObject
                    val player = playerObject.getAsJsonObject("player")
                    val stats = playerObject.getAsJsonArray("statistics")
                        ?.firstOrNull()?.asJsonObject ?: return@playerLoop
                    fun section(name: String) = stats.getAsJsonObject(name)
                    fun number(sectionName: String, key: String): Int =
                        section(sectionName)?.get(key)?.takeUnless { it.isJsonNull }
                            ?.let { runCatching { it.asString.toDouble().toInt() }.getOrNull() } ?: 0
                    val games = section("games")
                    val rawRating = games?.get("rating")?.takeUnless { it.isJsonNull }?.asString
                    val rating = rawRating?.replace(",", ".")?.toDoubleOrNull()
                    val name = player?.get("name")?.takeUnless { it.isJsonNull }?.asString
                        ?: return@playerLoop
                    output.add(
                        PlayerMatchRating(
                            playerId = player.get("id")?.takeUnless { it.isJsonNull }?.asInt,
                            playerName = name,
                            photo = player.get("photo")?.takeUnless { it.isJsonNull }?.asString,
                            teamName = team?.get("name")?.takeUnless { it.isJsonNull }?.asString ?: "Klub",
                            teamLogo = team?.get("logo")?.takeUnless { it.isJsonNull }?.asString,
                            position = games?.get("position")?.takeUnless { it.isJsonNull }?.asString,
                            minutes = number("games", "minutes"),
                            rating = rating?.takeIf { it in 0.0..10.0 },
                            goals = number("goals", "total"),
                            assists = number("goals", "assists"),
                            shotsOnTarget = number("shots", "on"),
                            keyPasses = number("passes", "key"),
                            tackles = number("tackles", "total"),
                            interceptions = number("tackles", "interceptions"),
                            saves = number("goals", "saves")
                        )
                    )
                }
            }
            output.sortedWith(compareByDescending<PlayerMatchRating> { it.rating ?: -1.0 }
                .thenByDescending { it.minutes })
        }
    }

