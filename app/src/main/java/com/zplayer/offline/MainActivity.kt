package com.zplayer.offline

import androidx.core.net.toUri
import androidx.compose.runtime.mutableLongStateOf
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.zplayer.offline.media.LibraryOptions
import com.zplayer.offline.media.LocalOptions
import android.os.Bundle
import android.content.Intent
import android.database.Cursor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import com.zplayer.offline.media.PlayerPreferences
import com.zplayer.offline.media.PlaybackProgressStore
import com.zplayer.offline.media.hasVideoAccess
import com.zplayer.offline.media.persistIfSupported
import com.zplayer.offline.media.requiredVideoPermissions
import com.zplayer.offline.ui.ZPlayerApp
import com.zplayer.offline.ui.ZPlayerTheme

class MainActivity : ComponentActivity() {
    private var libraryAccessGranted by mutableStateOf(false)
    private var darkThemeEnabled by mutableStateOf(false)
    private var activeVideoUri by mutableStateOf<String?>(null)
    private var activeVideoTitle by mutableStateOf("")
    private var activeVideoPositionMs by mutableLongStateOf(0L)
    private lateinit var playerPreferences: PlayerPreferences
    private lateinit var playbackProgressStore: PlaybackProgressStore

    var inPicture by mutableStateOf(false)
        private set

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPicture = isInPictureInPictureMode
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("uri", activeVideoUri)
        outState.putString("title", activeVideoTitle)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerPreferences = PlayerPreferences(this)
        playbackProgressStore = PlaybackProgressStore(this)
        darkThemeEnabled = playerPreferences.isDarkTheme()
        libraryAccessGranted = hasVideoAccess(this)

        val options = LibraryOptions(this)
        // Activity reapplies this style on rotation, including after leaving full-screen video.
        val bars = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { res ->
            val systemDark = (res.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            activeVideoUri != null || (if (options.followSystem) systemDark else darkThemeEnabled)
        }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        if (savedInstanceState == null) openIncoming(intent)
        savedInstanceState?.getString("uri")?.let { startVideo(it, savedInstanceState.getString("title").orEmpty(), 0L) }
        setContent {
            val permissionRequest = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) {
                libraryAccessGranted = hasVideoAccess(this@MainActivity)
            }
            val openVideo = rememberLauncherForActivityResult(com.zplayer.offline.media.OpenLocalDocument()) { uri ->
                if (uri != null) {
                    contentResolver.persistIfSupported(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val title = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Selected video"
                    val canonical = if (libraryAccessGranted && android.os.Build.VERSION.SDK_INT >= 29)
                        runCatching { android.provider.MediaStore.getMediaUri(this@MainActivity, uri) }.getOrNull() else null
                    startVideo((canonical ?: uri).toString(), title, 0L)
                }
            }
            val dark = if (options.followSystem) isSystemInDarkTheme() else darkThemeEnabled
            CompositionLocalProvider(LocalOptions provides options) {
            ZPlayerTheme(darkTheme = dark) {
                SideEffect {
                    val darkSystemIcons = !dark && activeVideoUri == null
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = darkSystemIcons
                        isAppearanceLightNavigationBars = darkSystemIcons
                    }
                }
                ZPlayerApp(
                    darkTheme = dark,
                    onDarkThemeChange = {
                        options.followSystem = false
                        darkThemeEnabled = it
                        playerPreferences.setDarkTheme(it)
                    },
                    libraryAccessGranted = libraryAccessGranted,
                    onRequestLibraryAccess = { permissionRequest.launch(requiredVideoPermissions()) },
                    onOpenVideo = { openVideo.launch(arrayOf("video/*")) },
                    activeVideoUri = activeVideoUri,
                    activeVideoTitle = activeVideoTitle,
                    activeVideoPositionMs = activeVideoPositionMs,
                    onStartVideo = ::startVideo,
                    onCloseVideo = { activeVideoUri = null },
                )
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openIncoming(intent)
    }

    private fun openIncoming(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data?.takeIf { it.scheme == "content" } ?: return
        val mime = runCatching { contentResolver.getType(uri) }.getOrNull() ?: intent.type
        if (mime?.startsWith("video/") != true) return
        startVideo(uri.toString(), queryDisplayName(uri) ?: "Selected video", 0)
    }

    override fun onResume() {
        super.onResume()
        libraryAccessGranted = hasVideoAccess(this)
    }

    private fun startVideo(uri: String, title: String, positionMs: Long) {
        activeVideoUri = uri
        activeVideoTitle = title
        activeVideoPositionMs = if (positionMs < 0L || !playerPreferences.rememberPosition()) {
            0L
        } else if (positionMs > 0L) {
            positionMs
        } else {
            playbackProgressStore.position(uri.toUri())
        }
    }

    private fun queryDisplayName(uri: android.net.Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor: Cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && column >= 0) cursor.getString(column) else null
        }
    }.getOrNull()
}
