package app.lazydex.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.TaskAlt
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
    UserStatus.CURRENT -> Icons.Default.LocalLibrary
    UserStatus.PLANNING -> Icons.Default.BookmarkBorder
    UserStatus.COMPLETED -> Icons.Default.TaskAlt
    UserStatus.PAUSED -> Icons.Default.PauseCircle
    UserStatus.DROPPED -> Icons.Default.Cancel
    UserStatus.REPEATING -> Icons.Default.Repeat
}

fun UserStatus.color(): Color = when (this) {
    UserStatus.CURRENT -> StatusCurrent
    UserStatus.COMPLETED -> StatusCompleted
    UserStatus.PAUSED -> StatusPaused
    UserStatus.DROPPED -> StatusDropped
    UserStatus.PLANNING -> StatusPlanning
    UserStatus.REPEATING -> StatusRepeating
}
