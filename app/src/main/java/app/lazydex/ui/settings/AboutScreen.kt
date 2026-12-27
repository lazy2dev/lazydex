@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.BuildConfig
import app.lazydex.R
import app.lazydex.data.local.LazyDexDatabase
import app.lazydex.ui.components.AdaptiveSheet
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.settings.components.LocalHighlightKey
import app.lazydex.ui.settings.components.TextPreferenceWidget
import kotlinx.coroutines.launch

internal object AboutPreferenceKeys {
    const val VERSION = "Version"
    const val CHECK_FOR_UPDATES = "Check for updates"
    const val WHATS_NEW = "What's new"
    const val OPEN_SOURCE_LICENSES = "Open source licenses"
    const val PRIVACY_POLICY = "Privacy policy"
}

private const val GITHUB_REPO_URL = "https://github.com/lazy2dev/lazydex"
private const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases"
private const val GITHUB_COMMITS_URL = "$GITHUB_REPO_URL/commits"
private const val PRIVACY_POLICY_URL = "$GITHUB_REPO_URL/blob/dev/LICENSE"

@Immutable
internal data class OpenSourceLibrary(
    val name: String,
    val license: String,
    val url: String? = null,
)

/**
 * Shipped runtime (`implementation` / `api`) dependencies across `:app`, `:data`, `:domain`, and `:core:common`.
 * Excludes `testImplementation` and `androidTestImplementation` dependencies (e.g., JUnit, SQLite JDBC).
 */
internal val LAZYDEX_OPEN_SOURCE_LIBRARIES: List<OpenSourceLibrary> = listOf(
    OpenSourceLibrary(
        name = "AndroidX Activity Compose",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    OpenSourceLibrary(
        name = "AndroidX Core KTX",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/core",
    ),
    OpenSourceLibrary(
        name = "AndroidX Core SplashScreen",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/core",
    ),
    OpenSourceLibrary(
        name = "AndroidX DataStore Preferences",
        license = "Apache License 2.0",
        url = "https://developer.android.com/topic/libraries/architecture/datastore",
    ),
    OpenSourceLibrary(
        name = "AndroidX Lifecycle",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/lifecycle",
    ),
    OpenSourceLibrary(
        name = "AndroidX Navigation Compose",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/compose/navigation",
    ),
    OpenSourceLibrary(
        name = "AndroidX Palette",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/palette",
    ),
    OpenSourceLibrary(
        name = "AndroidX Security Crypto",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/security",
    ),
    OpenSourceLibrary(
        name = "AndroidX WorkManager",
        license = "Apache License 2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/work",
    ),
    OpenSourceLibrary(
        name = "Coil 3",
        license = "Apache License 2.0",
        url = "https://coil-kt.github.io/coil/",
    ),
    OpenSourceLibrary(
        name = "Jetpack Compose & Material 3",
        license = "Apache License 2.0",
        url = "https://developer.android.com/compose",
    ),
    OpenSourceLibrary(
        name = "Jsoup",
        license = "MIT License",
        url = "https://jsoup.org/",
    ),
    OpenSourceLibrary(
        name = "Koin",
        license = "Apache License 2.0",
        url = "https://insert-koin.io/",
    ),
    OpenSourceLibrary(
        name = "Kotlin Coroutines",
        license = "Apache License 2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    OpenSourceLibrary(
        name = "Kotlinx Serialization",
        license = "Apache License 2.0",
        url = "https://github.com/Kotlin/kotlinx.serialization",
    ),
    OpenSourceLibrary(
        name = "Material Icons Extended",
        license = "Apache License 2.0",
        url = "https://fonts.google.com/icons",
    ),
    OpenSourceLibrary(
        name = "OkHttp",
        license = "Apache License 2.0",
        url = "https://square.github.io/okhttp/",
    ),
    OpenSourceLibrary(
        name = "Room",
        license = "Apache License 2.0",
        url = "https://developer.android.com/training/data-storage/room",
    ),
)

internal fun buildDiagnosticsText(
    versionName: String,
    versionCode: Int,
    androidRelease: String,
    sdkInt: Int,
    manufacturer: String,
    model: String,
    dbVersion: Int,
): String = """
    App: LazyDex Beta v$versionName ($versionCode)
    Android: $androidRelease (API $sdkInt)
    Device: $manufacturer $model
    Database: v$dbVersion
""".trimIndent()

internal fun filterLibraries(
    libraries: List<OpenSourceLibrary>,
    query: String,
): List<OpenSourceLibrary> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return libraries
    return libraries.filter { lib ->
        lib.name.lowercase().contains(trimmed) ||
            lib.license.lowercase().contains(trimmed)
    }
}

internal fun launchExternalUrl(
    url: String,
    launch: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) {
        onError(url)
        return
    }
    runCatching { launch(trimmed) }
        .onFailure { onError(trimmed) }
}

internal fun openExternalUrl(
    context: Context,
    url: String,
    onError: (String) -> Unit,
) {
    launchExternalUrl(
        url = url,
        launch = { target ->
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
            context.startActivity(browserIntent)
        },
        onError = onError,
    )
}

internal fun copyToClipboardSafely(
    clipboardManager: ClipboardManager,
    text: String,
): Boolean = runCatching {
    clipboardManager.setText(AnnotatedString(text))
}.isSuccess

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
    databaseVersion: Int = LazyDexDatabase.SCHEMA_VERSION,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLicensesSheet by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val showCopyFallbackSnackbar: (SnackbarHostState, String) -> Unit = { host, url ->
        coroutineScope.launch {
            val result = host.showSnackbar(
                message = "Unable to open link",
                actionLabel = "Copy URL",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                if (!copyToClipboardSafely(clipboardManager, url)) {
                    host.showSnackbar("Could not copy URL")
                }
            }
        }
    }

    val openUrl: (String) -> Unit = { url ->
        openExternalUrl(
            context = context,
            url = url,
            onError = { failedUrl -> showCopyFallbackSnackbar(snackbarHostState, failedUrl) },
        )
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "About",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back",
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier,
    ) { innerPadding ->
        CompositionLocalProvider(LocalHighlightKey provides highlightKey) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LogoHeader(
                    appName = "LazyDex",
                    versionLabel = "Beta v${BuildConfig.VERSION_NAME}",
                )

                TextPreferenceWidget(
                    title = AboutPreferenceKeys.VERSION,
                    subtitle = "Beta v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Tap to copy diagnostics",
                    icon = Icons.Default.Info,
                    onClick = {
                        val diagnostics = buildDiagnosticsText(
                            versionName = BuildConfig.VERSION_NAME,
                            versionCode = BuildConfig.VERSION_CODE,
                            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
                            sdkInt = Build.VERSION.SDK_INT,
                            manufacturer = Build.MANUFACTURER ?: "Unknown",
                            model = Build.MODEL ?: "Unknown",
                            dbVersion = databaseVersion,
                        )
                        val copied = copyToClipboardSafely(clipboardManager, diagnostics)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (copied) "Diagnostics copied to clipboard" else "Could not copy diagnostics",
                            )
                        }
                    },
                )

                TextPreferenceWidget(
                    title = AboutPreferenceKeys.CHECK_FOR_UPDATES,
                    subtitle = "GitHub releases",
                    icon = Icons.Default.NewReleases,
                    onClick = { openUrl(GITHUB_RELEASES_URL) },
                )

                TextPreferenceWidget(
                    title = AboutPreferenceKeys.WHATS_NEW,
                    subtitle = "Recent commits & changelog",
                    icon = Icons.Default.History,
                    onClick = { openUrl(GITHUB_COMMITS_URL) },
                )

                TextPreferenceWidget(
                    title = AboutPreferenceKeys.OPEN_SOURCE_LICENSES,
                    subtitle = "Third-party libraries used in LazyDex",
                    icon = Icons.Default.Description,
                    onClick = { showLicensesSheet = true },
                )

                TextPreferenceWidget(
                    title = AboutPreferenceKeys.PRIVACY_POLICY,
                    subtitle = "Local-only storage & license statement",
                    icon = Icons.Default.Security,
                    onClick = { openUrl(PRIVACY_POLICY_URL) },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinkIcon(
                        label = "GitHub",
                        icon = Icons.Default.Code,
                        url = GITHUB_REPO_URL,
                        onOpenUrl = openUrl,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showLicensesSheet) {
        AdaptiveSheet(
            onDismissRequest = { showLicensesSheet = false },
        ) {
            OpenSourceLicensesSheet(
                onDismiss = { showLicensesSheet = false },
            )
        }
    }
}

/**
 * Komikku-aligned centered branding header with bottom divider.
 */
@Composable
private fun LogoHeader(
    appName: String,
    versionLabel: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "$appName logo",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = appName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = versionLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
    }
}

/**
 * Komikku 1:1 `LinkIcon` adapted to route through [onOpenUrl] for safe error handling.
 */
@Composable
private fun LinkIcon(
    label: String,
    icon: ImageVector,
    url: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        modifier = modifier.padding(4.dp),
        onClick = { onOpenUrl(url) },
    ) {
        Icon(
            imageVector = icon,
            tint = MaterialTheme.colorScheme.primary,
            contentDescription = label,
        )
    }
}

/**
 * In-place searchable open-source licenses sheet hosted inside [AdaptiveSheet].
 * Owns [searchQuery] internally so [AdaptiveSheet]'s `movableContentOf` never loses focus on typing,
 * and mounts its own [SnackbarHost] inside the modal overlay window.
 */
@Composable
private fun OpenSourceLicensesSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val localSnackbarHostState = remember { SnackbarHostState() }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredLibraries = remember(searchQuery) {
        filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, searchQuery)
    }

    val openSheetUrl: (String) -> Unit = { url ->
        openExternalUrl(
            context = context,
            url = url,
            onError = { failedUrl ->
                coroutineScope.launch {
                    val result = localSnackbarHostState.showSnackbar(
                        message = "Unable to open link",
                        actionLabel = "Copy URL",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        if (!copyToClipboardSafely(clipboardManager, failedUrl)) {
                            localSnackbarHostState.showSnackbar("Could not copy URL")
                        }
                    }
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = AboutPreferenceKeys.OPEN_SOURCE_LICENSES,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close licenses",
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search libraries...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )

            if (filteredLibraries.isEmpty()) {
                EmptyScreen(
                    message = "No matching libraries found",
                    actions = listOf(
                        EmptyScreenAction(
                            label = "Clear search",
                            icon = Icons.Outlined.Close,
                            onClick = { searchQuery = "" },
                        ),
                    ),
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 8.dp),
                ) {
                    items(
                        items = filteredLibraries,
                        key = { it.name },
                    ) { library ->
                        LicenseLibraryRow(
                            library = library,
                            onOpenUrl = openSheetUrl,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = localSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@Composable
private fun LicenseLibraryRow(
    library: OpenSourceLibrary,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetUrl = library.url?.takeIf { it.isNotBlank() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (targetUrl != null) {
                    Modifier.clickable { onOpenUrl(targetUrl) }
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = library.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = library.license,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (targetUrl != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open ${library.name} website",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
