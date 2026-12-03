package com.example.data

import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class XtreamCodesService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {

    companion object {
        private const val USER_AGENT = "IPTVSmartersPro/3.0.0 (Android)"
    }

    /**
     * Normalizes the user-entered server URL:
     * - Trims whitespace
     * - Prepends http:// if missing protocol
     * - Removes trailing slashes
     */
    fun normalizeServerUrl(rawUrl: String): String {
        var trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed = "http://$trimmed"
        }
        return trimmed.removeSuffix("/")
    }

    /**
     * Authenticates with the Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={username}&password={password}
     */
    suspend fun authenticate(credentials: XtreamCredentials): Result<XtreamAccountInfo> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val pass = credentials.password

        val url = "$server/player_api.php?username=$user&password=$pass"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("HTTP Error ${response.code}: ${response.message}")
                    )
                }

                val bodyString = response.body?.string() ?: ""
                if (bodyString.isBlank()) {
                    return@withContext Result.failure(IOException("Empty response from server"))
                }

                val json = JSONObject(bodyString)
                if (!json.has("user_info")) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Invalid Xtream Codes server response (missing user_info)")
                    )
                }

                val userInfo = json.getJSONObject("user_info")
                val auth = userInfo.optInt("auth", if (userInfo.optBoolean("auth")) 1 else 0)
                val status = userInfo.optString("status", "Unknown")

                if (auth != 1) {
                    val msg = userInfo.optString("message", "Authentication failed: invalid username or password")
                    return@withContext Result.failure(SecurityException(msg))
                }

                // Check account status
                if (status.equals("Expired", ignoreCase = true)) {
                    return@withContext Result.failure(IllegalStateException("Account expired. Please contact your reseller."))
                }
                if (status.equals("Banned", ignoreCase = true) || status.equals("Disabled", ignoreCase = true)) {
                    return@withContext Result.failure(IllegalStateException("Account disabled or banned by provider."))
                }

                // Parse expiration date
                val expDateRaw = userInfo.optString("exp_date", null)
                val expUnix = expDateRaw?.toLongOrNull()
                val expFormatted = if (expUnix != null && expUnix > 0) {
                    val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    sdf.format(Date(expUnix * 1000L))
                } else {
                    "Unlimited / Illimité"
                }

                val activeCons = userInfo.optInt("active_cons", userInfo.optString("active_cons", "0").toIntOrNull() ?: 0)
                val maxConnections = userInfo.optInt("max_connections", userInfo.optString("max_connections", "1").toIntOrNull() ?: 1)
                val isTrial = userInfo.optInt("is_trial", 0) == 1

                val serverInfo = json.optJSONObject("server_info")
                val serverProtocol = serverInfo?.optString("server_protocol", "http") ?: "http"
                val serverPort = serverInfo?.optString("port", "80") ?: "80"
                val timezone = serverInfo?.optString("timezone", "UTC") ?: "UTC"

                val accountInfo = XtreamAccountInfo(
                    username = user,
                    status = status,
                    expDateUnix = expUnix,
                    expDateFormatted = expFormatted,
                    isTrial = isTrial,
                    activeConnections = activeCons,
                    maxConnections = maxConnections,
                    serverProtocol = serverProtocol,
                    serverUrl = server,
                    serverPort = serverPort,
                    timezone = timezone
                )

                Result.success(accountInfo)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Safely reads an optional non-blank, non-"null" string field from a JSONObject.
     */
    private fun JSONObject.optNonBlankString(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    /**
     * Resolves a stream's category name from explicit `category_name`, or `category_id` / `category_ids`
     * matched against the fetched Xtream category map, falling back to a default label.
     */
    private fun resolveCategoryName(
        item: JSONObject,
        categoryMap: Map<String, String>,
        fallback: String
    ): String {
        val explicitName = item.optNonBlankString("category_name")
        if (explicitName != null) return explicitName

        val catId = item.optNonBlankString("category_id")
            ?: item.optJSONArray("category_ids")?.let { arr ->
                if (arr.length() > 0 && !arr.isNull(0)) {
                    arr.optString(0, "").trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                } else null
            }

        if (catId != null) {
            categoryMap[catId]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return fallback
    }

    private suspend fun getCategories(
        credentials: XtreamCredentials,
        action: String,
        defaultName: String
    ): Result<List<XtreamCategory>> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val url = "$server/player_api.php?username=$user&password=${credentials.password}&action=$action"

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string()?.trim() ?: "[]"
                if (!body.startsWith("[")) {
                    return@withContext Result.success(emptyList())
                }
                val jsonArray = JSONArray(body)
                val categories = mutableListOf<XtreamCategory>()
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val catId = item.optNonBlankString("category_id") ?: continue
                    val catName = item.optNonBlankString("category_name") ?: defaultName
                    categories.add(
                        XtreamCategory(
                            categoryId = catId,
                            categoryName = catName,
                            parentId = item.optInt("parent_id", 0)
                        )
                    )
                }
                Result.success(categories)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves live TV categories from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_live_categories
     */
    suspend fun getLiveCategories(credentials: XtreamCredentials): Result<List<XtreamCategory>> =
        getCategories(credentials, "get_live_categories", "Live TV")

    /**
     * Retrieves VOD (Movie) categories from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_vod_categories
     */
    suspend fun getVodCategories(credentials: XtreamCredentials): Result<List<XtreamCategory>> =
        getCategories(credentials, "get_vod_categories", "Movies")

    /**
     * Retrieves Series categories from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_series_categories
     */
    suspend fun getSeriesCategories(credentials: XtreamCredentials): Result<List<XtreamCategory>> =
        getCategories(credentials, "get_series_categories", "Series")

    /**
     * Retrieves live channels from Xtream Codes server and converts them to LiveChannel model.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_live_streams
     */
    suspend fun getLiveStreams(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        categoryMap: Map<String, String> = emptyMap()
    ): Result<List<LiveChannel>> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val pass = credentials.password
        val catParam = if (categoryId != null && categoryId != "All") "&category_id=$categoryId" else ""
        val url = "$server/player_api.php?username=$user&password=$pass&action=get_live_streams$catParam"

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string()?.trim() ?: "[]"
                if (!body.startsWith("[")) {
                    return@withContext Result.success(emptyList())
                }
                val jsonArray = JSONArray(body)
                val channels = mutableListOf<LiveChannel>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val streamId = item.optInt("stream_id", item.optString("stream_id", "0").toIntOrNull() ?: 0)
                    val name = item.optNonBlankString("name") ?: "Channel $streamId"
                    val catName = resolveCategoryName(item, categoryMap, "Live TV")
                    val logo = item.optNonBlankString("stream_icon")
                    val num = item.optInt("num", i + 1)

                    // Determine quality tag from stream name
                    val quality = when {
                        name.contains("4K", ignoreCase = true) || name.contains("UHD", ignoreCase = true) -> StreamQuality.UHD_4K
                        name.contains("FHD", ignoreCase = true) || name.contains("1080", ignoreCase = true) -> StreamQuality.FHD_1080P
                        else -> StreamQuality.HD_720P
                    }

                    // Standard Xtream live stream playback URL (.ts or .m3u8)
                    val streamUrl = "$server/live/$user/$pass/$streamId.ts"

                    channels.add(
                        LiveChannel(
                            id = streamId.toString(),
                            number = num,
                            name = name,
                            category = catName,
                            currentProgram = "Direct Stream • 60 FPS",
                            nextProgram = "Program Guide (EPG)",
                            quality = quality,
                            isFavorite = false,
                            isLocked = false,
                            logoUrl = logo,
                            isPublished = true,
                            providerId = "xtream",
                            streamUrl = streamUrl
                        )
                    )
                }
                Result.success(channels)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves VOD (Movies) from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_vod_streams
     */
    suspend fun getVodStreams(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        categoryMap: Map<String, String> = emptyMap()
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val pass = credentials.password
        val catParam = if (categoryId != null && categoryId != "All") "&category_id=$categoryId" else ""
        val url = "$server/player_api.php?username=$user&password=$pass&action=get_vod_streams$catParam"

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string()?.trim() ?: "[]"
                if (!body.startsWith("[")) {
                    return@withContext Result.success(emptyList())
                }
                val jsonArray = JSONArray(body)
                val movies = mutableListOf<VodItem>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val streamId = item.optInt("stream_id", item.optString("stream_id", "0").toIntOrNull() ?: 0)
                    val name = item.optNonBlankString("name") ?: "Movie $streamId"
                    val catName = resolveCategoryName(item, categoryMap, "Movies")
                    val poster = item.optNonBlankString("stream_icon")
                    val rating = item.optNonBlankString("rating") ?: "8.0"
                    val ext = item.optNonBlankString("container_extension") ?: "mp4"

                    val quality = if (name.contains("4K", ignoreCase = true)) StreamQuality.UHD_4K else StreamQuality.FHD_1080P
                    val streamUrl = "$server/movie/$user/$pass/$streamId.$ext"

                    movies.add(
                        VodItem(
                            id = streamId.toString(),
                            title = name,
                            category = catName,
                            type = MediaType.MOVIE,
                            rating = rating,
                            year = 2024,
                            duration = "VOD",
                            quality = quality,
                            description = "Full Movie Streaming via Xtream Server.",
                            isFavorite = false,
                            isPublished = true,
                            posterUrl = poster,
                            streamUrl = streamUrl
                        )
                    )
                }
                Result.success(movies)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves Series from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_series
     */
    suspend fun getSeriesStreams(
        credentials: XtreamCredentials,
        categoryId: String? = null,
        categoryMap: Map<String, String> = emptyMap()
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val pass = credentials.password
        val catParam = if (categoryId != null && categoryId != "All") "&category_id=$categoryId" else ""
        val url = "$server/player_api.php?username=$user&password=$pass&action=get_series$catParam"

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string()?.trim() ?: "[]"
                if (!body.startsWith("[")) {
                    return@withContext Result.success(emptyList())
                }
                val jsonArray = JSONArray(body)
                val series = mutableListOf<VodItem>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val seriesId = item.optInt("series_id", item.optString("series_id", "0").toIntOrNull() ?: 0)
                    val name = item.optNonBlankString("name") ?: "Series $seriesId"
                    val catName = resolveCategoryName(item, categoryMap, "Series")
                    val cover = item.optNonBlankString("cover")
                    val rating = item.optNonBlankString("rating") ?: "8.5"
                    val plot = item.optNonBlankString("plot") ?: "Complete TV Series Collection."
                    val releaseYear = item.optNonBlankString("releaseDate")?.take(4)?.toIntOrNull()
                        ?: item.optInt("releaseDate", 2024)

                    series.add(
                        VodItem(
                            id = "series_$seriesId",
                            title = name,
                            category = catName,
                            type = MediaType.SERIES,
                            rating = rating,
                            year = releaseYear,
                            duration = "Series",
                            quality = StreamQuality.FHD_1080P,
                            description = plot,
                            isFavorite = false,
                            episodesCount = null,
                            isPublished = true,
                            posterUrl = cover,
                            streamUrl = null
                        )
                    )
                }
                Result.success(series)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves full Series info, seasons and episodes from Xtream Codes server.
     * Endpoint: {serverUrl}/player_api.php?username={user}&password={pass}&action=get_series_info&series_id={series_id}
     */
    suspend fun getSeriesInfo(
        credentials: XtreamCredentials,
        seriesId: String
    ): Result<SeriesDetails> = withContext(Dispatchers.IO) {
        val server = normalizeServerUrl(credentials.serverUrl)
        val user = credentials.username.trim()
        val pass = credentials.password
        val cleanSeriesId = seriesId.removePrefix("series_").trim()
        val url = "$server/player_api.php?username=$user&password=$pass&action=get_series_info&series_id=$cleanSeriesId"

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: "{}"
                val json = JSONObject(body)

                val infoObj = json.optJSONObject("info") ?: JSONObject()
                val name = infoObj.optString("name", "Series $cleanSeriesId")
                val cover = infoObj.optString("cover", null).takeIf { !it.isNullOrBlank() }
                val plot = infoObj.optString("plot", "Complete TV Series collection.")
                val cast = infoObj.optString("cast", "")
                val director = infoObj.optString("director", "")
                val genre = infoObj.optString("genre", "Series")
                val rating = infoObj.optString("rating", "8.5")
                val releaseDate = infoObj.optString("releaseDate", "2024")

                val backdropArray = infoObj.optJSONArray("backdrop_path")
                val backdropUrl = if (backdropArray != null && backdropArray.length() > 0) {
                    backdropArray.optString(0, null).takeIf { !it.isNullOrBlank() }
                } else null

                // Parse Episodes by Season
                val episodesBySeason = mutableMapOf<Int, MutableList<SeriesEpisode>>()
                val episodesObj = json.optJSONObject("episodes")

                if (episodesObj != null) {
                    val seasonKeys = episodesObj.keys()
                    while (seasonKeys.hasNext()) {
                        val sKey = seasonKeys.next()
                        val sNum = sKey.toIntOrNull() ?: 1
                        val epArray = episodesObj.optJSONArray(sKey)
                        if (epArray != null) {
                            val list = episodesBySeason.getOrPut(sNum) { mutableListOf() }
                            for (j in 0 until epArray.length()) {
                                val epItem = epArray.getJSONObject(j)
                                val epId = epItem.optString("id", epItem.optInt("id", 0).toString())
                                val epNum = epItem.optInt("episode_num", epItem.optString("episode_num", "1").toIntOrNull() ?: (j + 1))
                                val epTitle = epItem.optString("title", "Épisode $epNum")
                                val containerExt = epItem.optString("container_extension", "mp4").ifBlank { "mp4" }
                                val epInfo = epItem.optJSONObject("info")
                                val durationSecs = epInfo?.optInt("duration_secs", 0) ?: 0
                                val epPlot = epInfo?.optString("plot", "") ?: ""
                                val epRating = epInfo?.optString("rating", rating)

                                val streamUrl = "$server/series/$user/$pass/$epId.$containerExt"

                                list.add(
                                    SeriesEpisode(
                                        id = epId,
                                        seriesId = cleanSeriesId,
                                        seasonId = sNum.toString(),
                                        episodeNumber = epNum,
                                        title = epTitle,
                                        durationMinutes = if (durationSecs > 0) (durationSecs / 60) else 45,
                                        description = epPlot,
                                        isPublished = true,
                                        streamUrl = streamUrl,
                                        containerExtension = containerExt,
                                        rating = epRating
                                    )
                                )
                            }
                            list.sortBy { it.episodeNumber }
                        }
                    }
                } else {
                    // Fallback for flat array of episodes
                    val flatArray = json.optJSONArray("episodes")
                    if (flatArray != null) {
                        for (j in 0 until flatArray.length()) {
                            val epItem = flatArray.getJSONObject(j)
                            val epId = epItem.optString("id", epItem.optInt("id", 0).toString())
                            val sNum = epItem.optInt("season", 1)
                            val epNum = epItem.optInt("episode_num", j + 1)
                            val epTitle = epItem.optString("title", "Épisode $epNum")
                            val containerExt = epItem.optString("container_extension", "mp4").ifBlank { "mp4" }
                            val epInfo = epItem.optJSONObject("info")
                            val durationSecs = epInfo?.optInt("duration_secs", 0) ?: 0
                            val epPlot = epInfo?.optString("plot", "") ?: ""

                            val streamUrl = "$server/series/$user/$pass/$epId.$containerExt"
                            val list = episodesBySeason.getOrPut(sNum) { mutableListOf() }
                            list.add(
                                SeriesEpisode(
                                    id = epId,
                                    seriesId = cleanSeriesId,
                                    seasonId = sNum.toString(),
                                    episodeNumber = epNum,
                                    title = epTitle,
                                    durationMinutes = if (durationSecs > 0) (durationSecs / 60) else 45,
                                    description = epPlot,
                                    isPublished = true,
                                    streamUrl = streamUrl,
                                    containerExtension = containerExt
                                )
                            )
                        }
                    }
                }

                // Parse Seasons
                val parsedSeasons = mutableListOf<SeriesSeason>()
                val seasonsArray = json.optJSONArray("seasons")
                if (seasonsArray != null && seasonsArray.length() > 0) {
                    for (i in 0 until seasonsArray.length()) {
                        val sItem = seasonsArray.getJSONObject(i)
                        val sNum = sItem.optInt("season_number", sItem.optString("season_number", "1").toIntOrNull() ?: (i + 1))
                        val sName = sItem.optString("name", "Saison $sNum")
                        val sEpisodesCount = sItem.optInt("episode_count", episodesBySeason[sNum]?.size ?: 0)
                        val sCover = sItem.optString("cover", null).takeIf { !it.isNullOrBlank() }
                        val sAirYear = sItem.optString("air_date", "2024").take(4).toIntOrNull() ?: 2024

                        parsedSeasons.add(
                            SeriesSeason(
                                id = "season_${cleanSeriesId}_$sNum",
                                seriesId = cleanSeriesId,
                                seasonNumber = sNum,
                                title = sName,
                                episodesCount = sEpisodesCount,
                                releaseYear = sAirYear,
                                coverUrl = sCover
                            )
                        )
                    }
                } else {
                    // Derive seasons from episodes keys
                    episodesBySeason.keys.sorted().forEach { sNum ->
                        parsedSeasons.add(
                            SeriesSeason(
                                id = "season_${cleanSeriesId}_$sNum",
                                seriesId = cleanSeriesId,
                                seasonNumber = sNum,
                                title = "Saison $sNum",
                                episodesCount = episodesBySeason[sNum]?.size ?: 0,
                                releaseYear = releaseDate.take(4).toIntOrNull() ?: 2024,
                                coverUrl = cover
                            )
                        )
                    }
                }

                if (parsedSeasons.isEmpty()) {
                    parsedSeasons.add(
                        SeriesSeason(
                            id = "season_${cleanSeriesId}_1",
                            seriesId = cleanSeriesId,
                            seasonNumber = 1,
                            title = "Saison 1",
                            episodesCount = 0,
                            releaseYear = releaseDate.take(4).toIntOrNull() ?: 2024,
                            coverUrl = cover
                        )
                    )
                }

                val details = SeriesDetails(
                    seriesId = cleanSeriesId,
                    title = name,
                    coverUrl = cover,
                    backdropUrl = backdropUrl,
                    plot = plot,
                    cast = cast,
                    director = director,
                    genre = genre,
                    rating = rating,
                    releaseDate = releaseDate,
                    seasons = parsedSeasons.sortedBy { it.seasonNumber },
                    episodesBySeason = episodesBySeason
                )

                Result.success(details)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

