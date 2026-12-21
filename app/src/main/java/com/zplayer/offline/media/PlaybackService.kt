package com.zplayer.offline.media

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.zplayer.offline.MainActivity
import com.zplayer.offline.R

/** Publishes controls for the active local player while background audio is enabled. */
class PlaybackService : Service() {
    private lateinit var session: MediaSession
    private var player: Player? = null
    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) { publish() }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW))
        session = MediaSession(this, "Z Player").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { player?.play() }
                override fun onPause() { player?.pause() }
                override fun onSeekTo(pos: Long) { player?.seekTo(pos.coerceAtLeast(0)) }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        player?.removeListener(listener)
        player = active
        player?.addListener(listener)
        when (intent?.action) {
            "pause" -> player?.pause()
            "play" -> player?.play()
        }
        publish()
        if (player == null) stopSelf(startId)
        return START_NOT_STICKY
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun publish() {
        val media = player
        val playing = media?.isPlaying == true
        val showPlay = Util.shouldShowPlayButton(media)
        val toggle = if (showPlay) "play" else "pause"
        val action = PendingIntent.getService(this, 0, Intent(this, PlaybackService::class.java).setAction(toggle),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, media?.duration?.coerceAtLeast(0) ?: 0).build())
        val state = when {
            playing -> PlaybackState.STATE_PLAYING
            media?.playbackState == Player.STATE_BUFFERING && !showPlay -> PlaybackState.STATE_BUFFERING
            else -> PlaybackState.STATE_PAUSED
        }
        session.setPlaybackState(PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO).setState(
            state, media?.currentPosition ?: 0,
            if (playing) media.playbackParameters.speed else 0f).build())
        session.setSessionActivity(open)
        val notice = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_player_mark)
            .setContentTitle(title).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(!showPlay)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,
                if (showPlay) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause), toggle, action).build())
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0)).build()
        startForeground(201, notice)
    }

    override fun onTaskRemoved(rootIntent: Intent?) { player?.pause(); stopSelf() }
    override fun onDestroy() {
        player?.removeListener(listener)
        session.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "video_playback"
        private var active: Player? = null
        private var title = ""
        fun attach(context: Context, player: Player, name: String): Boolean {
            active = player
            title = name
            return runCatching { context.startForegroundService(Intent(context, PlaybackService::class.java)); true }
                .getOrElse { active = null; false }
        }
        fun detach(context: Context, player: Player) {
            if (active === player) {
                active = null
                context.stopService(Intent(context, PlaybackService::class.java))
            }
        }
    }
}
