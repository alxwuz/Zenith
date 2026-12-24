package com.etrisad.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

/** The app's own icon in its own shape, or a plain sign when the app is gone. */
@Composable
fun AppIcon(packageName: String, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val context = LocalContext.current
    SubcomposeAsyncImage(
        model = remember(packageName) { ImageRequest.Builder(context).data("app-icon://$packageName").build() },
        contentDescription = null,
        modifier = modifier,
        alpha = alpha,
        error = {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                ZenithIcon(ZenithIcons.Android, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
