# Cubic Music Rewind — V4.2 visual correction

This package is a direct continuation of V4.1 and focuses on the visual issues found in the real APK.

## Changed in V4.2
- Loader: removed the giant `READY, username` ending. The understated build/count status stays small. The REWIND/year lockup is now layered, compressed and poster-like, with no spinner or looping animation.
- Intro: removed the circular listening fingerprint completely. The personal opener now uses the listener name, year, angular campaign shapes and a one-shot bar signature seeded from local totals without spoiling songs/artists/albums.
- Top Song: removed the circular artwork backing. The winning square cover is presented as a physical wall frame with matting, shadow, plaque and subtle perspective.
- Top Artists: removed circular portraits from the Top 5 chart. #1 is a larger rectangular feature; #2–#5 are rectangular thumbnails.
- #1 Artist spotlight: full-width rectangular portrait with soft horizontal/vertical fades into the black page. Wikipedia high-resolution art/bio fallback remains.
- Album of the Year: sleeve enters from the left, vinyl rolls in from the right, then the album title is revealed by a pink swipe. No vinyl simply appearing in the middle.
- Top Albums: visual stack is drawn #5 -> #1 so #1 is physically on top and larger. The ranking also gives #1 a large feature row and drop-cap first letter; #2–#5 are supporting rows.
- Compose compatibility: no `matchParentSize()` and no custom font resource dependency.

## Kept
- Dynamic rewind year.
- Wikipedia artist metadata/image resolver.
- 15-page pager structure.
- Finale screenshot/share functionality.
- Existing RewindDataFetcher/data model.
