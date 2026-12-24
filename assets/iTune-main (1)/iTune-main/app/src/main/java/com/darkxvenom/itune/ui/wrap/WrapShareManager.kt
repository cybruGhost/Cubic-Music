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

package com.darkxvenom.itune.ui.wrap

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.WrapThemePreset
import com.darkxvenom.itune.data.wrap.YearWrapData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WrapShareManager {

    private const val TAG = "WrapShareManager"

    suspend fun renderWrapPoster(
        context: Context,
        data: YearWrapData,
        displayName: String,
        theme: WrapThemePreset,
        focusSlide: WrapSlideId = WrapSlideId.FINAL_POSTER,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val isLightLower = theme == WrapThemePreset.CRIMSON_NOIR || theme == WrapThemePreset.SOLAR_AMBER
        val lowerBg = if (isLightLower) Color.parseColor("#F3F0EA") else Color.parseColor("#1D1D1F")
        val lowerInk = if (isLightLower) Color.parseColor("#131315") else Color.parseColor("#F3F0EA")
        val subInk = if (isLightLower) Color.argb(170, 19, 19, 21) else Color.argb(180, 243, 240, 234)
        val accent = theme.accentHex.toInt()
        val accent2 = theme.secondaryAccentHex.toInt()

        // Upper optical pattern band height
        val upperH = 870f
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Fill lower editorial canvas
        basePaint.color = lowerBg
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), basePaint)

        // 2. Upper optical checkerboard + stripe artwork band (matches Image 5 & 12)
        basePaint.color = Color.parseColor("#18181A")
        canvas.drawRect(0f, 0f, w.toFloat(), upperH, basePaint)

        val cols = 12
        val cw = w.toFloat() / cols
        val ch = upperH / 8f
        for (r in 0 until 8) {
            for (c in 0 until cols) {
                if ((r + c) % 2 == 0) {
                    basePaint.color = if (c < 4) accent else Color.parseColor("#F3F0EA")
                    canvas.drawRect(c * cw, r * ch, (c + 1) * cw + 1f, (r + 1) * ch + 1f, basePaint)
                }
            }
        }

        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val med = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val norm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }

        // 3. Vertical giant "2026" extruded lettering on the left margin
        val yearStr = "${data.year}"
        canvas.save()
        canvas.translate(185f, upperH * 0.56f)
        canvas.rotate(-90f)
        bold.textAlign = Paint.Align.CENTER
        bold.textSize = 225f
        bold.color = Color.BLACK
        canvas.drawText(yearStr, 6f, 6f, bold)
        bold.color = accent
        canvas.drawText(yearStr, 0f, 0f, bold)
        canvas.restore()
        bold.textAlign = Paint.Align.LEFT

        // 4. Square hero artwork placed beside vertical 2026 lettering
        val topSong = data.topSongs.firstOrNull()
        val topArtist = data.topArtists.firstOrNull()
        val topAlbum = data.topAlbums.firstOrNull()
        val heroArtUrl = when (focusSlide) {
            WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS -> topAlbum?.artworkUrl ?: topSong?.artworkUrl
            else -> topArtist?.artworkUrl ?: topSong?.artworkUrl
        }
        val heroBitmap = loadBitmap(context, heroArtUrl)
        val artRect = RectF(236f, 96f, w - 74f, 774f)
        if (heroBitmap != null) {
            canvas.save()
            canvas.clipPath(Path().apply { addRect(artRect, Path.Direction.CW) })
            canvas.drawBitmap(heroBitmap, null, artRect, null)
            canvas.restore()
        } else {
            basePaint.color = Color.parseColor("#2A2A2E")
            canvas.drawRect(artRect, basePaint)
        }

        // 5. Crisp 2-Column Editorial Stats Section (zero box borders, matches Image 5 & 12)
        val padL = 74f
        val padR = w / 2f + 36f
        var yTop = 948f

        med.textSize = 27f
        med.color = subInk
        canvas.drawText("Top Artists", padL, yTop, med)
        canvas.drawText("Top Songs", padR, yTop, med)

        yTop += 58f
        data.topArtists.take(5).forEachIndexed { idx, a ->
            bold.textSize = 33f
            bold.color = lowerInk
            canvas.drawText("${idx + 1}  ${ellipsize(a.artistName, 17)}", padL, yTop + idx * 62f, bold)
        }
        data.topSongs.take(5).forEachIndexed { idx, s ->
            bold.textSize = 33f
            bold.color = lowerInk
            canvas.drawText("${idx + 1}  ${ellipsize(s.title, 17)}", padR, yTop + idx * 62f, bold)
        }

        // 6. Bottom Key Figures Row: Minutes Listened | Peak Month | Top Album
        val statsY = 1365f
        med.textSize = 27f
        med.color = subInk
        canvas.drawText("Minutes Listened", padL, statsY, med)
        canvas.drawText("Peak Month", padR, statsY, med)

        bold.textSize = 68f
        bold.color = lowerInk
        canvas.drawText("%,d".format(data.totalMinutes), padL, statsY + 76f, bold)

        bold.textSize = 54f
        bold.color = accent
        canvas.drawText(ellipsize(data.peakMonth?.monthName ?: data.personality.title, 12), padR, statsY + 72f, bold)

        val row2Y = 1545f
        med.textSize = 26f
        med.color = subInk
        canvas.drawText("Top Album", padL, row2Y, med)
        canvas.drawText("Sound Aura & Streak", padR, row2Y, med)

        bold.textSize = 34f
        bold.color = lowerInk
        canvas.drawText(ellipsize(topAlbum?.albumName ?: "Various Singles", 19), padL, row2Y + 48f, bold)
        canvas.drawText("${data.longestStreakDays}-day streak · ${data.totalPlays} plays", padR, row2Y + 48f, bold)

        norm.textSize = 26f
        norm.color = subInk
        val ageSuffix = data.listeningAge?.let { " • Age ${it.ageYears}" }.orEmpty()
        val clubSuffix = data.listeningClub?.let { " • ${it.clubName}" }.orEmpty()
        canvas.drawText(
            "${displayName.ifBlank { "iTune Listener" }} • ${data.uniqueSongsCount} songs$ageSuffix$clubSuffix",
            padL,
            row2Y + 104f,
            norm,
        )

        // 7. Editorial Footer with bare `ic_itune_waves`
        val iconY = h - 135f
        ContextCompat.getDrawable(context, R.drawable.ic_itune_waves)?.mutate()?.let { d ->
            d.setTint(lowerInk)
            val iconBmp = d.toBitmap(56, 56)
            canvas.drawBitmap(iconBmp, padL, iconY, null)
        }

        bold.textSize = 32f
        bold.color = lowerInk
        canvas.drawText("iTune", padL + 72f, iconY + 39f, bold)

        bold.textSize = 28f
        bold.textAlign = Paint.Align.RIGHT
        canvas.drawText("iTUNE WRAP ${data.year}", w - padL, iconY + 38f, bold)
        bold.textAlign = Paint.Align.LEFT

        bitmap
    }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap, year: Int): Boolean {
        val uri = withContext(Dispatchers.IO) {
            runCatching {
                val cacheDir = File(context.cacheDir, "wrap_shares").apply { mkdirs() }
                val file = File(cacheDir, "itune_wrap_${year}_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.onFailure { e ->
                Log.e(TAG, "Failed to prepare Wrap poster file", e)
            }.getOrNull()
        } ?: return false

        return withContext(Dispatchers.Main) {
            runCatching {
                val activity = context.findActivity()
                val launchContext = activity ?: context.applicationContext
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "My $year iTune Wrap!")
                    clipData = ClipData.newRawUri("iTune Wrap", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(intent, "Share $year Wrap").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchContext.startActivity(chooser)
                true
            }.onFailure { e ->
                Log.e(TAG, "Failed to share Wrap poster", e)
            }.getOrDefault(false)
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, year: Int): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val filename = "iTune_Wrap_${year}_${System.currentTimeMillis()}.png"
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/iTune")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save Wrap poster", e)
                false
            }
        }

    private suspend fun loadBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val req = ImageRequest.Builder(context).data(url).allowHardware(false).build()
            val res = context.imageLoader.execute(req)
            (res as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }

    private fun ellipsize(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take((maxChars - 1).coerceAtLeast(1)) + "…"
}
