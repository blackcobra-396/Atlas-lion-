package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun LiveTvScreen(
    channels: List<LiveChannel>,
    activeChannel: LiveChannel?,
    onChannelSelect: (LiveChannel) -> Unit,
    onFavoriteToggle: (LiveChannel) -> Unit,
    onError: ((String, Boolean) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    var isFullscreen by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("TOUTES LES CHAÎNES") }
    var categorySearchQuery by remember { mutableStateOf("") }
    var channelSearchQuery by remember { mutableStateOf("") }
    var isChannelSearchVisible by remember { mutableStateOf(false) }

    // Build distinct categories with their counts
    val categoryCounts = remember(channels) {
        val map = linkedMapOf<String, Int>()
        map["TOUTES LES CHAÎNES"] = channels.size
        val favCount = channels.count { it.isFavorite }
        if (favCount > 0) {
            map["FAVORIS"] = favCount
        }
        channels.forEach { ch ->
            val cat = ch.category.trim()
            if (cat.isNotEmpty()) {
                map[cat] = (map[cat] ?: 0) + 1
            }
        }
        map
    }

    val filteredCategoryList = remember(categoryCounts, categorySearchQuery) {
        if (categorySearchQuery.isBlank()) {
            categoryCounts.keys.toList()
        } else {
            categoryCounts.keys.filter { it.contains(categorySearchQuery, ignoreCase = true) }
        }
    }

    val displayedChannels = remember(channels, selectedCategory, channelSearchQuery) {
        val base = when (selectedCategory) {
            "TOUTES LES CHAÎNES" -> channels
            "FAVORIS" -> channels.filter { it.isFavorite }
            else -> channels.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
        if (channelSearchQuery.isBlank()) base
        else base.filter { it.name.contains(channelSearchQuery, ignoreCase = true) }
    }

    // Focus initial D-pad : première chaîne, une seule fois quand le contenu arrive
    val firstChannelFocusRequester = remember { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }
    LaunchedEffect(displayedChannels.firstOrNull()?.id, isFullscreen) {
        if (isFullscreen) {
            // Au retour du plein écran, refocaliser la première chaîne
            initialFocusDone = false
        } else if (!initialFocusDone && displayedChannels.isNotEmpty()) {
            if (runCatching { firstChannelFocusRequester.requestFocus(); true }.getOrDefault(false)) {
                initialFocusDone = true
            }
        }
    }
    val focusManager = LocalFocusManager.current
    val channelSearchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(isChannelSearchVisible) {
        // Ouverture volontaire via l'icône recherche : focus direct au champ
        if (isChannelSearchVisible) {
            runCatching { channelSearchFocusRequester.requestFocus() }
        }
    }

    // Fullscreen Playback mode
    if (isFullscreen && activeChannel != null) {
        // Liste des chaînes et multi-écran par-dessus la vidéo :
        // dans la catégorie affichée si la chaîne active y est, sinon
        // dans toute la liste de l'utilisateur.
        val navChannels = if (displayedChannels.any { it.id == activeChannel.id }) {
            displayedChannels
        } else {
            channels
        }
        AtlasVideoPlayer(
            streamUrl = activeChannel.streamUrl,
            title = activeChannel.name,
            subtitle = "${activeChannel.category} • ${activeChannel.currentProgram}",
            quality = activeChannel.quality,
            isLive = true,
            isFullscreen = true,
            onFullscreenToggle = { isFullscreen = false },
            onBackClick = { isFullscreen = false },
            onError = onError,
            channelList = navChannels.map { ch ->
                AtlasPlayerChannel(
                    id = ch.id,
                    number = ch.number,
                    name = ch.name,
                    isCurrent = ch.id == activeChannel.id,
                    streamUrl = ch.streamUrl
                )
            },
            onChannelSelected = { channelId ->
                navChannels.firstOrNull { it.id == channelId }
                    ?.let { onChannelSelect(it) }
            },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .navigationBarsPadding()
            .testTag("live_tv_screen")
    ) {
        val isWide = maxWidth >= 600.dp
        val sidebarWidth = if (isWide) 256.dp else 146.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // TOP BAR (Back Arrow, ATLAS LION Logo, Close X, Category Title, Search & Options)
            Surface(
                color = Color(0xFF0A0912),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .border(width = 0.6.dp, color = AtlasSurfaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isWide) 14.dp else 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left: Back, Official ATLAS LION Logo, Close X
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 2.dp)
                    ) {
                        val backInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { onBackClick?.invoke() },
                            interactionSource = backInteraction,
                            modifier = Modifier.size(38.dp).atlasFocusRing(backInteraction, androidx.compose.foundation.shape.CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retour",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        AtlasLionTvEmblem(
                            onClick = { onBackClick?.invoke() },
                            compact = !isWide
                        )

                        if (isWide) {
                            val closeInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { onBackClick?.invoke() },
                                interactionSource = closeInteraction,
                                modifier = Modifier.size(38.dp).atlasFocusRing(closeInteraction, androidx.compose.foundation.shape.CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fermer",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    // Center: Current Category Title
                    Text(
                        text = selectedCategory.uppercase(),
                        fontSize = if (isWide) 15.sp else 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasGold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .weight(1f, fill = false)
                    )

                    // Right: Search & Overflow Menu
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val searchToggleInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { isChannelSearchVisible = !isChannelSearchVisible },
                            interactionSource = searchToggleInteraction,
                            modifier = Modifier.size(38.dp).atlasFocusRing(searchToggleInteraction, androidx.compose.foundation.shape.CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Rechercher une chaîne",
                                tint = if (isChannelSearchVisible) AtlasGold else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        val optionsInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = {
                                if (activeChannel != null) {
                                    isFullscreen = true
                                }
                            },
                            interactionSource = optionsInteraction,
                            modifier = Modifier.size(38.dp).atlasFocusRing(optionsInteraction, androidx.compose.foundation.shape.CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Quick Channel Search Bar (If toggled)
            if (isChannelSearchVisible) {
                Surface(
                    color = AtlasSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        TextField(
                            value = channelSearchQuery,
                            onValueChange = { channelSearchQuery = it },
                            placeholder = { Text("Filtrer les chaînes...", color = AtlasTextMuted, fontSize = 13.sp) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(channelSearchFocusRequester)
                        )
                        if (channelSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { channelSearchQuery = "" },
                                modifier = Modifier
                                    .size(28.dp)
                                    .focusProperties { canFocus = false }
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = AtlasTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // MAIN BODY (Split Layout: Categories on Left, Channels Grid on Right)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                // LEFT COLUMN: CATEGORIES
                Column(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight()
                        .background(Color(0xFF0B0A12))
                        .border(width = 0.6.dp, color = AtlasSurfaceBorder)
                ) {
                    // Category Search Field (focusable seulement volontairement)
                    AtlasSearchFieldGate(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) { fieldModifier ->
                    Surface(
                        color = Color(0xFF141220),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(0.7.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = AtlasGold.copy(alpha = 0.7f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            TextField(
                                value = categorySearchQuery,
                                onValueChange = { categorySearchQuery = it },
                                placeholder = {
                                    Text(
                                        if (isWide) "Rechercher dans les catégories" else "Catégories...",
                                        fontSize = 11.sp,
                                        color = AtlasTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = fieldModifier.fillMaxWidth()
                            )
                        }
                    }
                    }

                    // Vertical List of Categories
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(filteredCategoryList, key = { it }) { category ->
                            val isSelected = category.equals(selectedCategory, ignoreCase = true)
                            val count = categoryCounts[category] ?: 0

                            val interactionSource = remember { MutableInteractionSource() }
                            val isFocused by interactionSource.collectIsFocusedAsState()

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Transparent,
                                border = when {
                                    isFocused -> androidx.compose.foundation.BorderStroke(2.5.dp, AtlasGold)
                                    isSelected -> androidx.compose.foundation.BorderStroke(1.dp, AtlasGold.copy(alpha = 0.75f))
                                    else -> null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            isSelected -> AtlasVioletDark
                                            isFocused -> AtlasCardSurface
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable(interactionSource = interactionSource, indication = null) {
                                        selectedCategory = category
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = category,
                                        fontSize = if (isWide) 12.5.sp else 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else AtlasTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Text(
                                        text = count.toString(),
                                        fontSize = if (isWide) 12.sp else 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                        color = if (isSelected) AtlasGold else AtlasTextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT COLUMN: CHANNELS GRID
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .background(AtlasBlack)
                ) {
                    if (displayedChannels.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.TvOff, contentDescription = null, tint = AtlasTextMuted, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Aucune chaîne disponible dans cette catégorie", color = AtlasTextSecondary, fontSize = 13.sp)
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (isWide) 136.dp else 104.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 60.dp)
                        ) {
                            gridItemsIndexed(
                                displayedChannels,
                                key = { index, channel -> "${channel.id}-$index" }
                            ) { index, channel ->
                                AtlasChannelTile(
                                    channel = channel,
                                    modifier = if (index == 0) {
                                        Modifier.focusRequester(firstChannelFocusRequester)
                                    } else Modifier,
                                    isPlaying = activeChannel?.id == channel.id,
                                    onSelect = {
                                        onChannelSelect(channel)
                                        isFullscreen = true
                                    },
                                    onFavoriteToggle = { onFavoriteToggle(channel) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tuile chaîne ATLAS LION (noir / violet / or) : logo Coil, un seul arrêt
 * D-pad, appui long = favori, focus net sans animation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AtlasChannelTile(
    channel: LiveChannel,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Card(
        modifier = modifier
            .aspectRatio(1.15f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSelect,
                onLongClick = onFavoriteToggle
            )
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused || isPlaying) Color(0xFF1D182B) else Color(0xFF12111A)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFocused) 2.5.dp else if (isPlaying) 1.8.dp else 0.8.dp,
            color = when {
                isFocused -> AtlasGold
                isPlaying -> AtlasGoldLight
                else -> AtlasSurfaceBorder
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Center Logo / Channel Icon
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1B1628))
                        .border(0.6.dp, AtlasViolet.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val logoUrl = channel.logoUrl?.takeIf { it.isNotBlank() }
                    if (logoUrl != null) {
                        AtlasRemoteImage(
                            url = logoUrl,
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize(),
                            decodeWidthPx = 168,
                            decodeHeightPx = 168
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = channel.name,
                            tint = if (isPlaying || isFocused) AtlasGold else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Top Quality or Live indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPlaying) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AtlasLiveRed,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                // Favori : non focusable au D-pad (appui long sur la tuile)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .focusProperties { canFocus = false }
                        .clickable { onFavoriteToggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (channel.isFavorite) AtlasGold else AtlasTextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Bottom Name Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color(0xE608080D))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPlaying) AtlasGold else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
