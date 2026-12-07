package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.configureAppCheck
import com.example.data.firebase.RitimFirestoreRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutFromGoogle
import com.example.data.local.CloudBackupManager
import com.example.data.local.DeviceMediaPermissions
import com.example.data.local.LocalAppSettings
import com.example.data.local.LocalGuestRepository
import com.example.data.local.LocalMediaScanner
import com.example.data.local.LocalPreferencesStore
import com.example.data.local.MediaShareHelper
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UiState
import com.example.ui.ai.AiDjBottomSheet
import com.example.ui.auth.AuthScreen
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CategoryPickerSheet
import com.example.ui.components.CreateCategoryDialog
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.GlassMeshBackdrop
import com.example.ui.player.EqualizerBottomSheet
import com.example.ui.player.FullPlayerScreen
import com.example.ui.player.MiniPlayerBar
import com.example.ui.player.SleepTimerBottomSheet
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.CloudSyncScreen
import com.example.ui.screens.GroupedMediaScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.DynamicCoverPalette
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.ProvideAppLocale
import com.example.ui.theme.RitimTheme
import com.example.viewmodel.RitimViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_GROUPED_MEDIA = "grouped_media"
private const val ROUTE_PLAYLISTS = "playlists"
private const val ROUTE_RADIO = "radio"
private const val ROUTE_CLOUD = "cloud"
private const val ROUTE_APPEARANCE = "appearance"

private enum class RitimNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LIBRARY(ROUTE_LIBRARY, R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    PLAYLISTS(ROUTE_PLAYLISTS, R.string.nav_playlists, Icons.Rounded.QueueMusic, Icons.Outlined.QueueMusic),
    RADIO(ROUTE_RADIO, R.string.nav_radio, Icons.Rounded.Radio, Icons.Outlined.Radio),
    CLOUD(ROUTE_CLOUD, R.string.nav_cloud, Icons.Rounded.CloudSync, Icons.Outlined.CloudSync),
    APPEARANCE(ROUTE_APPEARANCE, R.string.nav_appearance, Icons.Rounded.Palette, Icons.Outlined.Palette)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            RitimRootApp()
        }
    }
}

@Composable
private fun RitimRootApp() {
    val context = LocalContext.current
    val rootScope = rememberCoroutineScope()
    val localPrefs = remember(context) { LocalPreferencesStore(context.applicationContext) }
    val loadedSettings by localPrefs.settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val effectiveSettings = loadedSettings ?: LocalAppSettings()

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var activeDynamicPalette by remember { mutableStateOf<DynamicCoverPalette?>(null) }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            localPrefs.saveGuestModeEnabled(false)
        }
    }

    ProvideAppLocale(languageOption = effectiveSettings.languageOption) {
        RitimTheme(
            themeOption = effectiveSettings.themeOption,
            fontOption = effectiveSettings.fontOption,
            dynamicCoverPalette = activeDynamicPalette,
            dynamicCoverEnabled = effectiveSettings.dynamicCoverTheme
        ) {
            val user = currentUser
            when {
                user != null -> {
                    key("auth_${user.uid}") {
                        RitimMainShell(
                            isGuest = false,
                            currentUserId = user.uid,
                            userDisplayName = user.displayName.orEmpty(),
                            userEmail = user.email.orEmpty(),
                            localPrefs = localPrefs,
                            onDynamicPaletteChanged = { activeDynamicPalette = it },
                            onExitGuestMode = { }
                        )
                    }
                }
                loadedSettings == null -> {
                    GlassMeshBackdrop(modifier = Modifier.fillMaxSize()) {}
                }
                loadedSettings?.guestModeEnabled == true -> {
                    key("guest_local") {
                        RitimMainShell(
                            isGuest = true,
                            currentUserId = LocalGuestRepository.GUEST_USER_ID,
                            userDisplayName = stringResource(id = R.string.auth_guest_user),
                            userEmail = stringResource(id = R.string.auth_local_session),
                            localPrefs = localPrefs,
                            onDynamicPaletteChanged = { activeDynamicPalette = it },
                            onExitGuestMode = {
                                rootScope.launch {
                                    localPrefs.saveGuestModeEnabled(false)
                                }
                            }
                        )
                    }
                }
                else -> {
                    activeDynamicPalette = null
                    AuthScreen(
                        activeLanguage = effectiveSettings.languageOption,
                        onSelectLanguage = { lang ->
                            rootScope.launch { localPrefs.saveLanguage(lang) }
                        },
                        onAuthSuccess = { },
                        onContinueAsGuest = {
                            rootScope.launch {
                                localPrefs.saveGuestModeEnabled(true)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RitimMainShell(
    isGuest: Boolean,
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    localPrefs: LocalPreferencesStore,
    onDynamicPaletteChanged: (DynamicCoverPalette?) -> Unit,
    onExitGuestMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModelKey = if (isGuest) "guest_local" else "auth_$currentUserId"
    val viewModel: RitimViewModel = viewModel(
        key = viewModelKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuest) {
                    RitimViewModel(
                        appContext = app,
                        repository = LocalGuestRepository(app),
                        localPrefs = localPrefs,
                        mediaScanner = LocalMediaScanner(app),
                        backupManager = CloudBackupManager(app),
                        shareHelper = MediaShareHelper(app),
                        currentUserId = currentUserId,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        isGuest = true,
                        guestMigrationSource = null
                    )
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    RitimViewModel(
                        appContext = app,
                        repository = RitimFirestoreRepository(db),
                        localPrefs = localPrefs,
                        mediaScanner = LocalMediaScanner(app),
                        backupManager = CloudBackupManager(app),
                        shareHelper = MediaShareHelper(app),
                        currentUserId = currentUserId,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        isGuest = false,
                        guestMigrationSource = LocalGuestRepository(app)
                    )
                }
            }
        }
    )

    val mediaState by viewModel.mediaItemsState.collectAsStateWithLifecycle()
    val filteredItems by viewModel.filteredMediaItems.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val customCategoriesState by viewModel.customCategoriesState.collectAsStateWithLifecycle()
    val customPlaylistsState by viewModel.customPlaylistsState.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylists.collectAsStateWithLifecycle()
    val localSettings by viewModel.localSettings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.mediaFilter.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val backupProgress by viewModel.backupProgress.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val waveformLevels by viewModel.waveformLevels.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val isFullPlayerOpen by viewModel.isFullPlayerOpen.collectAsStateWithLifecycle()
    val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()
    val filteredRadioStations by viewModel.filteredRadioStations.collectAsStateWithLifecycle()
    val isRefreshingRadio by viewModel.isRefreshingRadio.collectAsStateWithLifecycle()
    val radioSearchQuery by viewModel.radioSearchQuery.collectAsStateWithLifecycle()
    val selectedRadioCategory by viewModel.selectedRadioCategory.collectAsStateWithLifecycle()
    val selectedRadioLanguage by viewModel.selectedRadioLanguage.collectAsStateWithLifecycle()
    val dynamicCoverPalette by viewModel.dynamicCoverPalette.collectAsStateWithLifecycle()
    val mediaGroupingMode by viewModel.mediaGroupingMode.collectAsStateWithLifecycle()
    val mediaGroupsSearchQuery by viewModel.mediaGroupsSearchQuery.collectAsStateWithLifecycle()
    val groupedMediaCollections by viewModel.groupedMediaCollections.collectAsStateWithLifecycle()
    val lastMediaScanSummary by viewModel.lastMediaScanSummary.collectAsStateWithLifecycle()
    val aiForYouState by viewModel.aiForYouState.collectAsStateWithLifecycle()
    val listeningProfile by viewModel.listeningProfile.collectAsStateWithLifecycle()
    val aiMixState by viewModel.aiMixState.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()

    LaunchedEffect(dynamicCoverPalette) {
        onDynamicPaletteChanged(dynamicCoverPalette)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(playbackState.errorMessage) {
        val err = playbackState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.playerController.clearError()
        }
    }

    // --- DEVICE MEDIA PERMISSIONS & AUTOMATIC SCANNING ---
    var mediaAccessState by remember(context) {
        mutableStateOf(DeviceMediaPermissions.checkAccess(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val updated = DeviceMediaPermissions.checkAccess(context)
        mediaAccessState = updated
        if (updated.hasAnyAccess) {
            permissionDeniedOnce = false
            viewModel.syncDeviceMediaAutomatically(silent = false)
        } else {
            permissionDeniedOnce = true
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.library_permission_needed_body)
                )
            }
        }
    }

    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Playback continues either way; notification controls show when granted.
    }
    val ensureNotificationPermissionForPlayback: () -> Unit = {
        if (!askedNotificationPermission && !DeviceMediaPermissions.hasNotificationPermission(context)) {
            val notifPerm = DeviceMediaPermissions.notificationPermissionOrNull()
            if (notifPerm != null) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(notifPerm)
            }
        }
    }

    // Automatically request media permissions once on first entry, or scan immediately if already granted
    LaunchedEffect(Unit) {
        viewModel.playerController.ensurePlaybackServiceConnected()
        val persisted = localPrefs.settingsFlow.first()
        val currentAccess = DeviceMediaPermissions.checkAccess(context)
        mediaAccessState = currentAccess
        if (currentAccess.hasAnyAccess) {
            if (persisted.autoScanEnabled) {
                viewModel.syncDeviceMediaAutomatically(silent = true)
            }
        } else if (!persisted.hasAutoPromptedMediaPermission && persisted.autoScanEnabled) {
            viewModel.markAutoPromptedMediaPermission()
            mediaPermissionsLauncher.launch(DeviceMediaPermissions.requiredPermissions())
        }
    }

    // Re-check live permission state and refresh device media whenever returning to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, localSettings.autoScanEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = DeviceMediaPermissions.checkAccess(context)
                mediaAccessState = updated
                if (updated.hasAnyAccess && localSettings.autoScanEnabled) {
                    viewModel.syncDeviceMediaAutomatically(silent = true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val triggerAutoScanDevice: () -> Unit = {
        val currentAccess = DeviceMediaPermissions.checkAccess(context)
        mediaAccessState = currentAccess
        if (currentAccess.hasFullAccess) {
            viewModel.syncDeviceMediaAutomatically(silent = false)
        } else {
            viewModel.markAutoPromptedMediaPermission()
            mediaPermissionsLauncher.launch(DeviceMediaPermissions.requiredPermissions())
        }
    }

    // --- ACTIVITY RESULT LAUNCHERS (ZERO-PERMISSION PHOTO PICKER & SAF) ---
    val scanFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.onFolderTreeSelected(uri)
    }

    val pickLocalFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onMediaFilesPicked(uris, folderLabel = context.getString(R.string.action_pick_files))
        }
    }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onMediaFilesPicked(uris, folderLabel = context.getString(R.string.action_pick_video))
        }
    }

    val cloudBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.onCloudBackupFolderSelected(uri)
    }

    val singleFileBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) viewModel.completeSingleItemBackup(uri)
    }

    val exportCatalogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportFullCatalogBackup(uri)
    }

    val restoreCatalogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreCatalogBackup(uri)
    }

    val importFromCloudLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onMediaFilesPicked(
                uris = uris,
                folderLabel = context.getString(R.string.cloud_import_files),
                importedFromCloud = true
            )
        }
    }

    // --- MODAL SHEETS & DIALOGS STATE ---
    var itemForCategorySheet by remember { mutableStateOf<SyncedMediaItem?>(null) }
    var itemForPlaylistSheet by remember { mutableStateOf<SyncedMediaItem?>(null) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showAiDjSheet by remember { mutableStateOf(false) }
    var aiDjInitialTab by remember { mutableStateOf(0) }
    var isSigningInWithGoogle by remember { mutableStateOf(false) }

    val triggerGoogleUpgradeSignIn: () -> Unit = {
        if (!isSigningInWithGoogle) {
            isSigningInWithGoogle = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    isSigningInWithGoogle = false
                },
                onAuthError = { errMsg ->
                    isSigningInWithGoogle = false
                    scope.launch {
                        snackbarHostState.showSnackbar(errMsg)
                    }
                },
                onAuthCancelled = {
                    isSigningInWithGoogle = false
                }
            )
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIBRARY

    val allMediaItems = (mediaState as? UiState.Success)?.data.orEmpty()
    val customPlaylists = (customPlaylistsState as? UiState.Success)?.data.orEmpty()
    val customCategories = (customCategoriesState as? UiState.Success)?.data.orEmpty()
    val linkedFolders = remember(localSettings.linkedFolderUris) {
        localSettings.linkedFolderUris.map { it to viewModel.resolveFolderLabel(it) }
    }
    val cloudFolderLabel = remember(localSettings.cloudBackupFolderUri) {
        localSettings.cloudBackupFolderUri?.let { viewModel.resolveFolderLabel(it) }
    }

    val triggerSingleBackup: (SyncedMediaItem) -> Unit = { item ->
        val suggestedName = viewModel.prepareSingleItemBackup(item)
        singleFileBackupLauncher.launch(suggestedName)
    }

    val ritimColors = LocalRitimColors.current

    GlassMeshBackdrop(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                bottomBar = {
                    if (!useNavRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = playbackState.currentItem != null && !isFullPlayerOpen,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut()
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    sleepTimerState = sleepTimerState,
                                    waveformLevels = waveformLevels,
                                    thumbnailFile = playbackState.currentItem?.let { viewModel.getThumbnailFile(it.id) },
                                    onExpandClick = { viewModel.openFullPlayer() },
                                    onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                    onSkipNext = viewModel::skipNextTrackOrRadio
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ritimColors.sheetSurface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(ritimColors.glassBorder)
                                )
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    RitimNavTab.entries.forEach { tab ->
                                        val selected = currentRoute == tab.route ||
                                            (tab == RitimNavTab.LIBRARY && currentRoute == ROUTE_GROUPED_MEDIA)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (tab == RitimNavTab.LIBRARY && currentRoute == ROUTE_GROUPED_MEDIA) {
                                                    navController.popBackStack(ROUTE_LIBRARY, inclusive = false)
                                                } else if (!selected) {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(ROUTE_LIBRARY) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(id = tab.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(id = tab.labelRes),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = ritimColors.accentPill.copy(alpha = 0.14f),
                                                selectedIconColor = ritimColors.accentPill,
                                                selectedTextColor = ritimColors.onGlass,
                                                unselectedIconColor = ritimColors.onGlassMuted,
                                                unselectedTextColor = ritimColors.onGlassMuted
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = ritimColors.sheetSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            RitimNavTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab == RitimNavTab.LIBRARY && currentRoute == ROUTE_GROUPED_MEDIA)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == RitimNavTab.LIBRARY && currentRoute == ROUTE_GROUPED_MEDIA) {
                                            navController.popBackStack(ROUTE_LIBRARY, inclusive = false)
                                        } else if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo(ROUTE_LIBRARY) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(id = tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = tab.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        indicatorColor = ritimColors.accentPill.copy(alpha = 0.14f),
                                        selectedIconColor = ritimColors.accentPill,
                                        selectedTextColor = ritimColors.onGlass,
                                        unselectedIconColor = ritimColors.onGlassMuted,
                                        unselectedTextColor = ritimColors.onGlassMuted
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_LIBRARY
                                ) {
                                    composable(ROUTE_LIBRARY) {
                                        LibraryScreen(
                                            mediaState = mediaState,
                                            filteredItems = filteredItems,
                                            categories = categories,
                                            searchQuery = searchQuery,
                                            activeFilter = activeFilter,
                                            selectedCategoryId = selectedCategoryId,
                                            linkedFolders = linkedFolders,
                                            mediaAccessState = mediaAccessState,
                                            permissionDeniedOnce = permissionDeniedOnce,
                                            isScanning = isScanning,
                                            playbackState = playbackState,
                                            thumbnailProvider = { viewModel.getThumbnailFile(it) },
                                            onSearchQueryChange = viewModel::setSearchQuery,
                                            onFilterChange = viewModel::setMediaFilter,
                                            onCategorySelected = viewModel::setSelectedCategoryId,
                                            onCreateCategoryClick = { showCreateCategoryDialog = true },
                                            onAutoScanDeviceClick = triggerAutoScanDevice,
                                            onManagePartialVideosClick = {
                                                mediaPermissionsLauncher.launch(DeviceMediaPermissions.videoSelectionPermissions())
                                            },
                                            onOpenAppSettingsClick = { DeviceMediaPermissions.openAppSettings(context) },
                                            onScanFolderClick = { scanFolderLauncher.launch(null) },
                                            onPickFilesClick = { pickLocalFilesLauncher.launch(arrayOf("audio/*", "video/*")) },
                                            onPickVideosClick = {
                                                pickVideoLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                )
                                            },
                                            onRescanFoldersClick = { viewModel.refreshAllMediaSources(silent = false) },
                                            onRemoveLinkedFolder = viewModel::removeLinkedFolder,
                                            onOpenEqualizer = { showEqualizerSheet = true },
                                            onOpenCollections = {
                                                navController.navigate(ROUTE_GROUPED_MEDIA) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenAiDj = {
                                                aiDjInitialTab = 0
                                                showAiDjSheet = true
                                            },
                                            onPlayItem = {
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playMediaItem(it)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onShareItem = { viewModel.shareMediaItem(it) },
                                            onCategorizeItem = { itemForCategorySheet = it },
                                            onAddToPlaylist = { itemForPlaylistSheet = it },
                                            onBackupItem = triggerSingleBackup,
                                            onDeleteItem = viewModel::deleteMediaItem,
                                            bottomPadding = 20.dp
                                        )
                                    }

                                    composable(ROUTE_GROUPED_MEDIA) {
                                        GroupedMediaScreen(
                                            groups = groupedMediaCollections,
                                            allItemsCount = allMediaItems.size,
                                            groupingMode = mediaGroupingMode,
                                            searchQuery = mediaGroupsSearchQuery,
                                            categories = categories,
                                            isScanning = isScanning,
                                            lastScanSummary = lastMediaScanSummary,
                                            playbackState = playbackState,
                                            thumbnailProvider = { viewModel.getThumbnailFile(it) },
                                            onGroupingModeChange = viewModel::setMediaGroupingMode,
                                            onSearchQueryChange = viewModel::setMediaGroupsSearchQuery,
                                            onNavigateBack = { navController.popBackStack() },
                                            onRescanClick = { viewModel.refreshAllMediaSources(silent = false) },
                                            onScanFolderClick = { scanFolderLauncher.launch(null) },
                                            onPlayGroupQueue = { queue, shuffle ->
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playPlaylist(queue, shuffle)
                                            },
                                            onPlayItemInQueue = { item, queue ->
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playMediaItem(item, queue)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onShareItem = { viewModel.shareMediaItem(it) },
                                            onCategorizeItem = { itemForCategorySheet = it },
                                            onAddToPlaylist = { itemForPlaylistSheet = it },
                                            onBackupItem = triggerSingleBackup,
                                            onDeleteItem = viewModel::deleteMediaItem,
                                            bottomPadding = 20.dp
                                        )
                                    }

                                    composable(ROUTE_PLAYLISTS) {
                                        PlaylistsScreen(
                                            smartPlaylists = smartPlaylists,
                                            customPlaylistsState = customPlaylistsState,
                                            allMediaItems = allMediaItems,
                                            categories = categories,
                                            playbackState = playbackState,
                                            thumbnailProvider = { viewModel.getThumbnailFile(it) },
                                            aiForYouState = aiForYouState,
                                            listeningProfile = listeningProfile,
                                            onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                            onOpenAiDj = {
                                                aiDjInitialTab = 0
                                                showAiDjSheet = true
                                            },
                                            onSaveAiPlaylist = viewModel::saveAiForYouPlaylist,
                                            onDeletePlaylist = viewModel::deletePlaylist,
                                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                            onPlayQueue = { queue, shuffle ->
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playPlaylist(queue, shuffle)
                                            },
                                            onPlayItemInQueue = { item, queue ->
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playMediaItem(item, queue)
                                            },
                                            onSharePlaylist = viewModel::sharePlaylist,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onShareItem = { viewModel.shareMediaItem(it) },
                                            onCategorizeItem = { itemForCategorySheet = it },
                                            onAddToPlaylist = { itemForPlaylistSheet = it },
                                            onBackupItem = triggerSingleBackup,
                                            onDeleteItem = viewModel::deleteMediaItem,
                                            bottomPadding = 20.dp
                                        )
                                    }

                                    composable(ROUTE_RADIO) {
                                        RadioScreen(
                                            stations = filteredRadioStations,
                                            totalStationsCount = radioStations.size,
                                            favoriteRadioIds = localSettings.favoriteRadioIds,
                                            searchQuery = radioSearchQuery,
                                            selectedCategory = selectedRadioCategory,
                                            selectedLanguageFilter = selectedRadioLanguage,
                                            activeAppLanguage = localSettings.languageOption,
                                            isRefreshing = isRefreshingRadio,
                                            playbackState = playbackState,
                                            equalizerState = equalizerState,
                                            onSearchQueryChange = viewModel::setRadioSearchQuery,
                                            onCategorySelected = viewModel::setSelectedRadioCategory,
                                            onLanguageFilterSelected = viewModel::setSelectedRadioLanguage,
                                            onRefreshStations = { viewModel.refreshTurkishRadioStations(silent = false) },
                                            onPlayStation = { station ->
                                                ensureNotificationPermissionForPlayback()
                                                viewModel.playRadioStation(station)
                                            },
                                            onTogglePlayPause = viewModel.playerController::togglePlayPause,
                                            onSkipNextRadio = viewModel::skipNextTrackOrRadio,
                                            onSkipPreviousRadio = viewModel::skipPreviousTrackOrRadio,
                                            onToggleFavoriteRadio = viewModel::toggleFavoriteRadio,
                                            onShareRadio = viewModel::shareRadioStation,
                                            onOpenFullPlayer = viewModel::openFullPlayer,
                                            onOpenEqualizer = { showEqualizerSheet = true },
                                            bottomPadding = 20.dp
                                        )
                                    }

                                    composable(ROUTE_CLOUD) {
                                        CloudSyncScreen(
                                            isGuest = isGuest,
                                            isSigningInWithGoogle = isSigningInWithGoogle,
                                            userEmail = userEmail,
                                            userDisplayName = userDisplayName,
                                            preferredProvider = localSettings.preferredCloudProvider,
                                            cloudBackupFolderLabel = cloudFolderLabel,
                                            allMediaItems = allMediaItems,
                                            customPlaylistsCount = customPlaylists.size,
                                            customCategoriesCount = customCategories.size,
                                            backupProgress = backupProgress,
                                            onConnectGoogleAccountClick = triggerGoogleUpgradeSignIn,
                                            onSelectProvider = viewModel::selectPreferredCloudProvider,
                                            onSelectCloudFolderClick = { cloudBackupFolderLauncher.launch(null) },
                                            onBackupAllClick = viewModel::backupAllUnbackedItems,
                                            onExportCatalogClick = { exportCatalogLauncher.launch("music_player_backup.json") },
                                            onRestoreCatalogClick = { restoreCatalogLauncher.launch(arrayOf("application/json", "*/*")) },
                                            onImportFromCloudClick = { importFromCloudLauncher.launch(arrayOf("audio/*", "video/*")) },
                                            onBackupSingleItemClick = triggerSingleBackup,
                                            onSendItemToCloudAppClick = { viewModel.shareMediaItem(it, toCloudApp = true) },
                                            bottomPadding = 20.dp
                                        )
                                    }

                                    composable(ROUTE_APPEARANCE) {
                                        AppearanceScreen(
                                            isGuest = isGuest,
                                            isSigningInWithGoogle = isSigningInWithGoogle,
                                            activeTheme = localSettings.themeOption,
                                            activeFont = localSettings.fontOption,
                                            activeLanguage = localSettings.languageOption,
                                            autoScanEnabled = localSettings.autoScanEnabled,
                                            dynamicCoverTheme = localSettings.dynamicCoverTheme,
                                            dynamicPalette = dynamicCoverPalette,
                                            equalizerState = equalizerState,
                                            userDisplayName = userDisplayName,
                                            userEmail = userEmail,
                                            onSelectTheme = viewModel::selectTheme,
                                            onSelectFont = viewModel::selectFont,
                                            onSelectLanguage = viewModel::selectLanguage,
                                            onToggleAutoScan = viewModel::setAutoScanEnabled,
                                            onToggleDynamicCoverTheme = viewModel::setDynamicCoverThemeEnabled,
                                            onOpenEqualizer = { showEqualizerSheet = true },
                                            onOpenSystemEqualizer = { viewModel.launchExternalEqualizer(context) },
                                            onConnectGoogleAccountClick = triggerGoogleUpgradeSignIn,
                                            onExitGuestModeClick = {
                                                viewModel.playerController.pausePlayback()
                                                onExitGuestMode()
                                            },
                                            onSignOutClick = {
                                                viewModel.playerController.pausePlayback()
                                                signOutFromGoogle(credentialManager, scope)
                                            },
                                            bottomPadding = 20.dp
                                        )
                                    }
                                }
                            }

                            if (useNavRail && playbackState.currentItem != null && !isFullPlayerOpen) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    sleepTimerState = sleepTimerState,
                                    waveformLevels = waveformLevels,
                                    thumbnailFile = playbackState.currentItem?.let { viewModel.getThumbnailFile(it.id) },
                                    onExpandClick = { viewModel.openFullPlayer() },
                                    onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                    onSkipNext = viewModel::skipNextTrackOrRadio
                                )
                            }
                        }
                    }
                }
            }

            // Full-Screen Audio & Video Player Overlay
            AnimatedVisibility(
                visible = isFullPlayerOpen && playbackState.currentItem != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                val currentCat = categories.firstOrNull { it.id == playbackState.currentItem?.categoryId }
                FullPlayerScreen(
                    exoPlayer = viewModel.playerController.exoPlayer,
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    sleepTimerState = sleepTimerState,
                    waveformLevels = waveformLevels,
                    category = currentCat,
                    thumbnailProvider = { viewModel.getThumbnailFile(it) },
                    onClose = viewModel::closeFullPlayer,
                    onTogglePlayPause = viewModel.playerController::togglePlayPause,
                    onSkipNext = viewModel::skipNextTrackOrRadio,
                    onSkipPrevious = viewModel::skipPreviousTrackOrRadio,
                    onSwipeNext = viewModel::swipeNextTrackOrRadio,
                    onSwipePrevious = viewModel::swipePreviousTrackOrRadio,
                    onSeekTo = viewModel.playerController::seekTo,
                    onSeekBy = viewModel.playerController::seekBy,
                    onToggleShuffle = viewModel.playerController::toggleShuffle,
                    onCycleRepeat = viewModel.playerController::cycleRepeatMode,
                    onSpeedSelected = viewModel.playerController::setPlaybackSpeed,
                    onToggleFavorite = viewModel::toggleFavoriteActiveOrMedia,
                    onShare = viewModel::shareActiveOrMedia,
                    onBackup = triggerSingleBackup,
                    onCategorize = { itemForCategorySheet = it },
                    onAddToPlaylist = { itemForPlaylistSheet = it },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenAiDj = {
                        aiDjInitialTab = 2
                        showAiDjSheet = true
                    },
                    onRetryLyrics = viewModel::retryLyricsForCurrentTrack,
                    onSearchLyrics = viewModel::searchLyricsManuallyForCurrentTrack,
                    onQueueItemClick = { index ->
                        viewModel.playerController.playQueue(
                            items = playbackState.queue,
                            startIndex = index,
                            thumbnailResolver = { viewModel.getThumbnailFile(it) }
                        )
                    }
                )
            }
        }
    }

    // --- BOTTOM SHEETS & DIALOGS ---
    itemForCategorySheet?.let { targetItem ->
        CategoryPickerSheet(
            item = targetItem,
            categories = categories,
            onSelectCategory = { catId -> viewModel.assignCategory(targetItem, catId) },
            onCreateNewCategoryClick = { showCreateCategoryDialog = true },
            onDismiss = { itemForCategorySheet = null }
        )
    }

    itemForPlaylistSheet?.let { targetItem ->
        AddToPlaylistSheet(
            item = targetItem,
            playlists = customPlaylists,
            onAddToPlaylist = { pl -> viewModel.addTrackToPlaylist(pl, targetItem) },
            onCreatePlaylistClick = { showCreatePlaylistDialog = true },
            onDismiss = { itemForPlaylistSheet = null }
        )
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onCreate = { name, iconKey, hex -> viewModel.createCustomCategory(name, iconKey, hex) },
            onDismiss = { showCreateCategoryDialog = false }
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onCreate = { name, desc, hex -> viewModel.createPlaylist(name, desc, hex) },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    if (showEqualizerSheet) {
        EqualizerBottomSheet(
            eqState = equalizerState,
            onToggleEnabled = viewModel::setEqualizerEnabled,
            onSelectPreset = viewModel::applyEqualizerPreset,
            onBandLevelChange = viewModel::setEqualizerBandLevel,
            onBassBoostChange = viewModel::setBassBoostStrength,
            onOpenSystemEqualizer = { viewModel.launchExternalEqualizer(context) },
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            sleepTimerState = sleepTimerState,
            isLiveRadio = playbackState.isLiveStream,
            onStartCountdown = viewModel::startSleepTimer,
            onExtendMinutes = viewModel::extendSleepTimer,
            onStartEndOfTrack = viewModel::startEndOfTrackSleepTimer,
            onToggleFadeOut = viewModel::setSleepTimerFadeOut,
            onCancelTimer = viewModel::cancelSleepTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showAiDjSheet) {
        AiDjBottomSheet(
            forYouState = aiForYouState,
            listeningProfile = listeningProfile,
            mixState = aiMixState,
            chatState = aiChatState,
            libraryTrackCount = allMediaItems.size,
            currentTrackTitle = playbackState.currentItem?.title,
            thumbnailProvider = { viewModel.getThumbnailFile(it) },
            initialTab = aiDjInitialTab,
            onGenerateForYou = viewModel::generateAiForYouPlaylists,
            onPlayForYouPlaylist = { playlist ->
                ensureNotificationPermissionForPlayback()
                viewModel.playPlaylist(playlist.tracks, shuffle = false)
                showAiDjSheet = false
            },
            onSaveForYouPlaylist = viewModel::saveAiForYouPlaylist,
            onClearListeningHistory = viewModel::clearListeningHistory,
            onGenerateMix = viewModel::generateAiSmartMix,
            onPlayMix = { mix ->
                ensureNotificationPermissionForPlayback()
                viewModel.playPlaylist(mix.tracks, shuffle = false)
                showAiDjSheet = false
            },
            onSaveMixAsPlaylist = viewModel::saveAiMixAsPlaylist,
            onApplyEqPreset = viewModel::applyEqualizerPreset,
            onSendChat = viewModel::sendAiChatMessage,
            onRetryChat = viewModel::retryLastAiChat,
            onClearChat = viewModel::clearAiChat,
            onDismiss = { showAiDjSheet = false }
        )
    }
}
