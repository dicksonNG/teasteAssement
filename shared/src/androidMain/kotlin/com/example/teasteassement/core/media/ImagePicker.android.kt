package com.example.teasteassement.core.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
actual fun rememberImagePickerLauncher(onImageSelected: (ByteArray?) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onImageSelected)
    // Survives process death while the camera app is in front.
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun deliver(uri: Uri?) {
        if (uri == null) return callback(null)
        scope.launch {
            val jpeg = withContext(Dispatchers.Default) { compressForUpload(context, uri) }
            callback(jpeg)
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { deliver(it) }
    // TakePicture launches the system camera app, which needs no CAMERA permission
    // as long as this app doesn't declare it.
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        deliver(if (saved) pendingCameraUri?.let(Uri::parse) else null)
    }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }

    return remember(gallery, camera) {
        object : ImagePickerLauncher {
            override val isCameraAvailable: Boolean = hasCamera

            override fun pickFromGallery() {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }

            override fun captureWithCamera() {
                if (!hasCamera) return pickFromGallery()
                val uri = newCameraFileUri(context)
                pendingCameraUri = uri.toString()
                try {
                    camera.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    pickFromGallery()
                }
            }
        }
    }
}

private fun newCameraFileUri(context: Context): Uri {
    val dir = File(context.cacheDir, "menu_photos").apply { mkdirs() }
    // Keep only the latest capture to avoid filling the cache.
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "menu_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** Decodes (applying EXIF rotation), downsizes to ≤1024 px and JPEG-encodes under 1 MB. */
private fun compressForUpload(context: Context, uri: Uri): ByteArray? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val scale = minOf(1f, MAX_IMAGE_DIMENSION_PX.toFloat() / max(width, height))
        decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    var quality = 85
    var bytes: ByteArray
    do {
        bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
        quality -= 10
    } while (bytes.size > MAX_IMAGE_BYTES && quality >= 40)
    bitmap.recycle()
    bytes
} catch (_: Exception) {
    null
}
