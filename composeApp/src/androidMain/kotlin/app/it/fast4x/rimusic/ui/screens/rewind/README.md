# Cubic Music Rewind

This is the active, redesigned 22-card Rewind implementation (23 cards during December). The original source backup is kept
separately in `ui/screens/rewindold` and excluded from Android compilation because it declares the
same Kotlin packages and classes.

- The story includes grounded hype interludes before the #1 song, top artist and finale, plus a
  scroll-safe #1-song story with listening facts, plausibly matched Wikipedia song/artist context
  and a real YouTube listener comment when available. The separate soundtrack card keeps the
  other highly-played songs.
- A Listener Alignment card combines the local listening index with measured listening days,
  catalog variety and peak hour. It shows genre signals only when a top track has a plausible
  matching Wikipedia entry, and includes the supplied lips sticker with tilted, layered canvas art.
- The share poster now includes a ranked top-five song list between the top-artist highlight and
  the listening-identity block.
- A dedicated animated Canvas interlude sits between songs 1–5 and 6–10. Its warm layered-petal
  geometry and repeated-year typography are native Compose art inspired by the supplied references.
- December adds a seasonal Canvas greeting with a softly lit garland, falling snow and a rotating
  star-built tree. It is inserted only from December 1 through 31; it is not a permanent overlay.
- Motion varies by chapter: cover orbit, portal, assembled Cubic geometry, kinetic type, bloom,
  shatter, cover cascade, time-of-day sky and eclipse finale. It is decorative, not a live audio
  spectrum; only the visible card animates and share capture freezes it.
- The #1-song story uses local play count, listening minutes and track length. Optional genre and
  article context are shown only when a plausible Wikipedia result matches the title and artist;
  otherwise it keeps to the verified listening history and does not guess the genre.
- Story audio follows the card chapters: opening picks, the #1 song and its story, top artist,
  songs 2–5, songs 6–10, the leading album, the top-album mix, and the finale. Hype cards keep the
  current chapter playing instead of restarting it, except the favorite tease which deliberately
  hands off to the #1 song at its reveal.
- The pre-#1 tease features the most listened-to currently liked song from that year's listening history,
  excluding #1 so its title and artwork remain a reveal. If none exists it uses another ranked
  song without calling it a favorite. The teaser soundtrack likewise excludes #1.
- Audio pacing now follows the story rather than one fixed timer: the top-five countdown changes
  near 16 seconds, reflective listening cards breathe longer, and the artist and finale chapters
  can hold a track for about 30 seconds.
  Ranked songs keep their listening-time order. Some chapters seek into a safe middle section
  when the actual stream duration allows it; this is an editorial cue, not detected chorus data.
- Rewind uses playback events recorded from local January 1 through the next January 1, with the
  current year ending at the latest available moment. Songs rank by total recorded listening
  milliseconds, then recorded play count, then song ID. Days and peak periods use the same local
  calendar; the current year's day percentage counts elapsed days only. Playback events are
  timestamped when their playback statistics finish, so a play crossing New Year belongs to the
  year in which it finishes. Listening below the user's history threshold is not in the event log.
- Each chapter has recovery candidates from the user's Rewind listening data. A failed stream
  candidate is skipped while the current preview continues; a lone playable song is not looped.
- A second player deck resolves and buffers the next song while the current preview continues,
  then uses an equal-power crossfade. The Rewind session owns audio focus so its two decks can
  overlap without muting one another. If a short track reaches its end before preparation finishes,
  it is kept audible until the incoming deck is ready. The regular Cubic player and queue remain
  separate and are resumed only if they have not been changed by the user.
- Motion is decorative and local to Rewind (not a claimed live audio spectrum). Only the visible
  card animates; motion freezes for the share capture.

hehe ,, thank me later ..
