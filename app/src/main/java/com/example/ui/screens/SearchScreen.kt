package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun SearchScreen(
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    channels: List<LiveChannel>,
    movies: List<VodItem>,
    activeChannel: LiveChannel?,
    onChannelSelect: (LiveChannel) -> Unit,
    onChannelFavoriteToggle: (LiveChannel) -> Unit,
    onVodFavoriteToggle: (VodItem) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Live TV", "Movies", "Series")
    val suggestions = listOf("Champions League", "Premier League", "Dune", "Savanna", "Apex Dynasty")

    val showChannels = (selectedFilter == "All" || selectedFilter == "Live TV")
    val showMovies = (selectedFilter == "All" || selectedFilter == "Movies")
    val showSeries = (selectedFilter == "All" || selectedFilter == "Series")

    val filteredMovies = remember(movies, selectedFilter) {
        if (selectedFilter == "Series") movies.filter { it.type == MediaType.SERIES }
        else if (selectedFilter == "Movies") movies.filter { it.type == MediaType.MOVIE }
        else movies
    }

    // Focus initial D-pad : première pastille de filtre, jamais le champ
    // (pas d'ouverture clavier subie à l'arrivée sur l'écran).
    val firstFilterFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFilterFocusRequester.requestFocus() }
    }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .padding(16.dp)
            .testTag("search_screen")
    ) {
        // Search Input Field : focusable seulement volontairement (gate)
        AtlasSearchFieldGate(modifier = Modifier.fillMaxWidth()) { fieldModifier ->
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onQueryChange,
            modifier = fieldModifier
                .fillMaxWidth()
                .testTag("search_input_field"),
            placeholder = { Text("Search channels, movies, sports events...", color = AtlasTextMuted, fontSize = 13.5.sp) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = AtlasGold)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.focusProperties { canFocus = false }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = AtlasTextSecondary)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AtlasGold,
                unfocusedBorderColor = AtlasSurfaceBorder,
                focusedTextColor = AtlasTextPrimary,
                unfocusedTextColor = AtlasTextPrimary,
                focusedContainerColor = AtlasSurface,
                unfocusedContainerColor = AtlasSurface
            ),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { focusManager.moveFocus(FocusDirection.Down) }
            )
        )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Type Filter Pills
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(filters, key = { _, filter -> filter }) { index, filter ->
                val isSelected = filter == selectedFilter
                val filterInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) AtlasGold else AtlasCardSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        if (isSelected) AtlasGoldLight else AtlasSurfaceBorder
                    ),
                    modifier = Modifier
                        .then(
                            if (index == 0) Modifier.focusRequester(firstFilterFocusRequester)
                            else Modifier
                        )
                        .atlasFocusRing(filterInteraction, RoundedCornerShape(14.dp))
                        .clickable(interactionSource = filterInteraction, indication = null) {
                            selectedFilter = filter
                        }
                        .height(32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = filter,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                            color = if (isSelected) AtlasBlack else AtlasTextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (searchQuery.isEmpty()) {
            // Quick Suggestions
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "POPULAR SEARCHES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AtlasGold,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestions, key = { it }) { tag ->
                        val tagInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AtlasSurface,
                            border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasSurfaceBorder),
                            modifier = Modifier
                                .atlasFocusRing(tagInteraction, RoundedCornerShape(12.dp))
                                .clickable(interactionSource = tagInteraction, indication = null) {
                                    onQueryChange(tag)
                                }
                                .height(32.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = AtlasVioletLight, modifier = Modifier.size(13.dp))
                                Text(text = tag, fontSize = 11.sp, color = AtlasTextSecondary)
                            }
                        }
                    }
                }
            }
        }

        if (channels.isEmpty() && filteredMovies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 90.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = AtlasTextMuted,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isBlank()) "Type to discover channels and movies" else "No results found for \"$searchQuery\"",
                        color = AtlasTextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                if (showChannels && channels.isNotEmpty()) {
                    item(key = "search_channels_header") {
                        SectionHeader(title = "Live Channels", subtitle = "${channels.size} matches")
                    }
                    itemsIndexed(
                        channels,
                        key = { index, channel -> "channel-${channel.id}-$index" }
                    ) { _, channel ->
                        ChannelCard(
                            channel = channel,
                            isPlaying = activeChannel?.id == channel.id,
                            onSelect = { onChannelSelect(channel) },
                            onFavoriteToggle = { onChannelFavoriteToggle(channel) }
                        )
                    }
                }

                if ((showMovies || showSeries) && filteredMovies.isNotEmpty()) {
                    item(key = "search_movies_header") {
                        Spacer(modifier = Modifier.height(8.dp))
                        SectionHeader(title = "Movies & Series", subtitle = "${filteredMovies.size} matches")
                    }
                    itemsIndexed(
                        filteredMovies,
                        key = { index, movie -> "vod-${movie.id}-$index" }
                    ) { _, movie ->
                        MoviePosterCard(
                            item = movie,
                            onSelect = { /* detail */ },
                            onFavoriteToggle = { onVodFavoriteToggle(movie) }
                        )
                    }
                }
            }
        }
    }
}
