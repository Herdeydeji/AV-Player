package com.example.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.audio.AudioEffectsManager
import com.example.data.preferences.UserPreferencesRepository
import com.example.media.AudityMediaEngine
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.*

class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var audioEffectsManager: AudioEffectsManager
    private lateinit var preferencesRepository: UserPreferencesRepository

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        preferencesRepository = UserPreferencesRepository(this)
        audioEffectsManager = AudioEffectsManager(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : NextRenderersFactory(this@MusicPlaybackService) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(audioEffectsManager.audityAudioProcessor))
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(true)
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            setEnableDecoderFallback(true)
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(this, AudityMediaEngine.createExtractorsFactory())

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Sync Audio Effects with Player session changes
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffectsManager.updateSessionId(audioSessionId)
            }
        })

        // Collect audio effect settings in real-time
        serviceScope.launch {
            preferencesRepository.audioEnhancementEnabled.collect { audioEffectsManager.audioEnhancementEnabled = it }
        }
        serviceScope.launch {
            preferencesRepository.enhancementStrength.collect { audioEffectsManager.enhancementStrength = it }
        }
        serviceScope.launch {
            preferencesRepository.equalizerPreset.collect { audioEffectsManager.equalizerPreset = it }
        }
        serviceScope.launch {
            preferencesRepository.bassBoostEnabled.collect { audioEffectsManager.bassBoostEnabled = it }
        }
        serviceScope.launch {
            preferencesRepository.vocalClarityEnabled.collect { audioEffectsManager.vocalClarityEnabled = it }
        }
        serviceScope.launch {
            preferencesRepository.loudnessEnabled.collect { audioEffectsManager.loudnessEnabled = it }
        }
        serviceScope.launch {
            preferencesRepository.stereoBalance.collect { audioEffectsManager.stereoBalance = it }
        }
        serviceScope.launch {
            preferencesRepository.monoEnabled.collect { audioEffectsManager.monoEnabled = it }
        }
        serviceScope.launch {
            preferencesRepository.preampGain.collect { audioEffectsManager.preampGain = it }
        }
        serviceScope.launch {
            preferencesRepository.eqBands.collect { audioEffectsManager.customEqBands = it }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            pendingIntentFlags
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        serviceScope.cancel()
        audioEffectsManager.releaseEffects()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
