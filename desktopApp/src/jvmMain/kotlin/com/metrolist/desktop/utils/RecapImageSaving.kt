package com.metrolist.desktop.utils

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.share
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.openFileSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Windows tidak punya lembar bagikan seperti Android, jadi kartu Recap Duo
// (persegi dan story) disimpan sebagai PNG lewat dialog berkas.
suspend fun saveRecapImage(image: ImageBitmap): Boolean {
    val bytes = withContext(Dispatchers.Default) {
        Image.makeFromBitmap(image.asSkiaBitmap()).use { skiaImage ->
            checkNotNull(skiaImage.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
        }
    }
    val story = image.height > image.width
    val destination =
        FileKit
            .openFileSaver(
                suggestedName = if (story) "audici-recap-duo-story" else "audici-recap-duo",
                defaultExtension = "png",
                allowedExtensions = setOf("png"),
                dialogSettings = FileKitDialogSettings(title = getString(Res.string.share)),
            )?.file ?: return false
    withContext(Dispatchers.IO) {
        val temporary = Files.createTempFile(destination.absoluteFile.parentFile.toPath(), ".audici-recap-", ".png")
        try {
            Files.write(temporary, bytes)
            Files.move(temporary, destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
    return true
}
