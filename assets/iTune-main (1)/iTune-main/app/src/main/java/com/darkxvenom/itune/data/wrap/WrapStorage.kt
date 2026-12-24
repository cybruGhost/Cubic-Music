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

package com.darkxvenom.itune.data.wrap

import android.content.Context
import android.util.Log
import com.darkxvenom.itune.data.account.MultiAccountManager
import com.darkxvenom.itune.data.timetravel.AlbumMetadataSanitizer
import com.darkxvenom.itune.data.timetravel.ListeningPersonality
import com.darkxvenom.itune.data.timetravel.TopAlbumStat
import com.darkxvenom.itune.data.timetravel.TopPlaylistStat
import com.darkxvenom.itune.data.timetravel.TopSongStat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Persists generated yearly iTune Wrap snapshots directly inside phone storage
 * (`files/wraps/wrap_<year>.json`) so Wrap loads instantly offline and retains
 * every monthly, daily, artist, album, and aura milestone locally.
 */
object WrapStorage {

    private const val TAG = "WrapStorage"
    private const val PREFS_NAME = "itune_wrap_prefs"
    private const val KEY_AUTO_SHOWN_YEARS = "auto_shown_years"
    private const val KEY_ORB_REVEALED_YEARS = "orb_revealed_years"
    private const val KEY_SELECTED_THEME = "selected_theme"
    private const val DIR_NAME = "wraps"
    private const val DEFAULT_ACCOUNT_ID = "acc_primary"

    private fun currentAccountId(context: Context): String {
        val app = context.applicationContext
        MultiAccountManager.init(app)
        val raw = MultiAccountManager.getActiveAccount()?.id
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_ACCOUNT_ID
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    }

    private fun accountWrapDir(context: Context, accountId: String): File {
        val safeId = accountId.ifBlank { DEFAULT_ACCOUNT_ID }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val root = File(context.applicationContext.filesDir, DIR_NAME)
        val dir = File(root, safeId)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun migrateLegacyWrapIfNeeded(context: Context, accountId: String, year: Int, targetFile: File) {
        if (targetFile.exists()) return
        val isPrimary = accountId == DEFAULT_ACCOUNT_ID ||
            MultiAccountManager.getActiveAccount()?.isDefault == true
        if (!isPrimary) return
        val legacyFile = File(File(context.applicationContext.filesDir, DIR_NAME), "wrap_$year.json")
        if (legacyFile.exists() && legacyFile.length() > 0L) {
            runCatching {
                legacyFile.copyTo(targetFile, overwrite = false)
                legacyFile.delete()
            }
        }
    }

    private fun wrapFile(context: Context, year: Int, accountId: String = currentAccountId(context)): File {
        val dir = accountWrapDir(context, accountId)
        val file = File(dir, "wrap_$year.json")
        migrateLegacyWrapIfNeeded(context, accountId, year, file)
        return file
    }

    fun saveWrap(context: Context, wrap: YearWrapData) {
        try {
            val file = wrapFile(context, wrap.year)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            val json = encodeWrap(wrap).toString()
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save ${wrap.year} Wrap to phone storage", e)
        }
    }

    fun loadWrap(context: Context, year: Int): YearWrapData? {
        return try {
            val file = wrapFile(context, year)
            if (!file.exists() || file.length() == 0L) return null
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            decodeWrap(obj)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load $year Wrap from phone storage", e)
            null
        }
    }

    fun listStoredYears(context: Context): List<Int> {
        val accountId = currentAccountId(context)
        val dir = accountWrapDir(context, accountId)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.mapNotNull { file ->
                Regex("^wrap_(\\d{4})\\.json$").matchEntire(file.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            ?.sortedDescending()
            .orEmpty()
    }

    fun deleteAccountWraps(context: Context, accountId: String) {
        runCatching {
            val safeId = accountId.ifBlank { return }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val dir = File(File(context.applicationContext.filesDir, DIR_NAME), safeId)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    fun exportAccountWrapsJson(context: Context, accountId: String): JSONObject {
        val out = JSONObject()
        val dir = accountWrapDir(context, accountId)
        dir.listFiles()?.forEach { file ->
            val year = Regex("^wrap_(\\d{4})\\.json$").matchEntire(file.name)?.groupValues?.getOrNull(1)
            if (year != null && file.length() > 0L) {
                runCatching {
                    out.put(year, JSONObject(file.readText(Charsets.UTF_8)))
                }
            }
        }
        return out
    }

    fun importAccountWrapsJson(context: Context, accountId: String, wrapsJson: JSONObject?) {
        deleteAccountWraps(context, accountId)
        if (wrapsJson == null || wrapsJson.length() == 0) return
        val dir = accountWrapDir(context, accountId)
        val keys = wrapsJson.keys()
        while (keys.hasNext()) {
            val yearKey = keys.next()
            val obj = wrapsJson.optJSONObject(yearKey) ?: continue
            val year = yearKey.toIntOrNull() ?: continue
            runCatching {
                File(dir, "wrap_$year.json").writeText(obj.toString(), Charsets.UTF_8)
            }
        }
    }

    fun hasAutoShownYear(context: Context, year: Int): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_AUTO_SHOWN_YEARS, emptySet()).orEmpty()
        return set.contains(year.toString())
    }

    fun markAutoShownYear(context: Context, year: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cur = prefs.getStringSet(KEY_AUTO_SHOWN_YEARS, emptySet()).orEmpty().toMutableSet()
        cur.add(year.toString())
        prefs.edit().putStringSet(KEY_AUTO_SHOWN_YEARS, cur).apply()
    }

    fun hasOrbRevealedYear(context: Context, year: Int): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_ORB_REVEALED_YEARS, emptySet()).orEmpty()
        return set.contains(year.toString())
    }

    fun markOrbRevealedYear(context: Context, year: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cur = prefs.getStringSet(KEY_ORB_REVEALED_YEARS, emptySet()).orEmpty().toMutableSet()
        cur.add(year.toString())
        prefs.edit().putStringSet(KEY_ORB_REVEALED_YEARS, cur).apply()
    }

    fun listRevealedYears(context: Context): Set<Int> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_ORB_REVEALED_YEARS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    fun loadArchivedWraps(context: Context): List<YearWrapData> {
        val revealed = listRevealedYears(context)
        if (revealed.isEmpty()) return emptyList()
        return listStoredYears(context)
            .filter { it in revealed }
            .mapNotNull { year -> loadWrap(context, year)?.takeIf { !it.isEmpty } }
            .sortedByDescending { it.year }
    }

    fun loadThemePreset(context: Context): WrapThemePreset {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getString(KEY_SELECTED_THEME, null)
        return WrapThemePreset.entries.firstOrNull { it.id == id } ?: WrapThemePreset.CRIMSON_NOIR
    }

    fun saveThemePreset(context: Context, preset: WrapThemePreset) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_THEME, preset.id).apply()
    }

    private fun encodeWrap(wrap: YearWrapData): JSONObject = JSONObject().apply {
        put("year", wrap.year)
        put("generatedAtMs", wrap.generatedAtMs)
        put("usesAllTimeFallback", wrap.usesAllTimeFallback)
        put("totalListeningSec", wrap.totalListeningSec)
        put("totalPlays", wrap.totalPlays)
        put("completedPlays", wrap.completedPlays)
        put("averageTrackSec", wrap.averageTrackSec)
        put("uniqueSongsCount", wrap.uniqueSongsCount)
        put("uniqueArtistsCount", wrap.uniqueArtistsCount)
        put("uniqueAlbumsCount", wrap.uniqueAlbumsCount)
        put("activeDaysCount", wrap.activeDaysCount)
        put("longestStreakDays", wrap.longestStreakDays)
        put("peakHour", wrap.peakHour)
        put("busiestDayName", wrap.busiestDayName)
        put("busiestDayMinutes", wrap.busiestDayMinutes)

        wrap.peakMonth?.let { put("peakMonth", encodeMonth(it)) }
        put("monthlyStats", JSONArray().apply {
            wrap.monthlyStats.forEach { put(encodeMonth(it)) }
        })
        wrap.peakDay?.let { day ->
            put("peakDay", JSONObject().apply {
                put("dateKey", day.dateKey)
                put("displayDate", day.displayDate)
                put("playCount", day.playCount)
                put("durationSec", day.durationSec)
                put("topSongTitle", day.topSongTitle ?: JSONObject.NULL)
                put("topSongArtist", day.topSongArtist ?: JSONObject.NULL)
                put("topSongArtwork", day.topSongArtwork ?: JSONObject.NULL)
            })
        }
        wrap.bingeRecord?.let { binge ->
            put("bingeRecord", JSONObject().apply {
                put("songId", binge.songId)
                put("songTitle", binge.songTitle)
                put("artistName", binge.artistName)
                put("artworkUrl", binge.artworkUrl ?: JSONObject.NULL)
                put("dayDisplay", binge.dayDisplay)
                put("playsInDay", binge.playsInDay)
                put("durationSecInDay", binge.durationSecInDay)
            })
        }

        put("hourlyActivity", JSONObject().apply { wrap.hourlyActivity.forEach { (k, v) -> put(k.toString(), v) } })
        put("hourlyDurationSec", JSONObject().apply { wrap.hourlyDurationSec.forEach { (k, v) -> put(k.toString(), v) } })
        put("dailyActivity", JSONObject().apply { wrap.dailyActivity.forEach { (k, v) -> put(k.toString(), v) } })
        put("dailyDurationSec", JSONObject().apply { wrap.dailyDurationSec.forEach { (k, v) -> put(k.toString(), v) } })

        put("topSongs", JSONArray().apply {
            wrap.topSongs.forEach { s ->
                put(JSONObject().apply {
                    put("rank", s.rank)
                    put("songId", s.songId)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("artistId", s.artistId ?: JSONObject.NULL)
                    put("album", s.album ?: JSONObject.NULL)
                    put("albumId", s.albumId ?: JSONObject.NULL)
                    put("artworkUrl", s.artworkUrl ?: JSONObject.NULL)
                    put("playCount", s.playCount)
                    put("durationSec", s.durationSec)
                })
            }
        })
        put("topArtists", JSONArray().apply {
            wrap.topArtists.forEach { a ->
                put(JSONObject().apply {
                    put("rank", a.rank)
                    put("artistName", a.artistName)
                    put("artistId", a.artistId ?: JSONObject.NULL)
                    put("artworkUrl", a.artworkUrl ?: JSONObject.NULL)
                    put("playCount", a.playCount)
                    put("durationSec", a.durationSec)
                    put("uniqueSongCount", a.uniqueSongCount)
                    put("sharePercent", a.sharePercent)
                })
            }
        })
        put("topAlbums", JSONArray().apply {
            wrap.topAlbums.forEach { al ->
                put(JSONObject().apply {
                    put("rank", al.rank)
                    put("albumName", al.albumName)
                    put("artistName", al.artistName)
                    put("albumId", al.albumId ?: JSONObject.NULL)
                    put("artworkUrl", al.artworkUrl ?: JSONObject.NULL)
                    put("playCount", al.playCount)
                    put("durationSec", al.durationSec)
                })
            }
        })
        put("topPlaylists", JSONArray().apply {
            wrap.topPlaylists.forEach { p ->
                put(JSONObject().apply {
                    put("rank", p.rank)
                    put("playlistName", p.playlistName)
                    put("artworkUrl", p.artworkUrl ?: JSONObject.NULL)
                    put("playCount", p.playCount)
                    put("durationSec", p.durationSec)
                })
            }
        })
        put("personality", JSONObject().apply {
            put("title", wrap.personality.title)
            put("tagline", wrap.personality.tagline)
            put("description", wrap.personality.description)
            put("primaryColorHex", wrap.personality.primaryColorHex)
        })
        put("aura", JSONObject().apply {
            put("title", wrap.aura.title)
            put("subtitle", wrap.aura.subtitle)
            put("primaryHex", wrap.aura.primaryHex)
            put("secondaryHex", wrap.aura.secondaryHex)
            put("accentHex", wrap.aura.accentHex)
            put("traits", JSONArray(wrap.aura.traits))
        })

        wrap.listeningAge?.let { age ->
            put("listeningAge", JSONObject().apply {
                put("ageYears", age.ageYears)
                put("dominantDecadeLabel", age.dominantDecadeLabel)
                put("averageReleaseYear", age.averageReleaseYear)
                put("headlineComment", age.headlineComment)
                put("earliestYear", age.earliestYear ?: 0)
                put("earliestSongTitle", age.earliestSongTitle ?: JSONObject.NULL)
                put("earliestArtistName", age.earliestArtistName ?: JSONObject.NULL)
                put("latestYear", age.latestYear ?: 0)
                put("latestSongTitle", age.latestSongTitle ?: JSONObject.NULL)
                put("decadeShares", JSONObject().apply {
                    age.decadeShares.forEach { (k, v) -> put(k, v) }
                })
            })
        }
        wrap.listeningClub?.let { club ->
            put("listeningClub", JSONObject().apply {
                put("clubName", club.clubName)
                put("roleBadge", club.roleBadge)
                put("description", club.description)
                put("clubColorHex", club.clubColorHex)
            })
        }
        put("artistTopTracks", JSONObject().apply {
            wrap.artistTopTracks.forEach { (k, list) ->
                put(k, JSONArray().apply {
                    list.forEach { s ->
                        put(JSONObject().apply {
                            put("rank", s.rank)
                            put("songId", s.songId)
                            put("title", s.title)
                            put("artist", s.artist)
                            put("artistId", s.artistId ?: JSONObject.NULL)
                            put("album", s.album ?: JSONObject.NULL)
                            put("albumId", s.albumId ?: JSONObject.NULL)
                            put("artworkUrl", s.artworkUrl ?: JSONObject.NULL)
                            put("playCount", s.playCount)
                            put("durationSec", s.durationSec)
                        })
                    }
                })
            }
        })
        put("songReleaseYears", JSONObject().apply {
            wrap.songReleaseYears.forEach { (k, v) -> put(k, v) }
        })
        put("songMediaAssets", JSONObject().apply {
            wrap.songMediaAssets.forEach { (id, asset) ->
                put(id, JSONObject().apply {
                    put("songId", asset.songId)
                    put("title", asset.title)
                    put("artist", asset.artist)
                    put("album", asset.album ?: JSONObject.NULL)
                    put("artworkUrl", asset.artworkUrl ?: JSONObject.NULL)
                    put("canvasUrl", asset.canvasUrl ?: JSONObject.NULL)
                    put("canvasFallbackUrl", asset.canvasFallbackUrl ?: JSONObject.NULL)
                    put("canvasSource", asset.canvasSource ?: JSONObject.NULL)
                    put("releaseYear", asset.releaseYear ?: 0)
                    put("lyricsLines", JSONArray().apply {
                        asset.lyricsLines.forEach { l ->
                            put(JSONObject().apply {
                                put("timeMs", l.timeMs)
                                put("text", l.text)
                            })
                        }
                    })
                })
            }
        })
        put("artistMediaAssets", JSONObject().apply {
            wrap.artistMediaAssets.forEach { (key, asset) ->
                put(key, JSONObject().apply {
                    put("artistName", asset.artistName)
                    put("artistId", asset.artistId ?: JSONObject.NULL)
                    put("heroArtworkUrl", asset.heroArtworkUrl ?: JSONObject.NULL)
                    put("appleLogoUrl", asset.appleLogoUrl ?: JSONObject.NULL)
                    put("logoAspect", asset.logoAspect.toDouble())
                    put("motionVideoUrl", asset.motionVideoUrl ?: JSONObject.NULL)
                    put("signatureUrl", asset.signatureUrl ?: JSONObject.NULL)
                    put("signatureIsSvg", asset.signatureIsSvg)
                    put("signatureAspect", asset.signatureAspect.toDouble())
                })
            }
        })
    }

    private fun encodeMonth(m: MonthlyWrapStat): JSONObject = JSONObject().apply {
        put("monthIndex", m.monthIndex)
        put("monthName", m.monthName)
        put("shortName", m.shortName)
        put("playCount", m.playCount)
        put("durationSec", m.durationSec)
        put("topSongTitle", m.topSongTitle ?: JSONObject.NULL)
        put("topSongArtist", m.topSongArtist ?: JSONObject.NULL)
        put("topSongArtwork", m.topSongArtwork ?: JSONObject.NULL)
        put("topArtistName", m.topArtistName ?: JSONObject.NULL)
        put("topArtistArtwork", m.topArtistArtwork ?: JSONObject.NULL)
    }

    private fun optNullStr(obj: JSONObject, key: String): String? =
        obj.optString(key, "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

    private fun decodeMonth(obj: JSONObject): MonthlyWrapStat = MonthlyWrapStat(
        monthIndex = obj.optInt("monthIndex"),
        monthName = obj.optString("monthName"),
        shortName = obj.optString("shortName"),
        playCount = obj.optInt("playCount"),
        durationSec = obj.optLong("durationSec"),
        topSongTitle = optNullStr(obj, "topSongTitle"),
        topSongArtist = optNullStr(obj, "topSongArtist"),
        topSongArtwork = optNullStr(obj, "topSongArtwork"),
        topArtistName = optNullStr(obj, "topArtistName"),
        topArtistArtwork = optNullStr(obj, "topArtistArtwork"),
    )

    private fun decodeWrap(obj: JSONObject): YearWrapData {
        val monthly = buildList {
            val arr = obj.optJSONArray("monthlyStats")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeMonth(it)) }
                }
            }
        }
        val peakMonth = obj.optJSONObject("peakMonth")?.let(::decodeMonth)
        val peakDay = obj.optJSONObject("peakDay")?.let { d ->
            PeakDayWrapStat(
                dateKey = d.optString("dateKey"),
                displayDate = d.optString("displayDate"),
                playCount = d.optInt("playCount"),
                durationSec = d.optLong("durationSec"),
                topSongTitle = optNullStr(d, "topSongTitle"),
                topSongArtist = optNullStr(d, "topSongArtist"),
                topSongArtwork = optNullStr(d, "topSongArtwork"),
            )
        }
        val binge = obj.optJSONObject("bingeRecord")?.let { b ->
            WrapBingeRecord(
                songId = b.optString("songId"),
                songTitle = b.optString("songTitle"),
                artistName = b.optString("artistName"),
                artworkUrl = optNullStr(b, "artworkUrl"),
                dayDisplay = b.optString("dayDisplay"),
                playsInDay = b.optInt("playsInDay"),
                durationSecInDay = b.optLong("durationSecInDay"),
            )
        }

        val hourlyActivity = mutableMapOf<Int, Int>().apply {
            obj.optJSONObject("hourlyActivity")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optInt(k)) } }
            }
        }
        val hourlyDuration = mutableMapOf<Int, Long>().apply {
            obj.optJSONObject("hourlyDurationSec")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optLong(k)) } }
            }
        }
        val dailyActivity = mutableMapOf<Int, Int>().apply {
            obj.optJSONObject("dailyActivity")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optInt(k)) } }
            }
        }
        val dailyDuration = mutableMapOf<Int, Long>().apply {
            obj.optJSONObject("dailyDurationSec")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optLong(k)) } }
            }
        }

        val topSongs = buildList {
            val arr = obj.optJSONArray("topSongs")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val (cleanAlb, cleanAlbId) = AlbumMetadataSanitizer.sanitize(
                        optNullStr(s, "album"),
                        optNullStr(s, "albumId"),
                    )
                    add(
                        TopSongStat(
                            rank = s.optInt("rank", size + 1),
                            songId = s.optString("songId"),
                            title = s.optString("title"),
                            artist = s.optString("artist"),
                            artistId = optNullStr(s, "artistId"),
                            album = cleanAlb,
                            albumId = cleanAlbId,
                            artworkUrl = optNullStr(s, "artworkUrl"),
                            playCount = s.optInt("playCount"),
                            durationSec = s.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val topArtists = buildList {
            val arr = obj.optJSONArray("topArtists")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    add(
                        WrapArtistStat(
                            rank = a.optInt("rank", size + 1),
                            artistName = a.optString("artistName"),
                            artistId = optNullStr(a, "artistId"),
                            artworkUrl = optNullStr(a, "artworkUrl"),
                            playCount = a.optInt("playCount"),
                            durationSec = a.optLong("durationSec"),
                            uniqueSongCount = a.optInt("uniqueSongCount", 1),
                            sharePercent = a.optInt("sharePercent", 0),
                        ),
                    )
                }
            }
        }

        val topAlbums = buildList {
            val arr = obj.optJSONArray("topAlbums")
            if (arr != null) {
                var r = 1
                for (i in 0 until arr.length()) {
                    val al = arr.optJSONObject(i) ?: continue
                    val (cleanName, cleanId) = AlbumMetadataSanitizer.sanitize(
                        optNullStr(al, "albumName"),
                        optNullStr(al, "albumId"),
                    )
                    if (cleanName == null) continue
                    add(
                        TopAlbumStat(
                            rank = r++,
                            albumName = cleanName,
                            artistName = al.optString("artistName"),
                            albumId = cleanId,
                            artworkUrl = optNullStr(al, "artworkUrl"),
                            playCount = al.optInt("playCount"),
                            durationSec = al.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val topPlaylists = buildList {
            val arr = obj.optJSONArray("topPlaylists")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    add(
                        TopPlaylistStat(
                            rank = p.optInt("rank", size + 1),
                            playlistName = p.optString("playlistName"),
                            artworkUrl = optNullStr(p, "artworkUrl"),
                            playCount = p.optInt("playCount"),
                            durationSec = p.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val personality = obj.optJSONObject("personality")?.let { p ->
            ListeningPersonality(
                title = p.optString("title", "The Deep Diver"),
                tagline = p.optString("tagline", "Focused & Intentional"),
                description = p.optString("description", ""),
                primaryColorHex = p.optLong("primaryColorHex", 0xFFFC3C44L),
            )
        } ?: ListeningPersonality("The Deep Diver", "Focused & Intentional", "", 0xFFFC3C44L)

        val aura = obj.optJSONObject("aura")?.let { au ->
            val traits = buildList {
                val arr = au.optJSONArray("traits")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            WrapAura(
                title = au.optString("title", "Crimson Pulse"),
                subtitle = au.optString("subtitle", ""),
                primaryHex = au.optLong("primaryHex", 0xFFFC3C44L),
                secondaryHex = au.optLong("secondaryHex", 0xFF7928CAL),
                accentHex = au.optLong("accentHex", 0xFFFF9500L),
                traits = traits,
            )
        } ?: WrapAura(
            title = "Crimson Pulse",
            subtitle = "Intense & Atmospheric",
            primaryHex = 0xFFFC3C44L,
            secondaryHex = 0xFF7928CAL,
            accentHex = 0xFFFF9500L,
            traits = listOf("High Replay Loyalty"),
        )

        val listeningAge = obj.optJSONObject("listeningAge")?.let { jo ->
            val decShares = mutableMapOf<String, Int>().apply {
                jo.optJSONObject("decadeShares")?.let { ds ->
                    ds.keys().forEach { k -> put(k, ds.optInt(k)) }
                }
            }
            WrapListeningAge(
                ageYears = jo.optInt("ageYears", 24),
                dominantDecadeLabel = jo.optString("dominantDecadeLabel", "2020s"),
                averageReleaseYear = jo.optInt("averageReleaseYear", 2024),
                headlineComment = jo.optString("headlineComment", "Right on the modern pulse."),
                earliestYear = jo.optInt("earliestYear", 0).takeIf { it > 1900 },
                earliestSongTitle = optNullStr(jo, "earliestSongTitle"),
                earliestArtistName = optNullStr(jo, "earliestArtistName"),
                latestYear = jo.optInt("latestYear", 0).takeIf { it > 1900 },
                latestSongTitle = optNullStr(jo, "latestSongTitle"),
                decadeShares = decShares,
            )
        }
        val listeningClub = obj.optJSONObject("listeningClub")?.let { jo ->
            WrapListeningClub(
                clubName = jo.optString("clubName", "Full-Track Purists"),
                roleBadge = jo.optString("roleBadge", "Dedicated Listener"),
                description = jo.optString("description", ""),
                clubColorHex = jo.optLong("clubColorHex", 0xFF1ED760L),
            )
        }
        val artistTopTracks = mutableMapOf<String, List<TopSongStat>>().apply {
            obj.optJSONObject("artistTopTracks")?.let { jo ->
                jo.keys().forEach { k ->
                    val arr = jo.optJSONArray(k) ?: return@forEach
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val s = arr.optJSONObject(i) ?: continue
                            add(
                                TopSongStat(
                                    rank = s.optInt("rank", size + 1),
                                    songId = s.optString("songId"),
                                    title = s.optString("title"),
                                    artist = s.optString("artist"),
                                    artistId = optNullStr(s, "artistId"),
                                    album = optNullStr(s, "album"),
                                    albumId = optNullStr(s, "albumId"),
                                    artworkUrl = optNullStr(s, "artworkUrl"),
                                    playCount = s.optInt("playCount"),
                                    durationSec = s.optLong("durationSec"),
                                ),
                            )
                        }
                    }
                    put(k.lowercase(Locale.ROOT), list)
                }
            }
        }
        val songReleaseYears = mutableMapOf<String, Int>().apply {
            obj.optJSONObject("songReleaseYears")?.let { jo ->
                jo.keys().forEach { k ->
                    val yr = jo.optInt(k, 0)
                    if (yr in 1900..2035) put(k, yr)
                }
            }
        }
        val songMediaAssets = mutableMapOf<String, WrapSongMediaAsset>().apply {
            obj.optJSONObject("songMediaAssets")?.let { jo ->
                jo.keys().forEach { k ->
                    val item = jo.optJSONObject(k) ?: return@forEach
                    val lyrics = buildList {
                        val lArr = item.optJSONArray("lyricsLines")
                        if (lArr != null) {
                            for (i in 0 until lArr.length()) {
                                val lo = lArr.optJSONObject(i) ?: continue
                                val text = lo.optString("text")
                                if (text.isNotBlank()) add(WrapTimedLyric(lo.optLong("timeMs"), text))
                            }
                        }
                    }
                    put(
                        k,
                        WrapSongMediaAsset(
                            songId = item.optString("songId", k),
                            title = item.optString("title"),
                            artist = item.optString("artist"),
                            album = optNullStr(item, "album"),
                            artworkUrl = optNullStr(item, "artworkUrl"),
                            canvasUrl = optNullStr(item, "canvasUrl"),
                            canvasFallbackUrl = optNullStr(item, "canvasFallbackUrl"),
                            canvasSource = optNullStr(item, "canvasSource"),
                            lyricsLines = lyrics,
                            releaseYear = item.optInt("releaseYear", 0).takeIf { it in 1900..2035 },
                        ),
                    )
                }
            }
        }
        val artistMediaAssets = mutableMapOf<String, WrapArtistMediaAsset>().apply {
            obj.optJSONObject("artistMediaAssets")?.let { jo ->
                jo.keys().forEach { k ->
                    val item = jo.optJSONObject(k) ?: return@forEach
                    put(
                        k.lowercase(Locale.ROOT),
                        WrapArtistMediaAsset(
                            artistName = item.optString("artistName"),
                            artistId = optNullStr(item, "artistId"),
                            heroArtworkUrl = optNullStr(item, "heroArtworkUrl"),
                            appleLogoUrl = optNullStr(item, "appleLogoUrl"),
                            logoAspect = item.optDouble("logoAspect", 2.4).toFloat(),
                            motionVideoUrl = optNullStr(item, "motionVideoUrl"),
                            signatureUrl = optNullStr(item, "signatureUrl"),
                            signatureIsSvg = item.optBoolean("signatureIsSvg", false),
                            signatureAspect = item.optDouble("signatureAspect", 2.4).toFloat(),
                        ),
                    )
                }
            }
        }

        return YearWrapData(
            year = obj.optInt("year", WrapReleaseSchedule.ACTIVE_WRAP_YEAR),
            generatedAtMs = obj.optLong("generatedAtMs", System.currentTimeMillis()),
            usesAllTimeFallback = obj.optBoolean("usesAllTimeFallback", false),
            totalListeningSec = obj.optLong("totalListeningSec"),
            totalPlays = obj.optInt("totalPlays"),
            completedPlays = obj.optInt("completedPlays"),
            averageTrackSec = obj.optLong("averageTrackSec"),
            uniqueSongsCount = obj.optInt("uniqueSongsCount"),
            uniqueArtistsCount = obj.optInt("uniqueArtistsCount"),
            uniqueAlbumsCount = obj.optInt("uniqueAlbumsCount"),
            activeDaysCount = obj.optInt("activeDaysCount"),
            longestStreakDays = obj.optInt("longestStreakDays"),
            peakHour = obj.optInt("peakHour", 16),
            busiestDayName = obj.optString("busiestDayName", "Saturday"),
            busiestDayMinutes = obj.optLong("busiestDayMinutes"),
            peakMonth = peakMonth,
            monthlyStats = monthly,
            peakDay = peakDay,
            bingeRecord = binge,
            hourlyActivity = hourlyActivity,
            hourlyDurationSec = hourlyDuration,
            dailyActivity = dailyActivity,
            dailyDurationSec = dailyDuration,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topPlaylists = topPlaylists,
            artistTopTracks = artistTopTracks,
            listeningAge = listeningAge,
            listeningClub = listeningClub,
            songMediaAssets = songMediaAssets,
            artistMediaAssets = artistMediaAssets,
            songReleaseYears = songReleaseYears,
            personality = personality,
            aura = aura,
        )
    }
}
