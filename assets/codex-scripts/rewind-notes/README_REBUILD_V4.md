# Cubic Music Rewind — V4 UI patch

This package is the updated Rewind implementation.

## Main changes
- 15-page deck (adds a dedicated #1 Artist spotlight page).
- New non-looping 6.8s opening reveal: bold colour blocks -> REWIND/year -> real listening stats -> ready state.
- Rewritten intro with shorter copy and a simpler three-cover campaign composition.
- Top 5 Artists remains a ranking page; #1 Artist now gets its own page.
- #1 Artist spotlight fetches Wikipedia portrait/bio when available and falls back to the local artist image.
- Discovery/Unique Songs layout now reserves separate artwork and number zones, preventing number/orbit overlap.
- Finale rebuilt with stronger purple/pink/orange/lime composition, 4 stats, listener level, top artist/song, share and replay.
- Removed over-written/AI-sounding copy across the deck in favor of direct labels.
- `matchParentSize()` removed for compatibility with the project's Compose version; fallback artwork uses `fillMaxSize()`.
- No hardcoded Rewind year.
- No infinite/repeating decorative animations or waveform code.

## Integration
Replace your existing `app.it.fast4x.rimusic.ui.screens.rewind` package with the `rewind` folder in this archive.

`RewindDataFetcher.kt` is unchanged from V3.
