package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.model.*
import com.example.ui.theme.*

/**
 * Anneau de focus TV net et instantané (aucune animation) : bordure dorée épaisse
 * quand l'élément détient le focus D-pad. À combiner avec le même
 * [MutableInteractionSource] que le clickable/bouton concerné.
 */
@Composable
fun Modifier.atlasFocusRing(
    interactionSource: MutableInteractionSource,
    shape: Shape = RoundedCornerShape(12.dp)
): Modifier {
    val isFocused by interactionSource.collectIsFocusedAsState()
    return this.then(
        if (isFocused) Modifier.border(2.5.dp, AtlasGold, shape) else Modifier
    )
}

/**
 * Image distante (affiche film/série, logo de chaîne) via Coil : taille de
 * décodage réduite, caches mémoire + disque explicites, pas de crossfade
 * (coûteux sur TV), placeholder uni et logo Atlas Lion en cas d'erreur.
 * L'appelant ne compose ceci que si l'URL est non vide.
 */
@Composable
fun AtlasRemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    decodeWidthPx: Int = 240,
    decodeHeightPx: Int = 360
) {
    val context = LocalContext.current
    val request = remember(url, decodeWidthPx, decodeHeightPx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(decodeWidthPx, decodeHeightPx)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        placeholder = ColorPainter(AtlasCardSurface),
        error = painterResource(id = R.drawable.ic_atlas_lion_logo),
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

/**
 * Porte d'entrée volontaire pour un champ de recherche sur TV : le champ
 * n'est PAS focusable au D-pad tant que l'utilisateur n'a pas validé
 * l'overlay « Activer la recherche » (OK télécommande ou toucher). Évite
 * le piège clavier quand on traverse l'écran. Dès que le champ perd le
 * focus, il redevient non focusable.
 *
 * [content] reçoit le Modifier à appliquer au champ de texte.
 */
@Composable
fun AtlasSearchFieldGate(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    content: @Composable (Modifier) -> Unit
) {
    var armed by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val fieldFocusRequester = remember { FocusRequester() }
    val overlayInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(armed) {
        if (armed) runCatching { fieldFocusRequester.requestFocus() }
    }

    Box(modifier = modifier) {
        content(
            Modifier
                .focusRequester(fieldFocusRequester)
                .focusProperties { canFocus = armed }
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        hadFocus = false
                        armed = false
                    }
                }
        )
        if (!armed) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .atlasFocusRing(overlayInteraction, shape)
                    .clickable(interactionSource = overlayInteraction, indication = null) {
                        armed = true
                    }
                    .semantics { contentDescription = "Activer la recherche" }
            )
        }
    }
}

@Composable
fun AtlasTopBar(
    currentRoute: AtlasRoute,
    userRole: UserRole = UserRole.SUBSCRIBER,
    subscriber: UserProfile? = null,
    admin: AdminUser? = null,
    isFirebaseConfigured: Boolean = false,
    isXtreamAuthenticated: Boolean = false,
    onRoleToggle: () -> Unit = {},
    onAdminClick: () -> Unit = {},
    onSubscriberClick: () -> Unit = {},
    onFirebaseConfigClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onDistributionClick: () -> Unit = {},
    onXtreamClick: () -> Unit = {}
) {
    Surface(
        color = AtlasSurface,
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .border(
                width = 0.8.dp,
                color = AtlasSurfaceBorder,
                shape = RoundedCornerShape(bottomStart = 0.dp, bottomEnd = 0.dp)
            )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Official Brand Logo & Wordmark
                val brandInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .atlasFocusRing(brandInteraction)
                        .clickable(interactionSource = brandInteraction, indication = null) { onSubscriberClick() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AtlasBlack)
                            .border(1.2.dp, AtlasGold, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_atlas_lion_logo),
                            contentDescription = "ATLAS LION Emblem",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "ATLAS LION",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp,
                                color = AtlasGold
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(AtlasViolet)
                            )
                        }
                        Text(
                            text = currentRoute.title.uppercase(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = AtlasVioletLight
                        )
                    }
                }

                // Controls & Badges
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Xtream Codes IPTV Connection Indicator / Button
                    val xtreamInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isXtreamAuthenticated) AtlasSuccessGreen.copy(alpha = 0.15f) else AtlasCardSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            if (isXtreamAuthenticated) AtlasSuccessGreen else AtlasGold
                        ),
                        modifier = Modifier
                            .atlasFocusRing(xtreamInteraction, RoundedCornerShape(16.dp))
                            .clickable(interactionSource = xtreamInteraction, indication = null) { onXtreamClick() }
                            .testTag("xtream_topbar_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = "Xtream Codes IPTV",
                                tint = if (isXtreamAuthenticated) AtlasSuccessGreen else AtlasGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isXtreamAuthenticated) "XTREAM ON" else "IPTV LOGIN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isXtreamAuthenticated) AtlasSuccessGreen else AtlasGold
                            )
                        }
                    }

                    // Safe Environment Indicator
                    val backendInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isFirebaseConfigured) AtlasSuccessGreen.copy(alpha = 0.15f) else AtlasVioletDark,
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            if (isFirebaseConfigured) AtlasSuccessGreen else AtlasViolet
                        ),
                        modifier = Modifier
                            .atlasFocusRing(backendInteraction, RoundedCornerShape(16.dp))
                            .clickable(interactionSource = backendInteraction, indication = null) { onFirebaseConfigClick() }
                            .testTag("backend_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isFirebaseConfigured) AtlasSuccessGreen else AtlasGold)
                            )
                            Text(
                                text = if (isFirebaseConfigured) "LIVE CLOUD" else "DEV MODE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isFirebaseConfigured) AtlasSuccessGreen else AtlasGold
                            )
                        }
                    }

                    // Admin Console Gate / Badge
                    val adminInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (admin != null) AtlasCardSurface else AtlasCardSurface.copy(alpha = 0.6f),
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            if (admin != null) AtlasGold else AtlasSurfaceBorder
                        ),
                        modifier = Modifier
                            .atlasFocusRing(adminInteraction, RoundedCornerShape(16.dp))
                            .clickable(interactionSource = adminInteraction, indication = null) { onAdminClick() }
                            .testTag("admin_portal_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (admin != null) Icons.Default.Shield else Icons.Outlined.Lock,
                                contentDescription = "Admin Portal",
                                tint = if (admin != null) AtlasGold else AtlasTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (admin != null) "ADMIN" else "LOGIN",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (admin != null) AtlasGold else AtlasTextSecondary
                            )
                        }
                    }

                    // Distribution / APK Center
                    val distributionInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onDistributionClick,
                        interactionSource = distributionInteraction,
                        modifier = Modifier
                            .size(36.dp)
                            .atlasFocusRing(distributionInteraction, CircleShape)
                            .testTag("distribution_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "APK & PWA Distribution",
                            tint = AtlasGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Global Search
                    val searchInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onSearchClick,
                        interactionSource = searchInteraction,
                        modifier = Modifier
                            .size(36.dp)
                            .atlasFocusRing(searchInteraction, CircleShape)
                            .testTag("search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search Streams",
                            tint = AtlasTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Subtle Gold Separator Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, AtlasGold.copy(alpha = 0.4f), Color.Transparent)
                        )
                    )
            )
        }
    }
}

@Composable
fun AtlasBottomNav(
    currentRoute: AtlasRoute,
    onNavigate: (AtlasRoute) -> Unit
) {
    NavigationBar(
        containerColor = AtlasSurface,
        tonalElevation = 10.dp,
        windowInsets = WindowInsets.navigationBars,
        modifier = Modifier
            .border(width = 0.8.dp, color = AtlasSurfaceBorder)
            .testTag("atlas_bottom_navigation")
    ) {
        val navItems = listOf(
            Triple(AtlasRoute.Home, Icons.Filled.Home, Icons.Outlined.Home),
            Triple(AtlasRoute.LiveTv, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
            Triple(AtlasRoute.Movies, Icons.Filled.Movie, Icons.Outlined.Movie),
            Triple(AtlasRoute.Series, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
            Triple(AtlasRoute.Favorites, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
            Triple(AtlasRoute.Profile, Icons.Filled.Person, Icons.Outlined.Person)
        )

        navItems.forEach { (route, selectedIcon, unselectedIcon) ->
            val isSelected = currentRoute.routeId == route.routeId
            NavigationBarItem(
                selected = isSelected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) selectedIcon else unselectedIcon,
                        contentDescription = route.title,
                        tint = if (isSelected) AtlasGold else AtlasTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = route.title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) AtlasGold else AtlasTextSecondary
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = AtlasCardSurface,
                    selectedIconColor = AtlasGold,
                    unselectedIconColor = AtlasTextSecondary,
                    selectedTextColor = AtlasGold,
                    unselectedTextColor = AtlasTextSecondary
                )
            )
        }
    }
}

@Composable
fun AtlasNavRail(
    currentRoute: AtlasRoute,
    onNavigate: (AtlasRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        containerColor = AtlasSurface,
        modifier = modifier.fillMaxHeight(),
        header = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AtlasBlack)
                    .border(1.dp, AtlasGold, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_atlas_lion_logo),
                    contentDescription = "ATLAS LION",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    ) {
        val navItems = listOf(
            Triple(AtlasRoute.Home, Icons.Filled.Home, "Home"),
            Triple(AtlasRoute.LiveTv, Icons.Filled.LiveTv, "Live TV"),
            Triple(AtlasRoute.Movies, Icons.Filled.Movie, "Movies"),
            Triple(AtlasRoute.Series, Icons.Filled.VideoLibrary, "Series"),
            Triple(AtlasRoute.Favorites, Icons.Filled.Favorite, "Favorites"),
            Triple(AtlasRoute.Profile, Icons.Filled.Person, "Profile"),
            Triple(AtlasRoute.Distribution, Icons.Filled.Download, "Download")
        )

        Spacer(modifier = Modifier.weight(1f))

        navItems.forEach { (route, icon, label) ->
            val isSelected = currentRoute.routeId == route.routeId
            NavigationRailItem(
                selected = isSelected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isSelected) AtlasGold else AtlasTextSecondary
                    )
                },
                label = {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) AtlasGold else AtlasTextSecondary
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = AtlasCardSurface
                )
            )
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun LiveBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AtlasLiveRed.copy(alpha = 0.18f))
            .border(1.dp, AtlasLiveRed.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AtlasLiveRed)
        )
        Text(
            text = "LIVE",
            color = AtlasLiveRed,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun QualityBadge(quality: StreamQuality) {
    val text = when (quality) {
        StreamQuality.UHD_4K -> "4K UHD"
        StreamQuality.FHD_1080P -> "1080p FHD"
        StreamQuality.HD_720P -> "720p HD"
    }
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = AtlasGold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AtlasCardSurface)
            .border(0.8.dp, AtlasGold.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.5.dp)
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AtlasGold)
            )
            Column {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    color = AtlasTextPrimary
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = AtlasTextSecondary
                    )
                }
            }
        }

        if (actionText != null && onActionClick != null) {
            val actionInteraction = remember { MutableInteractionSource() }
            TextButton(
                onClick = onActionClick,
                interactionSource = actionInteraction,
                modifier = Modifier.atlasFocusRing(actionInteraction, RoundedCornerShape(8.dp)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AtlasVioletLight
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = AtlasVioletLight,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelCard(
    channel: LiveChannel,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // Un seul arrêt D-pad : combinedClickable porte focus + OK + appui long
    // (favori). Aucune animation par carte (échelle/couleur) : bordure nette.
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSelect,
                onLongClick = onFavoriteToggle
            )
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused || isPlaying) AtlasCardSurface else AtlasSurface
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFocused) 2.5.dp else if (isPlaying) 1.5.dp else 0.8.dp,
            color = when {
                isFocused -> AtlasGold
                isPlaying -> AtlasGoldLight
                else -> AtlasSurfaceBorder
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Logo de chaîne (Coil) si disponible, sinon numéro
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPlaying) AtlasGold else AtlasCardSurface)
                    .border(
                        1.dp,
                        if (isPlaying) AtlasGoldLight else AtlasSurfaceBorder,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                val logoUrl = channel.logoUrl?.takeIf { it.isNotBlank() }
                if (logoUrl != null) {
                    AtlasRemoteImage(
                        url = logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier.fillMaxSize(),
                        decodeWidthPx = 144,
                        decodeHeightPx = 144
                    )
                } else {
                    Text(
                        text = "${channel.number}",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = if (isPlaying) AtlasBlack else AtlasGold
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Channel EPG details
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = channel.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = AtlasTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    QualityBadge(quality = channel.quality)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveBadge()
                    Text(
                        text = channel.currentProgram,
                        fontSize = 12.sp,
                        color = AtlasTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Next: ${channel.nextProgram}",
                    fontSize = 11.sp,
                    color = AtlasTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Favori : non focusable au D-pad (appui long sur la carte),
            // toucher direct conservé sur mobile.
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .focusProperties { canFocus = false }
                    .clickable { onFavoriteToggle() }
                    .testTag("fav_channel_${channel.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) AtlasGold else AtlasTextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun GoldenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(48.dp)
            .atlasFocusRing(interactionSource)
            .testTag("golden_button"),
        colors = ButtonDefaults.buttonColors(
            containerColor = AtlasGold,
            contentColor = AtlasBlack,
            disabledContainerColor = AtlasCardSurface,
            disabledContentColor = AtlasTextMuted
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp,
            fontSize = 14.sp
        )
    }
}

@Composable
fun VioletButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .height(48.dp)
            .atlasFocusRing(interactionSource)
            .testTag("violet_button"),
        colors = ButtonDefaults.buttonColors(
            containerColor = AtlasViolet,
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

// ==========================================
// AUTHENTICATION & SETUP DIALOGS
// ==========================================

@Composable
fun AdminLoginDialog(
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("••••••••") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = AtlasGold)
                Text("Admin Console Login", color = AtlasTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter administrative credentials to access subscriber management and streaming nodes.",
                    fontSize = 12.sp,
                    color = AtlasTextSecondary
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Admin Email") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasGold,
                        unfocusedBorderColor = AtlasSurfaceBorder,
                        focusedTextColor = AtlasTextPrimary,
                        unfocusedTextColor = AtlasTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasGold,
                        unfocusedBorderColor = AtlasSurfaceBorder,
                        focusedTextColor = AtlasTextPrimary,
                        unfocusedTextColor = AtlasTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(text = errorMessage ?: "", color = AtlasLiveRed, fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            GoldenButton(
                text = "Authenticate",
                onClick = {
                    onLogin(email, password)
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AtlasTextMuted)
            }
        }
    )
}

@Composable
fun SubscriberLoginDialog(
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit,
    onForgotPassword: (String) -> Unit
) {
    var email by remember { mutableStateOf("subscriber@atlaslion.tv") }
    var password by remember { mutableStateOf("••••••••") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = AtlasGold)
                Text("Subscriber Sign In", color = AtlasTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sign in to access your customized favorites, multi-screen devices, and 4K stream tiers.",
                    fontSize = 12.sp,
                    color = AtlasTextSecondary
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasGold,
                        unfocusedBorderColor = AtlasSurfaceBorder,
                        focusedTextColor = AtlasTextPrimary,
                        unfocusedTextColor = AtlasTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasGold,
                        unfocusedBorderColor = AtlasSurfaceBorder,
                        focusedTextColor = AtlasTextPrimary,
                        unfocusedTextColor = AtlasTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(
                    onClick = { onForgotPassword(email) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Forgot Password? Send Reset Link", fontSize = 11.5.sp, color = AtlasVioletLight)
                }
            }
        },
        confirmButton = {
            GoldenButton(
                text = "Sign In",
                onClick = { onLogin(email, password) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AtlasTextMuted)
            }
        }
    )
}

@Composable
fun CreateSubscriberDialog(
    packages: List<PackagePlan>,
    onDismiss: () -> Unit,
    onCreate: (email: String, displayName: String, packageId: String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var selectedPackageId by remember { mutableStateOf(packages.firstOrNull()?.id ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text("Create New Subscriber", color = AtlasTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "New subscribers are created with secure credentials. Passwords are never stored in plaintext.",
                    fontSize = 11.5.sp,
                    color = AtlasTextSecondary
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Subscriber Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Assign Subscription Plan:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AtlasGold)

                packages.forEach { pkg ->
                    val pkgInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .atlasFocusRing(pkgInteraction, RoundedCornerShape(8.dp))
                            .clickable(interactionSource = pkgInteraction, indication = null) { selectedPackageId = pkg.id }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(
                            selected = (pkg.id == selectedPackageId),
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = AtlasGold)
                        )
                        Column {
                            Text(text = "${pkg.name} — $${pkg.priceUsd}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AtlasTextPrimary)
                            Text(text = "${pkg.durationDays} days • Max ${pkg.maxDevices} devices", fontSize = 10.5.sp, color = AtlasTextMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            GoldenButton(
                text = "Create Account",
                onClick = { onCreate(email, displayName, selectedPackageId) },
                enabled = email.isNotBlank() && displayName.isNotBlank()
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AtlasTextMuted)
            }
        }
    )
}

@Composable
fun FirebaseConfigGuideDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasSurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CloudQueue, contentDescription = null, tint = AtlasGold)
                Text("Backend & Database Configuration", color = AtlasTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AtlasVioletDark.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasVioletLight)
                ) {
                    Text(
                        text = "SAFE DEVELOPMENT MODE ACTIVE\nLocal mock transactions and strict validation rules are active. No fake credentials or mock streaming connections are reported.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasGold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "To connect live production Firebase services:\n" +
                            "1. Download 'google-services.json' from your Firebase Console.\n" +
                            "2. Place it into the '/app' directory of the project.\n" +
                            "3. Provide Web API keys in 'web/.env' (VITE_FIREBASE_API_KEY).\n" +
                            "4. Firestore security rules are already deployed in 'firestore.rules'.\n" +
                            "5. Upstream provider credentials stay secured and isolated from subscriber devices.",
                    fontSize = 12.sp,
                    color = AtlasTextSecondary,
                    lineHeight = 18.sp
                )
            }
        },
        confirmButton = {
            GoldenButton(
                text = "Understood",
                onClick = onDismiss
            )
        }
    )
}
