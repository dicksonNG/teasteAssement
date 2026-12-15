package com.example.teasteassement.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.max

@Composable
actual fun rememberImagePickerLauncher(onImageSelected: (ByteArray?) -> Unit): ImagePickerLauncher {
    val callback by rememberUpdatedState(onImageSelected)
    // Delegates are weak references in UIKit: keep ours alive for the screen's lifetime.
    val delegate = remember { PickerDelegate() }
    delegate.onResult = { callback(it) }

    return remember {
        object : ImagePickerLauncher {
            override val isCameraAvailable: Boolean = UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera,
            )

            override fun pickFromGallery() =
                present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary)

            override fun captureWithCamera() = present(
                if (isCameraAvailable) {
                    UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                } else {
                    UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary // Simulator
                },
            )

            private fun present(sourceType: UIImagePickerControllerSourceType) {
                val picker = UIImagePickerController().apply {
                    this.sourceType = sourceType
                    this.delegate = delegate
                }
                topViewController()?.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

private class PickerDelegate : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    var onResult: ((ByteArray?) -> Unit)? = null

    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        onResult?.invoke(image?.let(::compressForUpload))
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onResult?.invoke(null)
    }
}

private fun topViewController(): UIViewController? {
    @Suppress("DEPRECATION")
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}

/** Redraws (which also applies orientation) at ≤1024 px, then JPEG-encodes under 1 MB. */
@OptIn(ExperimentalForeignApi::class)
private fun compressForUpload(image: UIImage): ByteArray? {
    val (width, height) = image.size.useContents { width to height }
    if (width <= 0.0 || height <= 0.0) return null
    val scale = minOf(1.0, MAX_IMAGE_DIMENSION_PX / max(width, height))
    val targetWidth = width * scale
    val targetHeight = height * scale

    UIGraphicsBeginImageContextWithOptions(CGSizeMake(targetWidth, targetHeight), false, 1.0)
    image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight))
    val resized = UIGraphicsGetImageFromCurrentImageContext() ?: image
    UIGraphicsEndImageContext()

    var quality = 0.85
    var data: NSData? = UIImageJPEGRepresentation(resized, quality)
    while (data != null && data.length.toLong() > MAX_IMAGE_BYTES && quality > 0.4) {
        quality -= 0.1
        data = UIImageJPEGRepresentation(resized, quality)
    }
    return data?.toByteArray()
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val result = ByteArray(length.toInt())
    if (result.isNotEmpty()) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return result
}
