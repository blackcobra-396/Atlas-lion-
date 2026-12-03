package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
fun VodScreen(
    title: String,
    items: List<VodItem>,
    onFavoriteToggle: (VodItem) -> Unit,
    activePlayingItem: VodItem? = null,
    onPlayItem: ((VodItem) -> Unit)? = null,
    onStopPlayback: (() -> Unit)? = null,
    onError: ((String, Boolean) -> Unit)? = null,
    selectedSeriesItem: VodItem? = null,
    selectedSeriesDetails: SeriesDetails? = null,
    isSeriesLoading: Boolean = false,
    selectedSeasonNumber: Int = 1,
    seriesErrorMessage: String? = null,
    onSeriesSelect: ((VodItem) -> Unit)? = null,
    onSeasonSelect: ((Int) -> Unit)? = null,
    onCloseSeriesDetails: (() -> Unit)? = null,
    onPlayEpisode: ((VodItem, Int, SeriesEpisode) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    if (activePlayingItem != null) {
        AtlasVideoPlayer(
            streamUrl = activePlayingItem.streamUrl,
            title = activePlayingItem.title,
            subtitle = "${activePlayingItem.category} • ${activePlayingItem.year} • ${activePlayingItem.duration}",
            quality = activePlayingItem.quality,
            isLive = false,
            isFullscreen = true,
            onBackClick = { onStopPlayback?.invoke() },
            onError = onError,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    var selectedCategory by remember { mutableStateOf("TOUT LE CATALOGUE") }
    var selectedItemForDetail by remember { mutableStateOf<VodItem?>(null) }
    var categorySearchQuery by remember { mutableStateOf("") }
    var itemSearchQuery by remember { mutableStateOf("") }
    var isItemSearchVisible by remember { mutableStateOf(false) }

    // Build distinct categories with item counts
    val categoryCounts = remember(items) {
        val map = linkedMapOf<String, Int>()
        map["TOUT LE CATALOGUE"] = items.size
        val favCount = items.count { it.isFavorite }
        if (favCount > 0) {
            map["FAVORIS"] = favCount
        }
        items.forEach { item ->
            val cat = item.category.trim()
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

    val displayedItems = remember(items, selectedCategory, itemSearchQuery) {
        val base = when (selectedCategory) {
            "TOUT LE CATALOGUE" -> items
            "FAVORIS" -> items.filter { it.isFavorite }
            else -> items.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
        if (itemSearchQuery.isBlank()) base
        else base.filter { it.title.contains(itemSearchQuery, ignoreCase = true) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .navigationBarsPadding()
            .testTag("vod_catalog_screen")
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
                            onClick = { isItemSearchVisible = !isItemSearchVisible },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Rechercher un titre",
                                tint = if (isItemSearchVisible) AtlasGold else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = { isItemSearchVisible = !isItemSearchVisible },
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

            // Quick Item Search Bar (If toggled)
            if (isItemSearchVisible) {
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
                            value = itemSearchQuery,
                            onValueChange = { itemSearchQuery = it },
                            placeholder = { Text("Filtrer par titre...", color = AtlasTextMuted, fontSize = 13.sp) },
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
                        if (itemSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { itemSearchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = AtlasTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // MAIN BODY (Split Layout: Categories on Left, Posters Grid on Right)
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
                    // Category Search Box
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

                // RIGHT COLUMN: POSTERS GRID (Vertical 2:3 posters with top-left gold rating pill)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .background(AtlasBlack)
                ) {
                    if (displayedItems.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = AtlasTextMuted, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Aucun titre disponible dans cette catégorie", color = AtlasTextSecondary, fontSize = 13.sp)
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
                            gridItems(displayedItems) { item ->
                                SmartersPosterCard(
                                    item = item,
                                    onSelect = {
                                        if (item.type == MediaType.SERIES) {
                                            onSeriesSelect?.invoke(item)
                                        } else {
                                            selectedItemForDetail = item
                                        }
                                    },
                                    onFavoriteToggle = { onFavoriteToggle(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Movie Detail Modal Dialog
    selectedItemForDetail?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedItemForDetail = null },
            containerColor = AtlasSurface,
            shape = RoundedCornerShape(20.dp),
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    // Poster Preview Area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(AtlasCardSurface, AtlasVioletDark)
                                )
                            )
                            .border(1.dp, AtlasSurfaceBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.type == MediaType.MOVIE) Icons.Default.Movie else Icons.Default.VideoLibrary,
                            contentDescription = null,
                            tint = AtlasGold,
                            modifier = Modifier.size(44.dp)
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            QualityBadge(quality = item.quality)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = item.title,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = AtlasTextPrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.category} • ${item.year} • ${item.duration}",
                            fontSize = 12.sp,
                            color = AtlasTextSecondary
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(text = item.rating, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = item.description,
                        fontSize = 12.sp,
                        color = AtlasTextSecondary,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                GoldenButton(
                    text = "Lire le titre",
                    icon = Icons.Default.PlayArrow,
                    onClick = {
                        val itemToPlay = selectedItemForDetail
                        selectedItemForDetail = null
                        itemToPlay?.let { onPlayItem?.invoke(it) }
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedItemForDetail = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)
                ) {
                    Text("Fermer")
                }
            }
        )
    }

    // Series Seasons & Episodes Modal Dialog
    selectedSeriesItem?.let { series ->
        AlertDialog(
            onDismissRequest = { onCloseSeriesDetails?.invoke() },
            containerColor = AtlasSurface,
            shape = RoundedCornerShape(20.dp),
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    // Header Banner with Series Title and Badges
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(AtlasCardSurface, AtlasVioletDark)
                                )
                            )
                            .border(1.dp, AtlasSurfaceBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VideoLibrary,
                            contentDescription = null,
                            tint = AtlasGold,
                            modifier = Modifier.size(42.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = AtlasViolet,
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasGold)
                            ) {
                                Text(
                                    text = "SÉRIE TV",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AtlasGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = series.title,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        color = AtlasTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${series.category} • ${series.year}",
                            fontSize = 12.sp,
                            color = AtlasTextSecondary
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(text = series.rating, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = selectedSeriesDetails?.plot ?: series.description,
                        fontSize = 11.5.sp,
                        color = AtlasTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isSeriesLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = AtlasGold, strokeWidth = 2.5.dp, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "Récupération des saisons et épisodes...",
                                    fontSize = 12.sp,
                                    color = AtlasGold,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else if (seriesErrorMessage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = seriesErrorMessage,
                                    fontSize = 12.sp,
                                    color = AtlasWarningAmber,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                GoldenButton(
                                    text = "Réessayer",
                                    icon = Icons.Default.Refresh,
                                    onClick = { onSeriesSelect?.invoke(series) }
                                )
                            }
                        }
                    } else if (selectedSeriesDetails != null) {
                        // Season Selector Horizontal Chips
                        Text(
                            text = "SAISONS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AtlasGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        val seasons = selectedSeriesDetails.seasons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            seasons.forEach { season ->
                                val isSeasonSelected = season.seasonNumber == selectedSeasonNumber
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSeasonSelected) AtlasGold else AtlasCardSurface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        0.8.dp,
                                        if (isSeasonSelected) AtlasGoldLight else AtlasSurfaceBorder
                                    ),
                                    modifier = Modifier
                                        .clickable { onSeasonSelect?.invoke(season.seasonNumber) }
                                        .height(30.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = season.title.ifBlank { "Saison ${season.seasonNumber}" },
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSeasonSelected) FontWeight.Black else FontWeight.Medium,
                                            color = if (isSeasonSelected) AtlasBlack else AtlasTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Episodes List
                        val episodes = selectedSeriesDetails.episodesBySeason[selectedSeasonNumber] ?: emptyList()
                        Text(
                            text = "ÉPISODES (${episodes.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AtlasTextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        if (episodes.isEmpty()) {
                            Text(
                                text = "Aucun épisode disponible pour cette saison.",
                                fontSize = 11.5.sp,
                                color = AtlasTextMuted,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(episodes) { ep ->
                                    EpisodeRowCard(
                                        episode = ep,
                                        onPlay = {
                                            onPlayEpisode?.invoke(series, selectedSeasonNumber, ep)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onCloseSeriesDetails?.invoke() },
                    colors = ButtonDefaults.textButtonColors(contentColor = AtlasGold)
                ) {
                    Text("Fermer", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

/**
 * Episode Row Card inside Series Details modal.
 */
@Composable
fun EpisodeRowCard(
    episode: SeriesEpisode,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) AtlasGold else AtlasSurfaceBorder,
        label = "episodeBorder"
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) AtlasCardSurface else Color(0xFF161422),
        border = androidx.compose.foundation.BorderStroke(if (isFocused) 1.5.dp else 0.8.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .focusable(interactionSource = interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onPlay() }
            .testTag("episode_row_${episode.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AtlasVioletDark.copy(alpha = 0.7f))
                        .border(0.6.dp, AtlasViolet, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${episode.episodeNumber}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = AtlasGold
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.title.ifBlank { "Épisode ${episode.episodeNumber}" },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (episode.durationMinutes > 0) {
                        Text(
                            text = "${episode.durationMinutes} min",
                            fontSize = 10.5.sp,
                            color = AtlasTextSecondary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AtlasGold,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Lire l'épisode",
                    tint = AtlasBlack,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

/**
 * Smarters Poster Card: Vertical 2:3 poster with top-left gold rating badge pill,
 * obsidian-violet dark poster gradient, and bottom dark gradient overlay with title.
 */
@Composable
fun SmartersPosterCard(
    item: VodItem,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(targetValue = if (isFocused || isHovered) 1.05f else 1.0f, label = "posterScale")
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AtlasGold
            isHovered -> AtlasViolet
            else -> AtlasSurfaceBorder
        },
        label = "posterBorder"
    )

    Card(
        modifier = modifier
            .aspectRatio(0.67f)
            .scale(scale)
            .focusable(interactionSource = interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onSelect() }
            .testTag("vod_poster_${item.id}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) Color(0xFF1F1C2E) else Color(0xFF13121C)
        ),
        border = androidx.compose.foundation.BorderStroke(if (isFocused) 2.dp else 0.8.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background Artwork / Poster gradient in Black & Violet
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (item.type == MediaType.SERIES) Color(0xFF2E1848) else Color(0xFF211A33),
                                Color(0xFF0A0910)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.type == MediaType.SERIES) Icons.Default.VideoLibrary else Icons.Default.Movie,
                    contentDescription = null,
                    tint = if (isFocused) AtlasGold else AtlasVioletLight.copy(alpha = 0.45f),
                    modifier = Modifier.size(44.dp)
                )
            }

            // TOP-LEFT RATING BADGE PILL in ATLAS LION Gold
            Surface(
                shape = RoundedCornerShape(topStart = 10.dp, bottomEnd = 8.dp),
                color = AtlasGold,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = item.rating.ifBlank { "8.0" },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = AtlasBlack,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Top-Right Favorite Toggle
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(30.dp)
            ) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (item.isFavorite) AtlasGold else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }

            // BOTTOM GRADIENT TITLE OVERLAY
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE606050A), Color(0xFF040307))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Column {
                    Text(
                        text = item.title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

/**
 * Movie Poster Card preserved for SearchScreen compatibility with Smarters Black/Violet/Gold theme.
 */
@Composable
fun MoviePosterCard(
    item: VodItem,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    SmartersPosterCard(
        item = item,
        onSelect = onSelect,
        onFavoriteToggle = onFavoriteToggle,
        modifier = Modifier.width(160.dp)
    )
}
