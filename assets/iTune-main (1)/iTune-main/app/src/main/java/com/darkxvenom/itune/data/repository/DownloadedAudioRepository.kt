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

package com.darkxvenom.itune.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.model.Song
import java.io.File

/** Reads audio saved by iTune in the public Downloads/iTune folder or custom selected directory. */
internal object DownloadedAudioRepository {
    data class DownloadedAudioEntry(
        val song: Song,
        val fileName: String,
        val albumArtist: String? = null,
    )

    private val ignoredAlbumNames = setOf("itune", "downloads", "download", "music", "unknown", "unknown album")

    private val audioExtensions = setOf("aac", "amr", "flac", "m4a", "mp3", "ogg", "opus", "wav", "webm")

    fun getDisplayPath(context: Context, treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            if (docId.startsWith("primary:")) {
                docId.removePrefix("primary:")
            } else if (docId.contains(":")) {
                val parts = docId.split(":", limit = 2)
                "${parts[0]}/${parts[1]}"
            } else {
                DocumentFile.fromTreeUri(context, treeUri)?.name ?: docId
            }
        }.getOrElse {
            DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Custom Folder"
        }
    }

    fun load(context: Context): List<Song> = loadEntries(context).map { it.song }

    fun loadEntries(context: Context): List<DownloadedAudioEntry> {
        val customEntries = loadFromCustomDirectory(context)
        val defaultEntries = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            loadFromMediaStore(context)
        } else {
            loadFromLegacyFolder(context)
        }
        return (customEntries + defaultEntries)
            .distinctBy { it.song.localUri ?: it.song.title }
            .sortedByDescending { it.song.localDateAddedSeconds ?: 0L }
    }

    fun findMatchingEntry(
        entries: List<DownloadedAudioEntry>,
        title: String,
        artists: String,
        recordedFileName: String? = null,
    ): DownloadedAudioEntry? {
        if (!recordedFileName.isNullOrBlank()) {
            entries.firstOrNull { it.fileName.equals(recordedFileName, ignoreCase = true) }?.let { return it }
        }
        entries.firstOrNull { AudioDownloader.matchesDownloadedFileName(title, artists, it.fileName) }?.let { return it }

        val normTitle = normalizeMatchTitle(title)
        if (normTitle.isBlank()) return null
        val targetArtists = tokenizeArtists(artists)
        return entries.firstOrNull { entry ->
            val entryTitle = normalizeMatchTitle(entry.song.title)
            if (entryTitle != normTitle) return@firstOrNull false
            if (targetArtists.isEmpty()) return@firstOrNull true
            val entryArtists = tokenizeArtists(entry.song.artist)
            if (entryArtists.isEmpty()) return@firstOrNull true
            entryArtists.any { ea -> targetArtists.any { ta -> ea.contains(ta) || ta.contains(ea) } }
        }
    }

    private fun normalizeMatchTitle(raw: String): String {
        val stripped = raw
            .replace(Regex("\\s*[\\(\\[](official\\s*(music\\s*)?(video|audio|lyric\\s*video|visualizer)|lyrics?|audio|hd|4k)[\\)\\]]", RegexOption.IGNORE_CASE), "")
            .trim()
        return stripped.lowercase().replace(Regex("[^a-z0-9\\p{L}]"), "")
    }

    private fun tokenizeArtists(raw: String): List<String> =
        raw.split(Regex("[,&•]|\\bfeat\\.?\\b|\\bft\\.?\\b", RegexOption.IGNORE_CASE))
            .map { it.lowercase().replace(Regex("[^a-z0-9\\p{L}]"), "") }
            .filter { it.isNotBlank() }

    private fun loadFromCustomDirectory(context: Context): List<DownloadedAudioEntry> {
        val customUriStr = SettingsStore.state.value.downloadedSongsPathUri
        if (customUriStr.isBlank()) return emptyList()
        return runCatching {
            val treeUri = Uri.parse(customUriStr)
            val dir = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
            if (!dir.isDirectory) return emptyList()
            dir.listFiles()
                .asSequence()
                .filter { it.isFile && isAudioFile(it.name.orEmpty(), it.type.orEmpty()) }
                .sortedByDescending { it.lastModified() }
                .map { doc ->
                    val name = doc.name.orEmpty()
                    createEntry(
                        context = context,
                        id = "download_${doc.uri.hashCode()}",
                        uri = doc.uri,
                        displayName = name,
                        title = "",
                        fileSizeBytes = doc.length(),
                        dateAddedSeconds = doc.lastModified() / 1000L,
                    )
                }
                .toList()
        }.getOrDefault(emptyList())
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun loadFromMediaStore(context: Context): List<DownloadedAudioEntry> {
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.TITLE,
            MediaStore.Downloads.MIME_TYPE,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.DATE_ADDED,
        )
        val entries = mutableListOf<DownloadedAudioEntry>()

        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Downloads.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("%iTune%"),
            "${MediaStore.Downloads.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.TITLE)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.MIME_TYPE)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_ADDED)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn).orEmpty()
                val mimeType = cursor.getString(mimeColumn).orEmpty()
                if (!isAudioFile(name, mimeType)) continue

                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                entries += createEntry(
                    context = context,
                    id = "download_$id",
                    uri = uri,
                    displayName = name,
                    title = cursor.getString(titleColumn).orEmpty(),
                    fileSizeBytes = cursor.getLong(sizeColumn),
                    dateAddedSeconds = cursor.getLong(dateColumn),
                )
            }
        }
        return entries
    }

    @Suppress("DEPRECATION")
    private fun loadFromLegacyFolder(context: Context): List<DownloadedAudioEntry> {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "iTune",
        )
        return directory.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && isAudioFile(it.name, "") }
            .sortedByDescending(File::lastModified)
            .map { file ->
                val modifiedSeconds = file.lastModified() / 1_000L
                createEntry(
                    context = context,
                    id = "download_${file.absolutePath.hashCode()}",
                    uri = Uri.fromFile(file),
                    displayName = file.name,
                    title = "",
                    fileSizeBytes = file.length(),
                    dateAddedSeconds = modifiedSeconds,
                )
            }
            .toList()
    }

    private fun isAudioFile(displayName: String, mimeType: String): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return mimeType.startsWith("audio/", ignoreCase = true) || extension in audioExtensions
    }

    private fun createEntry(
        context: Context,
        id: String,
        uri: Uri,
        displayName: String,
        title: String,
        fileSizeBytes: Long,
        dateAddedSeconds: Long,
    ): DownloadedAudioEntry {
        val baseName = displayName.substringBeforeLast('.', displayName)
        val filenameTitle = baseName.substringBefore(" - ", baseName).trim()
        val filenameArtist = baseName
            .substringAfter(" - ", "")
            .replace(Regex("\\s*\\[\\d+kbps\\]$", RegexOption.IGNORE_CASE), "")
            .trim()

        var parsedTitle = title.trim().ifBlank { filenameTitle }
        var parsedArtist = filenameArtist
        var parsedAlbum: String? = null
        var parsedAlbumArtist: String? = null
        var parsedTrackNumber: Int? = null
        var embeddedArtUri: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val tagArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
            if (!tagArtist.isNullOrBlank() && (parsedArtist.isBlank() || parsedArtist == "iShare")) {
                parsedArtist = tagArtist
            }
            val tagTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            if (!tagTitle.isNullOrBlank()) {
                parsedTitle = tagTitle
            }
            val tagAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()
            if (!tagAlbum.isNullOrBlank() && tagAlbum.lowercase() !in ignoredAlbumNames) {
                parsedAlbum = tagAlbum
            }
            parsedAlbumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            val rawTrackNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.trim()
            parsedTrackNumber = rawTrackNum?.substringBefore('/')?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            val artBytes = retriever.embeddedPicture
            if (artBytes != null && artBytes.isNotEmpty()) {
                embeddedArtUri = runCatching {
                    val cacheFile = File(
                        context.cacheDir,
                        "itune_dl_art_${uri.lastPathSegment?.hashCode() ?: System.currentTimeMillis()}.jpg",
                    )
                    if (!cacheFile.exists() || cacheFile.length() == 0L) {
                        cacheFile.writeBytes(artBytes)
                    }
                    "file://${cacheFile.absolutePath}"
                }.getOrNull()
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val song = Song(
            videoId = id,
            title = parsedTitle.ifBlank { "Downloaded song" },
            artist = parsedArtist,
            thumbnailUrl = embeddedArtUri,
            albumName = parsedAlbum,
            trackNumber = parsedTrackNumber,
            localUri = uri.toString(),
            downloadFormat = displayName.substringAfterLast('.', "").uppercase().ifBlank { null },
            localDateAddedSeconds = dateAddedSeconds.takeIf { it > 0L },
            localFileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
        )
        return DownloadedAudioEntry(
            song = song,
            fileName = displayName,
            albumArtist = parsedAlbumArtist,
        )
    }
}
