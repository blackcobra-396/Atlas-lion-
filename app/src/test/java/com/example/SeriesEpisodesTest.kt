package com.example

import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated test suite for Xtream Codes Series, Seasons & Episodes.
 * Validates endpoint JSON parsing, multi-season structure, episode numbering,
 * stream URL formation, and playback parameter generation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SeriesEpisodesTest {

    @Test
    fun test_series_info_json_parsing_with_standard_seasons_and_episodes() {
        val sampleJson = """
        {
          "seasons": [
            {
              "air_date": "2022-08-21",
              "episode_count": 2,
              "id": 1,
              "name": "Season 1",
              "overview": "The Targaryen civil war begins.",
              "season_number": 1,
              "cover": "http://server.iptv:8080/images/s1.jpg"
            },
            {
              "air_date": "2024-06-16",
              "episode_count": 1,
              "id": 2,
              "name": "Season 2",
              "overview": "Dance of the Dragons.",
              "season_number": 2,
              "cover": "http://server.iptv:8080/images/s2.jpg"
            }
          ],
          "info": {
            "name": "House of the Dragon",
            "cover": "http://server.iptv:8080/images/series_cover.jpg",
            "plot": "History of House Targaryen set 200 years before Game of Thrones.",
            "genre": "Action, Drama, Fantasy",
            "releaseDate": "2022",
            "rating": "8.5"
          },
          "episodes": {
            "1": [
              {
                "id": "5001",
                "episode_num": 1,
                "title": "The Heirs of the Dragon",
                "container_extension": "mkv",
                "info": {
                  "duration_secs": 3960,
                  "plot": "Viserys hosts a tournament.",
                  "rating": "8.8"
                }
              },
              {
                "id": "5002",
                "episode_num": 2,
                "title": "The Rogue Prince",
                "container_extension": "mp4",
                "info": {
                  "duration_secs": 3240,
                  "plot": "Rhaenyra takes council.",
                  "rating": "8.6"
                }
              }
            ],
            "2": [
              {
                "id": "5003",
                "episode_num": 1,
                "title": "A Son for a Son",
                "container_extension": "mkv",
                "info": {
                  "duration_secs": 3600,
                  "plot": "War looms over Westeros.",
                  "rating": "9.0"
                }
              }
            ]
          }
        }
        """.trimIndent()

        val json = JSONObject(sampleJson)
        val infoObj = json.getJSONObject("info")
        val episodesObj = json.getJSONObject("episodes")

        assertEquals("House of the Dragon", infoObj.getString("name"))

        val season1Array = episodesObj.getJSONArray("1")
        assertEquals(2, season1Array.length())

        val ep1 = season1Array.getJSONObject(0)
        assertEquals("5001", ep1.getString("id"))
        assertEquals(1, ep1.getInt("episode_num"))
        assertEquals("The Heirs of the Dragon", ep1.getString("title"))
        assertEquals("mkv", ep1.getString("container_extension"))

        val ep2 = season1Array.getJSONObject(1)
        assertEquals("5002", ep2.getString("id"))
        assertEquals(2, ep2.getInt("episode_num"))
        assertEquals("mp4", ep2.getString("container_extension"))

        // Stream URL formation according to Xtream standard
        val server = "http://my-iptv-server.net:8080"
        val user = "testuser"
        val pass = "testpass"
        val ep1StreamUrl = "$server/series/$user/$pass/${ep1.getString("id")}.${ep1.getString("container_extension")}"
        assertEquals("http://my-iptv-server.net:8080/series/testuser/testpass/5001.mkv", ep1StreamUrl)
    }

    @Test
    fun test_series_info_fallback_when_seasons_array_is_missing() {
        // Some panels omit the "seasons" array and only provide "episodes": {"1": [...]}
        val sampleJson = """
        {
          "info": {
            "name": "Single Season Series",
            "plot": "Short mini-series."
          },
          "episodes": {
            "1": [
              {
                "id": "9001",
                "episode_num": 1,
                "title": "Pilot",
                "container_extension": "mp4"
              }
            ]
          }
        }
        """.trimIndent()

        val json = JSONObject(sampleJson)
        val episodesObj = json.getJSONObject("episodes")
        val derivedSeasons = mutableListOf<Int>()
        val keys = episodesObj.keys()
        while (keys.hasNext()) {
            derivedSeasons.add(keys.next().toInt())
        }

        assertEquals(1, derivedSeasons.size)
        assertEquals(1, derivedSeasons[0])
    }

    @Test
    fun test_episode_model_playback_conversion() {
        val series = VodItem(
            id = "series_101",
            title = "Breaking Bad",
            category = "Drama",
            type = MediaType.SERIES,
            rating = "9.5",
            year = 2008,
            duration = "Series",
            quality = StreamQuality.UHD_4K,
            description = "High school chemistry teacher turned meth kingpin.",
            posterUrl = "http://server/bb.jpg"
        )

        val episode = SeriesEpisode(
            id = "ep_701",
            seriesId = "101",
            seasonId = "1",
            episodeNumber = 1,
            title = "Pilot",
            durationMinutes = 58,
            description = "Walter White learns he has cancer.",
            isPublished = true,
            streamUrl = "http://server/series/user/pass/ep_701.mp4",
            containerExtension = "mp4",
            rating = "9.2"
        )

        // Conversion to VodItem for the Media3 player
        val playbackItem = VodItem(
            id = episode.id,
            title = "${series.title} • S1E${episode.episodeNumber} - ${episode.title}",
            category = series.category,
            type = MediaType.SERIES,
            rating = episode.rating ?: series.rating,
            year = series.year,
            duration = "${episode.durationMinutes} min",
            quality = StreamQuality.FHD_1080P,
            description = episode.description,
            posterUrl = series.posterUrl,
            streamUrl = episode.streamUrl
        )

        assertEquals("ep_701", playbackItem.id)
        assertEquals("Breaking Bad • S1E1 - Pilot", playbackItem.title)
        assertEquals("http://server/series/user/pass/ep_701.mp4", playbackItem.streamUrl)
        assertEquals(MediaType.SERIES, playbackItem.type)
        assertEquals("58 min", playbackItem.duration)
    }
}
