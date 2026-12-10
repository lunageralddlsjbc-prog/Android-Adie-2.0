package com.luna.autoedit

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import java.io.File

enum class EditStyle { GAMING_MONTAGE, VELOCITY_BEAT, MLBB_TACTICAL }

@OptIn(UnstableApi::class)
class AutoEditEngine(private val context: Context) {

    fun exportMontage(
        segments: List<ClipSegment>,
        musicUri: Uri?,
        style: EditStyle,
        outputPath: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val editedItems = segments.mapIndexed { index, seg ->
            val clipped = MediaItem.Builder().setUri(seg.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(seg.startMs).setEndPositionMs(seg.endMs).build()
                ).build()

            val fx = mutableListOf<Effect>(Presentation.createForHeight(720))
            when (style) {
                EditStyle.GAMING_MONTAGE -> {
                    fx.add(Contrast(0.18f))
                    fx.add(HslAdjustment.Builder().adjustSaturation(20f).build())
                    if (index % 2 == 1) fx.add(ScaleAndRotateTransformation.Builder().setScale(1.12f, 1.12f).build())
                }
                EditStyle.VELOCITY_BEAT -> {
                    fx.add(Contrast(0.24f))
                    fx.add(ScaleAndRotateTransformation.Builder().setScale(1.16f, 1.16f).build())
                }
                EditStyle.MLBB_TACTICAL -> {
                    fx.add(Contrast(0.10f))
                    val bmp = TacticalOverlayFactory.createBadgeOverlay(seg.label, index)
                    val overlay = BitmapOverlay.createStaticBitmapOverlay(bmp, StaticOverlaySettings.Builder().build())
                    fx.add(OverlayEffect(ImmutableList.of(overlay)))
                }
            }

            val builder = EditedMediaItem.Builder(clipped).setEffects(Effects(emptyList(), fx))
            if (style == EditStyle.VELOCITY_BEAT) {
                val spd = if (index % 2 == 0) 1.35f else 0.78f
                builder.setSpeed(object : SpeedProvider {
                    override fun getSpeed(presentationTimeUs: Long) = spd
                    override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long) = C.TIME_UNSET
                })
            }
            builder.build()
        }

        val sequences = mutableListOf(EditedMediaItemSequence.withAudioAndVideoFrom(editedItems))
        if (musicUri != null) {
            val bg = EditedMediaItem.Builder(MediaItem.fromUri(musicUri)).build()
            sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(bg)).buildUpon().setIsLooping(true).build())
        }

        Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(c: Composition, r: ExportResult) {
                val gallery = saveToGallery(File(outputPath))
                onDone(gallery ?: outputPath)
            }
            override fun onError(c: Composition, r: ExportResult, e: ExportException) {
                onError(e.message ?: "Export failed")
            }
        }).build().start(Composition.Builder(sequences).build(), outputPath)
    }

    private fun saveToGallery(mp4: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, mp4.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LunaAutoEdit")
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out -> mp4.inputStream().use { it.copyTo(out) } }
        return "Movies/LunaAutoEdit/${mp4.name}"
    }
}
