# Cubic Music Rewind — dramatic rebuild

This folder is a drop-in replacement for `app.it.fast4x.rimusic.ui.screens.rewind`.

## Deck
The pager now has 14 story pages:
1. Intro — personal top-cover collage with a long staged reveal.
2. Listener Class — local Cubic listening-intensity badge. No fake global percentile.
3. Listening Time — animated minute counter + plays/days/hours.
4. #1 Song — cycles through real top-10 contenders, pauses, then reveals the winner.
5. Top Artists — five artists; ranks 5→2 tease first, then #1 lands. High-res Wikipedia fallback is attempted for the hero portrait.
6. Top Five Songs — staggered editorial chart.
7. Deep Cuts — ranks 6–10 from the existing top-10 data.
8. Peak Time — one-time clock-hand sweep to the real peak hour + weekly bars.
9. Listening Days — count-up + real fraction of the selected year.
10. Discovery — one-time music-universe reveal; no perpetual orbit animation.
11. Album of the Year — sleeve reveal, record slides out, then the album name types in.
12. Top Albums — five-cover fan/cascade followed by the clean ranking.
13. Month by Month — sequential twelve-bar year pulse.
14. Finale — shareable recap poster + listener class + Top Artist/Top Song + screenshot/share button.

## Opening sequence
`RewindLoadingScreen` is now a 6.3-second minimum non-looping reveal. It uses technical monochrome line/circle construction, then breaks into the Rewind palette. It never spins a loading disc.

The screen waits for both:
- the real database fetch, and
- the minimum opening reveal time.

If the database takes longer, it says `ONE MORE PASS…` rather than falsely claiming it is ready.

## Years
Nothing in the Rewind package hardcodes 2025/2026/etc.

`RewindScreen` now accepts:
```kotlin
rewindYear: Int = LocalDate.now().year
```
so existing calls keep working, while a future year picker can request any year explicitly.

## Artist artwork / Wikipedia
Existing artist thumbnails are still the first source. For the #1 artist hero, the Rewind can also query Wikipedia's MediaWiki API in the background and replace the hero with a larger image when a plausible result is available. The resolver also fetches the short Wikipedia description used under the #1 artist.

No extra networking dependency was added. It uses `HttpURLConnection`, `org.json`, caching, timeouts, and a Cubic Music user-agent.

InnerTube metadata was intentionally NOT invented inside this isolated package. If the full project already exposes an InnerTube artist metadata client, wire it into `RewindArtistArtwork` before the Wikipedia fallback.

## Listener Class calibration
The Cubic Index is a local intensity score, not a global percentile. The reference point is deliberately calibrated around:
- 45,000 minutes
- 14,000 plays
- 201 listening days
- 5,612 unique songs

That reference lands around index 70 (`HEAVY ROTATION`) and still leaves multiple harder tiers above it:
`RELENTLESS` → `SOUND MACHINE` → `TIME BENDER` → `BEYOND REPEAT`.

## Share button
The finale's `SHARE YOUR REWIND` button:
1. temporarily hides the story progress/actions,
2. captures the rendered Rewind view,
3. writes a PNG through MediaStore,
4. opens Android's normal share sheet.

The permanent small Cubic Music signature uses the existing drawable:
`R.drawable.ic_launcher`
(from `composeApp/src/androidMain/res/drawable/ic_launcher.png`).

## Layout safety rules in this rebuild
- No slide-level `.offset()` positioning.
- No looping waveform.
- No infinite decorative animation.
- Overlap only exists inside bounded hero frames where it is intentional (cover fan / sleeve + record).
- Headline zones stay on solid high-contrast backgrounds.
- Every page reserves a bottom brand zone so the Cubic Music logo cannot cover content.
- Animations are entrance/reveal choreography and then settle.

## Data layer
`RewindDataFetcher.kt` is preserved. Its existing top-song query already returns 10 songs, which powers both Top Five and Deep Cuts.
