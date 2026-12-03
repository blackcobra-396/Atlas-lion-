package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.AtlasLionRepository
import com.example.data.XtreamCodesService
import com.example.data.XtreamPreferencesManager
import com.example.model.*
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.AtlasLionTheme
import com.example.ui.viewmodel.AtlasLionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogRefreshTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var prefsManager: XtreamPreferencesManager

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        prefsManager = XtreamPreferencesManager(context)
        prefsManager.clearCredentials()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        prefsManager.clearCredentials()
    }

    @Test
    fun test_manual_catalog_refresh_fetches_new_channels_movies_series_episodes_and_categories() = runTest {
        val catalogVersion = AtomicInteger(1)

        val mockInterceptor = Interceptor { chain ->
            val request = chain.request()
            val url = request.url
            val action = url.queryParameter("action")
            val seriesId = url.queryParameter("series_id")
            val version = catalogVersion.get()

            val jsonBody = when (action) {
                null -> """
                    {
                      "user_info": {
                        "username": "atlas_vip",
                        "auth": 1,
                        "status": "Active",
                        "exp_date": "1893456000",
                        "is_trial": 0,
                        "active_cons": "0",
                        "max_connections": "1"
                      },
                      "server_info": {
                        "server_protocol": "http",
                        "port": "8080",
                        "timezone": "UTC"
                      }
                    }
                """.trimIndent()

                "get_live_categories" -> if (version == 1) {
                    """[{"category_id":"10","category_name":"FR | Sport"}]"""
                } else {
                    """[
                        {"category_id":"10","category_name":"FR | Sport"},
                        {"category_id":"11","category_name":"FR | Cinéma UHD"}
                    ]"""
                }

                "get_vod_categories" -> if (version == 1) {
                    """[{"category_id":"20","category_name":"Action 2025"}]"""
                } else {
                    """[
                        {"category_id":"20","category_name":"Action 2025"},
                        {"category_id":"21","category_name":"Nouveautés 4K"}
                    ]"""
                }

                "get_series_categories" -> if (version == 1) {
                    """[{"category_id":"30","category_name":"Séries Drame"}]"""
                } else {
                    """[
                        {"category_id":"30","category_name":"Séries Drame"},
                        {"category_id":"31","category_name":"Séries Sci-Fi"}
                    ]"""
                }

                "get_live_streams" -> if (version == 1) {
                    """[{"num":1,"name":"Atlas Sport 1 FHD","stream_id":101,"category_id":"10"}]"""
                } else {
                    """[
                        {"num":1,"name":"Atlas Sport 1 FHD","stream_id":101,"category_id":"10"},
                        {"num":2,"name":"Atlas Cinéma 4K","stream_id":102,"category_id":"11"}
                    ]"""
                }

                "get_vod_streams" -> if (version == 1) {
                    """[{"num":1,"name":"Opération Atlas","stream_id":201,"category_id":"20","container_extension":"mp4"}]"""
                } else {
                    """[
                        {"num":1,"name":"Opération Atlas","stream_id":201,"category_id":"20","container_extension":"mp4"},
                        {"num":2,"name":"Dune Horizon 4K","stream_id":202,"category_id":"21","container_extension":"mkv"}
                    ]"""
                }

                "get_series" -> if (version == 1) {
                    """[{"num":1,"name":"Royaume d'Or","series_id":301,"category_id":"30"}]"""
                } else {
                    """[
                        {"num":1,"name":"Royaume d'Or","series_id":301,"category_id":"30"},
                        {"num":2,"name":"Chroniques Stellaires","series_id":302,"category_id":"31"}
                    ]"""
                }

                "get_series_info" -> if (seriesId == "302" || seriesId == "series_302") {
                    """
                    {
                      "seasons": [{"season_number": 1, "name": "Saison 1"}],
                      "info": {"name": "Chroniques Stellaires", "plot": "Épopée spatiale."},
                      "episodes": {
                        "1": [
                          {"id": "9101", "episode_num": 1, "title": "Départ", "container_extension": "mp4"},
                          {"id": "9102", "episode_num": 2, "title": "Orbite", "container_extension": "mkv"}
                        ]
                      }
                    }
                    """.trimIndent()
                } else {
                    val extraEpisode = if (version >= 2) {
                        """,{"id": "8102", "episode_num": 2, "title": "Le Retour", "container_extension": "mkv"}"""
                    } else ""
                    """
                    {
                      "seasons": [{"season_number": 1, "name": "Saison 1"}],
                      "info": {"name": "Royaume d'Or", "plot": "Saga historique."},
                      "episodes": {
                        "1": [
                          {"id": "8101", "episode_num": 1, "title": "Couronne", "container_extension": "mp4"}
                          $extraEpisode
                        ]
                      }
                    }
                    """.trimIndent()
                }

                else -> "[]"
            }

            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(jsonBody.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val okHttpClient = OkHttpClient.Builder().addInterceptor(mockInterceptor).build()
        val xtreamService = XtreamCodesService(okHttpClient)
        val repository = AtlasLionRepository(xtreamService).apply {
            xtreamPreferencesManager = prefsManager
        }

        val savedCreds = XtreamCredentials(
            serverUrl = "http://provider.example.com:8080",
            username = "atlas_vip",
            password = "secret_password",
            rememberMe = true
        )
        prefsManager.saveCredentials(savedCreds)

        val viewModel = AtlasLionViewModel(repository)

        suspend fun awaitRefresh() {
            testDispatcher.scheduler.advanceUntilIdle()
            val deadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.isCatalogRefreshing && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
                testDispatcher.scheduler.advanceUntilIdle()
            }
            testDispatcher.scheduler.advanceUntilIdle()
        }

        // Initial catalog sync (Version 1)
        viewModel.refreshXtreamCatalog()
        awaitRefresh()

        assertFalse(viewModel.uiState.value.isCatalogRefreshing)
        assertEquals(1, viewModel.channels.value.size)
        assertEquals("FR | Sport", viewModel.channels.value[0].category)

        // Mark channel 101 & movie 201 as favorites before updating catalog
        viewModel.toggleFavorite(viewModel.channels.value[0])
        val movieV1 = viewModel.vodItems.value.first { it.id == "201" }
        viewModel.toggleVodFavorite(movieV1)

        // Provider publishes new channels, movies, series, episodes & categories (Version 2)
        catalogVersion.set(2)
        viewModel.refreshXtreamCatalog()
        awaitRefresh()

        // Verify loading finished and NO status reports/statistics were emitted
        assertFalse(viewModel.uiState.value.isCatalogRefreshing)
        assertNull(viewModel.uiState.value.statusMessage)

        // Verify new channels & new Live category
        val channels = viewModel.channels.value
        assertEquals(2, channels.size)
        assertTrue(channels.first { it.id == "101" }.isFavorite)
        val newChannel = channels.first { it.id == "102" }
        assertEquals("Atlas Cinéma 4K", newChannel.name)
        assertEquals("FR | Cinéma UHD", newChannel.category)

        // Verify new movie & new Movie category + preserved favorite
        val movies = viewModel.vodItems.value.filter { it.type == MediaType.MOVIE }
        assertEquals(2, movies.size)
        assertTrue(movies.first { it.id == "201" }.isFavorite)
        val newMovie = movies.first { it.id == "202" }
        assertEquals("Dune Horizon 4K", newMovie.title)
        assertEquals("Nouveautés 4K", newMovie.category)

        // Verify new series & new Series category
        val seriesList = viewModel.vodItems.value.filter { it.type == MediaType.SERIES }
        assertEquals(2, seriesList.size)
        val newSeries = seriesList.first { it.id == "series_302" }
        assertEquals("Chroniques Stellaires", newSeries.title)
        assertEquals("Séries Sci-Fi", newSeries.category)

        // Verify new episodes are fetched for existing and newly added series
        val oldSeriesDetails = repository.getSeriesInfo("series_301").getOrThrow()
        assertEquals(2, oldSeriesDetails.episodesBySeason[1]?.size)
        assertEquals("Le Retour", oldSeriesDetails.episodesBySeason[1]?.get(1)?.title)

        val newSeriesDetails = repository.getSeriesInfo("series_302").getOrThrow()
        assertEquals(2, newSeriesDetails.episodesBySeason[1]?.size)
    }

    @Test
    fun test_home_screen_discrete_mise_a_jour_button_triggers_refresh_without_reports() {
        var refreshClickCount = 0

        composeTestRule.setContent {
            AtlasLionTheme {
                HomeScreen(
                    channels = emptyList(),
                    vodItems = emptyList(),
                    activeChannel = null,
                    selectedCategory = "All",
                    onCategorySelect = {},
                    onChannelSelect = {},
                    onFavoriteToggle = {},
                    onVodFavoriteToggle = {},
                    onExploreLive = {},
                    onExploreAdmin = {},
                    onExploreMovies = {},
                    onExploreSeries = {},
                    onExploreFavorites = {},
                    onExploreProfile = {},
                    onVodDetailClick = {},
                    isCatalogRefreshing = false,
                    onRefreshCatalog = { refreshClickCount++ }
                )
            }
        }

        val refreshButton = composeTestRule.onNodeWithTag("home_refresh_catalog_button")
        refreshButton.assertIsDisplayed()
        refreshButton.performClick()

        assertEquals(1, refreshClickCount)
    }
}
