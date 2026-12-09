package app.lazydex.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import app.lazydex.R
import app.lazydex.data.coil.CoverModel
import app.lazydex.ui.theme.CoverPlaceholderColor
import app.lazydex.ui.theme.CoverPlaceholderOnBgColor
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

@Composable
fun CoverImage(
    coverImagePath: String,
    title: String,
    modifier: Modifier = Modifier,
    coverImageUrl: String? = null,
    shape: Shape = RoundedCornerShape(4.dp),
    isObscured: Boolean = false,
    requestSizePx: Int? = null,
) {
    val imageModel = remember(coverImagePath, coverImageUrl) {
        if (coverImagePath.isNotBlank() || !coverImageUrl.isNullOrBlank()) {
            CoverModel(
                url = coverImageUrl?.trim()?.takeIf { it.isNotBlank() },
                localPath = coverImagePath.trim().takeIf { it.isNotBlank() },
            )
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(CoverPlaceholderColor),
        contentAlignment = Alignment.Center
    ) {
        if (isObscured) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = "Adult Content Hidden",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(24.dp)
                )
            }
        } else if (imageModel != null) {
            val context = LocalContext.current
            val request = remember(imageModel, requestSizePx) {
                ImageRequest.Builder(context)
                    .data(imageModel)
                    .apply {
                        if (requestSizePx != null) {
                            size(requestSizePx)
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "Cover for $title",
                contentScale = ContentScale.Crop,
                error = painterResource(R.drawable.cover_error_vector),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                imageVector = ImageVector.vectorResource(R.drawable.cover_error_vector),
                contentDescription = "Cover for $title",
                modifier = Modifier.size(28.dp),
                colorFilter = ColorFilter.tint(CoverPlaceholderOnBgColor)
            )
        }
    }
}
