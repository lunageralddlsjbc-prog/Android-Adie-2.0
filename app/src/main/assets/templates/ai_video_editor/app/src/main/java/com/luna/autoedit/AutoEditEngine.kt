package com.luna.autoedit

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer

class AutoEditEngine(private val context: Context) {

    fun exportMontage(
        clipUris: List<Uri>,
        outputPath: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        val editedItems = clipUris.map { uri ->
            EditedMediaItem.Builder(MediaItem.fromUri(uri)).build()
        }
        val videoSequence = EditedMediaItemSequence.Builder(editedItems).build()
        val composition = Composition.Builder(videoSequence).build()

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
