# Rewind — premium story redesign

This folder is a drop-in rewrite of the Rewind package.

## What changed
- Full-screen story UI instead of repeated rounded stat cards.
- 12 visually distinct slides with a shared campaign palette.
- Page-aware reveals: animations trigger when the pager page becomes active.
- Animated waveform, orbit, vinyl and staged list reveals.
- Immersive Rewind mode: the mini player is intentionally not rendered over the story.
- Rebuilt loading screen with the same campaign language.
- Removed the old `components/` helpers because the new story system replaces them.
- Removed the old accidental `fff` file.
- Finale button now says **PLAY AGAIN** because the old callback restarted the deck rather than actually sharing.

## Files to replace
Replace your existing `app.it.fast4x.rimusic.ui.screens.rewind` package with this folder, preserving the same source root.

## Kept intact
- `RewindDataFetcher.kt` and its data model/query behavior.
- Existing model clean-up helpers such as `cleanTitle()`, `cleanName()`, `cleanArtistsText()` and `cleanAuthorsText()` are still used just as the old slides used them.
- Existing `R.drawable.rewind_playback_cover` is used by the intro.
- Existing `ImageCacheFactory.AsyncImage` remains the artwork loader.

## Design sequence
1. Intro — purple/orange campaign poster + spinning record.
2. Listening time — giant metric inside a black disc.
3. Top song — tilted cover + animated waveform.
4. Top artists — circular hero portrait + editorial ranking.
5. Top songs — lime chart/list poster.
6. Peak time — graphic clock + weekly activity bars.
7. Listening days — giant day count + year progress language.
8. Discovery — orbiting music-universe collage.
9. Top album — sleeve + animated vinyl.
10. Top albums — physical stacked-cover collage + ranking.
11. Month-by-month — animated 12-column listening timeline.
12. Finale — compact collectible recap poster + replay action.
