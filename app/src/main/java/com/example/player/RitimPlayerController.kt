package com.example.player

import androidx.annotation.OptIn
import androidx.annotation.StringRes
import com.example.R
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RadioStation
import com.example.data.model.SyncedMediaItem
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

enum class RepeatModeOption(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    OFF(R.string.repeat_off, "Tekrar Kapalı"),
    ALL(R.string.repeat_all, "Listeyi Tekrarla"),
    ONE(R.string.repeat_one, "Tek Parça Tekrarla")
}

enum class EqualizerPreset(
    @StringRes val titleRes: Int,
    val titleTr: String,
    val bandOffsetsNormalized: List<Float>, // 5 bands in range [-1f, 1f]
    val defaultBassBoost: Float
) {
    FLAT(R.string.eq_preset_flat, "Düz (Doğal)", listOf(0f, 0f, 0f, 0f, 0f), 0f),
    POP(R.string.eq_preset_pop, "Pop Stüdyo", listOf(0.25f, 0.45f, 0.2f, 0.4f, 0.55f), 0.35f),
    JAZZ(R.string.eq_preset_jazz, "Jazz", listOf(0.42f, 0.28f, -0.18f, 0.34f, 0.48f), 0.30f),
    ROCK(R.string.eq_preset_rock, "Rock & Enerji", listOf(0.65f, 0.25f, -0.15f, 0.45f, 0.75f), 0.50f),
    BASS_BOOST(R.string.eq_preset_bass, "Derin Bas", listOf(0.85f, 0.55f, 0.05f, 0.15f, 0.25f), 0.72f),
    VOCAL(R.string.eq_preset_vocal, "Vokal Netliği", listOf(-0.2f, 0.15f, 0.75f, 0.55f, 0.15f), 0.15f),
    ACOUSTIC(R.string.eq_preset_acoustic, "Akustik & Klasik", listOf(0.35f, 0.2f, 0.3f, 0.4f, 0.5f), 0.20f),
    ELECTRONIC(R.string.eq_preset_electronic, "Elektronik", listOf(0.8f, 0.35f, 0.0f, 0.5f, 0.8f), 0.65f),
    CUSTOM(R.string.eq_preset_custom, "Özel Ayar", listOf(0f, 0f, 0f, 0f, 0f), 0f);

    companion object {
        fun fromName(raw: String?): EqualizerPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FLAT
    }
}

data class EqualizerBandState(
    val index: Int,
    val labelHz: String,
    val normalizedLevel: Float // -1.0f .. +1.0f
)

data class EqualizerUiState(
    val enabled: Boolean = true,
    val activePreset: EqualizerPreset = EqualizerPreset.FLAT,
    val bands: List<EqualizerBandState> = defaultBands(),
    val bassBoostStrength: Float = 0f, // 0f .. 1f
    val hardwareAttached: Boolean = false
) {
    companion object {
        fun defaultBands(): List<EqualizerBandState> = listOf(
            EqualizerBandState(0, "60 Hz", 0f),
            EqualizerBandState(1, "230 Hz", 0f),
            EqualizerBandState(2, "910 Hz", 0f),
            EqualizerBandState(3, "3.6 kHz", 0f),
            EqualizerBandState(4, "14 kHz", 0f)
        )
    }
}

enum class SleepTimerMode {
    OFF,
    COUNTDOWN,
    END_OF_TRACK
}

data class SleepTimerUiState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val totalDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val fadeOutEnabled: Boolean = true
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

data class PlaybackUiState(
    val queue: List<SyncedMediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val currentItem: SyncedMediaItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val isLiveRadio: Boolean = false,
    val activeRadioStation: RadioStation? = null,
    val radioQueue: List<RadioStation> = emptyList(),
    val activeRadioIndex: Int = -1,
    val errorMessage: String? = null
) {
    val isLiveStream: Boolean get() = isLiveRadio
}

/**
 * Process-scoped Media3 playback controller backed by [RitimPlaybackService] so music
 * and live Turkish radio streams keep playing seamlessly in the background when the user
 * switches apps, locks the screen, or swipes the app away.
 */
class RitimPlayerController private constructor(
    context: Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _waveformLevels = MutableStateFlow(List(WAVEFORM_BAR_COUNT) { 0.06f })
    val waveformLevels: StateFlow<List<Float>> = _waveformLevels.asStateFlow()

    private val waveformSink = WaveformAudioSink { levels ->
        _waveformLevels.value = levels
    }

    @OptIn(UnstableApi::class)
    private val renderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(TeeAudioProcessor(waveformSink)))
                .build()
        }
    }

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory).build().apply {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        setAudioAttributes(attrs, true)
        setHandleAudioBecomingNoisy(true)
        setWakeMode(C.WAKE_MODE_NETWORK)
    }

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _equalizerState = MutableStateFlow(EqualizerUiState())
    val equalizerState: StateFlow<EqualizerUiState> = _equalizerState.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerUiState())
    val sleepTimerState: StateFlow<SleepTimerUiState> = _sleepTimerState.asStateFlow()

    @Volatile
    private var onTrackStartedCallback: ((SyncedMediaItem) -> Unit)? = null

    @Volatile
    private var onSleepTimerFinishedCallback: (() -> Unit)? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var activeRadioCandidateUrls: List<String> = emptyList()
    private var activeRadioCandidateIndex: Int = 0

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerEndRealtimeMs: Long = 0L

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
            if (isPlaying) {
                ensurePlaybackServiceConnected()
                attachAudioEffectsIfReady(exoPlayer.audioSessionId)
                if (!_playbackState.value.isLiveStream) {
                    startProgressLoop()
                }
            } else {
                stopProgressLoop()
                syncPositionNow()
                waveformSink.reset()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _playbackState.update { state ->
                state.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = if (state.isLiveStream) {
                        0L
                    } else {
                        exoPlayer.duration.takeIf { d -> d > 0L } ?: state.currentItem?.durationMs ?: 0L
                    }
                )
            }
            if (playbackState == Player.STATE_READY) {
                attachAudioEffectsIfReady(exoPlayer.audioSessionId)
            }
            if (playbackState == Player.STATE_ENDED &&
                _sleepTimerState.value.mode == SleepTimerMode.END_OF_TRACK
            ) {
                completeSleepTimerAndPause()
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachAudioEffectsIfReady(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val state = _playbackState.value
            if (state.isLiveStream) return
            val shouldStopAtTrackEnd = _sleepTimerState.value.mode == SleepTimerMode.END_OF_TRACK &&
                (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
            val idx = exoPlayer.currentMediaItemIndex
            val item = state.queue.getOrNull(idx)
            _playbackState.update {
                it.copy(
                    currentIndex = idx,
                    currentItem = item,
                    positionMs = 0L,
                    durationMs = exoPlayer.duration.takeIf { d -> d > 0L } ?: item?.durationMs ?: 0L,
                    errorMessage = null
                )
            }
            if (shouldStopAtTrackEnd) {
                completeSleepTimerAndPause()
                return
            }
            if (item != null) {
                onTrackStartedCallback?.invoke(item)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(TAG, "Playback error: ${error.errorCodeName}", error)
            val state = _playbackState.value
            if (state.isLiveRadio && state.activeRadioStation != null) {
                val nextCandidateIdx = activeRadioCandidateIndex + 1
                if (nextCandidateIdx < activeRadioCandidateUrls.size) {
                    activeRadioCandidateIndex = nextCandidateIdx
                    val nextUrl = activeRadioCandidateUrls[nextCandidateIdx]
                    Log.i(TAG, "Radio failover for ${state.activeRadioStation.name} -> $nextUrl")
                    prepareRadioStreamUrl(state.activeRadioStation, nextUrl)
                    return
                }
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "${state.activeRadioStation.name} canlı yayınına bağlanılamadı. İnternet bağlantınızı kontrol edin veya başka bir radyo seçin."
                    )
                }
                return
            }

            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Bu medya dosyası cihazda oynatılamadı. Dosya taşınmış veya erişim izni sona ermiş olabilir."
                )
            }
        }
    }

    init {
        exoPlayer.addListener(listener)
        attachAudioEffectsIfReady(exoPlayer.audioSessionId)
    }

    fun setOnTrackStartedListener(callback: ((SyncedMediaItem) -> Unit)?) {
        onTrackStartedCallback = callback
    }

    fun setOnSleepTimerFinishedListener(callback: (() -> Unit)?) {
        onSleepTimerFinishedCallback = callback
    }

    fun ensurePlaybackServiceConnected() {
        val currentCtrl = mediaController
        if (currentCtrl != null && currentCtrl.isConnected) return
        if (controllerFuture != null) return

        try {
            val sessionToken = SessionToken(
                appContext,
                ComponentName(appContext, RitimPlaybackService::class.java)
            )
            val future = MediaController.Builder(appContext, sessionToken).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    try {
                        mediaController = future.get()
                    } catch (e: Exception) {
                        Log.w(TAG, "MediaController connection error: ${e.message}")
                        controllerFuture = null
                    }
                },
                ContextCompat.getMainExecutor(appContext)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to bind RitimPlaybackService: ${e.message}")
            controllerFuture = null
        }
    }

    fun playQueue(
        items: List<SyncedMediaItem>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        thumbnailResolver: ((String) -> File?)? = null
    ) {
        val playable = items.filter { it.hasPlayableLocalUri() }
        if (playable.isEmpty()) {
            _playbackState.update {
                it.copy(errorMessage = "Bu listedeki dosyalar yalnızca bulut kataloğunda; oynatmak için cihazdan tarayın veya buluttan içe aktarın.")
            }
            return
        }
        ensurePlaybackServiceConnected()

        activeRadioCandidateUrls = emptyList()
        activeRadioCandidateIndex = 0

        val safeIndex = startIndex.coerceIn(0, playable.lastIndex)
        val mediaItems = playable.map { item ->
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(item.title)
                .setDisplayTitle(item.title)
                .setArtist(item.artist.ifBlank { item.resolvedMediaType().labelTr })
                .setAlbumTitle(item.album.ifBlank { item.folderName })

            val thumbBytes = try {
                thumbnailResolver?.invoke(item.id)
                    ?.takeIf { it.exists() && it.length() in 1L..512_000L }
                    ?.readBytes()
            } catch (_: Exception) {
                null
            }
            if (thumbBytes != null) {
                metadataBuilder.setArtworkData(thumbBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }

            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(Uri.parse(item.localUri))
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }

        exoPlayer.shuffleModeEnabled = shuffle
        exoPlayer.setMediaItems(mediaItems, safeIndex, 0L)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        val current = playable[safeIndex]
        _playbackState.update {
            it.copy(
                queue = playable,
                currentIndex = safeIndex,
                currentItem = current,
                shuffleEnabled = shuffle,
                positionMs = 0L,
                durationMs = current.durationMs,
                isLiveRadio = false,
                activeRadioStation = null,
                errorMessage = null
            )
        }
        onTrackStartedCallback?.invoke(current)
    }

    fun playSingleItem(
        item: SyncedMediaItem,
        contextQueue: List<SyncedMediaItem>,
        thumbnailResolver: ((String) -> File?)? = null
    ) {
        val playableQueue = contextQueue.filter { it.hasPlayableLocalUri() }
        val idx = playableQueue.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            playQueue(
                items = playableQueue,
                startIndex = idx,
                shuffle = _playbackState.value.shuffleEnabled,
                thumbnailResolver = thumbnailResolver
            )
        } else if (item.hasPlayableLocalUri()) {
            playQueue(
                items = listOf(item),
                startIndex = 0,
                shuffle = false,
                thumbnailResolver = thumbnailResolver
            )
        } else {
            _playbackState.update {
                it.copy(errorMessage = "Bu öğe başka bir cihazda taranmış. Oynatmak için yerel klasörünüzü tarayın veya buluttan içe aktarın.")
            }
        }
    }

    fun playRadioStation(
        station: RadioStation,
        stationList: List<RadioStation>,
        isFavorite: Boolean
    ) {
        val candidates = station.allCandidateUrls()
        if (candidates.isEmpty()) {
            _playbackState.update {
                it.copy(errorMessage = "${station.name} için geçerli yayın adresi bulunamadı.")
            }
            return
        }
        ensurePlaybackServiceConnected()

        activeRadioCandidateUrls = candidates
        activeRadioCandidateIndex = 0

        val effectiveList = if (stationList.any { it.id == station.id }) stationList else listOf(station)
        val idx = effectiveList.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
        val mediaItemModel = station.toSyncedMediaItem(isFavorite = isFavorite)

        exoPlayer.volume = 1f
        exoPlayer.shuffleModeEnabled = false
        exoPlayer.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer.playbackParameters = PlaybackParameters(1.0f)

        // End-of-track sleep timer does not apply to continuous live radio streams
        if (_sleepTimerState.value.mode == SleepTimerMode.END_OF_TRACK) {
            cancelSleepTimer()
        }

        _playbackState.update {
            it.copy(
                queue = listOf(mediaItemModel),
                currentIndex = 0,
                currentItem = mediaItemModel,
                isBuffering = true,
                positionMs = 0L,
                durationMs = 0L,
                playbackSpeed = 1.0f,
                isLiveRadio = true,
                activeRadioStation = station,
                radioQueue = effectiveList,
                activeRadioIndex = idx,
                errorMessage = null
            )
        }
        prepareRadioStreamUrl(station, candidates.first())
        onTrackStartedCallback?.invoke(mediaItemModel)
    }

    private fun prepareRadioStreamUrl(station: RadioStation, url: String) {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(station.name)
            .setDisplayTitle("${station.name} • LIVE")
            .setArtist("${station.slogan} • ${station.cityOrFrequency}")
            .setAlbumTitle("${station.countryFlag} ${station.languageLabel} Radio")
        station.faviconUrl?.takeIf { it.startsWith("https://") }?.let { iconUrl ->
            metaBuilder.setArtworkUri(Uri.parse(iconUrl))
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId("radio_${station.id}")
            .setUri(Uri.parse(url))
            .setMediaMetadata(metaBuilder.build())
            .build()

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun updateActiveRadioFavorite(stationId: String, isFavorite: Boolean) {
        _playbackState.update { state ->
            if (state.isLiveRadio && state.activeRadioStation?.id == stationId) {
                state.copy(currentItem = state.currentItem?.copy(favorite = isFavorite))
            } else {
                state
            }
        }
    }

    fun updateMetadataInQueue(updatedItem: SyncedMediaItem) {
        _playbackState.update { state ->
            val updatedQueue = state.queue.map { if (it.id == updatedItem.id) updatedItem else it }
            val updatedCurrent = if (state.currentItem?.id == updatedItem.id) updatedItem else state.currentItem
            state.copy(queue = updatedQueue, currentItem = updatedCurrent)
        }
    }

    fun togglePlayPause() {
        ensurePlaybackServiceConnected()
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            val state = _playbackState.value
            if (state.isLiveRadio && state.activeRadioStation != null && exoPlayer.playbackState == Player.STATE_IDLE) {
                val url = activeRadioCandidateUrls.getOrNull(activeRadioCandidateIndex)
                    ?: state.activeRadioStation.streamUrl
                prepareRadioStreamUrl(state.activeRadioStation, url)
                return
            }
            if (!state.isLiveStream && exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun skipNext(
        favoriteRadioIds: Set<String> = emptySet(),
        wrapAround: Boolean = false
    ) {
        val state = _playbackState.value
        if (state.isLiveRadio && state.radioQueue.size > 1) {
            val nextIdx = (state.activeRadioIndex + 1) % state.radioQueue.size
            val nextStation = state.radioQueue[nextIdx]
            playRadioStation(nextStation, state.radioQueue, nextStation.id in favoriteRadioIds)
            return
        }
        if (exoPlayer.hasNextMediaItem()) {
            exoPlayer.seekToNextMediaItem()
            exoPlayer.play()
        } else if (wrapAround && state.queue.size > 1) {
            exoPlayer.seekTo(0, 0L)
            exoPlayer.play()
        }
    }

    fun skipPrevious(
        favoriteRadioIds: Set<String> = emptySet(),
        forceTrackChange: Boolean = false
    ) {
        val state = _playbackState.value
        if (state.isLiveRadio && state.radioQueue.size > 1) {
            val prevIdx = if (state.activeRadioIndex <= 0) state.radioQueue.lastIndex else state.activeRadioIndex - 1
            val prevStation = state.radioQueue[prevIdx]
            playRadioStation(prevStation, state.radioQueue, prevStation.id in favoriteRadioIds)
            return
        }
        if (!forceTrackChange && exoPlayer.currentPosition > 3500L) {
            exoPlayer.seekTo(0L)
        } else if (exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem()
            exoPlayer.play()
        } else if (forceTrackChange && state.queue.size > 1) {
            exoPlayer.seekTo(state.queue.lastIndex, 0L)
            exoPlayer.play()
        } else {
            exoPlayer.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        if (_playbackState.value.isLiveStream) return
        val safePos = positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(safePos)
        _playbackState.update { it.copy(positionMs = safePos) }
    }

    fun seekBy(deltaMs: Long) {
        if (_playbackState.value.isLiveStream) return
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(
            0L,
            exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        )
        seekTo(target)
    }

    fun toggleShuffle() {
        if (_playbackState.value.isLiveStream) return
        val next = !_playbackState.value.shuffleEnabled
        exoPlayer.shuffleModeEnabled = next
        _playbackState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        if (_playbackState.value.isLiveStream) return
        val next = when (_playbackState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        exoPlayer.repeatMode = when (next) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
        _playbackState.update { it.copy(repeatMode = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        if (_playbackState.value.isLiveStream) return
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(safeSpeed)
        _playbackState.update { it.copy(playbackSpeed = safeSpeed) }
    }

    fun pausePlayback() {
        exoPlayer.pause()
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    // --- SLEEP TIMER (BACKGROUND-SAFE COUNTDOWN + GENTLE FADE-OUT + END OF TRACK) ---

    fun startSleepTimer(durationMinutes: Int) {
        val safeMinutes = durationMinutes.coerceIn(1, 240)
        val totalMs = safeMinutes * 60_000L
        val fadeOut = _sleepTimerState.value.fadeOutEnabled

        sleepTimerJob?.cancel()
        exoPlayer.volume = 1f
        sleepTimerEndRealtimeMs = SystemClock.elapsedRealtime() + totalMs

        _sleepTimerState.value = SleepTimerUiState(
            mode = SleepTimerMode.COUNTDOWN,
            totalDurationMs = totalMs,
            remainingMs = totalMs,
            fadeOutEnabled = fadeOut
        )
        launchCountdownTicker()
    }

    fun extendSleepTimer(additionalMinutes: Int) {
        val addMs = additionalMinutes.coerceIn(1, 120) * 60_000L
        val current = _sleepTimerState.value
        if (current.mode != SleepTimerMode.COUNTDOWN) {
            startSleepTimer(additionalMinutes)
            return
        }
        val now = SystemClock.elapsedRealtime()
        val remaining = (sleepTimerEndRealtimeMs - now).coerceAtLeast(0L)
        val nextRemaining = remaining + addMs
        sleepTimerEndRealtimeMs = now + nextRemaining
        exoPlayer.volume = 1f
        _sleepTimerState.update {
            it.copy(
                totalDurationMs = maxOf(it.totalDurationMs + addMs, nextRemaining),
                remainingMs = nextRemaining
            )
        }
        if (sleepTimerJob?.isActive != true) {
            launchCountdownTicker()
        }
    }

    fun startEndOfTrackSleepTimer() {
        if (_playbackState.value.isLiveStream) return
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEndRealtimeMs = 0L
        exoPlayer.volume = 1f
        _sleepTimerState.value = SleepTimerUiState(
            mode = SleepTimerMode.END_OF_TRACK,
            totalDurationMs = 0L,
            remainingMs = 0L,
            fadeOutEnabled = _sleepTimerState.value.fadeOutEnabled
        )
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        _sleepTimerState.update { it.copy(fadeOutEnabled = enabled) }
        if (!enabled) {
            exoPlayer.volume = 1f
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEndRealtimeMs = 0L
        exoPlayer.volume = 1f
        _sleepTimerState.update {
            SleepTimerUiState(
                mode = SleepTimerMode.OFF,
                totalDurationMs = 0L,
                remainingMs = 0L,
                fadeOutEnabled = it.fadeOutEnabled
            )
        }
    }

    private fun launchCountdownTicker() {
        sleepTimerJob?.cancel()
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = (sleepTimerEndRealtimeMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val current = _sleepTimerState.value
                if (current.mode != SleepTimerMode.COUNTDOWN) break

                if (remaining <= 0L) {
                    completeSleepTimerAndPause()
                    break
                }

                _sleepTimerState.update { it.copy(remainingMs = remaining) }

                if (current.fadeOutEnabled && remaining <= SLEEP_FADE_WINDOW_MS) {
                    val ratio = (remaining.toFloat() / SLEEP_FADE_WINDOW_MS.toFloat()).coerceIn(0.05f, 1f)
                    exoPlayer.volume = ratio
                    delay(200L)
                } else {
                    if (exoPlayer.volume < 0.99f) {
                        exoPlayer.volume = 1f
                    }
                    delay(500L)
                }
            }
        }
    }

    private fun completeSleepTimerAndPause() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEndRealtimeMs = 0L
        exoPlayer.pause()
        exoPlayer.volume = 1f
        _sleepTimerState.update {
            SleepTimerUiState(
                mode = SleepTimerMode.OFF,
                totalDurationMs = 0L,
                remainingMs = 0L,
                fadeOutEnabled = it.fadeOutEnabled
            )
        }
        onSleepTimerFinishedCallback?.invoke()
    }

    // --- EQUALIZER & BASS BOOST (IN-APP DSP + SYSTEM / 3RD PARTY EQ) ---

    private fun attachAudioEffectsIfReady(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        if (sessionId == attachedSessionId && equalizer != null) return

        releaseAudioEffects()
        attachedSessionId = sessionId

        try {
            val eq = Equalizer(0, sessionId)
            val bandCount = eq.numberOfBands.toInt().coerceAtLeast(0)
            val stateBands = if (bandCount > 0) {
                val existingLevels = _equalizerState.value.bands
                (0 until bandCount).map { i ->
                    val centerMilliHz = eq.getCenterFreq(i.toShort())
                    val hz = centerMilliHz / 1000
                    val label = if (hz >= 1000) {
                        String.format("%.1f kHz", hz / 1000.0).replace(".0 ", " ")
                    } else {
                        "$hz Hz"
                    }
                    val prevLevel = existingLevels.getOrNull(i)?.normalizedLevel ?: 0f
                    EqualizerBandState(index = i, labelHz = label, normalizedLevel = prevLevel)
                }
            } else {
                EqualizerUiState.defaultBands()
            }

            equalizer = eq
            bassBoost = try {
                BassBoost(0, sessionId)
            } catch (_: Exception) {
                null
            }

            _equalizerState.update { it.copy(bands = stateBands, hardwareAttached = true) }
            applyEqualizerStateToHardware(_equalizerState.value)
        } catch (e: Exception) {
            Log.w(TAG, "Hardware Equalizer unavailable for session $sessionId: ${e.message}")
            _equalizerState.update { it.copy(hardwareAttached = false) }
        }
    }

    fun restoreEqualizerState(
        enabled: Boolean,
        preset: EqualizerPreset,
        bandLevels: List<Float>,
        bassBoostStrength: Float
    ) {
        val currentBands = _equalizerState.value.bands
        val mappedBands = currentBands.mapIndexed { idx, band ->
            val targetLevel = bandLevels.getOrElse(idx) {
                preset.bandOffsetsNormalized.getOrElse(idx) { 0f }
            }
            band.copy(normalizedLevel = targetLevel.coerceIn(-1f, 1f))
        }
        val nextState = _equalizerState.value.copy(
            enabled = enabled,
            activePreset = preset,
            bands = mappedBands,
            bassBoostStrength = bassBoostStrength.coerceIn(0f, 1f)
        )
        _equalizerState.value = nextState
        applyEqualizerStateToHardware(nextState)
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _equalizerState.update { it.copy(enabled = enabled) }
        applyEqualizerStateToHardware(_equalizerState.value)
    }

    fun applyEqualizerPreset(preset: EqualizerPreset) {
        val currentBands = _equalizerState.value.bands
        val mappedBands = currentBands.mapIndexed { idx, band ->
            val offset = preset.bandOffsetsNormalized.getOrElse(idx) {
                preset.bandOffsetsNormalized.lastOrNull() ?: 0f
            }
            band.copy(normalizedLevel = offset.coerceIn(-1f, 1f))
        }
        val nextState = _equalizerState.value.copy(
            enabled = true,
            activePreset = preset,
            bands = mappedBands,
            bassBoostStrength = preset.defaultBassBoost
        )
        _equalizerState.value = nextState
        applyEqualizerStateToHardware(nextState)
    }

    fun setEqualizerBandLevel(bandIndex: Int, normalizedLevel: Float) {
        val clamped = normalizedLevel.coerceIn(-1f, 1f)
        val updatedBands = _equalizerState.value.bands.map { band ->
            if (band.index == bandIndex) band.copy(normalizedLevel = clamped) else band
        }
        val nextState = _equalizerState.value.copy(
            enabled = true,
            activePreset = EqualizerPreset.CUSTOM,
            bands = updatedBands
        )
        _equalizerState.value = nextState
        applyEqualizerStateToHardware(nextState)
    }

    fun setBassBoostStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        val nextState = _equalizerState.value.copy(
            enabled = true,
            bassBoostStrength = clamped
        )
        _equalizerState.value = nextState
        applyEqualizerStateToHardware(nextState)
    }

    fun openSystemEqualizer(activityContext: Context): Boolean {
        return try {
            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, exoPlayer.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, appContext.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(appContext.packageManager) != null) {
                activityContext.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun applyEqualizerStateToHardware(state: EqualizerUiState) {
        val eq = equalizer
        if (eq != null) {
            try {
                eq.enabled = state.enabled
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val bandCount = eq.numberOfBands.toInt()
                for (band in state.bands) {
                    if (band.index in 0 until bandCount) {
                        val target = if (band.normalizedLevel >= 0f) {
                            (band.normalizedLevel * maxLevel).toInt()
                        } else {
                            (-band.normalizedLevel * minLevel).toInt()
                        }.coerceIn(minLevel, maxLevel).toShort()
                        eq.setBandLevel(band.index.toShort(), target)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed applying EQ bands: ${e.message}")
            }
        }

        val bass = bassBoost
        if (bass != null) {
            try {
                bass.enabled = state.enabled && state.bassBoostStrength > 0.01f
                if (bass.strengthSupported) {
                    val targetStrength = (state.bassBoostStrength * 1000f).toInt().coerceIn(0, 1000).toShort()
                    bass.setStrength(targetStrength)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed applying BassBoost: ${e.message}")
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                syncPositionNow()
                delay(200L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncPositionNow() {
        if (_playbackState.value.isLiveStream) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.takeIf { it > 0L }
            ?: _playbackState.value.currentItem?.durationMs
            ?: 0L
        _playbackState.update { it.copy(positionMs = pos, durationMs = dur) }
    }

    private fun releaseAudioEffects() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
    }

    @OptIn(UnstableApi::class)
    private class WaveformAudioSink(
        private val onWaveformUpdated: (List<Float>) -> Unit
    ) : TeeAudioProcessor.AudioBufferSink {
        @Volatile
        private var currentEncoding: Int = C.ENCODING_PCM_16BIT

        @Volatile
        private var currentChannels: Int = 2

        private var lastEmitMs: Long = 0L
        private val smoothedBars = FloatArray(WAVEFORM_BAR_COUNT) { 0.06f }

        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
            currentEncoding = encoding
            currentChannels = channelCount.coerceAtLeast(1)
        }

        fun reset() {
            for (i in smoothedBars.indices) {
                smoothedBars[i] = 0.06f
            }
            onWaveformUpdated(smoothedBars.toList())
        }

        override fun handleBuffer(buffer: ByteBuffer) {
            val remaining = buffer.remaining()
            if (remaining <= 0) return

            val now = SystemClock.elapsedRealtime()
            if (now - lastEmitMs < 32L) return
            lastEmitMs = now

            val readBuf = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
            val bytesPerSample = when (currentEncoding) {
                C.ENCODING_PCM_8BIT -> 1
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_24BIT -> 3
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
                else -> 2
            }
            val frameSize = bytesPerSample * currentChannels
            val totalFrames = remaining / frameSize.coerceAtLeast(1)
            if (totalFrames <= 0) return

            val basePos = readBuf.position()
            val framesPerBar = (totalFrames / WAVEFORM_BAR_COUNT).coerceAtLeast(1)
            val frameStride = (framesPerBar / 6).coerceAtLeast(1)

            for (bar in 0 until WAVEFORM_BAR_COUNT) {
                val startFrame = (bar * totalFrames) / WAVEFORM_BAR_COUNT
                val endFrame = (((bar + 1) * totalFrames) / WAVEFORM_BAR_COUNT)
                    .coerceAtLeast(startFrame + 1)
                    .coerceAtMost(totalFrames)

                var peak = 0f
                var sumSq = 0f
                var count = 0

                var f = startFrame
                while (f < endFrame) {
                    val byteOffset = basePos + f * frameSize
                    if (byteOffset + bytesPerSample <= readBuf.limit()) {
                        val amp = when (currentEncoding) {
                            C.ENCODING_PCM_FLOAT -> abs(readBuf.getFloat(byteOffset)).coerceIn(0f, 1f)
                            C.ENCODING_PCM_16BIT -> abs(readBuf.getShort(byteOffset).toFloat() / 32768f)
                            C.ENCODING_PCM_8BIT -> abs(((readBuf.get(byteOffset).toInt() and 0xFF) - 128) / 128f)
                            C.ENCODING_PCM_32BIT -> abs(readBuf.getInt(byteOffset).toFloat() / Int.MAX_VALUE.toFloat())
                            C.ENCODING_PCM_24BIT -> {
                                val b0 = readBuf.get(byteOffset).toInt() and 0xFF
                                val b1 = readBuf.get(byteOffset + 1).toInt() and 0xFF
                                val b2 = readBuf.get(byteOffset + 2).toInt()
                                val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                                abs(sample24.toFloat() / 8_388_608f)
                            }
                            else -> abs(readBuf.getShort(byteOffset).toFloat() / 32768f)
                        }
                        if (amp > peak) peak = amp
                        sumSq += amp * amp
                        count++
                    }
                    f += frameStride
                }

                val rms = if (count > 0) sqrt(sumSq / count) else 0f
                val perceptual = ((rms * 0.65f + peak * 0.35f) * 2.1f).let {
                    sqrt(it.coerceIn(0f, 1f))
                }.coerceIn(0.06f, 1f)

                val prev = smoothedBars[bar]
                val factor = if (perceptual > prev) 0.65f else 0.32f
                smoothedBars[bar] = prev + (perceptual - prev) * factor
            }

            onWaveformUpdated(smoothedBars.toList())
        }
    }

    companion object {
        private const val TAG = "RitimPlayer"
        private const val SLEEP_FADE_WINDOW_MS = 6_000L
        const val WAVEFORM_BAR_COUNT = 32

        @Volatile
        private var instance: RitimPlayerController? = null

        fun getInstance(context: Context): RitimPlayerController {
            return instance ?: synchronized(this) {
                instance ?: RitimPlayerController(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
