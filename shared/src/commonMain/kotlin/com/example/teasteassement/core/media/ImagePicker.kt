package com.example.teasteassement.core.media

import androidx.compose.runtime.Composable

/** Opens the gallery or camera; the picked photo arrives as a compressed JPEG via the callback. */
interface ImagePickerLauncher {
    /** False on devices (and the iOS Simulator) without a camera. */
    val isCameraAvailable: Boolean

    fun pickFromGallery()

    /** Falls back to the gallery when no camera is available. */
    fun captureWithCamera()
}

/**
 * @param onImageSelected a JPEG at most [MAX_IMAGE_DIMENSION_PX] on its longest side and
 *   under [MAX_IMAGE_BYTES], or null if the user cancelled or the image couldn't be read.
 */
@Composable
expect fun rememberImagePickerLauncher(onImageSelected: (ByteArray?) -> Unit): ImagePickerLauncher

const val MAX_IMAGE_DIMENSION_PX = 1024
const val MAX_IMAGE_BYTES = 1_000_000
