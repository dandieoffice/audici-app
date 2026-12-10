package com.metrolist.android.utils

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

suspend fun shareImage(
    context: Context,
    image: ImageBitmap,
    chooserTitle: String,
): Boolean {
    val uri =
        withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File.createTempFile("image_", ".png", directory)
            try {
                file.outputStream().use { check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}

/** Simpan gambar PNG ke Pictures/Audici, mengikuti pola ArtistPhotoSaver. */
suspend fun saveImage(
    context: Context,
    image: ImageBitmap,
    fileName: String,
): Boolean =
    withContext(Dispatchers.IO) {
        val bitmap = image.asAndroidBitmap()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Tanpa izin penyimpanan, folder gambar khusus aplikasi yang dipakai.
            val directory =
                File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Audici").apply { mkdirs() }
            val target = File(directory, fileName)
            target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("image/png"), null)
            return@withContext true
        }
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Audici")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        try {
            resolver.openOutputStream(uri, "w")?.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                ?: error("Could not open image file")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
