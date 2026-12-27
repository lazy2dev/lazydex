@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lazydex.R
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.settings.components.InfoWidget
import app.lazydex.ui.settings.components.ListPreferenceWidget
import app.lazydex.ui.settings.components.LocalHighlightKey
import app.lazydex.ui.settings.components.PreferenceGroupHeader
import app.lazydex.ui.settings.components.SwitchPreferenceWidget
import app.lazydex.ui.settings.components.TrackingPreferenceWidget
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

internal object TrackingPreferenceKeys {
    const val TRACK_ON_ADD = "Track on adding to library"
    const val AUTO_UPDATE_PROGRESS = "Update tracker on progress change"
    const val AUTO_UPDATE_COMPLETED = "Update tracker when marked completed"
    const val AUTO_SYNC_PROGRESS = "Auto sync progress from trackers"
    const val ANILIST = "AniList"
    const val BLUR_ADULT_COVERS = "Blur 18+ Adult Covers"
}

private const val ANILIST_CLIENT_ID = "46821"
private const val ANILIST_AUTH_URL =
    "https://anilist.co/api/v2/oauth/authorize?client_id=$ANILIST_CLIENT_ID&response_type=token"

@Composable
fun SettingsTrackingScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val tracking = uiState.tracking
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var wasLoggedIn by rememberSaveable { mutableStateOf(tracking.isLoggedIn) }

    // Sync state when returning from browser deep-link OAuth (lazydex://anilist-auth).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshTrackingState()
    }

    LaunchedEffect(tracking.isLoggedIn) {
        if (!wasLoggedIn && tracking.isLoggedIn) {
            if (showLoginDialog) {
                showLoginDialog = false
                viewModel.clearLoginError()
            }
            val label = tracking.username?.takeIf { it.isNotBlank() }?.let { "Logged in as $it" } ?: "Logged in to AniList"
            snackbarHostState.showSnackbar(
                message = label,
                duration = SnackbarDuration.Short,
            )
        }
        wasLoggedIn = tracking.isLoggedIn
    }

    if (showLoginDialog) {
        AniListLoginDialog(
            isLoggingIn = tracking.isLoggingIn,
            errorMessage = tracking.loginError,
            onDismissRequest = {
                if (!tracking.isLoggingIn) {
                    showLoginDialog = false
                    viewModel.clearLoginError()
                }
            },
            onConfirmLogin = { token ->
                viewModel.loginWithToken(token)
            }
        )
    }

    if (showLogoutDialog) {
        AniListLogoutDialog(
            username = tracking.username,
            onDismissRequest = { showLogoutDialog = false },
            onConfirmLogout = {
                viewModel.logoutAniList()
                showLogoutDialog = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = "Logged out from AniList",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        )
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Tracking",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        CompositionLocalProvider(LocalHighlightKey provides highlightKey) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
            ) {
                SwitchPreferenceWidget(
                    title = TrackingPreferenceKeys.TRACK_ON_ADD,
                    subtitle = "Automatically track items when added to library",
                    checked = tracking.trackOnAdd,
                    onCheckedChange = { viewModel.setTrackOnAdd(it) }
                )

                SwitchPreferenceWidget(
                    title = TrackingPreferenceKeys.AUTO_UPDATE_PROGRESS,
                    subtitle = "Sync latest chapter, episode, or volume progress to tracker",
                    checked = tracking.autoUpdateAfterReading,
                    onCheckedChange = { viewModel.setAutoUpdateAfterReading(it) }
                )

                ListPreferenceWidget(
                    title = TrackingPreferenceKeys.AUTO_UPDATE_COMPLETED,
                    value = tracking.autoUpdateOnMarkRead,
                    entries = mapOf(
                        "ALWAYS" to "Always",
                        "ASK" to "Ask every time",
                        "NEVER" to "Never"
                    ),
                    onValueChange = { viewModel.setAutoUpdateOnMarkRead(it) }
                )

                SwitchPreferenceWidget(
                    title = TrackingPreferenceKeys.AUTO_SYNC_PROGRESS,
                    subtitle = "Fetch latest progress from linked tracking services",
                    checked = tracking.autoSyncProgressFromTrackers,
                    onCheckedChange = { viewModel.setAutoSyncProgressFromTrackers(it) }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                PreferenceGroupHeader(title = "Services")

                TrackingPreferenceWidget(
                    title = TrackingPreferenceKeys.ANILIST,
                    subtitle = if (tracking.isLoggedIn) {
                        "Logged in as: ${tracking.username ?: "Unknown"}"
                    } else {
                        "Tap to connect AniList account"
                    },
                    checked = tracking.isLoggedIn,
                    logoResId = R.drawable.brand_anilist,
                    onClick = {
                        if (tracking.isLoggedIn) {
                            showLogoutDialog = true
                        } else {
                            viewModel.clearLoginError()
                            showLoginDialog = true
                        }
                    }
                )

                if (tracking.isLoggedIn) {
                    AniListImportCard(
                        isImporting = tracking.isSyncing,
                        syncCurrent = tracking.syncCurrent,
                        syncTotal = tracking.syncTotal,
                        syncMessage = tracking.syncMessage,
                        errorMessage = tracking.syncError,
                        onImportNow = { viewModel.syncAniList() }
                    )
                }

                InfoWidget(
                    text = "Connect AniList to synchronize progress, status, and scores for supported titles. Your local library always remains the primary copy."
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                PreferenceGroupHeader(title = "Content & privacy")

                SwitchPreferenceWidget(
                    title = TrackingPreferenceKeys.BLUR_ADULT_COVERS,
                    subtitle = "Obscure 18+ adult covers across library and details",
                    checked = tracking.blurAdultCovers,
                    onCheckedChange = { viewModel.setBlurAdultCovers(it) }
                )

                InfoWidget(
                    text = "Safe list import pulls your AniList items without overwriting existing local data."
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AniListImportCard(
    isImporting: Boolean,
    syncCurrent: Int,
    syncTotal: Int,
    errorMessage: String?,
    onImportNow: () -> Unit,
    modifier: Modifier = Modifier,
    syncMessage: String? = null
) {
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import from AniList",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pulls Anime, Manga & Novels into library without overwriting existing local data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onImportNow,
                    enabled = !isImporting
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Importing")
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Import Now")
                    }
                }
            }

            if (isImporting || syncTotal > 0) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(12.dp))

                val percent = if (syncTotal > 0) {
                    ((syncCurrent.toFloat() / syncTotal) * 100).toInt().coerceIn(0, 100)
                } else {
                    0
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusLabel = when {
                        isImporting && syncTotal == 0 -> syncMessage ?: "Connecting to AniList..."
                        isImporting -> "${syncMessage ?: "Importing items"}: $syncCurrent / $syncTotal items"
                        else -> "Last import completed: $syncCurrent / $syncTotal items"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isImporting && syncTotal == 0) "..." else "$percent%",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isImporting && syncTotal == 0) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                } else {
                    val progressFloat = if (syncTotal > 0) {
                        (syncCurrent.toFloat() / syncTotal).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    LinearProgressIndicator(
                        progress = { progressFloat },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onImportNow,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AniListLoginDialog(
    isLoggingIn: Boolean,
    errorMessage: String?,
    onDismissRequest: () -> Unit,
    onConfirmLogin: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var token by rememberSaveable { mutableStateOf("") }
    var hideToken by remember { mutableStateOf(true) }
    var browserError by remember { mutableStateOf<String?>(null) }

    val submitLogin: () -> Unit = {
        if (!isLoggingIn && token.isNotBlank()) {
            onConfirmLogin(token)
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = !isLoggingIn,
            dismissOnClickOutside = !isLoggingIn,
        ),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Log In with AniList",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismissRequest,
                    enabled = !isLoggingIn
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close"
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Authorize LazyDex on AniList in your browser, then copy and paste the generated access token below:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    enabled = !isLoggingIn,
                    onClick = {
                        browserError = null
                        openExternalUrl(
                            context = context,
                            url = ANILIST_AUTH_URL,
                            onError = {
                                browserError = "Unable to open browser."
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Open AniList Login in Browser")
                }

                if (browserError != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = browserError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val copied = copyToClipboardSafely(clipboardManager, ANILIST_AUTH_URL)
                                browserError = if (copied) "Login URL copied." else "Could not copy URL."
                            }
                        ) {
                            Text("Copy URL")
                        }
                    }
                }

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    enabled = !isLoggingIn,
                    label = { Text("AniList Access Token") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (hideToken) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitLogin() }
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = { hideToken = !hideToken },
                            enabled = !isLoggingIn
                        ) {
                            Icon(
                                imageVector = if (hideToken) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (hideToken) "Show token" else "Hide token"
                            )
                        }
                    },
                    isError = !errorMessage.isNullOrBlank()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = submitLogin,
                enabled = !isLoggingIn && token.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLoggingIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Logging In...")
                } else {
                    Text("Log In")
                }
            }
        }
    )
}

@Composable
private fun AniListLogoutDialog(
    username: String?,
    onDismissRequest: () -> Unit,
    onConfirmLogout: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = "Log out from AniList?",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = "Logged in as ${username ?: "AniList user"}. Local media items and tracking history will not be deleted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onDismissRequest
                ) {
                    Text(text = "Cancel")
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onConfirmLogout,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(text = "Log Out")
                }
            }
        }
    )
}
