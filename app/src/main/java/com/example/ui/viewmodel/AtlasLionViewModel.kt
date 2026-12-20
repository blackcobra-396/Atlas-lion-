package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AtlasLionRepository
import com.example.data.XtreamPreferencesManager
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AtlasUiState(
    val currentRoute: AtlasRoute = AtlasRoute.Home,
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val activePlayingChannel: LiveChannel? = null,
    val activeVodDetail: VodItem? = null,
    val statusMessage: String? = null,
    val showAdminLoginModal: Boolean = false,
    val showSubscriberLoginModal: Boolean = false,
    val showCreateSubscriberDialog: Boolean = false,
    val showFirebaseConfigDialog: Boolean = false,
    val showAdminAccessDeniedDialog: Boolean = false,
    val isXtreamLoading: Boolean = false,
    val xtreamErrorMessage: String? = null,
    val streamPlaybackError: String? = null,
    val activePlayingVod: VodItem? = null,
    val isLivePlayerFullscreen: Boolean = false,
    val selectedSeriesItem: VodItem? = null,
    val selectedSeriesDetails: SeriesDetails? = null,
    val isSeriesDetailsLoading: Boolean = false,
    val selectedSeasonNumber: Int = 1,
    val seriesErrorMessage: String? = null,
    val isCatalogRefreshing: Boolean = false
)

class AtlasLionViewModel(
    private val repository: AtlasLionRepository = AtlasLionRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AtlasUiState())
    val uiState: StateFlow<AtlasUiState> = _uiState.asStateFlow()

    val currentSubscriber = repository.currentSubscriber
    val currentAdmin = repository.currentAdmin
    val currentUser = repository.currentUser
    val packages = repository.packages
    val subscribers = repository.subscribers
    val channels = repository.channels
    val vodItems = repository.vodItems
    val providers = repository.providers
    val devices = repository.devices
    val auditLogs = repository.auditLogs
    val connectionLogs = repository.connectionLogs
    val isFirebaseConfigured = repository.isFirebaseConfigured

    val xtreamCredentials = repository.xtreamCredentials
    val xtreamAccountInfo = repository.xtreamAccountInfo
    val isXtreamAuthenticated = repository.isXtreamAuthenticated

    // Categories are published before content (progressive catalog), so the
    // UI can render category lists without waiting for the full catalog.
    val liveCategories = repository.liveCategories
    val vodCategories = repository.vodCategories
    val seriesCategories = repository.seriesCategories
    val isCatalogLoading = repository.isCatalogLoading
    val loadingCategoryKeys = repository.loadingCategoryKeys
    val loadedCategoryKeys = repository.loadedCategoryKeys
    val catalogLastUpdatedAtMs = repository.catalogLastUpdatedAtMs

    val liveCategoryNames: StateFlow<List<String>> = liveCategories
        .map { categories -> categories.map { it.categoryName }.distinct() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val movieCategoryNames: StateFlow<List<String>> = vodCategories
        .map { categories -> categories.map { it.categoryName }.distinct() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesCategoryNames: StateFlow<List<String>> = seriesCategories
        .map { categories -> categories.map { it.categoryName }.distinct() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Targeted collection: unrelated uiState changes (modals, playback…)
    // never retrigger filtering; only distinct category/query changes do.
    private val selectedCategoryFlow: Flow<String> =
        _uiState.map { it.selectedCategory }.distinctUntilChanged()

    @OptIn(FlowPreview::class)
    private val debouncedSearchQueryFlow: Flow<String> =
        _uiState.map { it.searchQuery.trim() }
            .distinctUntilChanged()
            .debounce { query -> if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }

    val filteredChannels: StateFlow<List<LiveChannel>> = combine(
        channels,
        selectedCategoryFlow,
        debouncedSearchQueryFlow
    ) { channelList, category, query ->
        channelList.filter { channel ->
            val matchesCategory = (category == "All" || channel.category.equals(category, ignoreCase = true))
            val matchesQuery = query.isBlank() ||
                channel.name.contains(query, ignoreCase = true) ||
                channel.category.contains(query, ignoreCase = true) ||
                channel.currentProgram.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMovies: StateFlow<List<VodItem>> = combine(
        vodItems,
        debouncedSearchQueryFlow
    ) { items, query ->
        items.filter {
            it.type == MediaType.MOVIE &&
                (query.isBlank() || it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSeries: StateFlow<List<VodItem>> = combine(
        vodItems,
        debouncedSearchQueryFlow
    ) { items, query ->
        items.filter {
            it.type == MediaType.SERIES &&
                (query.isBlank() || it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Catalog starts empty (no demo content): pick the first channel as
        // soon as the progressive load publishes one.
        viewModelScope.launch {
            val initial = channels.first { it.isNotEmpty() }.firstOrNull()
            _uiState.update { state ->
                if (state.activePlayingChannel == null) {
                    state.copy(activePlayingChannel = initial)
                } else {
                    state
                }
            }
        }
    }

    /** Keeps the preview channel valid after login/refresh (catalog may have changed). */
    private fun reconcileActiveChannel() {
        val current = _uiState.value.activePlayingChannel
        val replacement = when {
            current == null -> channels.value.firstOrNull()
            channels.value.none { it.id == current.id } -> channels.value.firstOrNull()
            else -> channels.value.first { it.id == current.id }
        }
        if (replacement != current) {
            _uiState.update { it.copy(activePlayingChannel = replacement) }
        }
    }

    // ==========================================
    // NAVIGATION & ACCESS CONTROL
    // ==========================================

    fun navigateTo(route: AtlasRoute) {
        val isAdminRoute = route is AtlasRoute.AdminDashboard || route is AtlasRoute.AdminClients ||
            route is AtlasRoute.AdminPackages || route is AtlasRoute.AdminProviders || route is AtlasRoute.AdminLogs

        if (isAdminRoute) {
            val admin = currentAdmin.value
            if (admin == null || admin.status != AccountStatus.ACTIVE) {
                _uiState.update { it.copy(showAdminLoginModal = true) }
                return
            }
        }
        _uiState.update { it.copy(currentRoute = route) }
    }

    // ==========================================
    // SUBSCRIBER AUTHENTICATION
    // ==========================================

    fun loginSubscriber(email: String, pass: String, onResult: (Boolean, String?) -> Unit) {
        val result = repository.loginSubscriber(email, pass)
        result.fold(
            onSuccess = { sub ->
                _uiState.update {
                    it.copy(
                        showSubscriberLoginModal = false,
                        statusMessage = "Authenticated as ${sub.displayName}"
                    )
                }
                onResult(true, null)
            },
            onFailure = { error ->
                _uiState.update { it.copy(statusMessage = error.message) }
                onResult(false, error.message)
            }
        )
    }

    fun logoutSubscriber() {
        // Delegates to Xtream logout when a session is active (clears catalog).
        repository.logoutSubscriber()
        _uiState.update {
            it.copy(
                activePlayingChannel = null,
                activePlayingVod = null,
                selectedSeriesItem = null,
                selectedSeriesDetails = null,
                statusMessage = "Logged out successfully"
            )
        }
    }

    // ==========================================
    // ADMINISTRATOR AUTHENTICATION
    // ==========================================

    fun loginAdmin(email: String, pass: String, onResult: (Boolean, String?) -> Unit) {
        val result = repository.loginAdmin(email, pass)
        result.fold(
            onSuccess = { admin ->
                _uiState.update {
                    it.copy(
                        showAdminLoginModal = false,
                        currentRoute = AtlasRoute.AdminDashboard,
                        statusMessage = "Admin access verified: ${admin.displayName}"
                    )
                }
                onResult(true, null)
            },
            onFailure = { error ->
                _uiState.update { it.copy(statusMessage = error.message) }
                onResult(false, error.message)
            }
        )
    }

    fun logoutAdmin() {
        repository.logoutAdmin()
        _uiState.update {
            it.copy(
                currentRoute = AtlasRoute.Home,
                statusMessage = "Admin session ended"
            )
        }
    }

    // ==========================================
    // SUBSCRIBER MANAGEMENT
    // ==========================================

    fun createSubscriber(email: String, displayName: String, packageId: String, onResult: (Boolean, String?) -> Unit) {
        val res = repository.createSubscriber(email, displayName, packageId)
        res.fold(
            onSuccess = { sub ->
                _uiState.update { it.copy(showCreateSubscriberDialog = false, statusMessage = "Created subscriber ${sub.email}") }
                onResult(true, null)
            },
            onFailure = { err ->
                _uiState.update { it.copy(statusMessage = err.message) }
                onResult(false, err.message)
            }
        )
    }

    fun toggleSubscriberStatus(subscriberId: String) {
        val res = repository.toggleSubscriberStatus(subscriberId)
        res.onSuccess { status ->
            _uiState.update { it.copy(statusMessage = "Subscriber status updated to $status") }
        }
    }

    fun extendSubscriberExpiration(subscriberId: String, additionalDays: Int) {
        val res = repository.extendSubscriberExpiration(subscriberId, additionalDays)
        res.onSuccess { newExpiry ->
            _uiState.update { it.copy(statusMessage = "Extended subscription. New expiry: $newExpiry") }
        }
    }

    fun assignPackage(subscriberId: String, packageId: String) {
        val res = repository.assignPackage(subscriberId, packageId)
        res.onSuccess { sub ->
            _uiState.update { it.copy(statusMessage = "Assigned ${sub.subscriptionTier} to ${sub.email}") }
        }
    }

    fun sendPasswordReset(email: String) {
        val res = repository.sendPasswordReset(email)
        res.fold(
            onSuccess = { msg -> _uiState.update { it.copy(statusMessage = msg) } },
            onFailure = { err -> _uiState.update { it.copy(statusMessage = err.message) } }
        )
    }

    // ==========================================
    // STREAMING & VOD ACTIONS
    // ==========================================

    fun setCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
        if (category != "All" && isXtreamAuthenticated.value) {
            // Targeted load: make sure this live category's content is present
            // (repository short-circuits when it is already loaded and fresh).
            liveCategories.value
                .firstOrNull { it.categoryName.equals(category, ignoreCase = true) }
                ?.let { loadXtreamCategory(MediaType.LIVE_TV, it.categoryId) }
        }
    }

    /**
     * Loads a single Xtream category's content on demand (progressive
     * catalog). Safe to call repeatedly: fresh, already-loaded categories
     * are served from the repository cache without a network request.
     */
    fun loadXtreamCategory(mediaType: MediaType, categoryId: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            repository.loadXtreamCategoryContent(mediaType, categoryId, forceRefresh)
                .onFailure { error ->
                    _uiState.update {
                        it.copy(statusMessage = "Échec du chargement de la catégorie : ${error.message}")
                    }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectChannel(channel: LiveChannel) {
        val sub = currentSubscriber.value
        if (sub != null && sub.status != AccountStatus.ACTIVE) {
            _uiState.update { it.copy(statusMessage = "Account is ${sub.status}. Playback restricted.") }
            return
        }
        _uiState.update { it.copy(activePlayingChannel = channel, statusMessage = "Streaming ${channel.name}") }
    }

    fun toggleFavorite(channel: LiveChannel) {
        repository.toggleChannelFavorite(channel.id)
    }

    fun toggleVodFavorite(vod: VodItem) {
        repository.toggleVodFavorite(vod.id)
    }

    // ==========================================
    // MODAL DIALOG CONTROLS
    // ==========================================

    fun setShowAdminLoginModal(show: Boolean) {
        _uiState.update { it.copy(showAdminLoginModal = show) }
    }

    fun setShowSubscriberLoginModal(show: Boolean) {
        _uiState.update { it.copy(showSubscriberLoginModal = show) }
    }

    fun setShowCreateSubscriberDialog(show: Boolean) {
        _uiState.update { it.copy(showCreateSubscriberDialog = show) }
    }

    fun setShowFirebaseConfigDialog(show: Boolean) {
        _uiState.update { it.copy(showFirebaseConfigDialog = show) }
    }

    fun dismissAdminDeniedDialog() {
        _uiState.update { it.copy(showAdminAccessDeniedDialog = false) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    // ==========================================
    // XTREAM CODES IPTV OPERATIONS
    // ==========================================

    fun initializeXtream(context: Context) {
        if (repository.xtreamPreferencesManager == null) {
            repository.xtreamPreferencesManager = XtreamPreferencesManager(context.applicationContext)
            val saved = repository.restoreSavedXtreamSession()
            if (saved != null) {
                viewModelScope.launch {
                    _uiState.update { it.copy(isXtreamLoading = true) }
                    val result = repository.loginXtream(saved)
                    if (result.isSuccess) reconcileActiveChannel()
                    _uiState.update { state ->
                        state.copy(
                            isXtreamLoading = false,
                            xtreamErrorMessage = if (result.isFailure) result.exceptionOrNull()?.message else null
                        )
                    }
                }
            }
        }
    }

    fun loginXtream(credentials: XtreamCredentials, onResult: ((Boolean, String?) -> Unit)? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isXtreamLoading = true, xtreamErrorMessage = null) }
            val result = repository.loginXtream(credentials)
            if (result.isSuccess) {
                reconcileActiveChannel()
                _uiState.update {
                    it.copy(
                        isXtreamLoading = false,
                        xtreamErrorMessage = null,
                        currentRoute = AtlasRoute.Home,
                        statusMessage = "Connecté à Xtream Codes avec succès"
                    )
                }
                onResult?.invoke(true, null)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Erreur de connexion Xtream Codes"
                _uiState.update {
                    it.copy(
                        isXtreamLoading = false,
                        xtreamErrorMessage = err
                    )
                }
                onResult?.invoke(false, err)
            }
        }
    }

    fun logoutXtream() {
        repository.logoutXtream()
        _uiState.update {
            it.copy(
                currentRoute = AtlasRoute.XtreamLogin,
                activePlayingChannel = null,
                activePlayingVod = null,
                selectedSeriesItem = null,
                selectedSeriesDetails = null,
                isSeriesDetailsLoading = false,
                seriesErrorMessage = null,
                statusMessage = "Session Xtream Codes fermée"
            )
        }
    }

    fun clearSavedXtreamCredentials() {
        repository.logoutXtream()
        _uiState.update {
            it.copy(
                xtreamErrorMessage = null,
                statusMessage = "Identifiants enregistrés supprimés"
            )
        }
    }

    fun clearXtreamError() {
        _uiState.update { it.copy(xtreamErrorMessage = null) }
    }

    fun hasSavedXtreamCredentials(): Boolean {
        return repository.hasSavedXtreamCredentials()
    }

    fun refreshXtreamCatalog() {
        if (_uiState.value.isCatalogRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCatalogRefreshing = true) }
            try {
                val refreshResult = repository.refreshXtreamCatalog()
                refreshResult.onFailure { error ->
                    _uiState.update {
                        it.copy(statusMessage = "Échec de la mise à jour du catalogue : ${error.message}")
                    }
                }
                reconcileActiveChannel()
                val selectedSeries = _uiState.value.selectedSeriesItem
                if (selectedSeries != null) {
                    val refreshedSeries = repository.vodItems.value.find { it.id == selectedSeries.id } ?: selectedSeries
                    val seriesResult = repository.getSeriesInfo(refreshedSeries.id)
                    seriesResult.onSuccess { details ->
                        _uiState.update { state ->
                            val availableSeasonNumbers = details.seasons.map { it.seasonNumber }
                            val nextSeason = if (state.selectedSeasonNumber in availableSeasonNumbers) {
                                state.selectedSeasonNumber
                            } else {
                                availableSeasonNumbers.firstOrNull() ?: 1
                            }
                            state.copy(
                                selectedSeriesItem = refreshedSeries,
                                selectedSeriesDetails = details,
                                selectedSeasonNumber = nextSeason,
                                seriesErrorMessage = null
                            )
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isCatalogRefreshing = false) }
            }
        }
    }

    fun reportStreamPlaybackError(error: String) {
        _uiState.update { it.copy(streamPlaybackError = error) }
    }

    fun clearStreamPlaybackError() {
        _uiState.update { it.copy(streamPlaybackError = null) }
    }

    fun reportPlaybackNetworkError(message: String, isSimultaneousLimitSuspected: Boolean) {
        if (isSimultaneousLimitSuspected) {
            _uiState.update { it.copy(streamPlaybackError = message) }
        } else {
            _uiState.update { it.copy(statusMessage = message) }
        }
    }

    fun playVod(vod: VodItem?) {
        _uiState.update { it.copy(activePlayingVod = vod) }
    }

    fun stopVod() {
        _uiState.update { it.copy(activePlayingVod = null) }
    }

    fun setLivePlayerFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isLivePlayerFullscreen = fullscreen) }
    }

    fun selectSeries(series: VodItem) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedSeriesItem = series,
                    isSeriesDetailsLoading = true,
                    selectedSeriesDetails = null,
                    selectedSeasonNumber = 1,
                    seriesErrorMessage = null
                )
            }
            val result = repository.getSeriesInfo(series.id)
            if (result.isSuccess) {
                val details = result.getOrNull()
                val firstSeason = details?.seasons?.firstOrNull()?.seasonNumber ?: 1
                _uiState.update {
                    it.copy(
                        isSeriesDetailsLoading = false,
                        selectedSeriesDetails = details,
                        selectedSeasonNumber = firstSeason,
                        seriesErrorMessage = null
                    )
                }
            } else {
                val err = result.exceptionOrNull()?.message ?: "Impossible de récupérer les saisons et épisodes"
                _uiState.update {
                    it.copy(
                        isSeriesDetailsLoading = false,
                        seriesErrorMessage = err
                    )
                }
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        _uiState.update { it.copy(selectedSeasonNumber = seasonNumber) }
    }

    fun closeSeriesDetails() {
        _uiState.update {
            it.copy(
                selectedSeriesItem = null,
                selectedSeriesDetails = null,
                isSeriesDetailsLoading = false,
                seriesErrorMessage = null
            )
        }
    }

    fun playEpisode(series: VodItem, seasonNumber: Int, episode: SeriesEpisode) {
        val vodEpisode = VodItem(
            id = episode.id,
            title = "${series.title} • S${seasonNumber}E${episode.episodeNumber} - ${episode.title}",
            category = series.category,
            type = MediaType.SERIES,
            rating = episode.rating ?: series.rating,
            year = series.year,
            duration = "${episode.durationMinutes} min",
            quality = StreamQuality.FHD_1080P,
            description = episode.description.ifBlank { series.description },
            posterUrl = episode.posterUrl ?: series.posterUrl,
            streamUrl = episode.streamUrl
        )
        playVod(vodEpisode)
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS: Long = 250L
    }
}

