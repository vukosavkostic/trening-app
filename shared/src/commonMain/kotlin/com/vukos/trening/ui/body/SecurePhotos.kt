package com.vukos.trening.ui.body

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.vukos.trening.data.BodyPhoto
import com.vukos.trening.platform.PhotoVault
import com.vukos.trening.platform.PickedImage
import com.vukos.trening.platform.SecureScreen
import com.vukos.trening.platform.decodeImage

/** Nova slika (jos nesifrovana, iz kamere/galerije) ili postojeca (desifruje se u memoriji). */
@Composable
fun PhotoContent(newImage: PickedImage?, existing: BodyPhoto?, scale: ContentScale, modifier: Modifier) {
    val path = existing?.localPath
    val bmp by produceState<ImageBitmap?>(null, newImage, path) {
        value = when {
            newImage != null -> decodeImage(newImage.bytes)
            path != null -> PhotoVault.load(path)
            else -> null
        }
    }
    bmp?.let { Image(it, null, contentScale = scale, modifier = modifier) }
}

/** Zabrani screenshot i pregled u "Recent apps" dok je ekran sa slikama otvoren. */
@Composable
fun SecureWindow() = SecureScreen()
