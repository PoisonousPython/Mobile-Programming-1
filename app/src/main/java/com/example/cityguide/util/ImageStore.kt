package com.example.cityguide.util

import android.content.Context
import android.net.Uri
import android.widget.ImageView
import com.example.cityguide.R
import java.io.File
import java.util.UUID

/**
 * Small helper that manages "photos" for places.
 *
 * Seeded places reference bundled vector illustrations by drawable resource
 * name (e.g. "photo_cafe"). User-selected photos are copied from the gallery
 * into the app's private storage and referenced by a file URI, so they keep
 * working after the original content-URI permission expires and allow the
 * favorited places to be shown fully OFFLINE.
 */
object ImageStore {

    /**
     * Copies the image behind [uri] into filesDir/images and returns a
     * "file://..." reference that can be persisted in the place JSON.
     */
    fun save(context: Context, uri: Uri): String {
        return try {
            val dir = File(context.filesDir, "images").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            "file://${file.absolutePath}"
        } catch (_: Exception) {
            "" // on failure the place simply falls back to the placeholder
        }
    }

    /**
     * Resolves a stored photo reference and shows it in [imageView].
     * Supported sources: file paths, "file://" URIs, content URIs and
     * drawable resource names. Falls back to a bundled illustration.
     */
    fun loadInto(context: Context, source: String?, imageView: ImageView) {
        var handled = false
        if (!source.isNullOrEmpty()) {
            try {
                when {
                    source.startsWith("file://") -> {
                        val file = File(source.removePrefix("file://"))
                        if (file.exists()) {
                            imageView.setImageURI(Uri.fromFile(file))
                            handled = true
                        }
                    }
                    source.startsWith("content://") -> {
                        imageView.setImageURI(Uri.parse(source))
                        handled = true
                    }
                    else -> {
                        // Seeded places store a drawable resource name.
                        val id = context.resources.getIdentifier(
                            source, "drawable", context.packageName
                        )
                        if (id != 0) {
                            imageView.setImageResource(id)
                            handled = true
                        }
                    }
                }
            } catch (_: Exception) { /* fall through to placeholder */ }
        }
        if (!handled) {
            imageView.setImageResource(R.drawable.photo_exhibition)
        }
    }
}
