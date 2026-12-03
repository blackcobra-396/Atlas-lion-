package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

    // Fullscreen Playback mode
    if (isFullscreen && activeChannel != null) {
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
                        IconButton(
                            onClick = { onBackClick?.invoke() },
                            modifier = Modifier.size(38.dp)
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
                            IconButton(
                                onClick = { onBackClick?.invoke() },
                                modifier = Modifier.size(38.dp)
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
                        IconButton(
                            onClick = { isChannelSearchVisible = !isChannelSearchVisible },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Rechercher une chaîne",
                                tint = if (isChannelSearchVisible) AtlasGold else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (activeChannel != null) {
                                    isFullscreen = true
                                }
                            },
                            modifier = Modifier.size(38.dp)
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
                            modifier = Modifier.weight(1f)
                        )
                        if (channelSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { channelSearchQuery = "" }, modifier = Modifier.size(28.dp)) {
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
                    // Category Search Field
                    Surface(
                        color = Color(0xFF141220),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(0.7.dp, AtlasSurfaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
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
                                modifier = Modifier.fillMaxWidth()
                            )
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
                        items(filteredCategoryList) { category ->
                            val isSelected = category.equals(selectedCategory, ignoreCase = true)
                            val count = categoryCounts[category] ?: 0

                            val interactionSource = remember { MutableInteractionSource() }
                            val isFocused by interactionSource.collectIsFocusedAsState()

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Transparent,
                                border = when {
                                    isSelected -> androidx.compose.foundation.BorderStroke(1.dp, AtlasGold.copy(alpha = 0.75f))
                                    isFocused -> androidx.compose.foundation.BorderStroke(1.dp, AtlasGold)
                                    else -> null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            isSelected -> Brush.horizontalGradient(listOf(AtlasViolet, AtlasVioletDark))
                                            isFocused -> Brush.horizontalGradient(listOf(AtlasCardSurface, AtlasSurface))
                                            else -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .focusable(interactionSource = interactionSource)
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
                            items(displayedChannels) { channel ->
                                SmartersChannelCard(
                                    channel = channel,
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
 * Smarters-inspired Channel Card in ATLAS LION Black / Violet / Gold luxury palette.
 */
@Composable
fun SmartersChannelCard(
    channel: LiveChannel,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(targetValue = if (isFocused || isHovered) 1.05f else 1.0f, label = "channelScale")
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AtlasGold
            isPlaying -> AtlasGoldLight
            isHovered -> AtlasViolet
            else -> AtlasSurfaceBorder
        },
        label = "channelBorder"
    )

    Card(
        modifier = modifier
            .aspectRatio(1.15f)
            .scale(scale)
            .focusable(interactionSource = interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onSelect() }
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused || isPlaying) Color(0xFF1D182B) else Color(0xFF12111A)
        ),
        border = androidx.compose.foundation.BorderStroke(if (isFocused || isPlaying) 1.8.dp else 0.8.dp, borderColor)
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
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF261E3B), Color(0xFF161322))
                            )
                        )
                        .border(0.6.dp, AtlasViolet.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = channel.name,
                        tint = if (isPlaying || isFocused) AtlasGold else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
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

                // Favorite Icon
                IconButton(
                    onClick = onFavoriteToggle,
                    modifier = Modifier.size(24.dp)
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
