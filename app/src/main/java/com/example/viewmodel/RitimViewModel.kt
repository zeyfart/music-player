package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaGroup
import com.example.data.MediaGroupingMode
import com.example.data.MediaRepository
import com.example.data.MediaScanSummary
import com.example.data.RitimDataRepository
import com.example.data.ai.AiChatMessage
import com.example.data.ai.AiChatUiState
import com.example.data.ai.AiCuratedMix
import com.example.data.ai.AiForYouPlaylist
import com.example.data.ai.AiForYouUiState
import com.example.data.ai.AiMixUiState
import com.example.data.ai.ListeningProfileSummary
import com.example.data.ai.RitimAiRepository
import com.example.data.local.BatchBackupProgress
import com.example.data.local.CloudBackupManager
import com.example.data.local.DeviceMediaPermissions
import com.example.data.local.ListeningHistoryEntry
import com.example.data.local.LocalAppSettings
import com.example.data.local.LocalGuestRepository
import com.example.data.local.LocalMediaScanner
import com.example.data.local.LocalPreferencesStore
import com.example.data.local.MediaShareHelper
import com.example.data.local.SmartPlaylistEngine
import com.example.data.lyrics.LyricsRepository
import com.example.data.lyrics.LyricsUiState
import com.example.data.model.CategoryOption
import com.example.data.model.CloudProvider
import com.example.data.model.DefaultCategories
import com.example.data.model.MediaCategory
import com.example.data.model.MediaType
import com.example.data.model.RadioCategory
import com.example.data.model.RadioStation
import com.example.data.model.SmartPlaylist
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UiState
import com.example.data.model.UserPlaylist
import com.example.data.model.UserPreferences
import com.example.data.radio.TurkishRadioRepository
import com.example.player.EqualizerPreset
import com.example.player.EqualizerUiState
import com.example.player.PlaybackUiState
import com.example.player.RitimPlayerController
import com.example.player.SleepTimerUiState
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.toArgb
import com.example.R
import com.example.ui.theme.AlbumColorExtractor
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.DynamicCoverPalette
import com.example.ui.theme.RitimThemeOption
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Locale

enum class LibraryMediaFilter(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    ALL(R.string.filter_all, "Tümü"),
    AUDIO(R.string.filter_music, "Müzikler"),
    VIDEO(R.string.filter_videos, "Videolar"),
    FAVORITES(R.string.filter_favorites, "Favoriler")
}

class RitimViewModel(
    private val appContext: Context,
    private val repository: RitimDataRepository,
    private val localPrefs: LocalPreferencesStore,
    private val mediaScanner: LocalMediaScanner,
    private val backupManager: CloudBackupManager,
    private val shareHelper: MediaShareHelper,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    val isGuest: Boolean = false,
    private val guestMigrationSource: LocalGuestRepository? = null,
    val mediaRepository: MediaRepository = MediaRepository(mediaScanner, repository)
) : ViewModel() {

    val playerController: RitimPlayerController = RitimPlayerController.getInstance(appContext)
    private val radioRepository = TurkishRadioRepository()
    private val lyricsRepository = LyricsRepository(appContext)
    private val aiRepository = RitimAiRepository()
    val lastMediaScanSummary: StateFlow<MediaScanSummary?> = mediaRepository.lastScanSummary

    val playbackState: StateFlow<PlaybackUiState> = playerController.playbackState
    val equalizerState: StateFlow<EqualizerUiState> = playerController.equalizerState
    val sleepTimerState: StateFlow<SleepTimerUiState> = playerController.sleepTimerState
    val waveformLevels: StateFlow<List<Float>> = playerController.waveformLevels

    private val _aiForYouState = MutableStateFlow<AiForYouUiState>(AiForYouUiState.Idle)
    val aiForYouState: StateFlow<AiForYouUiState> = _aiForYouState.asStateFlow()
    private var aiForYouJob: Job? = null

    private val _aiMixState = MutableStateFlow<AiMixUiState>(AiMixUiState.Idle)
    val aiMixState: StateFlow<AiMixUiState> = _aiMixState.asStateFlow()
    private var aiMixJob: Job? = null

    private val _aiChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Ready())
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()
    private var aiChatJob: Job? = null
    private var lastAiChatPrompt: String? = null

    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()
    private var lyricsFetchJob: Job? = null

    private val _dynamicCoverPalette = MutableStateFlow<DynamicCoverPalette?>(null)
    val dynamicCoverPalette: StateFlow<DynamicCoverPalette?> = _dynamicCoverPalette.asStateFlow()
    private var paletteExtractionJob: Job? = null

    // --- TWO-TIER FIRESTORE STREAMS WITH SAFE CANCELLATION UNWRAPPING ---

    val userPreferencesState: StateFlow<UiState<UserPreferences?>> =
        repository.observeUserPreferences(currentUserId)
            .map<UserPreferences?, UiState<UserPreferences?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user preferences", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Kullanıcı tercihleri yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customCategoriesState: StateFlow<UiState<List<MediaCategory>>> =
        repository.observeCategories(currentUserId)
            .map<List<MediaCategory>, UiState<List<MediaCategory>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing categories", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Kategoriler yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customPlaylistsState: StateFlow<UiState<List<UserPlaylist>>> =
        repository.observePlaylists(currentUserId)
            .map<List<UserPlaylist>, UiState<List<UserPlaylist>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing playlists", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Çalma listeleri yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val mediaItemsState: StateFlow<UiState<List<SyncedMediaItem>>> =
        mediaRepository.observeMediaItems(currentUserId)
            .map<List<SyncedMediaItem>, UiState<List<SyncedMediaItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing media items", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Medya kitaplığı yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val localSettings: StateFlow<LocalAppSettings> = localPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalAppSettings())

    // --- COMBINED DOMAIN VIEWS ---

    val allCategories: StateFlow<List<CategoryOption>> = customCategoriesState
        .map { state ->
            val custom = (state as? UiState.Success)?.data.orEmpty().map { cat ->
                CategoryOption(
                    id = cat.id,
                    name = cat.name,
                    iconKey = cat.iconKey,
                    colorHex = cat.colorHex,
                    custom = true
                )
            }
            DefaultCategories.builtIn + custom
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DefaultCategories.builtIn)

    val smartPlaylists: StateFlow<List<SmartPlaylist>> = combine(
        mediaItemsState,
        allCategories
    ) { itemsState, categories ->
        val items = (itemsState as? UiState.Success)?.data.orEmpty()
        SmartPlaylistEngine.generateSmartPlaylists(items, categories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val listeningProfile: StateFlow<ListeningProfileSummary> = combine(
        localSettings,
        mediaItemsState,
        allCategories
    ) { settings, itemsState, categories ->
        val items = (itemsState as? UiState.Success)?.data.orEmpty()
        val history = settings.listeningHistory
        val artistCounts = linkedMapOf<String, Int>()
        val genreCounts = linkedMapOf<String, Int>()

        history.forEachIndexed { idx, entry ->
            val weight = if (idx < 10) 2 else 1
            val artist = entry.artist.trim()
            if (artist.isNotBlank() && !artist.equals("<unknown>", ignoreCase = true)) {
                artistCounts[artist] = (artistCounts[artist] ?: 0) + weight
            }
            val genre = entry.genre.trim()
            if (genre.isNotBlank() && !genre.equals("<unknown>", ignoreCase = true)) {
                genreCounts[genre] = (genreCounts[genre] ?: 0) + weight
            }
        }

        items.forEach { item ->
            val weight = item.playCount.toInt().coerceAtLeast(0) + (if (item.favorite) 2 else 0)
            if (weight > 0) {
                val artist = item.artist.trim()
                if (artist.isNotBlank() && !artist.equals("<unknown>", ignoreCase = true)) {
                    artistCounts[artist] = (artistCounts[artist] ?: 0) + weight
                }
                val genre = item.resolvedGenre(categories).trim()
                if (genre.isNotBlank()) {
                    genreCounts[genre] = (genreCounts[genre] ?: 0) + weight
                }
            }
        }

        val totalPlays = maxOf(
            history.size,
            items.sumOf { it.playCount }.toInt()
        )
        ListeningProfileSummary(
            recentHistory = history,
            topArtists = artistCounts.entries.sortedByDescending { it.value }.take(5).map { it.key },
            topGenres = genreCounts.entries.sortedByDescending { it.value }.take(5).map { it.key },
            totalPlayCount = totalPlays,
            favoriteCount = items.count { it.favorite }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ListeningProfileSummary())

    // --- FILTER & TRANSIENT UI STATES ---

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _mediaFilter = MutableStateFlow(LibraryMediaFilter.ALL)
    val mediaFilter: StateFlow<LibraryMediaFilter> = _mediaFilter.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _backupProgress = MutableStateFlow<BatchBackupProgress?>(null)
    val backupProgress: StateFlow<BatchBackupProgress?> = _backupProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isFullPlayerOpen = MutableStateFlow(false)
    val isFullPlayerOpen: StateFlow<Boolean> = _isFullPlayerOpen.asStateFlow()

    private val _pendingSingleBackupItem = MutableStateFlow<SyncedMediaItem?>(null)
    val pendingSingleBackupItem: StateFlow<SyncedMediaItem?> = _pendingSingleBackupItem.asStateFlow()

    private val _mediaGroupingMode = MutableStateFlow(MediaGroupingMode.ARTIST)
    val mediaGroupingMode: StateFlow<MediaGroupingMode> = _mediaGroupingMode.asStateFlow()

    private val _mediaGroupsSearchQuery = MutableStateFlow("")
    val mediaGroupsSearchQuery: StateFlow<String> = _mediaGroupsSearchQuery.asStateFlow()

    val filteredMediaItems: StateFlow<List<SyncedMediaItem>> = combine(
        mediaItemsState,
        searchQuery,
        mediaFilter,
        selectedCategoryId
    ) { itemsState, query, filter, catId ->
        val items = (itemsState as? UiState.Success)?.data.orEmpty()
        val trimmedQuery = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                LibraryMediaFilter.ALL -> true
                LibraryMediaFilter.AUDIO -> item.resolvedMediaType() == MediaType.AUDIO
                LibraryMediaFilter.VIDEO -> item.resolvedMediaType() == MediaType.VIDEO
                LibraryMediaFilter.FAVORITES -> item.favorite
            }
            val matchesCategory = catId == null || item.categoryId == catId
            val matchesQuery = trimmedQuery.isEmpty() ||
                item.title.lowercase().contains(trimmedQuery) ||
                item.artist.lowercase().contains(trimmedQuery) ||
                item.album.lowercase().contains(trimmedQuery) ||
                item.genre.lowercase().contains(trimmedQuery) ||
                item.folderName.lowercase().contains(trimmedQuery)
            matchesFilter && matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val groupedMediaCollections: StateFlow<List<MediaGroup>> = combine(
        mediaItemsState,
        mediaGroupingMode,
        allCategories,
        mediaGroupsSearchQuery
    ) { itemsState, mode, categories, query ->
        val items = (itemsState as? UiState.Success)?.data.orEmpty()
        mediaRepository.groupMediaItems(
            items = items,
            mode = mode,
            categories = categories,
            query = query
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- WORLD RADIO STATE (18 LANGUAGES) ---

    private val _radioStations = MutableStateFlow(radioRepository.curatedWorldStations())
    val radioStations: StateFlow<List<RadioStation>> = _radioStations.asStateFlow()

    private val _isRefreshingRadio = MutableStateFlow(false)
    val isRefreshingRadio: StateFlow<Boolean> = _isRefreshingRadio.asStateFlow()

    private val _radioSearchQuery = MutableStateFlow("")
    val radioSearchQuery: StateFlow<String> = _radioSearchQuery.asStateFlow()

    private val _selectedRadioCategory = MutableStateFlow(RadioCategory.ALL)
    val selectedRadioCategory: StateFlow<RadioCategory> = _selectedRadioCategory.asStateFlow()

    private val _selectedRadioLanguage = MutableStateFlow<AppLanguageOption?>(null)
    val selectedRadioLanguage: StateFlow<AppLanguageOption?> = _selectedRadioLanguage.asStateFlow()

    private var userPinnedRadioLanguage = false
    private val enrichedLanguageCodes = mutableSetOf<String>()

    val filteredRadioStations: StateFlow<List<RadioStation>> = combine(
        radioStations,
        radioSearchQuery,
        selectedRadioCategory,
        selectedRadioLanguage,
        localSettings
    ) { stations, query, category, langFilter, settings ->
        val q = query.trim().lowercase()
        val favIds = settings.favoriteRadioIds
        stations.filter { station ->
            val matchesLang = langFilter == null ||
                station.languageCode.equals(langFilter.code, ignoreCase = true)
            val matchesCat = when (category) {
                RadioCategory.ALL -> true
                RadioCategory.FAVORITES -> station.id in favIds
                else -> station.category == category
            }
            val matchesQuery = q.isEmpty() ||
                station.name.lowercase().contains(q) ||
                station.slogan.lowercase().contains(q) ||
                station.cityOrFrequency.lowercase().contains(q) ||
                station.languageLabel.lowercase().contains(q) ||
                station.countryCode.lowercase().contains(q) ||
                station.category.labelTr.lowercase().contains(q)
            matchesLang && matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), radioRepository.curatedWorldStations())

    private val deviceScanMutex = Mutex()
    private var mediaObserverDebounceJob: Job? = null
    private var mediaStoreObserver: ContentObserver? = null

    init {
        playerController.setOnTrackStartedListener { item ->
            val isRadio = item.id.startsWith("radio_")
            val entry = ListeningHistoryEntry(
                itemId = item.id,
                title = item.title,
                artist = item.artist,
                album = item.album,
                genre = item.resolvedGenre(allCategories.value),
                categoryId = item.categoryId,
                isRadio = isRadio,
                playedAtEpochMs = System.currentTimeMillis()
            )
            viewModelScope.launch {
                localPrefs.recordListeningHistory(entry)
                if (!isRadio) {
                    repository.incrementPlayCount(currentUserId, item.id)
                }
            }
        }
        playerController.setOnSleepTimerFinishedListener {
            _statusMessage.value = localizedString(R.string.status_sleep_timer_finished)
        }
        initializeUserAndSync()
        registerDeviceMediaObserver()
        observePlaybackForLyrics()
        observePlaybackForDynamicTheme()
    }

    private fun observePlaybackForDynamicTheme() {
        viewModelScope.launch {
            combine(
                playbackState.map { state ->
                    Triple(
                        state.currentItem?.id,
                        state.activeRadioStation?.accentHex,
                        state.currentItem?.categoryId
                    )
                }.distinctUntilChanged(),
                localSettings.map { it.dynamicCoverTheme }.distinctUntilChanged()
            ) { trackInfo, dynamicEnabled ->
                trackInfo to dynamicEnabled
            }.collect { (trackInfo, dynamicEnabled) ->
                val (itemId, streamAccentHex, categoryId) = trackInfo
                paletteExtractionJob?.cancel()
                if (!dynamicEnabled || itemId == null) {
                    _dynamicCoverPalette.value = null
                    return@collect
                }
                paletteExtractionJob = viewModelScope.launch {
                    val thumbFile = if (!itemId.startsWith("radio_")) {
                        getThumbnailFile(itemId)
                    } else {
                        null
                    }
                    val categoryFallback = allCategories.value.firstOrNull { it.id == categoryId }?.colorHex
                    val extracted = AlbumColorExtractor.extractPalette(
                        sourceKey = itemId,
                        thumbnailFile = thumbFile,
                        fallbackAccentHex = streamAccentHex ?: categoryFallback
                    )
                    _dynamicCoverPalette.value = extracted
                }
            }
        }
    }

    private fun observePlaybackForLyrics() {
        viewModelScope.launch {
            playbackState
                .map { Triple(it.currentItem?.id, it.isLiveStream, it.currentItem) }
                .distinctUntilChanged { old, new -> old.first == new.first && old.second == new.second }
                .collect { (_, isLiveStream, item) ->
                    if (item == null || isLiveStream) {
                        lyricsFetchJob?.cancel()
                        _lyricsState.value = LyricsUiState.Idle
                    } else {
                        fetchLyricsInternal(item, forceRefresh = false)
                    }
                }
        }
    }

    private fun fetchLyricsInternal(item: SyncedMediaItem, forceRefresh: Boolean) {
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading(item.id)
            val result = lyricsRepository.fetchLyricsForTrack(item, forceRefresh = forceRefresh)
            if (playbackState.value.currentItem?.id == item.id && !playbackState.value.isLiveStream) {
                _lyricsState.value = result
            }
        }
    }

    fun retryLyricsForCurrentTrack() {
        val current = playbackState.value.currentItem ?: return
        if (playbackState.value.isLiveStream) return
        fetchLyricsInternal(current, forceRefresh = true)
    }

    fun searchLyricsManuallyForCurrentTrack(query: String) {
        val current = playbackState.value.currentItem ?: return
        if (playbackState.value.isLiveStream) return
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading(current.id)
            val result = lyricsRepository.searchLyricsManually(
                trackId = current.id,
                query = trimmed,
                targetDurationMs = playbackState.value.durationMs.takeIf { it > 0L } ?: current.durationMs
            )
            if (playbackState.value.currentItem?.id == current.id && !playbackState.value.isLiveStream) {
                _lyricsState.value = result
            }
        }
    }

    private fun initializeUserAndSync() {
        viewModelScope.launch {
            val local = localPrefs.settingsFlow.first()
            playerController.restoreEqualizerState(
                enabled = local.eqEnabled,
                preset = EqualizerPreset.fromName(local.eqPresetName),
                bandLevels = local.eqBandLevels,
                bassBoostStrength = local.eqBassBoost
            )
            if (!userPinnedRadioLanguage) {
                _selectedRadioLanguage.value = local.languageOption
            }
            refreshRadioStationsForLanguage(local.languageOption, silent = true)

            repository.ensureUserProfile(
                userId = currentUserId,
                displayName = if (isGuest) {
                    localizedString(R.string.auth_guest_user)
                } else {
                    userDisplayName.ifBlank { localizedString(R.string.auth_default_user) }
                },
                initialTheme = local.themeOption,
                initialFont = local.fontOption,
                dynamicCoverTheme = local.dynamicCoverTheme
            )

            // If a guest upgrades to Google Sign-In, seamlessly migrate local categories, playlists, and media records
            if (!isGuest && guestMigrationSource != null) {
                migrateGuestDataToCloud(guestMigrationSource)
            }

            // Sync remote theme/font/dynamicCover preferences down to local DataStore for authenticated accounts
            if (!isGuest) {
                launch {
                    userPreferencesState.collect { state ->
                        val prefs = (state as? UiState.Success)?.data ?: return@collect
                        localPrefs.saveTheme(RitimThemeOption.fromId(prefs.themeId))
                        localPrefs.saveFont(AppFontOption.fromId(prefs.fontId))
                        localPrefs.saveDynamicCoverTheme(prefs.dynamicCoverTheme)
                        localPrefs.savePreferredCloudProvider(CloudProvider.fromRaw(prefs.preferredCloudProvider))
                        localPrefs.saveAutoScanEnabled(prefs.autoScanEnabled)
                    }
                }
            }

            // Auto-pull device music/videos & linked folders on startup if enabled
            if (local.autoScanEnabled) {
                if (DeviceMediaPermissions.checkAccess(appContext).hasAnyAccess) {
                    syncDeviceMediaAutomatically(silent = true)
                }
                if (local.linkedFolderUris.isNotEmpty()) {
                    rescanAllLinkedFolders(silent = true)
                }
            }
        }
    }

    private fun registerDeviceMediaObserver() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                scheduleDebouncedDeviceSync()
            }
        }
        try {
            appContext.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            appContext.contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            mediaStoreObserver = observer
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register MediaStore ContentObserver", e)
        }
    }

    private fun scheduleDebouncedDeviceSync() {
        mediaObserverDebounceJob?.cancel()
        mediaObserverDebounceJob = viewModelScope.launch {
            delay(1500L)
            val settings = localPrefs.settingsFlow.first()
            if (settings.autoScanEnabled && DeviceMediaPermissions.checkAccess(appContext).hasAnyAccess) {
                syncDeviceMediaAutomatically(silent = true)
            }
        }
    }

    fun markAutoPromptedMediaPermission() {
        viewModelScope.launch {
            localPrefs.markAutoPromptedMediaPermission()
        }
    }

    fun syncDeviceMediaAutomatically(silent: Boolean = false) {
        viewModelScope.launch {
            val access = DeviceMediaPermissions.checkAccess(appContext)
            if (!access.hasAnyAccess) {
                if (!silent) {
                    _statusMessage.value = "Telefondaki müzik ve videoları çekmek için medya izni gerekli."
                }
                return@launch
            }
            if (deviceScanMutex.isLocked && silent) return@launch

            deviceScanMutex.withLock {
                _isScanning.value = true
                try {
                    val currentState = mediaItemsState.first { it !is UiState.Loading }
                    val existingItems = (currentState as? UiState.Success)?.data.orEmpty()

                    val outcomeResult = mediaRepository.scanDeviceStorageAndPopulate(
                        userId = currentUserId,
                        includeAudio = access.hasAudioAccess,
                        includeVideo = access.hasAnyVideoAccess,
                        existingItems = existingItems
                    )

                    outcomeResult.onSuccess { outcome ->
                        val summary = outcome.summary
                        if (summary.detectedAudioCount == 0 && summary.detectedVideoCount == 0) {
                            if (!silent) {
                                _statusMessage.value = "Telefon depolamasında henüz desteklenen müzik veya video dosyası bulunamadı."
                            }
                        } else if (outcome.alreadyUpToDate) {
                            if (!silent) {
                                _statusMessage.value = "Cihaz tarandı (${summary.detectedAudioCount} müzik, ${summary.detectedVideoCount} video) — kitaplığın zaten güncel."
                            }
                        } else {
                            val totalNew = summary.newAudioCount + summary.newVideoCount
                            if (!silent || totalNew > 0) {
                                _statusMessage.value = when {
                                    totalNew > 0 -> "Cihazdan otomatik çekildi: ${summary.newAudioCount} müzik, ${summary.newVideoCount} video."
                                    else -> "${summary.upsertedCount} medya dosyası güncellendi."
                                }
                            }
                        }
                    }.onFailure { err ->
                        if (!silent) {
                            _statusMessage.value = "Medya dosyaları eklenirken hata: ${err.localizedMessage ?: "Bilinmeyen hata"}"
                        }
                    }
                } finally {
                    _isScanning.value = false
                }
            }
        }
    }

    fun refreshAllMediaSources(silent: Boolean = false) {
        viewModelScope.launch {
            val access = DeviceMediaPermissions.checkAccess(appContext)
            val folders = localPrefs.settingsFlow.first().linkedFolderUris
            if (access.hasAnyAccess) {
                syncDeviceMediaAutomatically(silent = silent)
            }
            if (folders.isNotEmpty()) {
                rescanAllLinkedFolders(silent = access.hasAnyAccess || silent)
            } else if (!access.hasAnyAccess && !silent) {
                _statusMessage.value = "Önce medya izni ver veya 'Klasör Tara' ile klasör seç."
            }
        }
    }

    private suspend fun migrateGuestDataToCloud(guestSource: LocalGuestRepository) {
        val snapshot = guestSource.readGuestSnapshot()
        if (!snapshot.hasData()) return

        var allSucceeded = true
        val categoryIdMap = mutableMapOf<String, String>()

        snapshot.categories.forEach { cat ->
            val result = repository.createCategory(
                userId = currentUserId,
                name = cat.name,
                iconKey = cat.iconKey,
                colorHex = cat.colorHex
            )
            result.onSuccess { newId ->
                categoryIdMap[cat.id] = newId
            }.onFailure {
                allSucceeded = false
            }
        }

        snapshot.playlists.forEach { pl ->
            val result = repository.createPlaylist(
                userId = currentUserId,
                name = pl.name,
                description = pl.description,
                trackIds = pl.trackIds,
                accentHex = pl.accentHex
            )
            if (result.isFailure) allSucceeded = false
        }

        if (snapshot.items.isNotEmpty()) {
            val remappedItems = snapshot.items.map { item ->
                item.copy(
                    userId = currentUserId,
                    categoryId = categoryIdMap[item.categoryId] ?: item.categoryId
                )
            }
            val result = repository.upsertScannedMediaItems(currentUserId, remappedItems)
            if (result.isFailure) allSucceeded = false
        }

        if (allSucceeded) {
            guestSource.clearGuestStore()
            _statusMessage.value = "Misafir modundaki yerel kitaplığın Google hesabına aktarıldı."
        }
    }

    // --- LIBRARY & FILTER ACTIONS ---

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setMediaFilter(filter: LibraryMediaFilter) {
        _mediaFilter.value = filter
    }

    fun setSelectedCategoryId(categoryId: String?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun setMediaGroupingMode(mode: MediaGroupingMode) {
        _mediaGroupingMode.value = mode
    }

    fun setMediaGroupsSearchQuery(query: String) {
        _mediaGroupsSearchQuery.value = query
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun openFullPlayer() {
        if (playbackState.value.currentItem != null) {
            _isFullPlayerOpen.value = true
        }
    }

    fun closeFullPlayer() {
        _isFullPlayerOpen.value = false
    }

    fun getThumbnailFile(itemId: String): File? = mediaRepository.getCachedThumbnailFile(itemId)

    fun resolveFolderLabel(uriString: String): String = mediaRepository.resolveFolderDisplayName(uriString)

    // --- LOCAL FOLDER & FILE SCANNING ---

    fun onFolderTreeSelected(treeUri: Uri) {
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Some document providers grant temporary read access
            }
            localPrefs.addLinkedFolderUri(treeUri.toString())
            scanSingleFolderTree(treeUri)
        }
    }

    fun removeLinkedFolder(uriString: String) {
        viewModelScope.launch {
            localPrefs.removeLinkedFolderUri(uriString)
            _statusMessage.value = "Klasör otomatik tarama listesinden kaldırıldı."
        }
    }

    fun rescanAllLinkedFolders(silent: Boolean = false) {
        viewModelScope.launch {
            val folders = localPrefs.settingsFlow.first().linkedFolderUris
            if (folders.isEmpty()) {
                if (!silent) {
                    _statusMessage.value = "Önce 'Klasör Tara' ile cihazından bir müzik veya video klasörü seç."
                }
                return@launch
            }
            _isScanning.value = true
            var totalAdded = 0
            for (uriStr in folders) {
                mediaRepository.scanFolderAndPopulate(currentUserId, Uri.parse(uriStr))
                    .onSuccess { outcome -> totalAdded += outcome.summary.upsertedCount }
            }
            _isScanning.value = false
            if (!silent) {
                _statusMessage.value = if (totalAdded > 0) {
                    "$totalAdded medya dosyası tarandı ve akıllı listeler güncellendi."
                } else {
                    "Seçili klasörlerde yeni ses veya video dosyası bulunamadı."
                }
            }
        }
    }

    private suspend fun scanSingleFolderTree(treeUri: Uri) {
        _isScanning.value = true
        val populateResult = mediaRepository.scanFolderAndPopulate(currentUserId, treeUri)
        _isScanning.value = false
        populateResult.onSuccess { outcome ->
            val summary = outcome.summary
            if (summary.upsertedCount == 0 && summary.detectedAudioCount == 0 && summary.detectedVideoCount == 0) {
                _statusMessage.value = "'${summary.sourceName}' içinde desteklenen MP3/ses veya video dosyası bulunamadı."
            } else {
                _statusMessage.value = if (isGuest) {
                    "'${summary.sourceName}' tarandı: ${summary.detectedAudioCount} müzik, ${summary.detectedVideoCount} video (${summary.upsertedCount} yerel kitaplığa eklendi)."
                } else {
                    "'${summary.sourceName}' tarandı: ${summary.detectedAudioCount} müzik, ${summary.detectedVideoCount} video (${summary.upsertedCount} senkronize edildi)."
                }
            }
        }.onFailure { err ->
            val prefix = if (isGuest) "Yerel kayıt başarısız" else "Bulut senkronizasyonu başarısız"
            _statusMessage.value = "$prefix: ${err.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }

    fun onMediaFilesPicked(
        uris: List<Uri>,
        folderLabel: String = "Seçilen Medyalar",
        importedFromCloud: Boolean = false
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanning.value = true
            uris.forEach { uri ->
                try {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                    // Photo Picker URIs are valid for the session even without persistable permission
                }
            }
            val provider = if (importedFromCloud) {
                backupManager.detectProviderFromUri(uris.first(), localSettings.value.preferredCloudProvider)
            } else {
                CloudProvider.NONE
            }
            val populateResult = mediaRepository.importUrisAndPopulate(
                userId = currentUserId,
                uris = uris,
                folderLabel = folderLabel,
                cloudProvider = provider
            )
            _isScanning.value = false
            populateResult.onSuccess { outcome ->
                val summary = outcome.summary
                if (summary.upsertedCount == 0 && summary.detectedAudioCount == 0 && summary.detectedVideoCount == 0) {
                    _statusMessage.value = "Seçilen dosyalardan geçerli ses veya video okunamadı."
                } else {
                    _statusMessage.value = if (importedFromCloud) {
                        "${summary.upsertedCount} dosya ${provider.displayName} üzerinden kitaplığına eklendi."
                    } else {
                        "${summary.upsertedCount} medya dosyası eklendi (${summary.detectedAudioCount} müzik, ${summary.detectedVideoCount} video)."
                    }
                }
            }.onFailure { err ->
                _statusMessage.value = "Dosyalar eklenirken hata: ${err.localizedMessage ?: "Bilinmeyen hata"}"
            }
        }
    }

    // --- PLAYBACK, LIVE RADIO & EQUALIZER ACTIONS ---

    fun playMediaItem(item: SyncedMediaItem, sourceList: List<SyncedMediaItem>? = null) {
        val queue = sourceList ?: filteredMediaItems.value
        playerController.playSingleItem(
            item = item,
            contextQueue = queue,
            thumbnailResolver = { getThumbnailFile(it) }
        )
        if (item.resolvedMediaType() == MediaType.VIDEO && item.hasPlayableLocalUri()) {
            _isFullPlayerOpen.value = true
        }
    }

    fun playPlaylist(items: List<SyncedMediaItem>, shuffle: Boolean = false) {
        playerController.playQueue(
            items = items,
            startIndex = 0,
            shuffle = shuffle,
            thumbnailResolver = { getThumbnailFile(it) }
        )
        if (items.firstOrNull()?.resolvedMediaType() == MediaType.VIDEO) {
            _isFullPlayerOpen.value = true
        }
    }

    fun setRadioSearchQuery(query: String) {
        _radioSearchQuery.value = query
    }

    fun setSelectedRadioCategory(category: RadioCategory) {
        _selectedRadioCategory.value = category
    }

    fun setSelectedRadioLanguage(languageOption: AppLanguageOption?) {
        userPinnedRadioLanguage = true
        _selectedRadioLanguage.value = languageOption
        if (languageOption != null && languageOption.code !in enrichedLanguageCodes) {
            refreshRadioStationsForLanguage(languageOption, silent = true)
        }
    }

    fun refreshTurkishRadioStations(silent: Boolean = false) {
        val targetLang = _selectedRadioLanguage.value ?: localSettings.value.languageOption
        refreshRadioStationsForLanguage(targetLang, silent = silent)
    }

    fun refreshRadioStationsForLanguage(languageOption: AppLanguageOption, silent: Boolean = false) {
        viewModelScope.launch {
            _isRefreshingRadio.value = true
            radioRepository.fetchEnrichedStationsForLanguage(languageOption)
                .onSuccess { mergedForLang ->
                    enrichedLanguageCodes.add(languageOption.code)
                    val others = _radioStations.value.filterNot {
                        it.languageCode.equals(languageOption.code, ignoreCase = true)
                    }
                    _radioStations.value = mergedForLang + others
                    if (!silent) {
                        _statusMessage.value = localizedString(
                            R.string.radio_refreshed_status,
                            mergedForLang.size,
                            languageOption.nativeName
                        )
                    }
                }
                .onFailure {
                    if (!silent) {
                        _statusMessage.value = localizedString(R.string.radio_refresh_fallback_status)
                    }
                }
            _isRefreshingRadio.value = false
        }
    }

    fun playRadioStation(station: RadioStation) {
        val favIds = localSettings.value.favoriteRadioIds
        val list = filteredRadioStations.value.ifEmpty { radioStations.value }
        playerController.playRadioStation(
            station = station,
            stationList = list,
            isFavorite = station.id in favIds
        )
    }

    fun toggleFavoriteRadio(station: RadioStation) {
        viewModelScope.launch {
            val wasFav = station.id in localSettings.value.favoriteRadioIds
            localPrefs.toggleFavoriteRadio(station.id)
            playerController.updateActiveRadioFavorite(station.id, !wasFav)
        }
    }

    fun skipNextTrackOrRadio() {
        playerController.skipNext(
            favoriteRadioIds = localSettings.value.favoriteRadioIds
        )
    }

    fun skipPreviousTrackOrRadio() {
        playerController.skipPrevious(
            favoriteRadioIds = localSettings.value.favoriteRadioIds
        )
    }

    fun swipeNextTrackOrRadio() {
        playerController.skipNext(
            favoriteRadioIds = localSettings.value.favoriteRadioIds,
            wrapAround = true
        )
    }

    fun swipePreviousTrackOrRadio() {
        playerController.skipPrevious(
            favoriteRadioIds = localSettings.value.favoriteRadioIds,
            forceTrackChange = true
        )
    }

    fun shareRadioStation(station: RadioStation) {
        shareHelper.shareRadioStation(station)
            .onFailure { err ->
                _statusMessage.value = "Radyo paylaşılamadı: ${err.localizedMessage}"
            }
    }

    fun toggleFavoriteActiveOrMedia(item: SyncedMediaItem) {
        val activeRadio = playbackState.value.activeRadioStation
        if (playbackState.value.isLiveRadio && activeRadio != null && item.id == "radio_${activeRadio.id}") {
            toggleFavoriteRadio(activeRadio)
        } else {
            toggleFavorite(item)
        }
    }

    fun shareActiveOrMedia(item: SyncedMediaItem) {
        val activeRadio = playbackState.value.activeRadioStation
        if (playbackState.value.isLiveRadio && activeRadio != null && item.id == "radio_${activeRadio.id}") {
            shareRadioStation(activeRadio)
        } else {
            shareMediaItem(item)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        playerController.setEqualizerEnabled(enabled)
        persistCurrentEqualizerState()
    }

    fun applyEqualizerPreset(preset: EqualizerPreset) {
        playerController.applyEqualizerPreset(preset)
        persistCurrentEqualizerState()
    }

    fun setEqualizerBandLevel(bandIndex: Int, normalizedLevel: Float) {
        playerController.setEqualizerBandLevel(bandIndex, normalizedLevel)
        persistCurrentEqualizerState()
    }

    fun setBassBoostStrength(strength: Float) {
        playerController.setBassBoostStrength(strength)
        persistCurrentEqualizerState()
    }

    private fun persistCurrentEqualizerState() {
        val current = equalizerState.value
        viewModelScope.launch {
            localPrefs.saveEqualizerSettings(
                enabled = current.enabled,
                presetName = current.activePreset.name,
                bandLevels = current.bands.map { it.normalizedLevel },
                bassBoost = current.bassBoostStrength
            )
        }
    }

    fun startSleepTimer(durationMinutes: Int) {
        val safeMinutes = durationMinutes.coerceIn(1, 240)
        playerController.startSleepTimer(safeMinutes)
        _statusMessage.value = localizedString(R.string.status_sleep_timer_set, safeMinutes)
    }

    fun extendSleepTimer(additionalMinutes: Int) {
        playerController.extendSleepTimer(additionalMinutes)
        _statusMessage.value = localizedString(R.string.status_sleep_timer_extended, additionalMinutes)
    }

    fun startEndOfTrackSleepTimer() {
        if (playbackState.value.isLiveStream) return
        playerController.startEndOfTrackSleepTimer()
        _statusMessage.value = localizedString(R.string.status_sleep_timer_end_of_track)
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        playerController.setSleepTimerFadeOut(enabled)
    }

    fun cancelSleepTimer() {
        playerController.cancelSleepTimer()
        _statusMessage.value = localizedString(R.string.status_sleep_timer_cancelled)
    }

    fun launchExternalEqualizer(activityContext: Context) {
        val opened = playerController.openSystemEqualizer(activityContext)
        if (!opened) {
            _statusMessage.value = "Cihazda harici sistem ekolayzer uygulaması bulunamadı; Music Player dahili ekolayzeri aktif olarak kullanılabilir."
        }
    }

    // --- CATEGORIZATION & FAVORITES ---

    fun assignCategory(item: SyncedMediaItem, categoryId: String) {
        viewModelScope.launch {
            repository.updateMediaCategory(currentUserId, item.id, categoryId)
                .onSuccess {
                    val updated = item.copy(categoryId = categoryId)
                    playerController.updateMetadataInQueue(updated)
                    val catName = allCategories.value.firstOrNull { it.id == categoryId }?.name ?: "Kategori"
                    _statusMessage.value = "'${item.title}' -> $catName kategorisine taşındı."
                }
                .onFailure { err ->
                    _statusMessage.value = "Kategori güncellenemedi: ${err.localizedMessage}"
                }
        }
    }

    fun toggleFavorite(item: SyncedMediaItem) {
        viewModelScope.launch {
            val nextFav = !item.favorite
            repository.toggleFavorite(currentUserId, item.id, nextFav)
                .onSuccess {
                    playerController.updateMetadataInQueue(item.copy(favorite = nextFav))
                }
                .onFailure { err ->
                    _statusMessage.value = "Favori durumu güncellenemedi: ${err.localizedMessage}"
                }
        }
    }

    fun createCustomCategory(name: String, iconKey: String, colorHex: String) {
        viewModelScope.launch {
            repository.createCategory(currentUserId, name, iconKey, colorHex)
                .onSuccess {
                    _statusMessage.value = if (isGuest) {
                        "'$name' kategorisi oluşturuldu."
                    } else {
                        "'$name' kategorisi oluşturuldu ve buluta senkronize edildi."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Kategori oluşturulamadı."
                }
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(currentUserId, categoryId)
                .onSuccess {
                    if (_selectedCategoryId.value == categoryId) {
                        _selectedCategoryId.value = null
                    }
                    _statusMessage.value = "Özel kategori silindi."
                }
                .onFailure { err ->
                    _statusMessage.value = "Kategori silinemedi: ${err.localizedMessage}"
                }
        }
    }

    fun deleteMediaItem(item: SyncedMediaItem) {
        viewModelScope.launch {
            repository.deleteMediaItem(currentUserId, item.id)
                .onSuccess {
                    _statusMessage.value = "'${item.title}' kitaplıktan kaldırıldı."
                }
                .onFailure { err ->
                    _statusMessage.value = "Öğe kaldırılamadı: ${err.localizedMessage}"
                }
        }
    }

    // --- CUSTOM PLAYLISTS ---

    fun createPlaylist(name: String, description: String, accentHex: String, initialTrackIds: List<String> = emptyList()) {
        viewModelScope.launch {
            repository.createPlaylist(currentUserId, name, description, initialTrackIds, accentHex)
                .onSuccess {
                    _statusMessage.value = "'$name' çalma listesi oluşturuldu."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Çalma listesi oluşturulamadı."
                }
        }
    }

    fun addTrackToPlaylist(playlist: UserPlaylist, item: SyncedMediaItem) {
        viewModelScope.launch {
            val nextIds = (playlist.trackIds + item.id).distinct()
            repository.updatePlaylistTracks(currentUserId, playlist.id, nextIds)
                .onSuccess {
                    _statusMessage.value = "'${item.title}' -> '${playlist.name}' listesine eklendi."
                }
                .onFailure { err ->
                    _statusMessage.value = "Listeye eklenemedi: ${err.localizedMessage}"
                }
        }
    }

    fun removeTrackFromPlaylist(playlist: UserPlaylist, trackId: String) {
        viewModelScope.launch {
            val nextIds = playlist.trackIds.filterNot { it == trackId }
            repository.updatePlaylistTracks(currentUserId, playlist.id, nextIds)
                .onFailure { err ->
                    _statusMessage.value = "Liste güncellenemedi: ${err.localizedMessage}"
                }
        }
    }

    fun deletePlaylist(playlist: UserPlaylist) {
        viewModelScope.launch {
            repository.deletePlaylist(currentUserId, playlist.id)
                .onSuccess {
                    _statusMessage.value = "'${playlist.name}' silindi."
                }
                .onFailure { err ->
                    _statusMessage.value = "Liste silinemedi: ${err.localizedMessage}"
                }
        }
    }

    // --- SHARING ---

    fun shareMediaItem(item: SyncedMediaItem, toCloudApp: Boolean = false) {
        viewModelScope.launch {
            val catName = allCategories.value.firstOrNull { it.id == item.categoryId }?.name ?: "Genel"
            shareHelper.shareMediaItem(item, catName, preferCloudUploadTitle = toCloudApp)
                .onFailure { err ->
                    _statusMessage.value = "Paylaşım başlatılamadı: ${err.localizedMessage}"
                }
        }
    }

    fun sharePlaylist(title: String, items: List<SyncedMediaItem>) {
        if (items.isEmpty()) {
            _statusMessage.value = "Boş çalma listesi paylaşılamaz."
            return
        }
        shareHelper.sharePlaylistSummary(title, items)
            .onFailure { err ->
                _statusMessage.value = "Liste paylaşılamadı: ${err.localizedMessage}"
            }
    }

    // --- CLOUD BACKUP & RESTORE (GOOGLE DRIVE / DROPBOX / ONEDRIVE VIA SAF + FIRESTORE) ---

    fun prepareSingleItemBackup(item: SyncedMediaItem): String {
        _pendingSingleBackupItem.value = item
        return backupManager.buildBackupFileName(item)
    }

    fun completeSingleItemBackup(destinationUri: Uri) {
        val item = _pendingSingleBackupItem.value ?: return
        _pendingSingleBackupItem.value = null
        val localUri = item.localUri
        if (localUri.isNullOrBlank()) {
            _statusMessage.value = "Bu öğenin cihazda yerel dosyası yok."
            return
        }
        viewModelScope.launch {
            _backupProgress.value = BatchBackupProgress(0, 1, item.title)
            val copyResult = backupManager.copyMediaToDocumentUri(localUri, destinationUri)
            _backupProgress.value = null
            copyResult.onSuccess { savedPath ->
                val provider = backupManager.detectProviderFromUri(
                    destinationUri,
                    localSettings.value.preferredCloudProvider
                )
                repository.recordCloudBackup(currentUserId, item.id, provider, savedPath)
                    .onSuccess {
                        _statusMessage.value = "'${item.title}' ${provider.displayName} üzerine yedeklendi."
                    }
                    .onFailure { err ->
                        _statusMessage.value = "Dosya kopyalandı fakat bulut kaydı güncellenemedi: ${err.localizedMessage}"
                    }
            }.onFailure { err ->
                _statusMessage.value = "Yedekleme başarısız: ${err.localizedMessage}"
            }
        }
    }

    fun onCloudBackupFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
                // continue with granted access
            }
            val detected = backupManager.detectProviderFromUri(
                treeUri,
                localSettings.value.preferredCloudProvider
            )
            localPrefs.saveCloudBackupFolderUri(treeUri.toString())
            localPrefs.savePreferredCloudProvider(detected)
            repository.updateCloudSettings(currentUserId, detected, localSettings.value.autoScanEnabled)
            _statusMessage.value = "${detected.displayName} yedekleme klasörü bağlandı."
        }
    }

    fun backupAllUnbackedItems() {
        val targetFolder = localSettings.value.cloudBackupFolderUri
        if (targetFolder.isNullOrBlank()) {
            _statusMessage.value = "Önce 'Yedekleme Klasörü Seç' ile Google Drive veya Dropbox klasörü bağlayın."
            return
        }
        val allItems = (mediaItemsState.value as? UiState.Success)?.data.orEmpty()
        val candidates = allItems.filter { it.hasPlayableLocalUri() && !it.backedUp }
        if (candidates.isEmpty()) {
            _statusMessage.value = "Tüm yerel medya dosyaların zaten yedeklenmiş durumda."
            return
        }

        viewModelScope.launch {
            val treeUri = Uri.parse(targetFolder)
            val provider = backupManager.detectProviderFromUri(treeUri, localSettings.value.preferredCloudProvider)
            val outcome = backupManager.batchBackupToFolderTree(
                items = candidates,
                targetTreeUri = treeUri,
                onProgress = { progress -> _backupProgress.value = progress }
            )
            _backupProgress.value = null

            outcome.onSuccess { result ->
                for ((item, backupUri) in result.succeededItems) {
                    repository.recordCloudBackup(currentUserId, item.id, provider, backupUri)
                }
                _statusMessage.value = if (result.failedCount == 0) {
                    "${result.succeededItems.size} dosya ${provider.displayName} bulutuna yedeklendi."
                } else {
                    "${result.succeededItems.size} dosya yedeklendi, ${result.failedCount} dosya aktarılamadı."
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Toplu bulut yedeklemesi başarısız."
            }
        }
    }

    fun exportFullCatalogBackup(destinationUri: Uri) {
        viewModelScope.launch {
            val cats = (customCategoriesState.value as? UiState.Success)?.data.orEmpty()
            val playlists = (customPlaylistsState.value as? UiState.Success)?.data.orEmpty()
            val items = (mediaItemsState.value as? UiState.Success)?.data.orEmpty()
            backupManager.exportCatalogJson(destinationUri, cats, playlists, items)
                .onSuccess {
                    _statusMessage.value = "Kitaplık ve çalma listesi yedeği (.json) başarıyla kaydedildi."
                }
                .onFailure { err ->
                    _statusMessage.value = "Dışa aktarma başarısız: ${err.localizedMessage}"
                }
        }
    }

    fun restoreCatalogBackup(sourceUri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            backupManager.importCatalogJson(sourceUri, currentUserId)
                .onSuccess { payload ->
                    payload.categories.forEach { cat ->
                        repository.createCategory(currentUserId, cat.name, cat.iconKey, cat.colorHex)
                    }
                    payload.playlists.forEach { pl ->
                        repository.createPlaylist(currentUserId, pl.name, pl.description, pl.trackIds, pl.accentHex)
                    }
                    if (payload.items.isNotEmpty()) {
                        repository.upsertScannedMediaItems(currentUserId, payload.items)
                    }
                    _statusMessage.value = "Yedek geri yüklendi: ${payload.playlists.size} liste, ${payload.categories.size} kategori, ${payload.items.size} medya kaydı."
                }
                .onFailure { err ->
                    _statusMessage.value = "Yedek geri yüklenemedi: ${err.localizedMessage}"
                }
            _isScanning.value = false
        }
    }

    // --- THEME, FONT & CLOUD PROVIDER PREFERENCES ---

    fun selectTheme(themeOption: RitimThemeOption) {
        viewModelScope.launch {
            localPrefs.saveTheme(themeOption)
            repository.updateAppearance(
                currentUserId,
                themeOption,
                localSettings.value.fontOption,
                localSettings.value.dynamicCoverTheme
            )
        }
    }

    fun selectFont(fontOption: AppFontOption) {
        viewModelScope.launch {
            localPrefs.saveFont(fontOption)
            repository.updateAppearance(
                currentUserId,
                localSettings.value.themeOption,
                fontOption,
                localSettings.value.dynamicCoverTheme
            )
        }
    }

    fun selectLanguage(languageOption: AppLanguageOption) {
        viewModelScope.launch {
            localPrefs.saveLanguage(languageOption)
            userPinnedRadioLanguage = false
            _selectedRadioLanguage.value = languageOption
            if (languageOption.code !in enrichedLanguageCodes) {
                refreshRadioStationsForLanguage(languageOption, silent = true)
            }
            val locale = Locale.forLanguageTag(languageOption.code)
            val config = Configuration(appContext.resources.configuration).apply {
                setLocale(locale)
            }
            val localizedCtx = appContext.createConfigurationContext(config)
            _statusMessage.value = localizedCtx.getString(
                R.string.status_language_updated,
                languageOption.nativeName
            )
        }
    }

    fun setDynamicCoverThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.saveDynamicCoverTheme(enabled)
            repository.updateAppearance(
                currentUserId,
                localSettings.value.themeOption,
                localSettings.value.fontOption,
                enabled
            )
            _statusMessage.value = if (enabled) {
                localizedString(R.string.status_dynamic_theme_on)
            } else {
                localizedString(R.string.status_dynamic_theme_off)
            }
        }
    }

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String {
        val lang = localSettings.value.languageOption
        val locale = Locale.forLanguageTag(lang.code)
        val config = Configuration(appContext.resources.configuration).apply {
            setLocale(locale)
        }
        val localizedCtx = appContext.createConfigurationContext(config)
        return if (args.isEmpty()) {
            localizedCtx.getString(resId)
        } else {
            localizedCtx.getString(resId, *args)
        }
    }

    fun selectPreferredCloudProvider(provider: CloudProvider) {
        viewModelScope.launch {
            localPrefs.savePreferredCloudProvider(provider)
            repository.updateCloudSettings(currentUserId, provider, localSettings.value.autoScanEnabled)
            _statusMessage.value = "Varsayılan bulut sağlayıcısı: ${provider.displayName}"
        }
    }

    fun setAutoScanEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.saveAutoScanEnabled(enabled)
            repository.updateCloudSettings(currentUserId, localSettings.value.preferredCloudProvider, enabled)
        }
    }

    // --- GEMINI AI DJ MIX & MUSIC ASSISTANT ---

    fun generateAiForYouPlaylists() {
        val libraryItems = (mediaItemsState.value as? UiState.Success)?.data.orEmpty()
        if (libraryItems.isEmpty()) {
            _aiForYouState.value = AiForYouUiState.Error(localizedString(R.string.ai_dj_mix_no_tracks))
            return
        }

        aiForYouJob?.cancel()
        aiForYouJob = viewModelScope.launch {
            _aiForYouState.value = AiForYouUiState.Loading
            try {
                val result = aiRepository.generatePersonalizedHistoryRecommendations(
                    libraryItems = libraryItems,
                    profile = listeningProfile.value,
                    languageName = localSettings.value.languageOption.nativeName,
                    onStreamingProgress = { chars ->
                        _aiForYouState.value = AiForYouUiState.Streaming(chars)
                    }
                )
                _aiForYouState.value = AiForYouUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini AI DJ personalized recommendations timed out", e)
                _aiForYouState.value = AiForYouUiState.Error(localizedString(R.string.ai_dj_error_timeout))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI DJ personalized recommendations failed", e)
                _aiForYouState.value = AiForYouUiState.Error(
                    e.localizedMessage ?: localizedString(R.string.ai_dj_error_timeout)
                )
            }
        }
    }

    fun saveAiForYouPlaylist(playlist: AiForYouPlaylist) {
        val hex = String.format("#%06X", 0xFFFFFF and localSettings.value.themeOption.previewPrimary.toArgb())
        createPlaylist(
            name = playlist.title,
            description = playlist.reason,
            accentHex = hex,
            initialTrackIds = playlist.tracks.map { it.id }
        )
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            localPrefs.clearListeningHistory()
            _aiForYouState.value = AiForYouUiState.Idle
        }
    }

    fun generateAiSmartMix(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        val libraryItems = (mediaItemsState.value as? UiState.Success)?.data.orEmpty()
        if (libraryItems.isEmpty()) {
            _aiMixState.value = AiMixUiState.Error(localizedString(R.string.ai_dj_mix_no_tracks))
            return
        }

        aiMixJob?.cancel()
        aiMixJob = viewModelScope.launch {
            _aiMixState.value = AiMixUiState.Loading
            try {
                val mix = aiRepository.generateSmartMix(
                    userPrompt = trimmed,
                    libraryItems = libraryItems,
                    profile = listeningProfile.value,
                    languageName = localSettings.value.languageOption.nativeName,
                    onStreamingProgress = { chars ->
                        _aiMixState.value = AiMixUiState.Streaming(chars)
                    }
                )
                _aiMixState.value = AiMixUiState.Success(mix)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini AI Smart Mix timed out", e)
                _aiMixState.value = AiMixUiState.Error(localizedString(R.string.ai_dj_error_timeout))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI Smart Mix failed", e)
                _aiMixState.value = AiMixUiState.Error(
                    e.localizedMessage ?: localizedString(R.string.ai_dj_error_timeout)
                )
            }
        }
    }

    fun saveAiMixAsPlaylist(mix: AiCuratedMix) {
        val hex = String.format("#%06X", 0xFFFFFF and localSettings.value.themeOption.previewPrimary.toArgb())
        createPlaylist(
            name = mix.title,
            description = mix.moodSummary,
            accentHex = hex,
            initialTrackIds = mix.tracks.map { it.id }
        )
    }

    fun sendAiChatMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        lastAiChatPrompt = trimmed

        val existingMessages = when (val current = _aiChatState.value) {
            is AiChatUiState.Ready -> current.messages
            is AiChatUiState.Loading -> current.messages
            is AiChatUiState.Streaming -> current.messages
            is AiChatUiState.Error -> current.messages
        }
        val userMessage = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        val updatedWithUser = existingMessages + userMessage

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            _aiChatState.value = AiChatUiState.Loading(updatedWithUser)
            try {
                val libraryCount = (mediaItemsState.value as? UiState.Success)?.data?.size ?: 0
                val reply = aiRepository.sendMusicChatStream(
                    userPrompt = trimmed,
                    priorMessages = existingMessages,
                    currentTrack = playbackState.value.currentItem,
                    activeRadio = playbackState.value.activeRadioStation,
                    eqState = equalizerState.value,
                    profile = listeningProfile.value,
                    libraryCount = libraryCount,
                    languageName = localSettings.value.languageOption.nativeName,
                    onChunkAccumulated = { partial ->
                        _aiChatState.value = AiChatUiState.Streaming(updatedWithUser, partial)
                    }
                )
                val modelMessage = AiChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
                _aiChatState.value = AiChatUiState.Ready(updatedWithUser + modelMessage)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini AI chat timed out", e)
                _aiChatState.value = AiChatUiState.Error(
                    message = localizedString(R.string.ai_dj_error_timeout),
                    messages = updatedWithUser
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI chat failed", e)
                _aiChatState.value = AiChatUiState.Error(
                    message = e.localizedMessage ?: localizedString(R.string.ai_dj_error_timeout),
                    messages = updatedWithUser
                )
            }
        }
    }

    fun retryLastAiChat() {
        val last = lastAiChatPrompt ?: return
        val currentMessages = when (val current = _aiChatState.value) {
            is AiChatUiState.Ready -> current.messages
            is AiChatUiState.Loading -> current.messages
            is AiChatUiState.Streaming -> current.messages
            is AiChatUiState.Error -> current.messages
        }
        val cleaned = if (currentMessages.lastOrNull()?.isUser == true) {
            currentMessages.dropLast(1)
        } else {
            currentMessages
        }
        _aiChatState.value = AiChatUiState.Ready(cleaned)
        sendAiChatMessage(last)
    }

    fun clearAiChat() {
        aiChatJob?.cancel()
        lastAiChatPrompt = null
        _aiChatState.value = AiChatUiState.Ready()
    }

    override fun onCleared() {
        super.onCleared()
        // Keep singleton playerController running in RitimPlaybackService for background playback!
        playerController.setOnTrackStartedListener(null)
        playerController.setOnSleepTimerFinishedListener(null)
        aiForYouJob?.cancel()
        aiMixJob?.cancel()
        aiChatJob?.cancel()
        lyricsFetchJob?.cancel()
        paletteExtractionJob?.cancel()
        mediaObserverDebounceJob?.cancel()
        mediaStoreObserver?.let { observer ->
            try {
                appContext.contentResolver.unregisterContentObserver(observer)
            } catch (_: Exception) {
            }
        }
        mediaStoreObserver = null
    }

    private companion object {
        const val TAG = "RitimViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
