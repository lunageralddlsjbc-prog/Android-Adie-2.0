package com.luna.autoedit

import android.content.Context
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer

class AutoEditEngine(private val context: Context) {

    fun exportMontage(
        clipUris: List<Uri>,
        musicUri: Uri?,
        zoomScale: Float,
        outputPath: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val videoEffects = mutableListOf<Effect>()
        if (zoomScale > 1.0f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(zoomScale, zoomScale)
                    .build()
            )
        }

        val editedItems = clipUris.map { uri ->
            EditedMediaItem.Builder(MediaItem.fromUri(uri))
                .setEffects(Effects(emptyList(), videoEffects))
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(editedItems))

        if (musicUri != null) {
            val bgMusic = EditedMediaItem.Builder(MediaItem.fromUri(musicUri)).build()
            val audioSeq = EditedMediaItemSequence.withAudioFrom(listOf(bgMusic))
                .buildUpon()
                .setIsLooping(true)
                .build()
            sequences.add(audioSeq)
        }

        val composition = Composition.Builder(sequences).build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    onDone()
                }
                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    onError(exportException.message ?: "Export failed")
                }
            })
            .build()

        transformer.start(composition, outputPath)
    }
}
