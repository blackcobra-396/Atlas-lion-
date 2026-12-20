package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.*
import com.example.ui.components.atlasFocusRing
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeScreen(
    channels: List<LiveChannel>,
    vodItems: List<VodItem>,
    activeChannel: LiveChannel?,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    onChannelSelect: (LiveChannel) -> Unit,
    onFavoriteToggle: (LiveChannel) -> Unit,
    onVodFavoriteToggle: (VodItem) -> Unit,
    onExploreLive: () -> Unit,
    onExploreAdmin: () -> Unit,
    onExploreMovies: () -> Unit,
    onExploreSeries: () -> Unit,
    onExploreFavorites: () -> Unit,
    onExploreProfile: () -> Unit,
    onVodDetailClick: (VodItem) -> Unit,
    userRole: UserRole = UserRole.SUBSCRIBER,
    isAdmin: Boolean = false,
    subscriber: UserProfile? = null,
    xtreamAccountInfo: XtreamAccountInfo? = null,
    onSearchClick: () -> Unit = {},
    onXtreamLoginClick: () -> Unit = {},
    onReloadContent: () -> Unit = {},
    isCatalogRefreshing: Boolean = false,
    onRefreshCatalog: () -> Unit = onReloadContent
) {
    var refreshToastMessage by remember { mutableStateOf<String?>(null) }

    // Compteurs mémorisés (évite de rescanner le catalogue à chaque recomposition)
    val movieCount = remember(vodItems) { vodItems.count { it.type == MediaType.MOVIE } }
    val seriesCount = remember(vodItems) { vodItems.count { it.type == MediaType.SERIES } }

    LaunchedEffect(refreshToastMessage) {
        if (refreshToastMessage != null) {
            kotlinx.coroutines.delay(2500)
            refreshToastMessage = null
        }
    }

    // Expiration date from Xtream account, subscriber profile, or fallback label
    val expirationDisplay = remember(xtreamAccountInfo, subscriber) {
        when {
            xtreamAccountInfo?.expDateFormatted != null && xtreamAccountInfo.expDateFormatted.isNotEmpty() ->
                xtreamAccountInfo.expDateFormatted
            subscriber?.expiryDate != null && subscriber.expiryDate.isNotEmpty() ->
                subscriber.expiryDate
            else -> "Non configurée"
        }
    }

    // Connected user display
    val connectedUserDisplay = remember(xtreamAccountInfo, subscriber) {
        when {
            xtreamAccountInfo?.username != null && xtreamAccountInfo.username.isNotEmpty() ->
                xtreamAccountInfo.username
            subscriber?.displayName != null && subscriber.displayName.isNotEmpty() ->
                subscriber.displayName
            subscriber?.username != null && subscriber.username.isNotEmpty() ->
                subscriber.username
            else -> "Invité"
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E0A19), AtlasBlack, Color(0xFF09070F))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("home_screen_lazy_column")
    ) {
        val isLandscapeOrWide = maxWidth >= 600.dp

        // Focus initial D-pad : première carte héros (TV EN DIRECT)
        val heroFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { heroFocusRequester.requestFocus() }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (isLandscapeOrWide) 28.dp else 14.dp,
                vertical = 10.dp
            )
        ) {
            item(key = "home_header") {
            Column {
                // 1. TOP HEADER BAR (ATLAS LION Logo, Time, Search & Action Icons)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Official ATLAS LION Logo + Live Clock
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscapeOrWide) 16.dp else 8.dp)
                    ) {
                        AtlasLionTvEmblem(
                            onClick = onExploreProfile,
                            compact = !isLandscapeOrWide
                        )

                        if (isLandscapeOrWide) {
                            HomeClockText(fontSize = 13.sp)
                        }
                    }

                    // Right: Quick Actions & Utilities
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isLandscapeOrWide) 8.dp else 2.dp)
                    ) {
                        if (isLandscapeOrWide) {
                            MiseAJourButton(
                                isRefreshing = isCatalogRefreshing,
                                onClick = onRefreshCatalog
                            )
                        }

                        // Main Search Pill / Button
                        val searchPillInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AtlasSurface.copy(alpha = 0.7f),
                            border = androidx.compose.foundation.BorderStroke(
                                0.8.dp,
                                AtlasViolet.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .atlasFocusRing(searchPillInteraction, RoundedCornerShape(20.dp))
                                .clickable(interactionSource = searchPillInteraction, indication = null) { onSearchClick() }
                                .testTag("home_search_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(
                                    horizontal = if (isLandscapeOrWide) 12.dp else 8.dp,
                                    vertical = 7.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Recherche",
                                    tint = AtlasGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (isLandscapeOrWide) {
                                    Text(
                                        text = "Recherche",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (isLandscapeOrWide) {
                            IconButton(
                                onClick = onExploreLive,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Radio,
                                    contentDescription = "Radio / Direct",
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { refreshToastMessage = "Flux synchronisés" },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        val profileInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onExploreProfile,
                            interactionSource = profileInteraction,
                            modifier = Modifier
                                .size(if (isLandscapeOrWide) 40.dp else 36.dp)
                                .atlasFocusRing(profileInteraction, CircleShape)
                                .testTag("home_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profil",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        val favoritesInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onExploreFavorites,
                            interactionSource = favoritesInteraction,
                            modifier = Modifier
                                .size(if (isLandscapeOrWide) 40.dp else 36.dp)
                                .atlasFocusRing(favoritesInteraction, CircleShape)
                                .testTag("home_favorites_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Favoris",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        if (isAdmin) {
                            IconButton(
                                onClick = onExploreAdmin,
                                modifier = Modifier.size(if (isLandscapeOrWide) 40.dp else 36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Console Admin",
                                    tint = AtlasVioletLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        val xtreamInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onXtreamLoginClick,
                            interactionSource = xtreamInteraction,
                            modifier = Modifier
                                .size(if (isLandscapeOrWide) 40.dp else 36.dp)
                                .atlasFocusRing(xtreamInteraction, CircleShape)
                                .testTag("home_xtream_switch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwitchAccount,
                                contentDescription = "Connexion Xtream",
                                tint = AtlasGold,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (!isLandscapeOrWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeClockText(fontSize = 11.sp)

                        MiseAJourButton(
                            isRefreshing = isCatalogRefreshing,
                            onClick = onRefreshCatalog
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isLandscapeOrWide) 22.dp else 14.dp))
            }
            }

            item(key = "home_hero_cards") {
                // 2. THE 3 MAJOR HERO CARDS (TV EN DIRECT, FILMS, SERIES) - Black, Violet & Gold Palette
                if (isLandscapeOrWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        AtlasHeroCard(
                            title = "TV EN DIRECT",
                            subtitleCount = "${channels.size} chaînes",
                            icon = Icons.Default.Tv,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFF8C56BD), Color(0xFF4C276D), Color(0xFF221235))
                            ),
                            accentBorderColor = AtlasVioletLight.copy(alpha = 0.55f),
                            onClick = onExploreLive,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "TV en direct actualisée"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .focusRequester(heroFocusRequester)
                                .testTag("hero_card_live")
                        )

                        AtlasHeroCard(
                            title = "FILMS",
                            subtitleCount = "$movieCount titres",
                            icon = Icons.Default.PlayCircleFilled,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFFE3BE4A), Color(0xFFA68018), Color(0xFF473509))
                            ),
                            accentBorderColor = AtlasGoldLight.copy(alpha = 0.65f),
                            onClick = onExploreMovies,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "Catalogue Films actualisé"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("hero_card_movies")
                        )

                        AtlasHeroCard(
                            title = "SERIES",
                            subtitleCount = "$seriesCount séries",
                            icon = Icons.Default.MovieFilter,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFF6B3FA0), Color(0xFF391C5E), Color(0xFF170B29))
                            ),
                            accentBorderColor = AtlasGold.copy(alpha = 0.45f),
                            onClick = onExploreSeries,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "Catalogue Séries actualisé"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("hero_card_series")
                        )
                    }
                } else {
                    // Portrait Mobile Stack
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AtlasHeroCard(
                            title = "TV EN DIRECT",
                            subtitleCount = "${channels.size} chaînes",
                            icon = Icons.Default.Tv,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFF8C56BD), Color(0xFF4C276D), Color(0xFF221235))
                            ),
                            accentBorderColor = AtlasVioletLight.copy(alpha = 0.55f),
                            onClick = onExploreLive,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "TV en direct actualisée"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .focusRequester(heroFocusRequester)
                                .testTag("hero_card_live")
                        )

                        AtlasHeroCard(
                            title = "FILMS",
                            subtitleCount = "$movieCount titres",
                            icon = Icons.Default.PlayCircleFilled,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFFE3BE4A), Color(0xFFA68018), Color(0xFF473509))
                            ),
                            accentBorderColor = AtlasGoldLight.copy(alpha = 0.65f),
                            onClick = onExploreMovies,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "Catalogue Films actualisé"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .testTag("hero_card_movies")
                        )

                        AtlasHeroCard(
                            title = "SERIES",
                            subtitleCount = "$seriesCount séries",
                            icon = Icons.Default.MovieFilter,
                            gradientBrush = Brush.verticalGradient(
                                listOf(Color(0xFF6B3FA0), Color(0xFF391C5E), Color(0xFF170B29))
                            ),
                            accentBorderColor = AtlasGold.copy(alpha = 0.45f),
                            onClick = onExploreSeries,
                            onRefreshClick = {
                                onReloadContent()
                                refreshToastMessage = "Catalogue Séries actualisé"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .testTag("hero_card_series")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            item(key = "home_secondary_cards") {
                // 3. THE 3 SECONDARY ACTION CARDS ROW (LIVE AVEC EPG, MULTI-ECRANS, RATTRAPER)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isLandscapeOrWide) 58.dp else 54.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscapeOrWide) 16.dp else 8.dp)
                ) {
                    AtlasSecondaryCard(
                        title = "LIVE AVEC EPG",
                        icon = Icons.Default.MenuBook,
                        onClick = onExploreLive,
                        isWide = isLandscapeOrWide,
                        modifier = Modifier.weight(1f)
                    )

                    AtlasSecondaryCard(
                        title = "MULTI-ECRANS",
                        icon = Icons.Default.GridView,
                        onClick = onExploreFavorites,
                        isWide = isLandscapeOrWide,
                        modifier = Modifier.weight(1f)
                    )

                    AtlasSecondaryCard(
                        title = "RATTRAPER",
                        icon = Icons.Default.History,
                        onClick = onExploreLive,
                        isWide = isLandscapeOrWide,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "home_toast") {
            // Quick notification badge if active
            if (refreshToastMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AtlasSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .padding(top = 12.dp)
                ) {
                    Text(
                        text = refreshToastMessage ?: "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasGold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
            }

            item(key = "home_footer") {
            // 4. BOTTOM FOOTER STATUS (Expiration on Left, Connected User on Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Expiration : $expirationDisplay",
                    fontSize = if (isLandscapeOrWide) 13.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = AtlasTextSecondary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Connecté :",
                        fontSize = if (isLandscapeOrWide) 13.sp else 11.5.sp,
                        color = AtlasTextSecondary
                    )
                    Text(
                        text = connectedUserDisplay,
                        fontSize = if (isLandscapeOrWide) 13.5.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasGold
                    )
                }
            }
            }
        }
    }
}

/** Horloge isolée : son tick ne recompose qu'elle-même. */
@Composable
private fun HomeClockText(fontSize: androidx.compose.ui.unit.TextUnit) {
    var currentTimeString by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val sdf = SimpleDateFormat("hh:mm a  MMM dd, yyyy", Locale.getDefault())
        while (true) {
            currentTimeString = sdf.format(Date())
            kotlinx.coroutines.delay(10000)
        }
    }
    if (currentTimeString.isNotEmpty()) {
        Text(
            text = currentTimeString,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = AtlasTextSecondary
        )
    } else {
        Spacer(modifier = Modifier.width(1.dp))
    }
}

/**
 * Official ATLAS LION Emblem + Player Wordmark Header
 */
@Composable
fun AtlasLionTvEmblem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        color = Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .atlasFocusRing(interactionSource, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AtlasBlack)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(listOf(AtlasGold, AtlasViolet)),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_atlas_lion_logo),
                    contentDescription = "ATLAS LION Logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Column {
                Text(
                    text = "ATLAS LION",
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                    color = AtlasGold
                )
                Text(
                    text = "PLAYER",
                    fontSize = if (compact) 8.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                    color = AtlasVioletLight
                )
            }
        }
    }
}

/**
 * Atlas Hero Card (TV EN DIRECT, FILMS, SERIES) in Black, Violet & Gold identity.
 * Centered giant icon, bold title, and bottom dark translucent update bar with circular refresh action.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AtlasHeroCard(
    title: String,
    subtitleCount: String,
    icon: ImageVector,
    gradientBrush: Brush,
    accentBorderColor: Color,
    onClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // Un seul arrêt D-pad ; appui long = actualiser. Focus net instantané,
    // sans animation d'échelle ni de couleur.
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            if (isFocused) 3.dp else 1.dp,
            if (isFocused) AtlasGold else accentBorderColor
        ),
        modifier = modifier
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onRefreshClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradientBrush)
        ) {
            // Subtle top-right count pill
            if (subtitleCount.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AtlasBlack.copy(alpha = 0.45f),
                    border = androidx.compose.foundation.BorderStroke(0.6.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = subtitleCount,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Main Center Stage: Giant Icon and Bold Title
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(62.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    color = Color.White
                )
            }

            // Bottom Translucent Sub-Bar with update status and refresh button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color(0xD90A0912))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dernière mise à jour: 1 sec ago",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f)
                    )

                    Surface(
                        shape = CircleShape,
                        color = AtlasCardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, AtlasGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .size(28.dp)
                            .focusProperties { canFocus = false }
                            .clickable { onRefreshClick() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Actualiser",
                                tint = AtlasGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Atlas Secondary Action Card (LIVE AVEC EPG, MULTI-ECRANS, RATTRAPER)
 * Sleek dark obsidian-violet pill with gold border and crisp white typography.
 */
@Composable
fun AtlasSecondaryCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isWide: Boolean = true,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isFocused) Color(0xFF241C3D) else Color(0xFF191528),
        border = androidx.compose.foundation.BorderStroke(
            if (isFocused) 2.5.dp else 1.dp,
            if (isFocused) AtlasGold else AtlasViolet.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .fillMaxHeight()
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 12.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = AtlasGold,
                modifier = Modifier.size(if (isWide) 20.dp else 16.dp)
            )

            Spacer(modifier = Modifier.width(if (isWide) 8.dp else 5.dp))

            Text(
                text = title,
                fontSize = if (isWide) 12.sp else 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                color = Color.White,
                maxLines = if (isWide) 1 else 2,
                textAlign = TextAlign.Center,
                lineHeight = 11.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Discrete single-click catalog refresh pill ("MISE À JOUR") with spinning icon animation.
 */
@Composable
fun MiseAJourButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // Transition infinie créée uniquement pendant l'actualisation.
    val rotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "catalogRefreshTransition")
        val spinAngle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "catalogRefreshRotation"
        )
        spinAngle
    } else 0f

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AtlasSurface.copy(alpha = 0.7f),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFocused) 2.5.dp else 0.8.dp,
            color = if (isRefreshing || isFocused) AtlasGold else AtlasViolet.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isRefreshing
            ) { onClick() }
            .testTag("home_refresh_catalog_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "MISE À JOUR",
                tint = AtlasGold,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(rotation)
            )
            Text(
                text = "MISE À JOUR",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
