package com.focus.app.core.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.focus.app.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusMusicStateHolder @Inject constructor() {
    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    fun update(newState: MusicPlaybackState) {
        _state.value = newState
    }
}

/**
 * Offline-first foreground music playback service using Android MediaPlayer (isLooping = true),
 * bundled `assets/focus_music/` MP3s (with `filesDir/focus_music/` override), and Regain's
 * AudioFocus policy (pause on LOSS / LOSS_TRANSIENT, ignore LOSS_TRANSIENT_CAN_DUCK).
 */
@AndroidEntryPoint
class FocusMusicService : Service() {

    @Inject lateinit var musicStateHolder: FocusMusicStateHolder

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentTrackId: String = "NO_SOUND"
    private var currentTitle: String = "No Sound"

    companion object {
        private const val TAG = "FocusMusic"
        const val CHANNEL_ID = "focus_music_channel"
        const val NOTIFICATION_ID = 1002
        const val ACTION_PLAY = "com.evertrail.focus.action.MUSIC_PLAY"
        const val ACTION_STOP = "com.evertrail.focus.action.MUSIC_STOP"
        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_TRACK_TITLE = "extra_track_title"
        const val EXTRA_LOCAL_FILE = "extra_local_file"

        fun createPlayIntent(context: Context, track: MusicTrack): Intent {
            return Intent(context, FocusMusicService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_TRACK_ID, track.id)
                putExtra(EXTRA_TRACK_TITLE, track.title)
                putExtra(EXTRA_LOCAL_FILE, track.localFileName)
            }
        }

        fun createStopIntent(context: Context): Intent {
            return Intent(context, FocusMusicService::class.java).apply {
                action = ACTION_STOP
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                runCatching { mediaPlayer?.let { if (it.isPlaying) it.pause() } }
                musicStateHolder.update(
                    musicStateHolder.state.value.copy(
                        isPlaying = false,
                        statusMessage = "Paused: $currentTitle",
                    ),
                )
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.let { if (!it.isPlaying) it.start() } }
                musicStateHolder.update(
                    musicStateHolder.state.value.copy(
                        isPlaying = mediaPlayer?.isPlaying == true,
                        statusMessage = "Playing $currentTitle",
                    ),
                )
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> Unit
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ensureChannel()
        val notif = buildNotification("Focus Music", "Ready")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY -> {
                val trackId = intent.getStringExtra(EXTRA_TRACK_ID) ?: "NO_SOUND"
                val title = intent.getStringExtra(EXTRA_TRACK_TITLE) ?: trackId
                val localFileName = intent.getStringExtra(EXTRA_LOCAL_FILE).orEmpty()
                if (trackId == "NO_SOUND" || localFileName.isBlank()) {
                    stopPlaybackAndSelf()
                    return START_NOT_STICKY
                }
                startTrack(trackId, title, localFileName)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releasePlayerAndFocus()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTrack(trackId: String, title: String, localFileName: String) {
        currentTrackId = trackId
        currentTitle = title
        releasePlayerAndFocus()

        if (!requestAudioFocus()) {
            Log.w(TAG, "Audio focus denied for $trackId")
            musicStateHolder.update(
                MusicPlaybackState(
                    selectedTrackId = trackId,
                    isPlaying = false,
                    isFileCached = true,
                    statusMessage = "Audio focus denied",
                ),
            )
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            isLooping = true
            setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.start()
                Log.d(TAG, "Playing track=$trackId looping=${mp.isLooping} isPlaying=${mp.isPlaying}")
                musicStateHolder.update(
                    MusicPlaybackState(
                        selectedTrackId = trackId,
                        isPlaying = true,
                        isFileCached = true,
                        statusMessage = "Playing $title",
                    ),
                )
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification("Focus Music", "Playing: $title"))
            }
            setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra track=$trackId")
                musicStateHolder.update(
                    MusicPlaybackState(
                        selectedTrackId = trackId,
                        isPlaying = false,
                        isFileCached = false,
                        statusMessage = "Playback error ($what/$extra) for $title",
                    ),
                )
                ServiceCompat.stopForeground(this@FocusMusicService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                true
            }
        }

        val dataSourceConfigured = runCatching {
            val localFile = File(File(filesDir, "focus_music"), localFileName)
            if (localFile.exists()) {
                player.setDataSource(localFile.absolutePath)
                true
            } else {
                val assetPath = "focus_music/$localFileName"
                try {
                    assets.openFd(assetPath).use { afd ->
                        player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                    true
                } catch (e: Exception) {
                    Log.d(TAG, "openFd fallback to cache for $assetPath: ${e.message}")
                    val cached = File(cacheDir, localFileName)
                    if (!cached.exists()) {
                        assets.open(assetPath).use { input ->
                            cached.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    player.setDataSource(cached.absolutePath)
                    true
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed configuring data source for $localFileName", it)
        }.getOrDefault(false)

        if (!dataSourceConfigured) {
            runCatching { player.release() }
            musicStateHolder.update(
                MusicPlaybackState(
                    selectedTrackId = trackId,
                    isPlaying = false,
                    isFileCached = false,
                    statusMessage = "$title unavailable offline",
                ),
            )
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        mediaPlayer = player
        musicStateHolder.update(
            MusicPlaybackState(
                selectedTrackId = trackId,
                isPlaying = false,
                isFileCached = true,
                statusMessage = "Loading $title...",
            ),
        )
        runCatching { player.prepareAsync() }.onFailure {
            releasePlayerAndFocus()
            musicStateHolder.update(
                MusicPlaybackState(
                    selectedTrackId = trackId,
                    isPlaying = false,
                    isFileCached = false,
                    statusMessage = "Failed to load $title",
                ),
            )
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun releasePlayerAndFocus() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        val am = audioManager
        if (am != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    private fun stopPlaybackAndSelf() {
        releasePlayerAndFocus()
        val pausedMsg = if (currentTrackId != "NO_SOUND") "Paused: $currentTitle" else "No Sound"
        musicStateHolder.update(
            MusicPlaybackState(
                selectedTrackId = currentTrackId,
                isPlaying = false,
                isFileCached = currentTrackId != "NO_SOUND",
                statusMessage = pausedMsg,
            ),
        )
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Focus Music Playback",
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openAppPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            1,
            createStopIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openAppPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }
}
