package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.model.StreamQuality
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ATLAS_USER_AGENT = "IPTVSmartersPro/3.0.0 (Android; ATLAS LION Player)"

/**
 * Production Video Player for ATLAS LION using AndroidX Media3 / ExoPlayer.
 * Supports:
 * - Xtream Codes Live TV (MPEG-TS .ts and HLS .m3u8)
 * - Movies & Series VOD (MP4, MKV, TS)
 * - D-pad TV Remote navigation (Android TV / Box TV)
 * - Play / Pause / Seek / Fullscreen / Back controls
 * - Lifecycle-aware resource release
 * - Differentiated error handling (401/403/404/500/timeout)
 */
@OptIn(UnstableApi::class)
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var isPlaying by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }

    // Build ExoPlayer with IPTV Smarters User-Agent & cross-protocol redirects
    val exoPlayer = remember(context) {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ATLAS_USER_AGENT)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000)
            .setAllowCrossProtocolRedirects(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setSeekBackIncrementMs(10000)
            .setSeekForwardIncrementMs(10000)
            .build().apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    // Auto-hide HUD controls after 5 seconds of continuous playback
    LaunchedEffect(areControlsVisible, isPlaying) {
        if (areControlsVisible && isPlaying && playerError == null) {
            delay(5000)
            areControlsVisible = false
        }
    }

    // Periodic progress tracker for VOD seeking
    LaunchedEffect(exoPlayer, isLive) {
        while (!isLive) {
            if (exoPlayer.isPlaying) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(1000)
        }
    }

    // Set MediaItem when streamUrl changes
    LaunchedEffect(streamUrl, exoPlayer) {
        if (streamUrl.isNullOrBlank()) {
            isLoading = false
            playerError = "Aucun flux disponible pour cette chaîne / vidéo"
            return@LaunchedEffect
        }

        isLoading = true
        playerError = null

        try {
            val uri = Uri.parse(streamUrl)
            val mediaItemBuilder = MediaItem.Builder().setUri(uri)

            // Explicit MIME hints for Xtream Codes
            when {
                streamUrl.contains(".m3u8", ignoreCase = true) -> {
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }
                streamUrl.contains(".mp4", ignoreCase = true) -> {
                    mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MP4)
                }
                streamUrl.contains(".mkv", ignoreCase = true) -> {
                    mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MATROSKA)
                }
            }

            exoPlayer.setMediaItem(mediaItemBuilder.build())
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } catch (e: Exception) {
            isLoading = false
            playerError = "Impossible d'initialiser le flux : ${e.localizedMessage}"
            onError?.invoke(playerError ?: "", false)
        }
    }

    // Player events listener (Loading, Errors, Playback states)
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isLoading = true
                    }
                    Player.STATE_READY -> {
                        isLoading = false
                        playerError = null
                        totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
                    }
                    Player.STATE_ENDED -> {
                        isLoading = false
                        isPlaying = false
                    }
                    Player.STATE_IDLE -> {}
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isLoading = false
                val cause = error.cause
                val isHttpError = cause is HttpDataSource.InvalidResponseCodeException
                val responseCode = if (isHttpError) (cause as HttpDataSource.InvalidResponseCodeException).responseCode else 0

                val (message, isLimitSuspected) = when {
                    responseCode == 401 || responseCode == 403 -> {
                        Pair(
                            "Accès au flux refusé (HTTP $responseCode). Vérifiez votre abonnement ou assurez-vous qu'aucun autre appareil ne lit ce compte.",
                            true
                        )
                    }
                    responseCode == 404 -> {
                        Pair("Flux momentanément indisponible sur le serveur (HTTP 404).", false)
                    }
                    responseCode >= 500 -> {
                        Pair("Erreur interne du serveur IPTV (HTTP $responseCode).", false)
                    }
                    cause is java.net.ConnectException || cause is java.net.UnknownHostException -> {
                        Pair("Impossible de contacter le serveur du fournisseur IPTV.", false)
                    }
                    cause is java.net.SocketTimeoutException -> {
                        Pair("Délai de connexion dépassé (Timeout). Flux trop lent.", false)
                    }
                    else -> {
                        Pair("Erreur de décodage du flux : ${error.localizedMessage ?: error.errorCodeName}", false)
                    }
                }

                playerError = message
                onError?.invoke(message, isLimitSuspected)
            }
        }

        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Lifecycle Observer: pause on stop, release properly on dispose
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    exoPlayer.release()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.stop()
            exoPlayer.release()
        }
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

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                areControlsVisible = !areControlsVisible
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
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = { playerView ->
                playerView.player = exoPlayer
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
                        text = if (isLive) "Chargement du direct..." else "Mise en mémoire tampon...",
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
                            playerError = null
                            isLoading = true
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }
                    )
                }
            }
        }

        // Animated HUD Controls (Top Bar, Center Play/Pause, Bottom Bar)
        AnimatedVisibility(
            visible = areControlsVisible && playerError == null,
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

                        if (onFullscreenToggle != null) {
                            PlayerIconButton(
                                icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Quitter plein écran" else "Plein écran",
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
                            onClick = {
                                exoPlayer.seekBack()
                            }
                        )
                    }

                    // Main Center Play / Pause Button with D-pad TV focus
                    val focusInteractionSource = remember { MutableInteractionSource() }
                    val isFocused by focusInteractionSource.collectIsFocusedAsState()

                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(AtlasGold)
                            .border(
                                width = if (isFocused) 3.dp else 1.5.dp,
                                color = if (isFocused) Color.White else AtlasGoldLight,
                                shape = CircleShape
                            )
                            .focusable(interactionSource = focusInteractionSource)
                            .clickable {
                                if (isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    exoPlayer.play()
                                }
                            }
                            .testTag("player_toggle_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Lecture",
                            tint = AtlasBlack,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    if (!isLive) {
                        PlayerIconButton(
                            icon = Icons.Default.Forward10,
                            contentDescription = "+10 secondes",
                            size = 46.dp,
                            onClick = {
                                exoPlayer.seekForward()
                            }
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
                            modifier = Modifier.fillMaxWidth().height(26.dp)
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
                                    text = "DIRECT XTREAM • HLS/TS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AtlasGold
                                )
                            }
                            Text(
                                text = "Faible latence",
                                fontSize = 11.sp,
                                color = AtlasTextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 38.dp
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
            .focusable(interactionSource = interactionSource)
            .clickable(onClick = onClick)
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
