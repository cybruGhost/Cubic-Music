/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.ui.browse


import androidx.compose.ui.res.stringResource
import com.darkxvenom.itune.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.BrowseMoodsRepository
import com.darkxvenom.itune.data.repository.ImageCacheManager
import com.darkxvenom.itune.data.library.ContentLocaleCatalog
import com.darkxvenom.itune.data.library.NewReleasesRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.model.BrowseCategoryItem
import com.darkxvenom.itune.data.model.BrowseSegment
import com.darkxvenom.itune.data.model.BrowseType
import com.darkxvenom.itune.data.model.CARD_ART_PX
import com.darkxvenom.itune.data.model.PendingArtistNav
import com.darkxvenom.itune.data.model.artworkAt
import com.darkxvenom.itune.ui.components.AppleMemojiAvatar
import com.darkxvenom.itune.ui.components.TopSpringLoadingBar
import com.darkxvenom.itune.ui.components.rememberSpringOverscrollState
import com.darkxvenom.itune.ui.components.springOverscroll
import com.darkxvenom.itune.ui.theme.AppleMusicRed
import com.darkxvenom.itune.ui.theme.AppleOledBlack
import com.darkxvenom.itune.ui.theme.AppleTextPrimary
import com.darkxvenom.itune.ui.theme.AppleTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun BrowseScreen(
    modifier: Modifier = Modifier,
    onCategoryClick: (BrowseCategoryItem) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onProfileLongClick: (() -> Unit)? = null,
    onOpenContentSettings: () -> Unit = onProfileClick,
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val overscrollState = rememberSpringOverscrollState()
    var isRefreshing by remember { mutableStateOf(false) }
    var selectedSegment by remember { mutableStateOf(BrowseSegment.CATALOG) }

    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val localeSignature = remember(settingsState.contentLanguage, settingsState.contentCountry) {
        SettingsStore.localeSignature()
    }
    val regionSummary = remember(
        settingsState.contentCountry,
        settingsState.contentLanguage,
        settingsState.hideExplicitContent,
    ) {
        ContentLocaleCatalog.activeRegionSummary(
            storedCountry = settingsState.contentCountry,
            storedLanguage = settingsState.contentLanguage,
            hideExplicit = settingsState.hideExplicitContent,
        )
    }

    val categories by BrowseMoodsRepository.categories.collectAsStateWithLifecycle()
    val genres by BrowseMoodsRepository.genres.collectAsStateWithLifecycle()
    val moodsSyncing by BrowseMoodsRepository.isRefreshing.collectAsStateWithLifecycle()
    val releases by NewReleasesRepository.releases.collectAsStateWithLifecycle()
    val featuredPlaylists by NewReleasesRepository.featuredPlaylists.collectAsStateWithLifecycle()
    val releasesLoading by NewReleasesRepository.isLoading.collectAsStateWithLifecycle()

    val visiblePlaylists = remember(featuredPlaylists, settingsState.hideExplicitContent) {
        ContentLocaleCatalog.filterVisible(featuredPlaylists, settingsState.hideExplicitContent) {
            it.isExplicit
        }
    }
    val visibleReleases = remember(releases, settingsState.hideExplicitContent) {
        ContentLocaleCatalog.filterVisible(releases, settingsState.hideExplicitContent) {
            it.isExplicit
        }
    }

    LaunchedEffect(localeSignature) {
        BrowseMoodsRepository.ensureLoaded()
        NewReleasesRepository.ensureLoaded()
    }

    // ONLY trigger loading when pulling down from the very top of the grid
    LaunchedEffect(overscrollState.offset.value) {
        if (gridState.firstVisibleItemIndex == 0 && overscrollState.offset.value > 25f && !isRefreshing) {
            isRefreshing = true
            BrowseMoodsRepository.refresh()
            NewReleasesRepository.refresh()
        }
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(3500)
            isRefreshing = false
        }
    }

    // Top black fade shade on scroll
    val isScrolled by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 4
        }
    }

    val topShadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "BrowseTopShadeAlpha"
    )

    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .springOverscroll(overscrollState),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 156.dp + navBottomDp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Section: Serif "Browse" Title + Profile Avatar + Segmented Tab Control
            item(span = { GridItemSpan(2) }, key = "browse_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 8.dp, bottom = 14.dp)
                ) {
                    // Title Row: Display Serif "Browse" + Profile Avatar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ui_browse),
                            color = AppleTextPrimary,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )

                        AppleMemojiAvatar(
                            size = 38.dp,
                            onClick = onProfileClick,
                            onLongClick = onProfileLongClick,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Active Content Country / Language / Explicit badge pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF1C1C1E))
                            .border(
                                width = 0.6.dp,
                                color = Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(999.dp),
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onOpenContentSettings() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (settingsState.hideExplicitContent) Color(0xFF34C759)
                                    else AppleMusicRed,
                                ),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = regionSummary,
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Apple Segmented Control: Moods | Playlists | Newly Added
                    BrowseSegmentedControl(
                        selectedSegment = selectedSegment,
                        onSegmentSelected = { segment ->
                            selectedSegment = segment
                        }
                    )
                }
            }

            when (selectedSegment) {
                BrowseSegment.CATALOG -> {
                    // Localized Moods & Moments cards
                    items(categories, key = { "mood_${it.id}" }) { item ->
                        BrowseCategoryCardItem(
                            item = item,
                            onClick = { onCategoryClick(item) },
                        )
                    }

                    if (genres.isNotEmpty()) {
                        item(span = { GridItemSpan(2) }, key = "genres_section_header") {
                            Text(
                                text = stringResource(R.string.ui_genres_styles),
                                color = AppleTextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                            )
                        }
                        items(genres, key = { "genre_${it.id}" }) { genre ->
                            BrowseCategoryCardItem(
                                item = genre,
                                onClick = { onCategoryClick(genre) },
                            )
                        }
                    }
                }

                BrowseSegment.CHARTS -> {
                    item(span = { GridItemSpan(2) }, key = "browse_charts_content") {
                        BrowseChartsView(
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                BrowseSegment.INSTRUMENTS -> {
                    if (visibleReleases.isEmpty()) {
                        item(span = { GridItemSpan(2) }, key = "releases_empty") {
                            BrowseEmptySectionMessage(
                                text = if (releasesLoading) {
                                    "Loading newly added releases..."
                                } else {
                                    "No new releases available for this language & country"
                                },
                            )
                        }
                    } else {
                        items(visibleReleases, key = { "rel_${it.browseId}" }) { release ->
                            BrowseMediaGridCard(
                                title = release.title,
                                subtitle = release.artist.ifBlank { release.releaseType.label },
                                badge = release.year?.toString() ?: release.releaseType.label,
                                imageUrl = release.thumbnailUrl,
                                cacheKey = "${release.browseId}_browse_rel",
                                onClick = {
                                    MusicPlayerState.pendingArtistNav = PendingArtistNav(
                                        browseId = release.browseId,
                                        name = release.title,
                                        subtitle = release.subtitleLine,
                                        thumbnailUrl = release.thumbnailUrl,
                                        initialType = BrowseType.ALBUM,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        // Top Status Bar Area Black Blur Shade Scrim: Only appears when scrolling down
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(110.dp)
                .graphicsLayer { alpha = topShadeAlpha }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AppleOledBlack,
                            AppleOledBlack.copy(alpha = 0.94f),
                            AppleOledBlack.copy(alpha = 0.65f),
                            AppleOledBlack.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Sleek Left-to-Right Animated Loading Line: ONLY visible when at the top
        TopSpringLoadingBar(
            isVisible = (isRefreshing || moodsSyncing || releasesLoading) && gridState.firstVisibleItemIndex == 0,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Composable
private fun BrowseSegmentedControl(
    selectedSegment: BrowseSegment,
    onSegmentSelected: (BrowseSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF1C1C1E))
            .padding(2.5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrowseSegment.entries.forEach { segment ->
                val isSelected = segment == selectedSegment

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) Color(0xFF38383A) else Color.Transparent,
                    animationSpec = tween(durationMillis = 160),
                    label = "SegmentBgColor"
                )

                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else AppleTextSecondary,
                    animationSpec = tween(durationMillis = 160),
                    label = "SegmentTextColor"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(bgColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSegmentSelected(segment) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = segment.title,
                        color = textColor,
                        fontSize = 13.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = (-0.2).sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowseCategoryCardItem(
    item: BrowseCategoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cachedUrl by remember(item.imageUrl) {
        mutableStateOf(ImageCacheManager.cachedImageUrl(item.imageUrl, context))
    }

    LaunchedEffect(item.imageUrl) {
        ImageCacheManager.cacheImage(item.imageUrl, context)
        cachedUrl = ImageCacheManager.cachedImageUrl(item.imageUrl, context)
    }

    val accentPair = remember(item.id) {
        val palettes = listOf(
            Color(0xFF2B2440) to Color(0xFF1A1626),
            Color(0xFF3E1F2A) to Color(0xFF1F1217),
            Color(0xFF19323C) to Color(0xFF121C22),
            Color(0xFF33291A) to Color(0xFF1B1610),
            Color(0xFF1D3326) to Color(0xFF111C16),
        )
        palettes[abs(item.id.hashCode()) % palettes.size]
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.448f)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(listOf(accentPair.first, accentPair.second)),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        if (item.imageUrl.isNotBlank()) {
            AsyncImage(
                model = cachedUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Apple Classical category title in crisp San Francisco typography with soft shadow
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.TextStyle(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    blurRadius = 6f
                )
            ),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 10.dp, bottom = 9.dp)
        )
    }
}

@Composable
private fun BrowseMediaGridCard(
    title: String,
    subtitle: String,
    badge: String?,
    imageUrl: String?,
    cacheKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C1C1E))
            .border(
                width = 0.5.dp,
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(bottom = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(Color(0xFF2C2C2E)),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                val sizedUrl = imageUrl.artworkAt(CARD_ART_PX)
                AsyncImage(
                    model = remember(sizedUrl, cacheKey) {
                        ImageRequest.Builder(context)
                            .data(sizedUrl)
                            .memoryCacheKey(cacheKey)
                            .diskCacheKey(cacheKey)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(180)
                            .build()
                    },
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = AppleTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = AppleTextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun BrowseEmptySectionMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = AppleTextSecondary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
