/**
 * iTune Live Music Shelves (Best New Songs, New This Week, Trending Artists, Trending Videos)
 * Fetches real live public chart data (CORS-enabled itunes.apple.com RSS + lookup previews),
 * supports interactive category/region pills, horizontal arrows, and dynamic ScrollCard hooks.
 */
(() => {
  'use strict';

  const songsTrackEl = document.getElementById('live-songs-grid');
  const albumsTrackEl = document.getElementById('live-albums-grid');
  const artistsTrackEl = document.getElementById('live-artists-grid');
  const videosTrackEl = document.getElementById('live-videos-grid');
  const filterButtons = Array.from(document.querySelectorAll('[data-chart-filter]'));

  if (!songsTrackEl && !albumsTrackEl && !artistsTrackEl && !videosTrackEl) return;

  const SUPPORTED_COUNTRIES = new Set(['us', 'gb', 'in', 'ca', 'au', 'de', 'fr', 'jp', 'kr', 'br', 'mx']);
  const feedCache = new Map();
  let previewAudio = null;
  let activePreviewId = null;
  let loadSeq = 0;

  function detectCountry() {
    try {
      const lang = (navigator.language || 'en-US').split(/[-_]/);
      const region = (lang[1] || '').toLowerCase();
      if (SUPPORTED_COUNTRIES.has(region)) return region;
    } catch (_) {}
    return 'us';
  }

  function scaleArtwork(url, w, h) {
    if (!url || typeof url !== 'string') return '';
    const height = h || w;
    return url.replace(/\/\d+x\d+bb(\.(?:jpg|png|webp))$/i, `/${w}x${height}bb.jpg`);
  }

  function parseRssEntries(data, imgW, imgH) {
    const entries = data && data.feed && Array.isArray(data.feed.entry) ? data.feed.entry : [];
    return entries
      .map((entry) => {
        const id = entry?.id?.attributes?.['im:id'] || '';
        const rawTitle = entry?.['im:name']?.label || entry?.title?.label || '';
        const rawArtist = entry?.['im:artist']?.label || '';
        const images = Array.isArray(entry?.['im:image']) ? entry['im:image'] : [];
        const bestImg = images.length ? images[images.length - 1]?.label : '';
        const rating = (entry?.['im:contentAdvisoryRating']?.label || '').toLowerCase();
        const isExplicit = rating === 'explicit';
        const genre = entry?.category?.attributes?.label || '';
        return {
          id,
          title: rawTitle,
          artist: rawArtist,
          genre,
          artwork: scaleArtwork(bestImg, imgW, imgH),
          explicit: isExplicit,
          ytUrl: `https://music.youtube.com/search?q=${encodeURIComponent(`${rawTitle} ${rawArtist}`.trim())}`,
          ytArtistUrl: `https://music.youtube.com/search?q=${encodeURIComponent(rawArtist.trim())}`,
        };
      })
      .filter((item) => item.title);
  }

  async function fetchFeed(type, country, limit, genreId) {
    const genreSegment = genreId ? `/genre=${genreId}` : '';
    const cacheKey = `${type}:${country}:${limit}:${genreId || ''}`;
    if (feedCache.has(cacheKey)) {
      return feedCache.get(cacheKey);
    }
    const url = `https://itunes.apple.com/${country}/rss/${type}/limit=${limit}${genreSegment}/explicit=true/json`;
    const res = await fetch(url);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    feedCache.set(cacheKey, data);
    return data;
  }

  async function fetchChartItems(type, limit, imgW, imgH, opts = {}) {
    const country = opts.country || detectCountry();
    const genreId = opts.genreId || '';
    try {
      const data = await fetchFeed(type, country, limit, genreId);
      const parsed = parseRssEntries(data, imgW, imgH);
      if (parsed.length > 0) return parsed;
    } catch (_) {}

    if (country !== 'us') {
      const fallback = await fetchFeed(type, 'us', limit, genreId);
      return parseRssEntries(fallback, imgW, imgH);
    }
    return [];
  }

  function clearPlayingState() {
    document
      .querySelectorAll('.yt-song-item.is-playing, .yt-album-card.is-playing, .yt-video-card.is-playing')
      .forEach((el) => el.classList.remove('is-playing'));
  }

  function stopHeroAudioIfAny() {
    const heroAudio = document.getElementById('local-audio');
    if (heroAudio && !heroAudio.paused) {
      try {
        heroAudio.pause();
      } catch (_) {}
    }
  }

  async function togglePreview(item, cardEl) {
    if (activePreviewId === item.id && previewAudio && !previewAudio.paused) {
      previewAudio.pause();
      clearPlayingState();
      activePreviewId = null;
      return;
    }

    if (!item.id) {
      window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
      return;
    }

    try {
      const lookupRes = await fetch(`https://itunes.apple.com/lookup?id=${encodeURIComponent(item.id)}`);
      const lookupData = await lookupRes.json();
      const firstMatch = Array.isArray(lookupData?.results)
        ? lookupData.results.find((r) => Boolean(r.previewUrl))
        : null;

      if (!firstMatch || !firstMatch.previewUrl) {
        window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
        return;
      }

      stopHeroAudioIfAny();
      if (!previewAudio) {
        previewAudio = new Audio();
        previewAudio.addEventListener('ended', () => {
          clearPlayingState();
          activePreviewId = null;
        });
      }

      clearPlayingState();
      activePreviewId = item.id;
      previewAudio.src = firstMatch.previewUrl;
      await previewAudio.play();
      cardEl.classList.add('is-playing');
    } catch (_) {
      window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
    }
  }

  function createExplicitBadge() {
    const badge = document.createElement('span');
    badge.className = 'yt-explicit-badge';
    badge.title = 'Explicit';
    badge.textContent = 'E';
    return badge;
  }

  function refreshScrollMotion() {
    if (typeof window.__refreshScrollCards === 'function') {
      window.__refreshScrollCards();
    }
  }

  function renderSongs(items) {
    if (!songsTrackEl) return;
    songsTrackEl.innerHTML = '';

    items.forEach((item, index) => {
      const card = document.createElement('div');
      card.className = 'yt-song-item';
      card.setAttribute('data-scroll-card', '');
      card.setAttribute('data-card-index', String(index));
      card.setAttribute('role', 'button');
      card.setAttribute('tabindex', '0');
      card.setAttribute('aria-label', `${item.title} by ${item.artist}`);

      const thumbWrap = document.createElement('div');
      thumbWrap.className = 'yt-song-thumb';
      const img = document.createElement('img');
      img.src = item.artwork;
      img.alt = `${item.title} cover`;
      img.decoding = 'async';
      thumbWrap.appendChild(img);

      const meta = document.createElement('div');
      meta.className = 'yt-song-meta';

      const titleRow = document.createElement('div');
      titleRow.className = 'yt-title-row';
      const title = document.createElement('span');
      title.className = 'yt-item-title';
      title.textContent = item.title;
      titleRow.appendChild(title);
      if (item.explicit) titleRow.appendChild(createExplicitBadge());

      const artist = document.createElement('div');
      artist.className = 'yt-item-artist';
      artist.textContent = item.artist;

      meta.append(titleRow, artist);

      const ext = document.createElement('a');
      ext.className = 'yt-ext-link';
      ext.href = item.ytUrl;
      ext.target = '_blank';
      ext.rel = 'noopener noreferrer';
      ext.title = 'Search on YouTube Music';
      ext.setAttribute('aria-label', `Open ${item.title} on YouTube Music`);
      ext.innerHTML =
        '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="7" y1="17" x2="17" y2="7"/><polyline points="7 7 17 7 17 17"/></svg>';
      ext.addEventListener('click', (e) => e.stopPropagation());

      card.append(thumbWrap, meta, ext);
      card.addEventListener('click', () => togglePreview(item, card));
      card.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          togglePreview(item, card);
        }
      });

      songsTrackEl.appendChild(card);
    });
  }

  function renderAlbums(items) {
    if (!albumsTrackEl) return;
    albumsTrackEl.innerHTML = '';

    items.forEach((item, index) => {
      const card = document.createElement('a');
      card.className = 'yt-album-card';
      card.setAttribute('data-scroll-card', '');
      card.setAttribute('data-card-index', String(index));
      card.href = item.ytUrl;
      card.target = '_blank';
      card.rel = 'noopener noreferrer';
      card.setAttribute('aria-label', `${item.title} by ${item.artist}`);

      const artWrap = document.createElement('div');
      artWrap.className = 'yt-album-art';
      const img = document.createElement('img');
      img.src = item.artwork;
      img.alt = `${item.title} cover`;
      img.decoding = 'async';
      artWrap.appendChild(img);

      const titleRow = document.createElement('div');
      titleRow.className = 'yt-title-row';
      const title = document.createElement('span');
      title.className = 'yt-item-title';
      title.textContent = item.title;
      titleRow.appendChild(title);
      if (item.explicit) titleRow.appendChild(createExplicitBadge());

      const artist = document.createElement('div');
      artist.className = 'yt-item-artist';
      artist.textContent = item.artist;

      card.append(artWrap, titleRow, artist);
      albumsTrackEl.appendChild(card);
    });
  }

  function renderArtists(songs, albums) {
    if (!artistsTrackEl) return;
    const seen = new Set();
    const artists = [];
    const combined = [...songs, ...albums];

    for (const item of combined) {
      const primaryName = (item.artist || '').split(/,|&|feat\.|ft\.| x /i)[0].trim();
      const key = primaryName.toLowerCase();
      if (!key || seen.has(key) || /various artists/i.test(primaryName)) continue;
      seen.add(key);
      artists.push({
        name: primaryName,
        sub: item.genre || 'Trending Artist',
        artwork: scaleArtwork(item.artwork, 360, 360),
        url: `https://music.youtube.com/search?q=${encodeURIComponent(primaryName)}`,
      });
      if (artists.length >= 16) break;
    }

    artistsTrackEl.innerHTML = '';
    artists.forEach((artist, index) => {
      const card = document.createElement('a');
      card.className = 'yt-artist-card';
      card.setAttribute('data-scroll-card', '');
      card.setAttribute('data-card-index', String(index));
      card.href = artist.url;
      card.target = '_blank';
      card.rel = 'noopener noreferrer';
      card.setAttribute('aria-label', `${artist.name} on YouTube Music`);

      const avatar = document.createElement('div');
      avatar.className = 'yt-artist-avatar';
      const img = document.createElement('img');
      img.src = artist.artwork;
      img.alt = artist.name;
      img.decoding = 'async';
      avatar.appendChild(img);

      const nameEl = document.createElement('div');
      nameEl.className = 'yt-artist-name';
      nameEl.textContent = artist.name;

      const subEl = document.createElement('div');
      subEl.className = 'yt-artist-sub';
      subEl.textContent = artist.sub;

      card.append(avatar, nameEl, subEl);
      artistsTrackEl.appendChild(card);
    });
  }

  function renderVideos(items) {
    if (!videosTrackEl) return;
    videosTrackEl.innerHTML = '';

    items.forEach((item, index) => {
      const card = document.createElement('a');
      card.className = 'yt-video-card';
      card.setAttribute('data-scroll-card', '');
      card.setAttribute('data-card-index', String(index));
      card.href = item.ytUrl;
      card.target = '_blank';
      card.rel = 'noopener noreferrer';
      card.setAttribute('aria-label', `${item.title} music video by ${item.artist}`);

      const thumb = document.createElement('div');
      thumb.className = 'yt-video-thumb';
      const img = document.createElement('img');
      img.src = item.artwork;
      img.alt = `${item.title} music video`;
      img.decoding = 'async';

      const playIcon = document.createElement('span');
      playIcon.className = 'yt-video-play';
      playIcon.setAttribute('aria-hidden', 'true');
      playIcon.innerHTML =
        '<svg viewBox="0 0 24 24" fill="currentColor"><polygon points="7 4 20 12 7 20 7 4"/></svg>';

      thumb.append(img, playIcon);

      const titleRow = document.createElement('div');
      titleRow.className = 'yt-title-row';
      const title = document.createElement('span');
      title.className = 'yt-item-title';
      title.textContent = item.title;
      titleRow.appendChild(title);
      if (item.explicit) titleRow.appendChild(createExplicitBadge());

      const artist = document.createElement('div');
      artist.className = 'yt-item-artist';
      artist.textContent = item.artist;

      card.append(thumb, titleRow, artist);
      videosTrackEl.appendChild(card);
    });
  }

  function wireShelfArrows() {
    document.querySelectorAll('[data-shelf-nav]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const targetId = btn.getAttribute('data-target');
        const dir = btn.getAttribute('data-dir') === 'prev' ? -1 : 1;
        const scroller = targetId ? document.getElementById(targetId) : null;
        if (!scroller) return;
        const step = Math.max(260, Math.round(scroller.clientWidth * 0.72));
        scroller.scrollBy({ left: dir * step, behavior: 'smooth' });
      });
    });
  }

  async function loadAllShelves(opts = {}) {
    const seq = ++loadSeq;
    try {
      const [songs, albums, videos] = await Promise.all([
        fetchChartItems('topsongs', 24, 180, 180, opts),
        fetchChartItems('topalbums', 18, 440, 440, opts),
        fetchChartItems('topmusicvideos', 16, 480, 360, opts),
      ]);
      if (seq !== loadSeq) return;

      if (songs.length) renderSongs(songs);
      if (albums.length) renderAlbums(albums);
      if (songs.length || albums.length) renderArtists(songs, albums);
      if (videos.length) renderVideos(videos);

      refreshScrollMotion();
    } catch (_) {
      if (songsTrackEl && !songsTrackEl.children.length) {
        songsTrackEl.innerHTML = '<p class="yt-shelf-empty">Unable to reach public chart feeds right now.</p>';
      }
      if (albumsTrackEl && !albumsTrackEl.children.length) {
        albumsTrackEl.innerHTML = '<p class="yt-shelf-empty">Unable to reach public release feeds right now.</p>';
      }
    }
  }

  function wireFilterPills() {
    filterButtons.forEach((btn) => {
      btn.addEventListener('click', () => {
        filterButtons.forEach((b) => {
          b.classList.remove('is-active');
          b.setAttribute('aria-pressed', 'false');
        });
        btn.classList.add('is-active');
        btn.setAttribute('aria-pressed', 'true');

        const mode = btn.getAttribute('data-chart-filter') || 'all';
        if (mode === 'in') {
          loadAllShelves({ country: 'in' });
        } else if (mode === 'us') {
          loadAllShelves({ country: 'us' });
        } else if (mode === 'pop') {
          loadAllShelves({ genreId: '14' });
        } else if (mode === 'hiphop') {
          loadAllShelves({ genreId: '18' });
        } else if (mode === 'electronic') {
          loadAllShelves({ genreId: '7' });
        } else {
          loadAllShelves({});
        }
      });
    });
  }

  function init() {
    wireShelfArrows();
    wireFilterPills();
    loadAllShelves({});
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
