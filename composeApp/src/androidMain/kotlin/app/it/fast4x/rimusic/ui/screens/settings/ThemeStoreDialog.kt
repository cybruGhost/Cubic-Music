package app.it.fast4x.rimusic.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.PlayerSurfaceStyle
import app.kreate.android.R

private enum class ThemeStoreCategory { All, Surfaces, Presets }

private data class SurfaceThemeCard(
    val style: PlayerSurfaceStyle,
    val description: Int,
    val features: List<Int>,
)

private data class AppearancePresetCard(
    val index: Int,
    val title: Int,
    val description: Int,
    val image: Int,
    val features: List<Int>,
)

@Composable
internal fun ThemeStoreDialog(
    selectedSurface: PlayerSurfaceStyle,
    selectedPresetIndex: Int,
    onDismiss: () -> Unit,
    onApplySurface: (PlayerSurfaceStyle) -> Unit,
    onPreviewPreset: (Int) -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(ThemeStoreCategory.All) }
    val surfaceCards = listOf(
        SurfaceThemeCard(
            PlayerSurfaceStyle.Deck,
            R.string.player_surface_deck_description,
            listOf(R.string.theme_feature_artwork_layout, R.string.theme_feature_cubic_playback, R.string.theme_feature_queue_lyrics),
        ),
        SurfaceThemeCard(
            PlayerSurfaceStyle.Standard,
            R.string.player_surface_standard_description,
            listOf(R.string.theme_feature_presets, R.string.theme_feature_cubic_playback, R.string.theme_feature_queue_lyrics),
        ),
        SurfaceThemeCard(
            PlayerSurfaceStyle.FuckSpotify,
            R.string.player_surface_fuck_spotify_description,
            listOf(R.string.theme_feature_artwork_layout, R.string.theme_feature_lyrics_preview, R.string.theme_feature_cubic_playback),
        ),
        SurfaceThemeCard(
            PlayerSurfaceStyle.Ring,
            R.string.player_surface_ring_description,
            listOf(R.string.theme_feature_apple_layout, R.string.theme_feature_queue_lyrics, R.string.theme_feature_audio_output),
        ),
        SurfaceThemeCard(
            PlayerSurfaceStyle.Liquid,
            R.string.player_surface_liquid_description,
            listOf(R.string.theme_feature_liquid_artwork, R.string.theme_feature_waveform, R.string.theme_feature_cubic_playback),
        ),
        SurfaceThemeCard(
            PlayerSurfaceStyle.Cassette,
            R.string.player_surface_cassette_description,
            listOf(R.string.theme_feature_animated_tape, R.string.theme_feature_waveform, R.string.theme_feature_cubic_playback),
        ),
    )
    val presetCards = listOf(
        AppearancePresetCard(0, R.string.preset_classic, R.string.theme_preset_classic_description, R.drawable.preset0, listOf(R.string.theme_feature_wavy_timeline, R.string.theme_feature_large_artwork)),
        AppearancePresetCard(1, R.string.preset_modern, R.string.theme_preset_modern_description, R.drawable.preset1, listOf(R.string.theme_feature_thin_timeline, R.string.theme_feature_sliding_artwork)),
        AppearancePresetCard(2, R.string.preset_minimal, R.string.theme_preset_minimal_description, R.drawable.preset2, listOf(R.string.theme_feature_minimal_controls, R.string.theme_feature_clean_artwork)),
        AppearancePresetCard(3, R.string.preset_dark_edge, R.string.theme_preset_dark_edge_description, R.drawable.preset3, listOf(R.string.theme_feature_pure_black, R.string.theme_feature_compact_layout)),
        AppearancePresetCard(4, R.string.preset_gradient, R.string.theme_preset_gradient_description, R.drawable.preset4, listOf(R.string.theme_feature_animated_gradient, R.string.theme_feature_diagonal_artwork)),
        AppearancePresetCard(5, R.string.preset_vibrant, R.string.theme_preset_vibrant_description, R.drawable.preset5, listOf(R.string.theme_feature_cover_colors, R.string.theme_feature_ocean_timeline)),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.98f).fillMaxHeight(0.94f),
            color = colorPalette().background0,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 22.dp, top = 18.dp, end = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theme_store_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorPalette().text,
                        )
                        Text(
                            text = stringResource(R.string.theme_store_subtitle),
                            fontSize = 13.sp,
                            color = colorPalette().textSecondary,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close), tint = colorPalette().text)
                    }
                }

                val activeTitle = when {
                    selectedSurface != PlayerSurfaceStyle.Standard -> stringResource(selectedSurface.textId)
                    selectedPresetIndex in presetCards.indices -> stringResource(presetCards[selectedPresetIndex].title)
                    else -> stringResource(R.string.player_surface_standard)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colorPalette().background1)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colorPalette().accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(stringResource(R.string.theme_store_current), fontSize = 11.sp, color = colorPalette().textSecondary)
                        Text(activeTitle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colorPalette().text)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeStoreCategory.values().forEach { item ->
                        val label = when (item) {
                            ThemeStoreCategory.All -> R.string.theme_store_all
                            ThemeStoreCategory.Surfaces -> R.string.theme_store_surfaces
                            ThemeStoreCategory.Presets -> R.string.theme_store_presets
                        }
                        val selected = category == item
                        Box(
                            modifier = Modifier.clip(CircleShape)
                                .background(if (selected) colorPalette().accent else colorPalette().background1)
                                .clickable { category = item }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = stringResource(label),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) colorPalette().background0 else colorPalette().text,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (category != ThemeStoreCategory.Presets) {
                        ThemeStoreSectionTitle(stringResource(R.string.theme_store_player_surfaces))
                        surfaceCards.forEach { card ->
                            SurfaceThemeStoreCard(
                                card = card,
                                selected = selectedSurface == card.style,
                                onApply = { onApplySurface(card.style) },
                            )
                        }
                    }
                    if (category != ThemeStoreCategory.Surfaces) {
                        ThemeStoreSectionTitle(stringResource(R.string.theme_store_appearance_presets))
                        presetCards.forEach { card ->
                            AppearancePresetStoreCard(
                                card = card,
                                selected = selectedSurface == PlayerSurfaceStyle.Standard && selectedPresetIndex == card.index,
                                onPreview = { onPreviewPreset(card.index) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemeStoreSectionTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = colorPalette().text,
    )
}

@Composable
private fun SurfaceThemeStoreCard(
    card: SurfaceThemeCard,
    selected: Boolean,
    onApply: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(colorPalette().background1)
            .border(1.dp, if (selected) colorPalette().accent.copy(alpha = 0.8f) else colorPalette().text.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(12.dp),
    ) {
        SurfaceThemePreview(card.style)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(card.style.textId),
                modifier = Modifier.weight(1f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = colorPalette().text,
            )
            if (selected) ThemeStoreSelectedBadge()
        }
        Text(
            text = stringResource(card.description),
            modifier = Modifier.padding(top = 4.dp),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = colorPalette().textSecondary,
        )
        card.features.forEach { feature -> ThemeStoreFeature(feature) }
        Button(
            onClick = onApply,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            enabled = !selected,
        ) {
            Text(stringResource(if (selected) R.string.theme_store_selected else R.string.theme_store_use_surface))
        }
    }
}

@Composable
private fun AppearancePresetStoreCard(
    card: AppearancePresetCard,
    selected: Boolean,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(colorPalette().background1)
            .border(1.dp, if (selected) colorPalette().accent.copy(alpha = 0.8f) else colorPalette().text.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Image(
            painter = painterResource(card.image),
            contentDescription = stringResource(card.title),
            modifier = Modifier.width(106.dp).height(154.dp).clip(RoundedCornerShape(15.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(card.title),
                    modifier = Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorPalette().text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected) ThemeStoreSelectedBadge()
            }
            Text(
                text = stringResource(card.description),
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colorPalette().textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            card.features.forEach { feature -> ThemeStoreFeature(feature) }
            OutlinedButton(
                onClick = onPreview,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            ) {
                Text(stringResource(R.string.theme_store_preview_choose), maxLines = 1)
            }
        }
    }
}

@Composable
private fun ThemeStoreFeature(label: Int) {
    Row(
        modifier = Modifier.padding(top = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = colorPalette().accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(stringResource(label), fontSize = 11.sp, color = colorPalette().textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ThemeStoreSelectedBadge() {
    Box(
        modifier = Modifier.clip(CircleShape).background(colorPalette().accent.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(stringResource(R.string.theme_store_selected), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colorPalette().accent)
    }
}

@Composable
private fun SurfaceThemePreview(style: PlayerSurfaceStyle) {
    // These drawn previews keep every surface discoverable until screenshot artwork is added.
    val colors = when (style) {
        PlayerSurfaceStyle.Deck -> listOf(Color(0xFF5B3FD6), Color(0xFF0B0B0E))
        PlayerSurfaceStyle.Standard -> listOf(Color(0xFF37404B), Color(0xFF15191E))
        PlayerSurfaceStyle.FuckSpotify -> listOf(Color(0xFF6E2945), Color(0xFF20121A))
        PlayerSurfaceStyle.Ring -> listOf(Color(0xFF46415B), Color(0xFF17151E))
        PlayerSurfaceStyle.Liquid -> listOf(Color(0xFF226F75), Color(0xFF101B24))
        PlayerSurfaceStyle.Cassette -> listOf(Color(0xFF83552B), Color(0xFF251B15))
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(colors)).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(62.dp).clip(RoundedCornerShape(if (style == PlayerSurfaceStyle.Cassette) 10.dp else 17.dp))
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.4f), Color.Black.copy(alpha = 0.28f)))),
                contentAlignment = Alignment.Center,
            ) {
                if (style == PlayerSurfaceStyle.Cassette) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(2) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFF1A1715)).border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape))
                        }
                    }
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(25.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Cubic Music", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(stringResource(style.textId), fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { 0.38f },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                )
            }
        }
        Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier.size(if (index == 1) 19.dp else 13.dp).clip(CircleShape)
                        .background(if (index == 1) Color.White else Color.White.copy(alpha = 0.46f)),
                )
            }
        }
    }
}
