package com.example.ui.components

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.model.StreamQuality
import com.example.ui.theme.*
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ATLAS_USER_AGENT = "AtlasLion/1.0 (Android; Atlas Lion Player)"
private const val MAX_NETWORK_RETRIES = 5
private const val PREF_AUDIO_LANGUAGE = "preferred_audio_language"
private const val PREF_AUDIO_LABEL = "preferred_audio_label"
private const val PREF_SUBTITLE_LANGUAGE = "preferred_subtitle_language"
private const val PREF_SUBTITLE_LABEL = "preferred_subtitle_label"
private const val SUBTITLES_OFF = "__off__"
private const val PREF_RESIZE_MODE = "preferred_resize_mode"

/** Chaîne proposée dans la liste par-dessus la vidéo (lecteur direct). */
data class AtlasPlayerChannel(
    val id: String,
    val number: Int,
    val name: String,
    val isCurrent: Boolean,
    val streamUrl: String? = null
)

/**
 * Lecteur vidéo ATLAS LION (AndroidX Media3 / ExoPlayer) pour les listes
 * fournies par l'utilisateur.
 *
 * - Direct HLS (.m3u8) et MPEG-TS (.ts), VOD progressive (MP4, MKV, TS…)
 * - Une seule instance ExoPlayer retenue entre aperçu et plein écran :
 *   la bascule ne recrée ni ne libère le lecteur, la lecture continue.
 * - Tampon adapté au direct, reprise automatique bornée sur erreur réseau.
 * - Plein écran en paysage sur téléphone, orientation libre à la sortie ;
 *   paysage maintenu sur Android TV.
 * - Navigation D-pad (Android TV / box TV), contrôles lecture/pause/seek.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun AtlasVideoPlayer(
    streamUrl: String?,
    title: String,
    subtitle: String? = null,
    quality: StreamQuality = StreamQuality.FHD_1080P,
    isLive: Boolean = true,
    isFullscreen: Boolean = false,
    onFullscreenToggle: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onError: ((message: String, isSimultaneousLimitSuspected: Boolean) -> Unit)? = null,
    channelList: List<AtlasPlayerChannel> = emptyList(),
    onChannelSelected: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    // Instance unique retenue hors composition : l'aperçu et le plein écran
    // sont deux branches Compose différentes, un simple remember() serait
    // recréé (et l'ancien libéré) à chaque bascule. Le holder conserve le
    // même ExoPlayer, son tampon et sa position ; la libération réelle n'a
    // lieu qu'après un délai de grâce sans aucun lecteur affiché.
    val exoPlayer = remember { AtlasPlayerHolder.acquire(context) }

    val latestStreamUrl by rememberUpdatedState(streamUrl)
    val latestIsLive by rememberUpdatedState(isLive)
    val latestOnError by rememberUpdatedState(onError)

    var playWhenReadyState by remember { mutableStateOf(exoPlayer.playWhenReady) }
    var isLoading by remember {
        mutableStateOf(
            exoPlayer.playbackState == Player.STATE_BUFFERING ||
                (AtlasPlayerHolder.loadedStreamUrl == streamUrl &&
                    exoPlayer.playbackState == Player.STATE_IDLE && !streamUrl.isNullOrBlank())
        )
    }
    var playerError by remember { mutableStateOf<String?>(null) }
    var retryMessage by remember { mutableStateOf<String?>(null) }
    var retryJob by remember { mutableStateOf<Job?>(null) }
    var positionBeforeErrorMs by remember { mutableLongStateOf(0L) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(exoPlayer.currentPosition.coerceAtLeast(0L)) }
    var totalDurationMs by remember { mutableLongStateOf(exoPlayer.duration.coerceAtLeast(0L)) }

    // --- Pistes audio / sous-titres ---------------------------------------
    var showTrackMenu by remember { mutableStateOf(false) }
    var tracksVersion by remember { mutableIntStateOf(0) }
    val trackMenuFocusRequester = remember { FocusRequester() }
    val trackButtonFocusRequester = remember { FocusRequester() }
    val trackPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("atlas_player_prefs", Context.MODE_PRIVATE)
    }

    // --- Contrôles plein écran (capture Reda 23/12/2026, sans multi-écran)
    var isLocked by remember { mutableStateOf(false) }
    var showChannelList by remember { mutableStateOf(false) }
    var channelListForMulti by remember { mutableStateOf(false) }
    var multiChannel by remember { mutableStateOf<AtlasPlayerChannel?>(null) }
    var multiSoundOnSecond by remember { mutableStateOf(false) }
    var showCastInfo by remember { mutableStateOf(false) }
    var lockHintVisible by remember { mutableStateOf(false) }
    var brightnessLevel by remember { mutableFloatStateOf(-1f) }
    var volumeLevel by remember { mutableFloatStateOf(-1f) }
    var gestureIndicator by remember { mutableStateOf<String?>(null) }
    var gestureIndicatorValue by remember { mutableFloatStateOf(0f) }
    var playerResizeMode by remember {
        mutableIntStateOf(
            trackPrefs.getInt(PREF_RESIZE_MODE, AspectRatioFrameLayout.RESIZE_MODE_FIT)
        )
    }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val channelListState = rememberLazyListState()

    // --- Télécommande / D-pad ---------------------------------------------
    // Le focus doit toujours être quelque part de connu : le bouton
    // lecture/pause quand les contrôles sont affichés, la racine du lecteur
    // quand ils sont masqués. Sans ça, OK et les flèches tombent dans le
    // vide (surface vidéo ou zone plein écran) et rien ne répond.
    val playerRootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val channelListButtonFocusRequester = remember { FocusRequester() }
    val channelListFocusRequester = remember { FocusRequester() }
    val castCloseFocusRequester = remember { FocusRequester() }
    val lockButtonFocusRequester = remember { FocusRequester() }
    var focusedControl by remember { mutableStateOf<String?>(null) }
    var seekIndicator by remember { mutableStateOf<String?>(null) }

    fun togglePlayPause() {
        when {
            exoPlayer.playbackState == Player.STATE_ENDED -> {
                AtlasPlayerHolder.desiredPlayWhenReady = true
                exoPlayer.seekTo(0L)
                exoPlayer.play()
            }
            exoPlayer.playWhenReady -> {
                AtlasPlayerHolder.desiredPlayWhenReady = false
                exoPlayer.pause()
            }
            else -> {
                AtlasPlayerHolder.desiredPlayWhenReady = true
                exoPlayer.play()
            }
        }
        areControlsVisible = true
    }

    fun seekBy(deltaMs: Long) {
        if (isLive) return
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: totalDurationMs
        val target = (exoPlayer.currentPosition + deltaMs)
            .coerceAtLeast(0L)
            .let { if (duration > 0L) it.coerceAtMost(duration) else it }
        exoPlayer.seekTo(target)
        currentPositionMs = target
        seekIndicator = if (deltaMs < 0L) "-10 s" else "+10 s"
        areControlsVisible = true
    }

    fun focusPlayPause() {
        coroutineScope.launch {
            delay(60)
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    fun showGestureIndicator(kind: String, value: Float) {
        gestureIndicator = kind
        gestureIndicatorValue = value.coerceIn(0f, 1f)
        areControlsVisible = true
    }

    fun adjustBrightness(deltaFraction: Float) {
        val act = context.findActivity() ?: return
        val attrs = act.window.attributes
        val current = when {
            brightnessLevel >= 0f -> brightnessLevel
            attrs.screenBrightness >= 0f -> attrs.screenBrightness
            else -> 0.5f
        }
        val next = (current + deltaFraction).coerceIn(0.01f, 1f)
        brightnessLevel = next
        attrs.screenBrightness = next
        act.window.attributes = attrs
        showGestureIndicator("brightness", next)
    }

    fun adjustVolume(deltaFraction: Float) {
        val manager = audioManager ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = if (volumeLevel >= 0f) volumeLevel
            else manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
        val next = (current + deltaFraction).coerceIn(0f, 1f)
        volumeLevel = next
        manager.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            (next * max).toInt().coerceIn(0, max),
            0
        )
        showGestureIndicator("volume", next)
    }

    fun cycleResizeMode() {
        playerResizeMode = when (playerResizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        trackPrefs.edit().putInt(PREF_RESIZE_MODE, playerResizeMode).apply()
        areControlsVisible = true
    }

    fun resizeModeLabel(): String = when (playerResizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Remplir (étirer)"
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoomer (recadrer)"
        else -> "Adapter (original)"
    }

    // Restaure la luminosité système à la sortie du lecteur.
    DisposableEffect(context) {
        onDispose {
            context.findActivity()?.let { act ->
                val attrs = act.window.attributes
                attrs.screenBrightness = -1f
                act.window.attributes = attrs
            }
        }
    }

    // L'indicateur luminosité/volume disparaît après un court délai.
    LaunchedEffect(gestureIndicator, gestureIndicatorValue) {
        if (gestureIndicator != null) {
            delay(900)
            gestureIndicator = null
        }
    }

    LaunchedEffect(seekIndicator) {
        if (seekIndicator != null) {
            delay(900)
            seekIndicator = null
        }
    }

    fun closeTrackMenu() {
        showTrackMenu = false
        // Rend le focus D-pad au bouton qui a ouvert le menu.
        coroutineScope.launch {
            delay(60)
            runCatching { trackButtonFocusRequester.requestFocus() }
        }
    }

    fun onAudioTrackSelected(option: AtlasTrackOption) {
        selectTrack(exoPlayer, option)
        AtlasPlayerHolder.preferredTracksAppliedForUrl = latestStreamUrl
        trackPrefs.edit()
            .putString(PREF_AUDIO_LANGUAGE, option.language.orEmpty())
            .putString(PREF_AUDIO_LABEL, option.rawLabel.orEmpty())
            .apply()
        tracksVersion += 1
    }

    fun onSubtitleTrackSelected(option: AtlasTrackOption) {
        selectTrack(exoPlayer, option)
        AtlasPlayerHolder.preferredTracksAppliedForUrl = latestStreamUrl
        trackPrefs.edit()
            .putString(PREF_SUBTITLE_LANGUAGE, option.language.orEmpty())
            .putString(PREF_SUBTITLE_LABEL, option.rawLabel.orEmpty())
            .apply()
        tracksVersion += 1
    }

    fun onSubtitlesDisabled() {
        disableSubtitles(exoPlayer)
        AtlasPlayerHolder.preferredTracksAppliedForUrl = latestStreamUrl
        trackPrefs.edit()
            .putString(PREF_SUBTITLE_LANGUAGE, SUBTITLES_OFF)
            .putString(PREF_SUBTITLE_LABEL, "")
            .apply()
        tracksVersion += 1
    }

    // Réapplique la langue préférée mémorisée quand un nouveau flux expose
    // une piste correspondante, une seule fois par flux pour ne jamais
    // contredire un choix manuel fait pendant la lecture.
    fun applyPreferredTracks(tracks: Tracks) {
        val url = latestStreamUrl
        if (url.isNullOrBlank() || AtlasPlayerHolder.preferredTracksAppliedForUrl == url) return
        val audioOptions = buildTrackOptions(tracks, C.TRACK_TYPE_AUDIO)
        val subtitleOptions = buildTrackOptions(tracks, C.TRACK_TYPE_TEXT)
        if (audioOptions.isEmpty() && subtitleOptions.isEmpty()) return

        var audioResolved = true
        val preferredAudioLanguage = trackPrefs.getString(PREF_AUDIO_LANGUAGE, null)
        val preferredAudioLabel = trackPrefs.getString(PREF_AUDIO_LABEL, null)
        if (!preferredAudioLanguage.isNullOrBlank() || !preferredAudioLabel.isNullOrBlank()) {
            val match = findPreferredTrack(audioOptions, preferredAudioLanguage, preferredAudioLabel)
            audioResolved = match != null
            if (match != null && !match.isSelected) selectTrack(exoPlayer, match)
        }

        var subtitlesResolved = true
        val preferredSubtitleLanguage = trackPrefs.getString(PREF_SUBTITLE_LANGUAGE, null)
        val preferredSubtitleLabel = trackPrefs.getString(PREF_SUBTITLE_LABEL, null)
        when {
            preferredSubtitleLanguage == SUBTITLES_OFF -> disableSubtitles(exoPlayer)
            !preferredSubtitleLanguage.isNullOrBlank() || !preferredSubtitleLabel.isNullOrBlank() -> {
                val match = findPreferredTrack(
                    subtitleOptions, preferredSubtitleLanguage, preferredSubtitleLabel
                )
                subtitlesResolved = match != null
                if (match != null && !match.isSelected) selectTrack(exoPlayer, match)
            }
        }

        if (audioResolved && subtitlesResolved) {
            AtlasPlayerHolder.preferredTracksAppliedForUrl = url
        }
    }

    // --- Orientation -------------------------------------------------------
    // Téléphone : plein écran = paysage capteur, sortie = orientation libre
    // (UNSPECIFIED laisse le système/manifeste décider et respecte le
    // verrouillage de rotation de l'utilisateur). Android TV : paysage forcé.
    val activity = remember(context) { context.findActivity() }
    val isTv = remember(context) { context.isTelevision() }

    // Compteur partagé : quand l'aperçu laisse la place au plein écran (ou
    // l'inverse), le dispose de l'ancienne branche ne doit pas restaurer
    // l'orientation libre par-dessus celle que la nouvelle vient de poser.
    DisposableEffect(activity, isTv) {
        AtlasPlayerHolder.retainOrientation()
        onDispose { AtlasPlayerHolder.releaseOrientation(activity, isTv) }
    }
    LaunchedEffect(isFullscreen, isTv, activity) {
        activity?.requestedOrientation = when {
            isTv -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Auto-hide HUD controls after 5 seconds of continuous playback
    LaunchedEffect(areControlsVisible, playWhenReadyState, playerError, showTrackMenu, showChannelList, showCastInfo, isLocked) {
        if (areControlsVisible && playWhenReadyState && playerError == null && !showTrackMenu && !showChannelList && !showCastInfo && !isLocked) {
            delay(5000)
            areControlsVisible = false
        }
    }

    // Periodic progress tracker for VOD seeking
    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!latestIsLive && exoPlayer.isPlaying) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(1000)
        }
    }

    // Charge le flux uniquement s'il change. Même URL après une bascule
    // aperçu <-> plein écran : on ne recharge rien, on restaure seulement
    // l'intention de lecture (le detach avait mis en pause pendant la grâce).
    LaunchedEffect(streamUrl, exoPlayer) {
        if (streamUrl.isNullOrBlank()) {
            retryJob?.cancel()
            retryMessage = null
            AtlasPlayerHolder.clearLoadedStream()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            isLoading = false
            playerError = "Aucun flux disponible pour cette chaîne / vidéo"
            return@LaunchedEffect
        }

        if (AtlasPlayerHolder.loadedStreamUrl == streamUrl) {
            playerError = null
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                // Source en erreur ou arrêtée : re-préparer la même source
                // sans la recréer (le compteur de reprises reste borné).
                isLoading = true
                exoPlayer.prepare()
            } else {
                isLoading = exoPlayer.playbackState == Player.STATE_BUFFERING
            }
            exoPlayer.playWhenReady = AtlasPlayerHolder.desiredPlayWhenReady
            return@LaunchedEffect
        }

        isLoading = true
        playerError = null
        retryMessage = null
        retryJob?.cancel()
        AtlasPlayerHolder.retryAttempts = 0
        AtlasPlayerHolder.desiredPlayWhenReady = true
        AtlasPlayerHolder.preferredTracksAppliedForUrl = null
        positionBeforeErrorMs = 0L
        currentPositionMs = 0L
        totalDurationMs = 0L

        try {
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(streamUrl))
                .apply { mimeTypeForStream(streamUrl)?.let { setMimeType(it) } }
                .build()

            // HLS / MPEG-TS / progressif choisis selon l'extension réelle du
            // chemin (les paramètres de requête sont ignorés), repli sur la
            // fabrique par défaut pour les URL sans extension.
            exoPlayer.setMediaSource(AtlasPlayerHolder.createMediaSource(streamUrl, mediaItem))
            AtlasPlayerHolder.markLoadedStream(streamUrl)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } catch (e: Exception) {
            isLoading = false
            playerError = "Impossible d'initialiser le flux : ${e.localizedMessage}"
            latestOnError?.invoke(playerError ?: "", false)
        }
    }

    // Player events listener (Loading, Errors, Playback states)
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> isLoading = true
                    Player.STATE_READY -> {
                        isLoading = false
                        playerError = null
                        retryMessage = null
                        retryJob?.cancel()
                        retryJob = null
                        AtlasPlayerHolder.retryAttempts = 0
                        totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
                    }
                    Player.STATE_ENDED -> {
                        isLoading = false
                        AtlasPlayerHolder.resumeAfterForeground = false
                    }
                    Player.STATE_IDLE -> {}
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playWhenReadyState = playWhenReady
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksVersion += 1
                applyPreferredTracks(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                val responseCode = error.httpResponseCode()
                val causes = generateSequence<Throwable>(error.cause) { it.cause }.toList()
                if (!latestIsLive) {
                    positionBeforeErrorMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }

                // Reprise automatique bornée sur erreur réseau transitoire :
                // 5 tentatives max, backoff 1 s, 2 s, 4 s, 8 s, 15 s.
                // 401/403/404 et erreurs de décodage ne sont pas réessayés.
                if (isRetryableNetworkError(error, responseCode) &&
                    AtlasPlayerHolder.retryAttempts < MAX_NETWORK_RETRIES &&
                    !latestStreamUrl.isNullOrBlank()
                ) {
                    AtlasPlayerHolder.retryAttempts += 1
                    val attempt = AtlasPlayerHolder.retryAttempts
                    val backoffMs = (1_000L shl (attempt - 1)).coerceAtMost(15_000L)
                    val urlAtError = latestStreamUrl
                    isLoading = true
                    playerError = null
                    retryMessage = "Reconnexion au flux… tentative $attempt/$MAX_NETWORK_RETRIES"
                    retryJob?.cancel()
                    retryJob = coroutineScope.launch {
                        delay(backoffMs)
                        if (latestStreamUrl == urlAtError &&
                            AtlasPlayerHolder.loadedStreamUrl == urlAtError &&
                            AtlasPlayerHolder.isRetained(exoPlayer)
                        ) {
                            if (latestIsLive) {
                                exoPlayer.seekToDefaultPosition()
                            }
                            exoPlayer.prepare()
                            if (!latestIsLive && positionBeforeErrorMs > 0L) {
                                exoPlayer.seekTo(positionBeforeErrorMs)
                            }
                            exoPlayer.playWhenReady = AtlasPlayerHolder.desiredPlayWhenReady
                        }
                    }
                    return
                }

                isLoading = false
                retryMessage = null
                val (message, isLimitSuspected) = when {
                    responseCode == 401 || responseCode == 403 -> Pair(
                        "Accès au flux refusé (HTTP $responseCode). Vérifiez votre liste ou assurez-vous qu'aucun autre appareil ne lit ce compte.",
                        true
                    )
                    responseCode == 404 -> Pair(
                        "Flux momentanément indisponible sur le serveur de votre liste (HTTP 404).",
                        false
                    )
                    responseCode != null && responseCode >= 500 -> Pair(
                        "Erreur interne du serveur de votre liste (HTTP $responseCode).",
                        false
                    )
                    causes.any { it is java.net.SocketTimeoutException } -> Pair(
                        "Délai de connexion dépassé (Timeout). Flux trop lent.",
                        false
                    )
                    causes.any {
                        it is java.net.ConnectException || it is java.net.UnknownHostException
                    } -> Pair(
                        "Impossible de contacter le serveur de votre liste.",
                        false
                    )
                    else -> Pair(
                        "Erreur de lecture du flux : ${error.localizedMessage ?: error.errorCodeName}",
                        false
                    )
                }
                playerError = message
                latestOnError?.invoke(message, isLimitSuspected)
            }
        }

        exoPlayer.addListener(listener)
        // Lecteur retenu déjà chargé (bascule aperçu/plein écran) : les
        // pistes sont déjà connues, appliquer la préférence si besoin.
        applyPreferredTracks(exoPlayer.currentTracks)
        onDispose {
            retryJob?.cancel()
            exoPlayer.removeListener(listener)
        }
    }

    // Cycle de vie : pause en arrière-plan, reprise au retour si la lecture
    // était voulue. Aucune libération ici (ni ON_DESTROY, ni dispose) : le
    // seul point de release() est le holder, après le délai de grâce, ce qui
    // supprime la double libération et la coupure à la bascule plein écran.
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    AtlasPlayerHolder.resumeAfterForeground =
                        AtlasPlayerHolder.desiredPlayWhenReady && exoPlayer.playWhenReady
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (AtlasPlayerHolder.resumeAfterForeground) {
                        exoPlayer.playWhenReady = true
                    }
                    AtlasPlayerHolder.resumeAfterForeground = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Détachement de cette branche Compose : décrémente le compteur du
    // holder. Si l'autre branche (aperçu/plein écran) prend le relais, le
    // lecteur n'est ni arrêté ni libéré ; sinon libération différée unique.
    DisposableEffect(exoPlayer) {
        onDispose { AtlasPlayerHolder.detach(exoPlayer) }
    }

    // Android TV Back Button handling in fullscreen
    if (isFullscreen) {
        BackHandler {
            if (onFullscreenToggle != null) {
                onFullscreenToggle()
            } else if (onBackClick != null) {
                onBackClick()
            }
        }
    }

    // Déclaré après le handler plein écran : Retour ferme d'abord le menu
    // des langues, sans quitter le lecteur.
    BackHandler(enabled = showTrackMenu) {
        closeTrackMenu()
    }
    BackHandler(enabled = showChannelList) {
        showChannelList = false
        coroutineScope.launch {
            delay(60)
            runCatching { channelListButtonFocusRequester.requestFocus() }
        }
    }
    BackHandler(enabled = showCastInfo) {
        showCastInfo = false
        focusPlayPause()
    }
    // Verrouillé : Retour (télécommande) déverrouille, seul geste accepté.
    BackHandler(enabled = isLocked) {
        isLocked = false
        lockHintVisible = false
        areControlsVisible = true
        focusPlayPause()
    }
    // Focus initial : cadenas quand verrouillé, bouton Fermer du panneau Cast.
    LaunchedEffect(isLocked) {
        if (isLocked) {
            delay(60)
            runCatching { lockButtonFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(showCastInfo) {
        if (showCastInfo) {
            delay(60)
            runCatching { castCloseFocusRequester.requestFocus() }
        }
    }

    // Focus initial du menu sur la piste audio active (ou la première).
    LaunchedEffect(showTrackMenu) {
        if (showTrackMenu) {
            delay(60)
            runCatching { trackMenuFocusRequester.requestFocus() }
        }
    }

    // Focus initial sur lecture/pause à l'entrée en plein écran, et retour
    // du focus à la racine quand les contrôles se masquent : les touches de
    // la télécommande sont alors captées par onPreviewKeyEvent ci-dessous
    // au lieu d'être perdues avec les boutons disparus.
    LaunchedEffect(isFullscreen) {
        if (isFullscreen) focusPlayPause()
    }
    LaunchedEffect(areControlsVisible, isFullscreen) {
        if (isFullscreen && !areControlsVisible && !showTrackMenu && !showChannelList) {
            delay(80)
            runCatching { playerRootFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .focusRequester(playerRootFocusRequester)
            .onFocusChanged { if (it.isFocused) focusedControl = "root" }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val overlayOpen = showTrackMenu || showChannelList || showCastInfo
                when (event.key) {
                    Key.MediaPlayPause -> {
                        if (!isLocked && !overlayOpen) togglePlayPause()
                        true
                    }
                    Key.MediaPlay -> {
                        if (!isLocked && !overlayOpen && !exoPlayer.playWhenReady) togglePlayPause()
                        true
                    }
                    Key.MediaPause -> {
                        if (!isLocked && !overlayOpen && exoPlayer.playWhenReady) togglePlayPause()
                        true
                    }
                    Key.MediaRewind, Key.MediaSkipBackward -> {
                        if (!isLocked && !overlayOpen) seekBy(-10_000L)
                        true
                    }
                    Key.MediaFastForward, Key.MediaSkipForward -> {
                        if (!isLocked && !overlayOpen) seekBy(10_000L)
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> when {
                        isLocked -> {
                            isLocked = false
                            lockHintVisible = false
                            areControlsVisible = true
                            focusPlayPause()
                            true
                        }
                        overlayOpen -> false // OK active l'option focalisée du menu
                        !areControlsVisible -> {
                            togglePlayPause()
                            focusPlayPause()
                            true
                        }
                        focusedControl == null || focusedControl == "root" ||
                            focusedControl == "playPause" -> {
                            togglePlayPause()
                            true
                        }
                        else -> false // OK active le bouton focalisé (sous-titres, etc.)
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        val delta = if (event.key == Key.DirectionLeft) -10_000L else 10_000L
                        when {
                            isLocked || overlayOpen -> false
                            !areControlsVisible -> {
                                areControlsVisible = true
                                if (!isLive) seekBy(delta)
                                focusPlayPause()
                                true
                            }
                            !isLive && (focusedControl == null || focusedControl == "root" ||
                                focusedControl == "playPause" || focusedControl == "replay" ||
                                focusedControl == "forward" || focusedControl == "slider") -> {
                                seekBy(delta)
                                true
                            }
                            else -> false // déplacement du focus entre boutons
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown -> when {
                        isLocked || overlayOpen -> false
                        !areControlsVisible -> {
                            areControlsVisible = true
                            focusPlayPause()
                            true
                        }
                        else -> false // navigation D-pad entre les rangées de boutons
                    }
                    else -> false
                }
            }
            .focusable()
            // Tactile uniquement, NON focusable : une zone plein écran
            // cliquable captait le focus D-pad et piégeait la télécommande.
            .pointerInput(isLocked, showChannelList, showTrackMenu) {
                detectTapGestures {
                    if (!isLocked && !showChannelList && !showTrackMenu) {
                        areControlsVisible = !areControlsVisible
                    }
                }
            }
            .testTag("atlas_video_player")
    ) {
        // Video Surface via AndroidX Media3 PlayerView
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false // Custom ATLAS LION Gold & Black HUD controls
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    resizeMode = playerResizeMode
                    // La surface vidéo ne doit jamais prendre le focus
                    // télécommande : les contrôles Compose le gardent.
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    // Garde la dernière image pendant un reset/reconnexion
                    // plutôt qu'un écran noir.
                    setKeepContentOnPlayerReset(true)
                }
            },
            update = { playerView ->
                // Ne ré-attacher la surface que si elle change vraiment :
                // réassigner le même lecteur provoque un clignotement.
                if (playerView.player != exoPlayer) {
                    playerView.player = exoPlayer
                }
                if (playerView.resizeMode != playerResizeMode) {
                    playerView.resizeMode = playerResizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Loading Spinner Overlay
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = AtlasGold,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(46.dp)
                    )
                    Text(
                        text = retryMessage
                            ?: if (isLive) "Chargement du direct..." else "Mise en mémoire tampon...",
                        color = AtlasGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Error Banner Overlay
        playerError?.let { errText ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Erreur",
                        tint = AtlasWarningAmber,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = errText,
                        color = AtlasTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    GoldenButton(
                        text = "Réessayer la lecture",
                        icon = Icons.Default.Refresh,
                        onClick = {
                            if (!streamUrl.isNullOrBlank()) {
                                retryJob?.cancel()
                                AtlasPlayerHolder.retryAttempts = 0
                                AtlasPlayerHolder.desiredPlayWhenReady = true
                                playerError = null
                                retryMessage = null
                                isLoading = true
                                if (isLive) exoPlayer.seekToDefaultPosition()
                                exoPlayer.prepare()
                                if (!isLive && positionBeforeErrorMs > 0L) {
                                    exoPlayer.seekTo(positionBeforeErrorMs)
                                }
                                exoPlayer.playWhenReady = true
                            }
                        }
                    )
                }
            }
        }

        // Zones de glissement vertical plein écran : luminosité à gauche,
        // volume à droite (tactile téléphone ; la télécommande garde le D-pad).
        if (isFullscreen && !isLocked && !showChannelList && !showTrackMenu && playerError == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.28f)
                    .fillMaxHeight(0.55f)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            adjustBrightness(-dragAmount / size.height.coerceAtLeast(1))
                        }
                    }
                    .testTag("player_brightness_gesture")
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.28f)
                    .fillMaxHeight(0.55f)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            adjustVolume(-dragAmount / size.height.coerceAtLeast(1))
                        }
                    }
                    .testTag("player_volume_gesture")
            )
        }

        // Indicateur visuel luminosité / volume pendant le glissement.
        gestureIndicator?.let { kind ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier
                    .align(if (kind == "brightness") Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 28.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = if (kind == "brightness") Icons.Default.BrightnessHigh
                            else Icons.Default.VolumeUp,
                        contentDescription = if (kind == "brightness") "Luminosité" else "Volume",
                        tint = AtlasGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(110.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(gestureIndicatorValue.coerceIn(0.02f, 1f))
                                .background(AtlasGold)
                        )
                    }
                    Text(
                        text = "${(gestureIndicatorValue * 100).toInt()} %",
                        color = AtlasTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Retour visuel du saut -10 s / +10 s (télécommande et boutons).
        seekIndicator?.let { label ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = label,
                    color = AtlasGold,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                )
            }
        }

        // Animated HUD Controls (Top Bar, Center Play/Pause, Bottom Bar)
        AnimatedVisibility(
            visible = areControlsVisible && playerError == null && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.75f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .padding(14.dp)
            ) {
                // Top Header: Back, Title, Live Badge, Quality Badge, Fullscreen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onBackClick != null || isFullscreen) {
                            PlayerIconButton(
                                icon = Icons.Default.ArrowBack,
                                contentDescription = "Retour",
                                onFocusChanged = { if (it) focusedControl = "back" },
                                onClick = {
                                    if (isFullscreen && onFullscreenToggle != null) {
                                        onFullscreenToggle()
                                    } else {
                                        onBackClick?.invoke()
                                    }
                                }
                            )
                        }

                        if (isLive) {
                            LiveBadge()
                        } else {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = AtlasVioletDark,
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasVioletLight)
                            ) {
                                Text(
                                    text = "VOD",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AtlasGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = title,
                                color = AtlasTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    color = AtlasTextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QualityBadge(quality = quality)

                        if (isFullscreen) {
                            PlayerIconButton(
                                icon = Icons.Default.Cast,
                                contentDescription = "Cast",
                                onFocusChanged = { if (it) focusedControl = "cast" },
                                onClick = {
                                    areControlsVisible = true
                                    showCastInfo = true
                                }
                            )
                            PlayerIconButton(
                                icon = Icons.Default.LockOpen,
                                contentDescription = "Verrouiller l'écran",
                                onFocusChanged = { if (it) focusedControl = "lock" },
                                onClick = {
                                    isLocked = true
                                    lockHintVisible = false
                                    showChannelList = false
                                    showCastInfo = false
                                    if (showTrackMenu) closeTrackMenu()
                                }
                            )
                        }

                        PlayerIconButton(
                            icon = Icons.Default.Subtitles,
                            contentDescription = "Langues et sous-titres",
                            focusRequester = trackButtonFocusRequester,
                            onFocusChanged = { if (it) focusedControl = "subtitles" },
                            onClick = {
                                if (showTrackMenu) {
                                    closeTrackMenu()
                                } else {
                                    areControlsVisible = true
                                    showTrackMenu = true
                                }
                            }
                        )

                        if (onFullscreenToggle != null) {
                            PlayerIconButton(
                                icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Quitter plein écran" else "Plein écran",
                                onFocusChanged = { if (it) focusedControl = "fullscreen" },
                                onClick = onFullscreenToggle
                            )
                        }
                    }
                }

                // Center Controller: Play / Pause / Rewind / Fast-Forward
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isLive) {
                        PlayerIconButton(
                            icon = Icons.Default.Replay10,
                            contentDescription = "-10 secondes",
                            size = 46.dp,
                            onFocusChanged = { if (it) focusedControl = "replay" },
                            onClick = { seekBy(-10_000L) }
                        )
                    }

                    // Main Center Play / Pause Button with D-pad TV focus
                    val focusInteractionSource = remember { MutableInteractionSource() }
                    val isFocused by focusInteractionSource.collectIsFocusedAsState()

                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .focusRequester(playPauseFocusRequester)
                            .onFocusChanged { if (it.isFocused) focusedControl = "playPause" }
                            .clip(CircleShape)
                            .background(AtlasGold)
                            .border(
                                width = if (isFocused) 3.dp else 1.5.dp,
                                color = if (isFocused) Color.White else AtlasGoldLight,
                                shape = CircleShape
                            )
                            .clickable(
                                interactionSource = focusInteractionSource,
                                indication = null
                            ) { togglePlayPause() }
                            .testTag("player_toggle_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playWhenReadyState) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playWhenReadyState) "Pause" else "Lecture",
                            tint = AtlasBlack,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    if (!isLive) {
                        PlayerIconButton(
                            icon = Icons.Default.Forward10,
                            contentDescription = "+10 secondes",
                            size = 46.dp,
                            onFocusChanged = { if (it) focusedControl = "forward" },
                            onClick = { seekBy(10_000L) }
                        )
                    }
                }

                // Bottom HUD: Time Scrub bar for VOD, or Live Status indicator
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    if (!isLive && totalDurationMs > 0L) {
                        // VOD Progress Slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatMs(currentPositionMs),
                                fontSize = 11.sp,
                                color = AtlasTextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatMs(totalDurationMs),
                                fontSize = 11.sp,
                                color = AtlasTextMuted
                            )
                        }

                        Slider(
                            value = (currentPositionMs.toFloat() / totalDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                            onValueChange = { ratio ->
                                val targetMs = (ratio * totalDurationMs).toLong()
                                currentPositionMs = targetMs
                                exoPlayer.seekTo(targetMs)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = AtlasGold,
                                activeTrackColor = AtlasGold,
                                inactiveTrackColor = AtlasSurfaceBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .onFocusChanged { if (it.isFocused) focusedControl = "slider" }
                        )
                    } else if (isLive) {
                        // Live Stream Indicator
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red)
                                )
                                Text(
                                    text = "DIRECT • ${streamFormatLabel(streamUrl)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AtlasGold
                                )
                            }
                            Text(
                                text = "Flux de votre liste",
                                fontSize = 11.sp,
                                color = AtlasTextMuted
                            )
                        }
                    }

                    // Liste des chaînes, format d'image et multi-écran,
                    // sans quitter le lecteur.
                    if (isFullscreen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (channelList.isNotEmpty() && onChannelSelected != null) {
                                PlayerTextButton(
                                    icon = Icons.Default.List,
                                    label = "Liste des chaînes",
                                    focusRequester = channelListButtonFocusRequester,
                                    onFocusChanged = { if (it) focusedControl = "channelList" },
                                    onClick = {
                                        areControlsVisible = true
                                        channelListForMulti = false
                                        showChannelList = true
                                    }
                                )
                            }
                            if (channelList.isNotEmpty()) {
                                PlayerTextButton(
                                    icon = Icons.Default.Splitscreen,
                                    label = if (multiChannel == null) "Multi-écran" else "Changer 2e écran",
                                    onFocusChanged = { if (it) focusedControl = "multi" },
                                    onClick = {
                                        areControlsVisible = true
                                        channelListForMulti = true
                                        showChannelList = true
                                    }
                                )
                            }
                            PlayerTextButton(
                                icon = Icons.Default.AspectRatio,
                                label = "Format d'image : ${resizeModeLabel()}",
                                onFocusChanged = { if (it) focusedControl = "format" },
                                onClick = { cycleResizeMode() }
                            )
                        }
                    }
                }
            }
        }

        // Menu des pistes audio et sous-titres du flux en cours.
        if (showTrackMenu) {
            // Lecture de tracksVersion : recompose le menu quand Media3
            // signale de nouvelles pistes ou un changement de sélection.
            val currentTracksVersion = tracksVersion
            val audioOptions = remember(currentTracksVersion, showTrackMenu) {
                buildTrackOptions(exoPlayer.currentTracks, C.TRACK_TYPE_AUDIO)
            }
            val subtitleOptions = remember(currentTracksVersion, showTrackMenu) {
                buildTrackOptions(exoPlayer.currentTracks, C.TRACK_TYPE_TEXT)
            }
            val subtitlesAreOff = subtitleOptions.none { it.isSelected }
            val initialFocusOption = audioOptions.firstOrNull { it.isSelected }
                ?: audioOptions.firstOrNull()

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.93f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasSurfaceBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 14.dp)
                    .widthIn(min = 240.dp, max = 320.dp)
                    .heightIn(max = 560.dp)
                    .pointerInput(Unit) { detectTapGestures { /* consomme les taps hors options, sans prendre le focus D-pad */ } }
                    .testTag("atlas_track_menu")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Langues",
                            color = AtlasTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        PlayerIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Fermer le menu des langues",
                            size = 32.dp,
                            onFocusChanged = { if (it) focusedControl = "trackClose" },
                            onClick = { closeTrackMenu() }
                        )
                    }

                    Text(
                        text = "Audio",
                        color = AtlasGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (audioOptions.isEmpty()) {
                        Text(
                            text = "Aucune piste audio détectée dans ce flux",
                            color = AtlasTextMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        audioOptions.forEach { option ->
                            TrackMenuItem(
                                label = option.label,
                                isSelected = option.isSelected,
                                focusRequester = if (option === initialFocusOption) {
                                    trackMenuFocusRequester
                                } else {
                                    null
                                },
                                onClick = { onAudioTrackSelected(option) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sous-titres",
                        color = AtlasGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TrackMenuItem(
                        label = "Désactivés",
                        isSelected = subtitlesAreOff,
                        focusRequester = if (initialFocusOption == null) {
                            trackMenuFocusRequester
                        } else {
                            null
                        },
                        onClick = { onSubtitlesDisabled() }
                    )
                    if (subtitleOptions.isEmpty()) {
                        Text(
                            text = "Aucun sous-titre dans ce flux",
                            color = AtlasTextMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        subtitleOptions.forEach { option ->
                            TrackMenuItem(
                                label = option.label,
                                isSelected = option.isSelected,
                                focusRequester = null,
                                onClick = { onSubtitleTrackSelected(option) }
                            )
                        }
                    }

                }
            }
        }

        // Liste des chaînes par-dessus la vidéo, sans quitter le lecteur.
        if (showChannelList && channelList.isNotEmpty() && onChannelSelected != null) {
            val currentIndex = channelList.indexOfFirst { it.isCurrent }.coerceAtLeast(0)
            LaunchedEffect(showChannelList) {
                runCatching { channelListState.scrollToItem(currentIndex) }
                delay(80)
                runCatching { channelListFocusRequester.requestFocus() }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.93f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasSurfaceBorder),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp, top = 56.dp, bottom = 56.dp)
                    .widthIn(min = 260.dp, max = 360.dp)
                    .fillMaxHeight(0.92f)
                    .pointerInput(Unit) { detectTapGestures { /* consomme les taps hors lignes, sans prendre le focus D-pad */ } }
                    .testTag("atlas_channel_list_overlay")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (channelListForMulti) "2e écran : choisir une chaîne" else "Chaînes (${channelList.size})",
                            color = AtlasTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        PlayerIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Fermer la liste des chaînes",
                            size = 32.dp,
                            onFocusChanged = { if (it) focusedControl = "channelListClose" },
                            onClick = {
                                showChannelList = false
                                coroutineScope.launch {
                                    delay(60)
                                    runCatching { channelListButtonFocusRequester.requestFocus() }
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        state = channelListState,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(channelList, key = { _, ch -> ch.id }) { index, ch ->
                            TrackMenuItem(
                                label = if (ch.number > 0) "${ch.number} - ${ch.name}" else ch.name,
                                isSelected = ch.isCurrent,
                                focusRequester = if (index == currentIndex) {
                                    channelListFocusRequester
                                } else {
                                    null
                                },
                                onClick = {
                                    showChannelList = false
                                    areControlsVisible = true
                                    focusPlayPause()
                                    if (channelListForMulti) {
                                        multiChannel = ch
                                        multiSoundOnSecond = false
                                        exoPlayer.volume = 1f
                                    } else if (!ch.isCurrent) {
                                        onChannelSelected(ch.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Cast : point d'entrée honnête, aucune fausse promesse.
        if (showCastInfo) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.93f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasSurfaceBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 14.dp)
                    .widthIn(min = 250.dp, max = 330.dp)
                    .pointerInput(Unit) { detectTapGestures { /* consomme les taps, sans prendre le focus D-pad */ } }
                    .testTag("atlas_cast_info")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cast",
                            color = AtlasTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        PlayerIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Fermer Cast",
                            size = 32.dp,
                            focusRequester = castCloseFocusRequester,
                            onFocusChanged = { if (it) focusedControl = "castClose" },
                            onClick = {
                                showCastInfo = false
                                focusPlayPause()
                            }
                        )
                    }
                    Text(
                        text = "Le Cast n'est pas encore intégré à Atlas Lion : " +
                            "il nécessite le module Google Cast, laissé de côté " +
                            "pour garder l'application légère et gratuite. " +
                            "Pour regarder sur la télé, installe Atlas Lion " +
                            "directement sur la télé ou la box, avec ta propre liste.",
                        color = AtlasTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Multi-écran : 2e chaîne dans un panneau par-dessus, lecteur
        // séparé muet par défaut pour garder la fluidité et un seul son.
        multiChannel?.let { second ->
            if (!second.streamUrl.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, AtlasGold),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 86.dp)
                        .fillMaxWidth(0.46f)
                        .aspectRatio(16f / 9f)
                        .testTag("atlas_multi_screen")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AtlasSecondScreenPlayer(
                            streamUrl = second.streamUrl,
                            soundOn = multiSoundOnSecond,
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlayerIconButton(
                                icon = if (multiSoundOnSecond) Icons.Default.VolumeUp
                                    else Icons.Default.VolumeOff,
                                contentDescription = if (multiSoundOnSecond)
                                    "Son sur le 2e écran" else "Son sur l'écran principal",
                                size = 34.dp,
                                onFocusChanged = { if (it) focusedControl = "multiSound" },
                                onClick = {
                                    multiSoundOnSecond = !multiSoundOnSecond
                                    exoPlayer.volume = if (multiSoundOnSecond) 0f else 1f
                                }
                            )
                            PlayerIconButton(
                                icon = Icons.Default.Close,
                                contentDescription = "Fermer le multi-écran",
                                size = 34.dp,
                                onFocusChanged = { if (it) focusedControl = "multiClose" },
                                onClick = {
                                    multiChannel = null
                                    multiSoundOnSecond = false
                                    exoPlayer.volume = 1f
                                }
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.7f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = second.name,
                                color = AtlasTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Écran verrouillé : tout est bloqué sauf le cadenas discret
        // (appui long pour déverrouiller, Retour télécommande aussi).
        if (isLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { lockHintVisible = true }
                    }
                    .testTag("atlas_player_locked")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .focusRequester(lockButtonFocusRequester)
                            .onFocusChanged { if (it.isFocused) focusedControl = "locked" }
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(
                                0.8.dp,
                                AtlasSurfaceBorder,
                                CircleShape
                            )
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { lockHintVisible = true },
                                onLongClick = {
                                    isLocked = false
                                    lockHintVisible = false
                                    areControlsVisible = true
                                    focusPlayPause()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Écran verrouillé, appui long pour déverrouiller",
                            tint = AtlasGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (lockHintVisible) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.8f)
                        ) {
                            Text(
                                text = "Appui long sur le cadenas pour déverrouiller",
                                color = AtlasTextPrimary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Détient l'unique ExoPlayer de l'application.
 *
 * L'aperçu et le plein écran sont deux branches Compose distinctes : quand
 * l'une remplace l'autre, l'ancienne est disposée. Un lecteur en remember()
 * serait donc libéré puis recréé (coupure, re-buffering). Ici, chaque
 * branche acquiert/détache une référence ; la libération réelle n'a lieu
 * qu'après [RELEASE_GRACE_MS] sans aucune branche affichée, en un seul
 * point, ce qui exclut toute double libération.
 *
 * Conséquence assumée : une seule surface de lecture à la fois (aperçu OU
 * plein écran), ce qui correspond à l'usage actuel des écrans Live/VOD.
 */
@OptIn(UnstableApi::class)
private object AtlasPlayerHolder {
    private const val RELEASE_GRACE_MS = 1_500L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var httpDataSourceFactory: DefaultHttpDataSource.Factory? = null
    private var pendingRelease: Runnable? = null
    private var referenceCount = 0
    private var orientationReferenceCount = 0

    var loadedStreamUrl: String? = null
        private set
    var desiredPlayWhenReady: Boolean = true
    var resumeAfterForeground: Boolean = false
    var retryAttempts: Int = 0
    var preferredTracksAppliedForUrl: String? = null

    @Synchronized
    fun acquire(context: Context): ExoPlayer {
        pendingRelease?.let { mainHandler.removeCallbacks(it) }
        pendingRelease = null
        player?.let { retained ->
            referenceCount += 1
            return retained
        }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ATLAS_USER_AGENT)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)
        httpDataSourceFactory = httpFactory

        // Tampon pensé pour le direct : démarrage après ~2,5 s de tampon,
        // reprise après re-buffering à 5 s, réserve 15 à 50 s pour absorber
        // les à-coups du serveur de la liste sans latence excessive.
        // Le même lecteur sert la VOD (instance unique) : ce profil y reste
        // correct, simplement moins agressif qu'un tampon VOD dédié.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 2_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000
            )
            .setBackBuffer(30_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // applicationContext : le holder survit aux branches Compose, il ne
        // doit pas retenir une Activity.
        val created = ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_OFF }
        player = created
        referenceCount = 1
        return created
    }

    @Synchronized
    fun detach(detached: ExoPlayer) {
        if (player !== detached) return
        referenceCount = (referenceCount - 1).coerceAtLeast(0)
        if (referenceCount > 0) return
        // Silence pendant la grâce ; desiredPlayWhenReady est conservé pour
        // reprendre à l'identique si l'autre branche prend le relais.
        detached.pause()
        pendingRelease?.let { mainHandler.removeCallbacks(it) }
        val releaseRunnable = Runnable { releaseRetainedPlayer(detached) }
        pendingRelease = releaseRunnable
        mainHandler.postDelayed(releaseRunnable, RELEASE_GRACE_MS)
    }

    @Synchronized
    private fun releaseRetainedPlayer(expected: ExoPlayer) {
        if (player !== expected || referenceCount > 0) return
        // Références nullées AVANT release() : aucun second appel possible.
        player = null
        httpDataSourceFactory = null
        pendingRelease = null
        loadedStreamUrl = null
        desiredPlayWhenReady = true
        resumeAfterForeground = false
        retryAttempts = 0
        preferredTracksAppliedForUrl = null
        expected.stop()
        expected.clearMediaItems()
        expected.release()
    }

    @Synchronized
    fun isRetained(candidate: ExoPlayer): Boolean = player === candidate

    fun markLoadedStream(url: String) {
        loadedStreamUrl = url
    }

    fun clearLoadedStream() {
        loadedStreamUrl = null
    }

    /**
     * Choisit la source selon l'extension du chemin : HLS pour .m3u8,
     * progressif (extracteur MPEG-TS/MP4/Matroska) pour .ts et la VOD,
     * fabrique par défaut pour les URL sans extension des listes
     * utilisateur (elle retombe alors sur le progressif).
     */
    fun createMediaSource(streamUrl: String, mediaItem: MediaItem): MediaSource {
        val httpFactory = checkNotNull(httpDataSourceFactory) {
            "AtlasPlayerHolder.acquire() doit être appelé avant createMediaSource()"
        }
        return when (streamExtension(streamUrl)) {
            "m3u8", "m3u" -> HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
            "ts", "mp4", "mkv", "webm", "mov", "avi", "mp3", "aac" ->
                ProgressiveMediaSource.Factory(httpFactory).createMediaSource(mediaItem)
            else -> DefaultMediaSourceFactory(httpFactory).createMediaSource(mediaItem)
        }
    }

    @Synchronized
    fun retainOrientation() {
        orientationReferenceCount += 1
    }

    @Synchronized
    fun releaseOrientation(activity: Activity?, isTv: Boolean) {
        orientationReferenceCount = (orientationReferenceCount - 1).coerceAtLeast(0)
        if (orientationReferenceCount > 0) return
        // Plus aucun lecteur affiché : téléphone en orientation libre,
        // Android TV reste en paysage forcé.
        activity?.requestedOrientation = if (isTv) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

/** Extension du dernier segment du chemin, requête ignorée ; indices de requête en repli. */
private fun streamExtension(streamUrl: String): String {
    val uri = runCatching { Uri.parse(streamUrl) }.getOrNull() ?: return ""
    val lastSegment = uri.path?.trimEnd('/')?.substringAfterLast('/').orEmpty()
    val extension = lastSegment.substringAfterLast('.', "").lowercase()
    if (extension.isNotEmpty() && extension.length <= 5) return extension
    val query = uri.query?.lowercase().orEmpty()
    return when {
        "m3u8" in query -> "m3u8"
        "output=ts" in query || "type=ts" in query -> "ts"
        else -> ""
    }
}

private fun mimeTypeForStream(streamUrl: String): String? = when (streamExtension(streamUrl)) {
    "m3u8", "m3u" -> MimeTypes.APPLICATION_M3U8
    "ts" -> "video/mp2t"
    "mp4", "mov" -> MimeTypes.VIDEO_MP4
    "mkv" -> MimeTypes.VIDEO_MATROSKA
    else -> null
}

private fun streamFormatLabel(streamUrl: String?): String =
    when (streamUrl?.let { streamExtension(it) }) {
        "m3u8", "m3u" -> "HLS"
        "ts" -> "MPEG-TS"
        else -> "FLUX"
    }

private fun PlaybackException.httpResponseCode(): Int? {
    var cause: Throwable? = cause
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
        cause = cause.cause
    }
    return null
}

/** Erreurs réseau transitoires réessayables ; jamais l'auth, le 404 ni le décodage. */
private fun isRetryableNetworkError(error: PlaybackException, httpResponseCode: Int?): Boolean {
    if (httpResponseCode != null) {
        return httpResponseCode == 408 || httpResponseCode == 429 || httpResponseCode >= 500
    }
    val causes = generateSequence<Throwable>(error.cause) { it.cause }.toList()
    if (causes.any {
            it is HttpDataSource.CleartextNotPermittedException ||
                it is HttpDataSource.InvalidContentTypeException
        }
    ) {
        return false
    }
    if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
    ) {
        return true
    }
    return causes.any { it is IOException }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.isTelevision(): Boolean {
    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        packageManager.hasSystemFeature("android.software.leanback")
}

/** Une piste audio ou de sous-titres proposée dans le menu des langues. */
private data class AtlasTrackOption(
    val group: Tracks.Group,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val rawLabel: String?,
    val isSelected: Boolean
)

private fun buildTrackOptions(tracks: Tracks, trackType: Int): List<AtlasTrackOption> {
    val options = mutableListOf<AtlasTrackOption>()
    var position = 0
    tracks.groups
        .filter { it.type == trackType }
        .forEach { group ->
            for (index in 0 until group.length) {
                if (!group.isTrackSupported(index)) continue
                position += 1
                val format = group.getTrackFormat(index)
                options += AtlasTrackOption(
                    group = group,
                    trackIndex = index,
                    label = trackDisplayLabel(format, trackType, position),
                    language = format.language,
                    rawLabel = format.label,
                    isSelected = group.isTrackSelected(index)
                )
            }
        }
    return options
}

/** Nom lisible : langue en français (Locale) + label de la piste si présent. */
private fun trackDisplayLabel(format: Format, trackType: Int, position: Int): String {
    val languageName = format.language
        ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?.let { code ->
            val locale = Locale.forLanguageTag(code.replace('_', '-'))
            locale.getDisplayLanguage(Locale.FRENCH)
                .takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
                ?.replaceFirstChar { it.titlecase(Locale.FRENCH) }
        }
    val rawLabel = format.label?.trim()?.takeIf { it.isNotEmpty() }
    val base = when {
        trackType == C.TRACK_TYPE_VIDEO && format.height > 0 ->
            "${format.height}p" + if (format.width > 0) " (${format.width}×${format.height})" else ""
        trackType == C.TRACK_TYPE_VIDEO && rawLabel != null -> rawLabel
        trackType == C.TRACK_TYPE_VIDEO -> "Qualité $position"
        languageName != null && rawLabel != null &&
            !rawLabel.contains(languageName, ignoreCase = true) ->
            "$languageName • $rawLabel"
        languageName != null -> languageName
        rawLabel != null -> rawLabel
        trackType == C.TRACK_TYPE_AUDIO -> "Piste audio $position"
        else -> "Sous-titres $position"
    }
    if (trackType != C.TRACK_TYPE_AUDIO || format.channelCount <= 0) return base
    val channels = when (format.channelCount) {
        1 -> "Mono"
        2 -> "Stéréo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "${format.channelCount} canaux"
    }
    return "$base • $channels"
}

private fun primaryLanguageSubtag(language: String?): String? =
    language?.trim()?.lowercase()?.replace('_', '-')?.substringBefore('-')
        ?.takeIf { it.isNotEmpty() && it != "und" }

private fun findPreferredTrack(
    options: List<AtlasTrackOption>,
    preferredLanguage: String?,
    preferredLabel: String?
): AtlasTrackOption? {
    val preferredSubtag = primaryLanguageSubtag(preferredLanguage)
    if (preferredSubtag != null) {
        val byLanguage = options.filter {
            primaryLanguageSubtag(it.language) == preferredSubtag
        }
        byLanguage.firstOrNull { it.isSelected }?.let { return it }
        byLanguage.firstOrNull()?.let { return it }
    }
    val label = preferredLabel?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return options.firstOrNull { it.rawLabel?.equals(label, ignoreCase = true) == true }
}

/** Applique immédiatement la piste choisie via un override Media3 par groupe. */
@OptIn(UnstableApi::class)
private fun selectTrack(player: ExoPlayer, option: AtlasTrackOption) {
    val builder = player.trackSelectionParameters.buildUpon()
    if (option.group.type == C.TRACK_TYPE_TEXT) {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
    }
    builder.setOverrideForType(
        TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex)
    )
    player.trackSelectionParameters = builder.build()
}

@OptIn(UnstableApi::class)
private fun disableSubtitles(player: ExoPlayer) {
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .build()
}

@Composable
private fun TrackMenuItem(
    label: String,
    isSelected: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            isFocused -> AtlasGold
            isSelected -> AtlasVioletDark
            else -> Color.Transparent
        },
        border = androidx.compose.foundation.BorderStroke(
            if (isFocused) 2.dp else 0.8.dp,
            if (isFocused) Color.White else AtlasSurfaceBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = if (isSelected) "Piste sélectionnée" else null,
                tint = when {
                    isFocused -> AtlasBlack
                    isSelected -> AtlasGold
                    else -> Color.Transparent
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (isFocused) AtlasBlack else AtlasTextPrimary,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Lecteur du 2e écran (multi-écran) : instance séparée, libérée à la
 * fermeture. Muet par défaut ; un seul des deux écrans a le son.
 */
@OptIn(UnstableApi::class)
@Composable
private fun AtlasSecondScreenPlayer(
    streamUrl: String,
    soundOn: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val secondPlayer = remember(streamUrl) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(
                MediaItem.Builder()
                    .setUri(Uri.parse(streamUrl))
                    .apply { mimeTypeForStream(streamUrl)?.let { setMimeType(it) } }
                    .build()
            )
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    LaunchedEffect(soundOn, secondPlayer) {
        secondPlayer.volume = if (soundOn) 1f else 0f
    }
    DisposableEffect(secondPlayer) {
        onDispose {
            secondPlayer.stop()
            secondPlayer.clearMediaItems()
            secondPlayer.release()
        }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = secondPlayer
                useController = false
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { view ->
            if (view.player != secondPlayer) view.player = secondPlayer
        },
        modifier = modifier
    )
}

@Composable
private fun PlayerTextButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) AtlasGold else Color.Black.copy(alpha = 0.65f),
        border = androidx.compose.foundation.BorderStroke(
            if (isFocused) 2.dp else 0.8.dp,
            if (isFocused) Color.White else AtlasSurfaceBorder
        ),
        modifier = Modifier
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .onFocusChanged { onFocusChanged?.invoke(it.isFocused) }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isFocused) AtlasBlack else AtlasTextPrimary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                color = if (isFocused) AtlasBlack else AtlasTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 38.dp,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Surface(
        shape = CircleShape,
        color = if (isFocused) AtlasGold else Color.Black.copy(alpha = 0.65f),
        border = androidx.compose.foundation.BorderStroke(
            if (isFocused) 2.dp else 0.8.dp,
            if (isFocused) Color.White else AtlasSurfaceBorder
        ),
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .onFocusChanged { onFocusChanged?.invoke(it.isFocused) }
            // Un seul interactionSource pour focus D-pad + clic tactile/OK.
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isFocused) AtlasBlack else AtlasTextPrimary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
