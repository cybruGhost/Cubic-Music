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

package com.darkxvenom.itune.data.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handles exporting and importing user playlists (Local, Spotify, and YouTube Music)
 * to and from device storage as complete `.txt` backup files containing all metadata.
 */
object PlaylistStorageHelper {

    private const val HEADER_START = "# ============================================================"
    private const val HEADER_END = "# ============================================================"
    private const val DATA_START_MARKER = "# --- DATA START ---"
    private const val DATA_END_MARKER = "# --- DATA END ---"

    /**
     * Serializes a [UserPlaylist] into a human-readable text document containing
     * playlist info, tracklist, and the complete lossless JSON payload.
     */
    fun generateExportText(playlist: UserPlaylist): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val playlistType = when {
            playlist.isSpotifyAccount -> "Spotify Playlist"
            playlist.isGoogleAccount -> "YouTube Music Playlist"
            else -> "Local Playlist"
        }

        val json = JSONObject().apply {
            put("version", 1)
            put("app", "iTune")
            put("format", "iTune-Playlist-Backup")
            put("id", playlist.id)
            put("name", playlist.name)
            put("createdAtMs", playlist.createdAtMs)
            put("updatedAtMs", playlist.updatedAtMs)
            put("isGoogleAccount", playlist.isGoogleAccount)
            put("ytPlaylistId", playlist.ytPlaylistId ?: JSONObject.NULL)
            put("isSpotifyAccount", playlist.isSpotifyAccount)
            put("spotifyPlaylistId", playlist.spotifyPlaylistId ?: JSONObject.NULL)
            put("isPublic", playlist.isPublic)
            put("coverImageUrl", playlist.coverImageUrl ?: JSONObject.NULL)
            put("isEditable", playlist.isEditable)

            val songsArr = JSONArray()
            playlist.songs.forEach { song ->
                songsArr.put(JSONObject().apply {
                    put("id", song.id)
                    put("title", song.title)
                    put("artists", song.artists)
                    put("artistId", song.artistId ?: JSONObject.NULL)
                    put("album", song.album ?: JSONObject.NULL)
                    put("albumId", song.albumId ?: JSONObject.NULL)
                    put("thumbnailUrl", song.thumbnailUrl)
                    put("durationSec", song.durationSec)
                    put("isVideo", song.isVideo)
                    put("addedAtMs", song.addedAtMs)
                    put("isExplicit", song.isExplicit ?: JSONObject.NULL)
                    put("setVideoId", song.setVideoId ?: JSONObject.NULL)
                    put("spotifyTrackUri", song.spotifyTrackUri ?: JSONObject.NULL)
                    put("savedLocally", song.savedLocally)
                    put("isYtmSynced", song.isYtmSynced)
                })
            }
            put("songs", songsArr)
        }

        return buildString {
            appendLine(HEADER_START)
            appendLine("# iTune Playlist Backup")
            appendLine("# Playlist: ${playlist.name}")
            appendLine("# Type: $playlistType")
            appendLine("# Songs: ${playlist.songs.size}")
            appendLine("# Exported: $dateStr")
            appendLine(HEADER_END)
            appendLine()
            appendLine(DATA_START_MARKER)
            appendLine(json.toString(2))
            appendLine(DATA_END_MARKER)
            appendLine()
            appendLine("# Tracklist:")
            playlist.songs.forEachIndexed { i, s ->
                val dur = if (s.durationSec > 0) " (${s.durationSec / 60}:${(s.durationSec % 60).toString().padStart(2, '0')})" else ""
                appendLine("${i + 1}. ${s.title} - ${s.artists}$dur")
            }
        }
    }

    /**
     * Exports a playlist directly into a folder selected via SAF OpenDocumentTree,
     * writing a `${playlist.name}.txt` file with all metadata.
     */
    fun exportToTreeFolder(context: Context, playlist: UserPlaylist, treeUri: Uri): Result<String> = runCatching {
        val dir = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Cannot access selected folder")
        if (!dir.canWrite()) {
            error("Permission denied for selected folder")
        }

        val cleanName = playlist.name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "Playlist" }
        val fileName = "$cleanName.txt"

        // Overwrite existing backup file with same name if present
        dir.findFile(fileName)?.delete()

        val fileDoc = dir.createFile("text/plain", fileName)
            ?: error("Could not create file \"$fileName\" in selected folder")

        val textContent = generateExportText(playlist)
        context.contentResolver.openOutputStream(fileDoc.uri)?.use { out ->
            out.write(textContent.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Failed to open output stream for writing")

        val folderDisplayName = DownloadedAudioRepository.getDisplayPath(context, treeUri)
        folderDisplayName
    }

    /**
     * Parses playlist content from text (supports full JSON format and fallback plaintext tracklists).
     */
    fun parsePlaylistFromText(text: String, fallbackName: String = "Imported Playlist"): UserPlaylist {
        // 1. Try extracting JSON between DATA START and DATA END markers
        val jsonString = if (text.contains(DATA_START_MARKER) && text.contains(DATA_END_MARKER)) {
            text.substringAfter(DATA_START_MARKER).substringBefore(DATA_END_MARKER).trim()
        } else if (text.trim().startsWith("{") && text.trim().endsWith("}")) {
            text.trim()
        } else {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start in 0 until end) {
                text.substring(start, end + 1)
            } else {
                null
            }
        }

        if (jsonString != null) {
            val root = runCatching { JSONObject(jsonString) }.getOrNull()
            if (root != null) {
                val name = root.optString("name").ifBlank { fallbackName }
                val songsArr = root.optJSONArray("songs")
                val songsList = mutableListOf<SavedSongMetadata>()
                if (songsArr != null) {
                    for (i in 0 until songsArr.length()) {
                        val sObj = songsArr.optJSONObject(i) ?: continue
                        val id = sObj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        songsList.add(
                            SavedSongMetadata(
                                id = id,
                                title = sObj.optString("title").ifBlank { "Unknown Title" },
                                artists = sObj.optString("artists").ifBlank { "Unknown Artist" },
                                artistId = sObj.optNullableString("artistId"),
                                album = sObj.optNullableString("album"),
                                albumId = sObj.optNullableString("albumId"),
                                thumbnailUrl = sObj.optString("thumbnailUrl"),
                                durationSec = sObj.optLong("durationSec", 0L),
                                isVideo = sObj.optBoolean("isVideo", false),
                                addedAtMs = sObj.optLong("addedAtMs", System.currentTimeMillis()),
                                isExplicit = sObj.optBoolean("isExplicit", false),
                                setVideoId = sObj.optNullableString("setVideoId"),
                                spotifyTrackUri = sObj.optNullableString("spotifyTrackUri"),
                                savedLocally = sObj.optBoolean("savedLocally", true),
                                isYtmSynced = sObj.optBoolean("isYtmSynced", false),
                            )
                        )
                    }
                }
                val now = System.currentTimeMillis()
                return UserPlaylist(
                    id = "up_${now}_${(1000..9999).random()}",
                    name = name,
                    songs = songsList,
                    createdAtMs = root.optLong("createdAtMs", now),
                    updatedAtMs = now,
                    isGoogleAccount = root.optBoolean("isGoogleAccount", false),
                    ytPlaylistId = root.optNullableString("ytPlaylistId"),
                    isSpotifyAccount = root.optBoolean("isSpotifyAccount", false),
                    spotifyPlaylistId = root.optNullableString("spotifyPlaylistId"),
                    isPublic = root.optBoolean("isPublic", false),
                    coverImageUrl = root.optNullableString("coverImageUrl"),
                    isEditable = true,
                )
            }
        }

        // 2. Fallback: Parse line-by-line tracklist if given an external plain text file
        val lines = text.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("//") }
        val fallbackSongs = lines.mapIndexed { idx, line ->
            val cleanLine = line.replaceFirst(Regex("""^\d+[\.\)]\s*"""), "").trim()
            val title = cleanLine.substringBefore(" - ", cleanLine).trim()
            val artist = cleanLine.substringAfter(" - ", "").trim()
            SavedSongMetadata(
                id = "txt_${System.currentTimeMillis()}_$idx",
                title = title.ifBlank { cleanLine },
                artists = artist,
                thumbnailUrl = "",
                durationSec = 0L,
                addedAtMs = System.currentTimeMillis(),
            )
        }

        val now = System.currentTimeMillis()
        return UserPlaylist(
            id = "up_${now}_${(1000..9999).random()}",
            name = fallbackName,
            songs = fallbackSongs,
            createdAtMs = now,
            updatedAtMs = now,
            isEditable = true,
        )
    }

    /**
     * Reads a playlist backup from an input file Uri, parses it, and creates/saves it into [LibraryStore].
     */
    fun importFromFileUri(context: Context, uri: Uri): Result<UserPlaylist> = runCatching {
        val content = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not open file for reading")

        var displayName = "Imported Playlist"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) {
                    displayName = name.substringBeforeLast('.')
                }
            }
        }

        val parsed = parsePlaylistFromText(content, fallbackName = displayName)
        if (parsed.songs.isEmpty()) {
            error("No songs found in this playlist file")
        }

        LibraryStore.ensureInit(context)
        val saved = LibraryStore.createUserPlaylist(
            context = context,
            name = parsed.name,
            initialSongs = parsed.songs,
            isGoogleAccount = parsed.isGoogleAccount,
            ytPlaylistId = parsed.ytPlaylistId,
            isSpotifyAccount = parsed.isSpotifyAccount,
            spotifyPlaylistId = parsed.spotifyPlaylistId,
            isPublic = parsed.isPublic,
            coverImageUrl = parsed.coverImageUrl,
        )
        saved
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }
}
