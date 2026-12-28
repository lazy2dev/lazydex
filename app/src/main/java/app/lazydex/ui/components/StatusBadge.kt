package app.lazydex.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.lazydex.domain.model.UserStatus
import app.lazydex.ui.theme.StatusCompleted
import app.lazydex.ui.theme.StatusCurrent
import app.lazydex.ui.theme.StatusDropped
import app.lazydex.ui.theme.StatusPaused
import app.lazydex.ui.theme.StatusPlanning
import app.lazydex.ui.theme.StatusRepeating

fun UserStatus.icon(): ImageVector = when (this) {
    UserStatus.CURRENT -> Icons.Rounded.PlayCircle
    UserStatus.PLANNING -> Icons.Rounded.Bookmark
    UserStatus.COMPLETED -> Icons.Rounded.CheckCircle
    UserStatus.PAUSED -> Icons.Rounded.PauseCircle
    UserStatus.DROPPED -> Icons.Rounded.Cancel
    UserStatus.REPEATING -> Icons.Rounded.Repeat
}

fun UserStatus.color(): Color = when (this) {
    UserStatus.CURRENT -> StatusCurrent
    UserStatus.COMPLETED -> StatusCompleted
    UserStatus.PAUSED -> StatusPaused
    UserStatus.DROPPED -> StatusDropped
    UserStatus.PLANNING -> StatusPlanning
    UserStatus.REPEATING -> StatusRepeating
}
