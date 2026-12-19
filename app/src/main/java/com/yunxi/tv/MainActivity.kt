package com.yunxi.tv

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.webkit.CookieManager
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.FileProvider
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yunxi.tv.data.TvStore
import com.yunxi.tv.databinding.ActivityMainBinding
import com.yunxi.tv.databinding.DialogLanguageBinding
import com.yunxi.tv.databinding.DialogTxtBrowserBinding
import com.yunxi.tv.databinding.DialogTxtTransferBinding
import com.yunxi.tv.databinding.DialogUpdateProgressBinding
import com.yunxi.tv.databinding.RowActionBinding
import com.yunxi.tv.i18n.AppLanguage
import com.yunxi.tv.i18n.I18n
import com.yunxi.tv.model.ChannelItem
import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.model.PlayItem
import com.yunxi.tv.model.PlayKind
import com.yunxi.tv.model.SectionKind
import com.yunxi.tv.model.TvSection
import com.yunxi.tv.theme.AppTheme
import com.yunxi.tv.theme.AppThemeManager
import com.yunxi.tv.ui.ActionSpec
import com.yunxi.tv.ui.ChannelAdapter
import com.yunxi.tv.ui.Dialogs
import com.yunxi.tv.ui.FocusRingView
import com.yunxi.tv.ui.RemoteCursorView
import com.yunxi.tv.ui.SectionRailAdapter
import com.yunxi.tv.ui.SourceEditorDialog
import com.yunxi.tv.ui.SpeedTestCache
import com.yunxi.tv.ui.SpeedTestDialog
import com.yunxi.tv.ui.UiKit
import com.yunxi.tv.ui.VideoSectionDialog
import com.yunxi.tv.ui.WebSettingsDialog
import com.yunxi.tv.ui.showNameDialog
import com.yunxi.tv.ui.storageAccessNeeded
import com.yunxi.tv.util.AuthorAvatarLoader
import com.yunxi.tv.util.AuthorInfo
import com.yunxi.tv.util.AvailableUpdate
import com.yunxi.tv.util.MediaScanner
import com.yunxi.tv.util.RemoteScroll
import com.yunxi.tv.util.ScanResult
import com.yunxi.tv.util.SourceParser
import com.yunxi.tv.util.TxtUploadServer
import com.yunxi.tv.util.UpdateChecker
import com.yunxi.tv.util.UpdateClient
import com.yunxi.tv.util.sectionCopyLines
import com.yunxi.tv.web.WebController
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale
import kotlin.math.abs

internal const val EXTRA_REOPEN_SETTINGS = "com.yunxi.tv.extra.REOPEN_SETTINGS"

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var store: TvStore
    private lateinit var trackSelector: DefaultTrackSelector
    private lateinit var player: ExoPlayer
    private var webController: WebController? = null
    private var authorAvatarRefreshThread: Thread? = null
    private var remoteCursorView: RemoteCursorView? = null
    private var cursorX = 0f
    private var cursorY = 0f
    private var cursorPlaced = false
    private var cursorClickPending = false

    private lateinit var sectionAdapter: SectionRailAdapter
    private lateinit var channelAdapter: ChannelAdapter

    private var currentSectionId: String? = null
    private var currentItems: List<PlayItem> = emptyList()
    private var currentIndex: Int = -1
    private var currentItem: PlayItem? = null
    private var currentMode: PlayKind? = null

    private data class FolderCache(val folder: String, val result: ScanResult)
    private val folderCache = mutableMapOf<String, FolderCache>()

    private var channelPanelOpen = false
    private var settingsPanelOpen = false
    private var channelPanelWidth = 0
    private var settingsPanelWidth = 0

    private var webFullscreenActive = false
    private var playbackErrors = 0
    private var wasPlayingBeforeBackground = false
    private var lastStorageAccess = true

    private var videoSpeed = 1.0f
    private var isScrubbing = false
    private var videoControlsShownForCurrent = false

    private var pendingEditorDialog: SourceEditorDialog? = null
    private var pendingVideoDialog: VideoSectionDialog? = null
    private var pendingReplaceSectionId: String? = null

    private val resolutionChips = mutableListOf<Pair<Int, TextView>>()
    private val aspectChips = mutableListOf<Pair<String, TextView>>()
    private val speedChips = mutableListOf<Pair<Float, TextView>>()
    private val languageChips = mutableListOf<Pair<String, TextView>>()
    private val themeItems = mutableListOf<Pair<AppTheme, LinearLayout>>()
    private val cursorSpeedChips = mutableListOf<Pair<Int, TextView>>()
    private val scrollSpeedChips = mutableListOf<Pair<Int, TextView>>()
    private var scrollUpKeyChip: TextView? = null
    private var scrollDownKeyChip: TextView? = null
    /** -1 = waiting for an up-scroll key, +1 = waiting for a down-scroll key. */
    private var pendingScrollKeyDir = 0
    private var txtUploadServer: TxtUploadServer? = null
    private var txtTransferDialog: Dialog? = null
    private var pendingOpenTxtBrowser = false

    private var sniffPrompted = false
    private var sniffSuppressNextWebPlay = false
    private var nativeSniffFallback: PlayItem? = null
    private var currentPlayHeaders: Map<String, String> = emptyMap()
    private var sniffStallTask: Runnable? = null
    private var sniffNudgeTask: Runnable? = null
    private var sniffNudgeCount = 0

    private val mainHandler = Handler(Looper.getMainLooper())
    private var hideHudRunnable: Runnable? = null
    private var hideControlsTask: Runnable? = null
    private var autoRetryTask: Runnable? = null
    private var updateCheckRunning = false
    private var updatePromptShown = false
    private var updateDownloadThread: Thread? = null
    private var updateDownloadDialog: Dialog? = null
    @Volatile private var updateDownloadCancelled = false
    private var updateDownloadGeneration = 0
    private var pendingInstallApkPath: String? = null

    // Gesture state
    private var gestureTracking = false
    private var gesturePointerId = 0
    private var gestureStartX = 0f
    private var gestureStartY = 0f
    private var gestureStartTime = 0L
    private var gestureSwiped = false
    private var gestureMovedFar = false
    private var touchSlop = 0f
    private var swipeThreshold = 0f

    private val m3uFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePickedM3u(uri)
    }
    private val pickVideoTextFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            takePersistableFolderAccess(uri)
            val dialog = pendingVideoDialog
            if (dialog != null && dialog.isShowing()) dialog.applyPickedFolder(uri)
        }
    }
    private val replaceFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val sectionId = pendingReplaceSectionId
        pendingReplaceSectionId = null
        if (uri != null && sectionId != null) handleReplaceFolderResult(sectionId, uri)
    }
    private val storagePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onStorageAccessGained()
        } else {
            pendingOpenTxtBrowser = false
            UiKit.toast(this, "没有获得文件读取权限")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = TvStore(this)
        store.load()
        AppThemeManager.applyTo(this, store.themeId)
        I18n.init(this, store.language)
        val reopenSettings = intent?.getBooleanExtra(EXTRA_REOPEN_SETTINGS, false) == true
        intent?.removeExtra(EXTRA_REOPEN_SETTINGS)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        swipeThreshold = UiKit.dp(this, 40).toFloat()
        hideSystemBars()

        folderCache.clear()
        SpeedTestCache.results.clear()
        lastStorageAccess = storageAccessNeeded(this)

        setupPanels()
        setupPlayer()
        setupWeb()
        setupVideoControls()
        setupSettings()
        setupOnboarding()
        setupActionButtons()
        setupProgressTicker()
        setupRemoteCursor()
        setupFocusRing()

        rebuildChannelPanel()
        if (store.sections.isEmpty()) {
            showOnboarding()
        } else {
            val initial = chooseInitialSection()
            if (initial != null) activateSection(initial.id, preferredItemKey = store.lastPlayedKey) else showOnboarding()
        }
        I18n.localizeTree(b.root)
        if (reopenSettings && store.sections.isNotEmpty() && b.onboarding.root.visibility != View.VISIBLE) {
            openSettings()
        }
        reconcileLauncherIconIfNeeded()
        if (savedInstanceState == null) {
            // Startup check is silent unless a newer GitHub release exists.
            mainHandler.postDelayed({ checkForUpdates(manual = false) }, 1_600L)
        }
    }

    /**
     * The system keeps activity-alias enabled flags even after app data is
     * cleared, while our stored theme resets to default. If the visible icon no
     * longer matches the stored theme, move to a task hosted by the right alias.
     */
    private fun reconcileLauncherIconIfNeeded() {
        if (AppThemeManager.isLauncherAliasInSync(applicationContext, store.themeId)) return
        if (!AppThemeManager.enableLauncherAlias(applicationContext, store.themeId)) return
        val launch = Intent()
            .setComponent(AppThemeManager.launcherComponent(applicationContext, store.themeId))
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            )
        if (settingsPanelOpen) launch.putExtra(EXTRA_REOPEN_SETTINGS, true)
        startActivity(launch)
        AppThemeManager.disableOtherLauncherAliases(applicationContext, store.themeId)
    }

    // ---------------------------------------------------------------------------------------------
    // Window / lifecycle
    // ---------------------------------------------------------------------------------------------

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, b.root)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        if (currentMode == PlayKind.LIVE || currentMode == PlayKind.LOCAL) {
            if (wasPlayingBeforeBackground) {
                player.play()
            }
        } else if (currentMode == PlayKind.WEB) {
            webController?.resumeHost()
        }
        wasPlayingBeforeBackground = false
    }

    override fun onResume() {
        super.onResume()
        if (I18n.refreshSystemLanguageIfNeeded(this)) {
            if (settingsPanelOpen) intent?.putExtra(EXTRA_REOPEN_SETTINGS, true)
            recreate()
            return
        }
        hideSystemBars()
        pendingVideoDialog?.takeIf { it.isShowing() }?.refreshStorageButton()
        val needed = storageAccessNeeded(this)
        if (pendingOpenTxtBrowser && !needed) {
            pendingOpenTxtBrowser = false
            showTxtFileBrowser()
        }
        if (lastStorageAccess && !needed) {
            onStorageAccessGained()
        }
        lastStorageAccess = needed
        resumePendingUpdateInstallIfAllowed()
    }

    override fun onStop() {
        cancelAutoRetry()
        if (currentMode == PlayKind.LIVE || currentMode == PlayKind.LOCAL) {
            wasPlayingBeforeBackground = player.playWhenReady &&
                player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED
            if (wasPlayingBeforeBackground) player.pause()
        } else if (currentMode == PlayKind.WEB) {
            webController?.pauseHost()
        }
        store.save()
        super.onStop()
    }

    override fun onDestroy() {
        updateDownloadGeneration++
        updateDownloadCancelled = true
        updateDownloadDialog?.takeIf { it.isShowing }?.dismiss()
        updateDownloadDialog = null
        mainHandler.removeCallbacksAndMessages(null)
        cancelAutoRetry()
        stopTxtTransferServer()
        webController?.destroy()
        webController = null
        if (::player.isInitialized) {
            player.removeListener(playerListener)
            player.release()
        }
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (pendingScrollKeyDir != 0) {
            cancelScrollKeyCapture()
            return
        }
        if (channelPanelOpen) {
            closeChannels()
            return
        }
        if (settingsPanelOpen) {
            closeSettings()
            return
        }
        if (currentMode == PlayKind.LOCAL && b.videoOverlay.visibility == View.VISIBLE) {
            cancelHideControls()
            b.speedMenu.visibility = View.GONE
            b.videoOverlay.visibility = View.GONE
            return
        }
        if (currentMode == PlayKind.WEB && b.btnExitFullscreen.visibility == View.VISIBLE) {
            exitWebFullscreenByUser()
            return
        }
        if (currentMode == PlayKind.WEB && webController?.goBack() == true) {
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    // ---------------------------------------------------------------------------------------------
    // Player
    // ---------------------------------------------------------------------------------------------

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (currentMode != PlayKind.LIVE && currentMode != PlayKind.LOCAL) return
            if (nativeSniffFallback != null) {
                Log.i(
                    "YunxiPlay",
                    "state=$playbackState isPlaying=${player.isPlaying} pos=${player.currentPosition} " +
                        "buffered=${player.bufferedPosition} totalBuffered=${player.totalBufferedDuration}"
                )
            }
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    if (nativeSniffFallback != null) armSniffNativeStallWatch()
                    if (currentMode == PlayKind.LOCAL && b.videoOverlay.visibility == View.VISIBLE) {
                        hideLoading()
                    } else {
                        showLoading(if (currentMode == PlayKind.LOCAL) "正在缓冲视频…" else "正在缓冲直播源…")
                    }
                }
                Player.STATE_READY -> onPlayerReady()
                Player.STATE_ENDED -> onPlayerEnded()
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (currentMode != PlayKind.LIVE && currentMode != PlayKind.LOCAL) return
            if (isPlaying) {
                hideLoading()
                if (nativeSniffFallback != null) cancelSniffNativeStallWatch()
            }
            if (currentMode == PlayKind.LOCAL) {
                updatePlayPauseIcon()
                if (isPlaying) {
                    if (!isScrubbing && b.speedMenu.visibility != View.VISIBLE && !isPanelOpen()) {
                        scheduleHideControls(3500)
                    }
                } else {
                    cancelHideControls()
                    if (player.playbackState == Player.STATE_READY && !isPanelOpen() &&
                        b.errorOverlay.visibility != View.VISIBLE
                    ) {
                        showVideoControls(false)
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (currentMode != PlayKind.LIVE && currentMode != PlayKind.LOCAL) return
            handlePlayerError(error)
        }
    }

    private fun setupPlayer() {
        trackSelector = DefaultTrackSelector(this)
        player = ExoPlayer.Builder(this)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        b.playerView.player = player
        b.playerView.setShutterBackgroundColor(Color.BLACK)
        player.addListener(playerListener)
        applyTrackSelection()
        applyAspectRatio()
        b.playerHost.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                if (store.aspectRatio == "4:3" || store.aspectRatio == "16:9") applyAspectRatio()
            }
        }
        b.playerView.visibility = View.VISIBLE
    }

    private fun applyTrackSelection() {
        val params = trackSelector.parameters.buildUpon()
        when (store.resolutionHeight) {
            1080 -> params.setMaxVideoSize(1920, 1080)
            720 -> params.setMaxVideoSize(1280, 720)
            480 -> params.setMaxVideoSize(854, 480)
            else -> params.clearVideoSizeConstraints()
        }
        params.setExceedVideoConstraintsIfNecessary(true)
            .setExceedRendererCapabilitiesIfNecessary(true)
            .setForceHighestSupportedBitrate(false)
        trackSelector.setParameters(params.build())
    }

    private fun applyAspectRatio() {
        val lp = b.playerView.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        when (store.aspectRatio) {
            "zoom" -> {
                b.playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                lp.width = FrameLayout.LayoutParams.MATCH_PARENT
                lp.height = FrameLayout.LayoutParams.MATCH_PARENT
                lp.gravity = Gravity.CENTER
            }
            "stretch" -> {
                b.playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                lp.width = FrameLayout.LayoutParams.MATCH_PARENT
                lp.height = FrameLayout.LayoutParams.MATCH_PARENT
                lp.gravity = Gravity.CENTER
            }
            "16:9", "4:3" -> {
                // Media3 1.5's PlayerView derives its internal aspect ratio from
                // the current video format. To force a display ratio, size the
                // PlayerView itself inside the black playerHost instead.
                val ratio = if (store.aspectRatio == "16:9") 16f / 9f else 4f / 3f
                val hostW = b.playerHost.width
                val hostH = b.playerHost.height
                if (hostW > 0 && hostH > 0) {
                    if (hostW.toFloat() / hostH > ratio) {
                        lp.height = hostH
                        lp.width = (hostH * ratio).toInt().coerceAtLeast(1)
                    } else {
                        lp.width = hostW
                        lp.height = (hostW / ratio).toInt().coerceAtLeast(1)
                    }
                } else {
                    lp.width = FrameLayout.LayoutParams.MATCH_PARENT
                    lp.height = FrameLayout.LayoutParams.MATCH_PARENT
                }
                lp.gravity = Gravity.CENTER
                b.playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            else -> {
                b.playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                lp.width = FrameLayout.LayoutParams.MATCH_PARENT
                lp.height = FrameLayout.LayoutParams.MATCH_PARENT
                lp.gravity = Gravity.CENTER
            }
        }
        b.playerView.layoutParams = lp
    }

    private fun prepareAndPlay(item: PlayItem, headers: Map<String, String> = emptyMap()) {
        val uri = Uri.parse(item.url)
        val path = item.url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val mediaBuilder = MediaItem.Builder().setUri(uri).setMediaId(item.key)
        when {
            path.endsWith(".m3u8") -> mediaBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            path.endsWith(".mpd") -> mediaBuilder.setMimeType("application/dash+xml")
        }
        val mediaItem = mediaBuilder.build()
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme == "rtsp" || scheme == "rtsps") {
            player.setMediaSource(RtspMediaSource.Factory().createMediaSource(mediaItem))
        } else if (headers.isNotEmpty() && (path.endsWith(".m3u8") || path.endsWith(".m3u"))) {
            // Chromium sniffed HLS stream: reuse its Referer/Cookie/UA so the
            // CDN accepts ExoPlayer's playlist and segment requests.
            val httpFactory = DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(headers)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .setAllowCrossProtocolRedirects(true)
            val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
            player.setMediaSource(HlsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem))
        } else {
            player.setMediaItem(mediaItem)
        }
        player.prepare()
        player.playWhenReady = true
    }

    private fun onPlayerReady() {
        hideLoading()
        cancelSniffNativeStallWatch()
        playbackErrors = 0
        if (currentMode == PlayKind.LIVE && currentPlayHeaders.isNotEmpty()) {
            showHud(
                currentItem?.title ?: "原生播放",
                "已改用原生 ExoPlayer 播放 · 更省电视资源"
            )
        }
        if (currentMode == PlayKind.LOCAL) {
            updateVideoProgressUi()
            updatePlayPauseIcon()
            if (!videoControlsShownForCurrent && !isPanelOpen()) {
                videoControlsShownForCurrent = true
                showVideoControls(true)
            }
        }
    }

    private fun onPlayerEnded() {
        hideLoading()
        cancelSniffNativeStallWatch()
        if (currentMode == PlayKind.LOCAL) {
            cancelHideControls()
            showVideoControls(false)
            updatePlayPauseIcon()
            val duration = player.duration
            if (duration != C.TIME_UNSET && duration > 0) {
                b.seekBar.progress = 1000
                b.tvCurrentTime.text = com.yunxi.tv.util.formatPlaybackTime(duration)
            }
        } else if (currentMode == PlayKind.LIVE) {
            showError(
                "直播播放已结束",
                "这个直播源停止了播放，可以重新连接，或上下滑动切换其他频道。",
                testAvailable = true
            )
        }
    }

    private fun handlePlayerError(error: PlaybackException) {
        hideLoading()
        val sniffFallback = nativeSniffFallback
        if (sniffFallback != null) {
            Log.i("YunxiSniff", "native playback failed (${error.errorCodeName}); fallback to webpage")
            fallbackFromSniffedNative("原生播放失败，已切回网页播放")
            return
        }
        val item = currentItem ?: return
        if (item.kind == PlayKind.LIVE && store.autoReconnect && playbackErrors == 0) {
            playbackErrors++
            showLoading("直播连接中断，正在自动重连…")
            cancelAutoRetry()
            val key = item.key
            val task = Runnable {
                if (currentItem?.key == key && currentMode == PlayKind.LIVE) {
                    player.prepare()
                    player.playWhenReady = true
                }
            }
            autoRetryTask = task
            mainHandler.postDelayed(task, 2500)
            return
        }
        val (title, hint) = friendlyPlayerError(error, item.kind)
        val detail = buildString {
            append(hint)
            append("\n")
            if (item.kind == PlayKind.LIVE) {
                append(com.yunxi.tv.util.hostOf(item.url))
                append(" · ")
            }
            append(error.errorCodeName)
        }
        showError(title, detail, testAvailable = item.kind == PlayKind.LIVE)
    }

    private fun friendlyPlayerError(error: PlaybackException, kind: PlayKind): Pair<String, String> {
        val live = kind == PlayKind.LIVE
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                (if (live) "连接直播源超时" else "读取视频超时") to "服务器或文件在限定时间内没有响应，请检查网络后重试。"
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
                if (live) "无法连接到直播源" to "请检查网络是否可用，或确认直播源地址仍然有效。"
                else "无法读取这个视频" to "请确认文件仍然存在，并且应用有读取该文件夹的权限。"
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "直播源服务器返回错误" to "链接可能已失效、需要鉴权，或服务器暂时不可用。可以测速查看 HTTP 状态。"
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                if (live) "找不到直播源" to "服务器返回 404，请检查链接地址是否仍然有效。"
                else "找不到这个视频文件" to "文件可能已被移动、重命名或删除，请在频道页重新扫描文件夹。"
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "没有读取权限" to "请重新选择文件夹，或在视频分区里授权读取设备文件。"
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "直播源播放列表无法解析" to "链接返回的内容不是有效的直播流，或播放列表格式不受支持。"
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                if (live) "直播源格式无法播放" to "请确认这是可播放的 HLS / FLV / MP4 / RTSP 直播源。"
                else "视频文件格式无法播放" to "文件可能已损坏，或容器格式不受支持。"
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                if (live) "设备无法解码这个直播源" to "直播源可能使用了设备不支持的编码（例如部分 HEVC / AV1 流）。"
                else "设备无法解码这个视频" to "视频可能使用了不支持的编码或过高的分辨率，请尝试其他文件。"
            else -> if (live) "直播源播放出错" to "可以点击“重新连接”再试一次，或切换到其他频道。"
            else "本地视频播放出错" to "可以点击“重新打开”再试一次，或切换到其他视频。"
        }
    }

    private fun cancelAutoRetry() {
        autoRetryTask?.let { mainHandler.removeCallbacks(it) }
        autoRetryTask = null
    }

    // ---------------------------------------------------------------------------------------------
    // Web
    // ---------------------------------------------------------------------------------------------

    private fun setupWeb() {
        webController = WebController(
            this,
            b.webView,
            { b.root.width - b.root.paddingLeft - b.root.paddingRight },
            object : WebController.Listener {
                override fun onWebLoading(url: String) {
                    if (currentMode != PlayKind.WEB) return
                    webFullscreenActive = false
                    hideError()
                    showLoading("正在打开网页…")
                    refreshEdgeHints()
                }

                override fun onWebFinished(url: String, title: String?) {
                    if (currentMode != PlayKind.WEB) return
                    hideLoading()
                    refreshEdgeHints()
                }

                override fun onWebFailed(title: String, detail: String) {
                    if (currentMode != PlayKind.WEB) return
                    webFullscreenActive = false
                    hideLoading()
                    showError(title, detail, testAvailable = true)
                }

                override fun onFullscreenChanged(active: Boolean) {
                    if (currentMode != PlayKind.WEB) return
                    webFullscreenActive = active
                    refreshEdgeHints()
                }

                override fun onWebStreamFound(url: String, headers: Map<String, String>) {
                    if (currentMode != PlayKind.WEB) return
                    onSniffCandidate(url, headers)
                }
            }
        )
    }

    private fun exitWebFullscreenByUser() {
        if (currentMode != PlayKind.WEB) return
        b.webView.evaluateJavascript(
            "window.__yunxiExitFullscreen && window.__yunxiExitFullscreen();",
            null
        )
        webFullscreenActive = false
        refreshEdgeHints()
    }

    /**
     * Called for HLS playlist requests seen by the WebView. Only web items with
     * the per-item nativePlayer switch enabled take this path. The switch is
     * in that channel's 网页设置; there is no interruption dialog any more.
     */
    private fun onSniffCandidate(url: String, headers: Map<String, String>) {
        val item = currentItem ?: return
        if (currentMode != PlayKind.WEB) return
        if (!item.webPrefs.nativePlayer) return
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?')
        if (!path.endsWith(".m3u8") && !path.endsWith(".m3u")) return
        if (path.contains("/ad/") || path.contains("advert") || path.contains("preroll") || path.contains("splash")) {
            Log.i("YunxiSniff", "skip ad-like candidate $url")
            return
        }
        Log.i("YunxiSniff", "found $url headers=${headers.keys.sorted()}")
        if (sniffPrompted) return
        sniffPrompted = true
        val nativeHeaders = buildSniffHeaders(url, headers)
        Log.i("YunxiSniff", "switch native url=$url headerKeys=${nativeHeaders.keys.sorted()}")
        val native = item.copy(kind = PlayKind.LIVE, url = url)
        playItem(native, sniffFallback = item, playHeaders = nativeHeaders)
        armSniffNativeStallWatch()
    }

    private fun buildSniffHeaders(url: String, rawHeaders: Map<String, String>): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val allowed = setOf("user-agent", "referer", "origin", "cookie", "accept", "accept-language")
        for ((k, v) in rawHeaders) {
            if (k.lowercase(Locale.US) in allowed && v.isNotBlank()) out[k] = v
        }
        fun has(name: String) = out.keys.any { it.equals(name, ignoreCase = true) }
        if (!has("User-Agent")) {
            val ua = runCatching { b.webView.settings.userAgentString }.getOrNull()
            if (!ua.isNullOrBlank()) out["User-Agent"] = ua
        }
        if (!has("Cookie")) {
            val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            if (!cookie.isNullOrBlank()) out["Cookie"] = cookie
        }
        if (!has("Referer")) currentItem?.url?.let { out["Referer"] = it }
        return out
    }

    /**
     * Some live HLS servers (notably CCTV's CDN) hand ExoPlayer a playlist that
     * initializes MediaCodec but never reaches READY. ExoPlayer doesn't emit an
     * error in that case, so the old fallback never ran. Watch the first ten
     * seconds and return to the original webpage if no picture starts.
     */
    private fun armSniffNativeStallWatch() {
        cancelSniffNativeStallWatch()
        if (nativeSniffFallback == null) return
        val key = currentItem?.key
        if (sniffNudgeCount == 0) {
            val nudge = Runnable {
                sniffNudgeTask = null
                if (currentMode != PlayKind.LIVE || nativeSniffFallback == null || currentItem?.key != key) return@Runnable
                if (sniffNudgeCount != 0 || player.playbackState != Player.STATE_BUFFERING) return@Runnable
                if (player.bufferedPosition > 2000) {
                    sniffNudgeCount = 1
                    val target = (player.bufferedPosition - 300).coerceAtLeast(0)
                    Log.i(
                        "YunxiSniff",
                        "live nudge seekTo=$target from=${player.currentPosition} buffered=${player.bufferedPosition} " +
                            "totalBuffered=${player.totalBufferedDuration}"
                    )
                    player.seekTo(target)
                }
            }
            sniffNudgeTask = nudge
            mainHandler.postDelayed(nudge, 3_000L)
        }
        val task = Runnable {
            sniffStallTask = null
            if (currentMode != PlayKind.LIVE || nativeSniffFallback == null || currentItem?.key != key) return@Runnable
            val ready = player.playbackState == Player.STATE_READY && player.isPlaying
            Log.i(
                "YunxiSniff",
                "native watchdog state=${player.playbackState} isPlaying=${player.isPlaying} " +
                    "pos=${player.currentPosition} buffered=${player.bufferedPosition} " +
                    "totalBuffered=${player.totalBufferedDuration}"
            )
            if (!ready) fallbackFromSniffedNative("原生播放 10 秒内仍未出画面，已切回原网页")
        }
        sniffStallTask = task
        mainHandler.postDelayed(task, 10_000L)
    }

    private fun cancelSniffNativeStallWatch() {
        sniffStallTask?.let { mainHandler.removeCallbacks(it) }
        sniffStallTask = null
        sniffNudgeTask?.let { mainHandler.removeCallbacks(it) }
        sniffNudgeTask = null
    }

    private fun fallbackFromSniffedNative(message: String) {
        val fallback = nativeSniffFallback ?: return
        nativeSniffFallback = null
        cancelAutoRetry()
        cancelSniffNativeStallWatch()
        sniffSuppressNextWebPlay = true
        Log.i("YunxiSniff", "fallback to webpage: $message")
        UiKit.toast(this, message)
        playItem(fallback)
    }

    // ---------------------------------------------------------------------------------------------
    // Panels
    // ---------------------------------------------------------------------------------------------

    private fun setupPanels() {
        val width = resources.displayMetrics.widthPixels
        channelPanelWidth = minOf(
            UiKit.dp(this, 500),
            maxOf(UiKit.dp(this, 400), (width * 0.68f).toInt())
        )
        settingsPanelWidth = minOf(
            UiKit.dp(this, 410),
            maxOf(UiKit.dp(this, 350), (width * 0.58f).toInt())
        )
        b.channelPanel.root.layoutParams.width = channelPanelWidth
        b.settingsPanel.root.layoutParams.width = settingsPanelWidth
        val settingsLp = b.settingsPanel.root.layoutParams as? FrameLayout.LayoutParams
        if (settingsLp != null) {
            settingsLp.gravity = Gravity.END
            b.settingsPanel.root.layoutParams = settingsLp
        }
        b.channelPanel.root.visibility = View.GONE
        b.settingsPanel.root.visibility = View.GONE
        b.channelPanel.root.translationX = -channelPanelWidth.toFloat()
        b.settingsPanel.root.translationX = settingsPanelWidth.toFloat()
        b.scrim.visibility = View.GONE
        b.scrim.alpha = 1f
        b.scrim.setOnClickListener { closeBothPanels() }

        sectionAdapter = SectionRailAdapter { section -> onSectionTapped(section) }
        channelAdapter = ChannelAdapter(
            onPlay = { position -> onChannelRowPlayed(position) },
            onWebSettings = { item -> openWebSettingsFor(item) },
            onMore = { item -> showItemActions(item) }
        )
        b.channelPanel.sectionRail.layoutManager = LinearLayoutManager(this)
        b.channelPanel.sectionRail.adapter = sectionAdapter
        b.channelPanel.sectionRail.itemAnimator = null
        b.channelPanel.channelList.layoutManager = LinearLayoutManager(this)
        b.channelPanel.channelList.adapter = channelAdapter
        b.channelPanel.channelList.itemAnimator = null
    }

    private fun setupActionButtons() {
        b.btnExitFullscreen.setOnClickListener { exitWebFullscreenByUser() }
        // Two jobs: in touch-enabled webpage mode they are the only chrome
        // above the WebView, and in remote-cursor mode the pointer can click
        // them from live, webpage or local playback.
        b.webEdgeLeft.setOnClickListener {
            if (currentMode == PlayKind.WEB || store.cursorEnabled) openChannels()
        }
        b.webEdgeRight.setOnClickListener {
            if (currentMode == PlayKind.WEB || store.cursorEnabled) openSettings()
        }
        b.channelPanel.btnCloseChannels.setOnClickListener { closeChannels() }
        b.channelPanel.btnAddLive.setOnClickListener { openUnifiedSourceEditor() }
        b.channelPanel.btnAddTxt.setOnClickListener { showAddTxtOptions() }
        b.channelPanel.btnAddSection.setOnClickListener { showCreateSectionDialog() }
        b.channelPanel.btnAddVideo.setOnClickListener { openVideoSectionDialog() }
        b.channelPanel.btnSectionManage.setOnClickListener {
            val section = store.sectionById(currentSectionId) ?: store.sections.firstOrNull()
            if (section != null) showSectionActions(section)
        }
        b.settingsPanel.btnCloseSettings.setOnClickListener { closeSettings() }
    }

    private fun isPanelOpen(): Boolean = channelPanelOpen || settingsPanelOpen

    private fun openChannels() {
        if (b.onboarding.root.visibility == View.VISIBLE) return
        if (channelPanelOpen) return
        if (pendingScrollKeyDir != 0) cancelScrollKeyCapture()
        hideHud()
        cancelHideControls()
        b.speedMenu.visibility = View.GONE
        b.videoOverlay.visibility = View.GONE
        if (settingsPanelOpen) {
            settingsPanelOpen = false
            b.settingsPanel.root.animate().cancel()
            b.settingsPanel.root.visibility = View.GONE
            b.settingsPanel.root.translationX = settingsPanelWidth.toFloat()
        }
        rebuildChannelPanel()
        channelPanelOpen = true
        b.scrim.animate().cancel()
        b.scrim.visibility = View.VISIBLE
        b.scrim.alpha = 0f
        b.scrim.animate().alpha(1f).setDuration(180).start()
        val panel = b.channelPanel.root
        panel.animate().cancel()
        panel.visibility = View.VISIBLE
        panel.translationX = -channelPanelWidth.toFloat()
        panel.animate()
            .translationX(0f)
            .setDuration(230)
            .setInterpolator(DecelerateInterpolator())
            .start()
        refreshEdgeHints()
        if (!store.cursorEnabled) focusChannelPanelInitial()
    }

    private fun openSettings() {
        if (b.onboarding.root.visibility == View.VISIBLE) return
        if (settingsPanelOpen) return
        hideHud()
        cancelHideControls()
        b.speedMenu.visibility = View.GONE
        b.videoOverlay.visibility = View.GONE
        if (channelPanelOpen) {
            channelPanelOpen = false
            b.channelPanel.root.animate().cancel()
            b.channelPanel.root.visibility = View.GONE
            b.channelPanel.root.translationX = -channelPanelWidth.toFloat()
        }
        refreshSettingsUi()
        settingsPanelOpen = true
        b.scrim.animate().cancel()
        b.scrim.visibility = View.VISIBLE
        b.scrim.alpha = 0f
        b.scrim.animate().alpha(1f).setDuration(180).start()
        val panel = b.settingsPanel.root
        panel.animate().cancel()
        panel.visibility = View.VISIBLE
        panel.translationX = settingsPanelWidth.toFloat()
        panel.animate()
            .translationX(0f)
            .setDuration(230)
            .setInterpolator(DecelerateInterpolator())
            .start()
        refreshEdgeHints()
        if (!store.cursorEnabled) focusSettingsInitial()
    }

    private fun closeChannels() {
        if (!channelPanelOpen) return
        channelPanelOpen = false
        val panel = b.channelPanel.root
        panel.animate().cancel()
        panel.animate()
            .translationX(-channelPanelWidth.toFloat())
            .setDuration(190)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { if (!channelPanelOpen) panel.visibility = View.GONE }
            .start()
        hideScrimIfNeeded()
        onPanelClosed()
    }

    private fun closeSettings() {
        if (!settingsPanelOpen) return
        if (pendingScrollKeyDir != 0) cancelScrollKeyCapture()
        settingsPanelOpen = false
        val panel = b.settingsPanel.root
        panel.animate().cancel()
        panel.animate()
            .translationX(settingsPanelWidth.toFloat())
            .setDuration(190)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { if (!settingsPanelOpen) panel.visibility = View.GONE }
            .start()
        hideScrimIfNeeded()
        onPanelClosed()
    }

    private fun closeBothPanels() {
        closeChannels()
        closeSettings()
    }

    private fun closePanelsNow() {
        if (pendingScrollKeyDir != 0) cancelScrollKeyCapture()
        channelPanelOpen = false
        settingsPanelOpen = false
        b.channelPanel.root.animate().cancel()
        b.settingsPanel.root.animate().cancel()
        b.channelPanel.root.visibility = View.GONE
        b.settingsPanel.root.visibility = View.GONE
        b.channelPanel.root.translationX = -channelPanelWidth.toFloat()
        b.settingsPanel.root.translationX = settingsPanelWidth.toFloat()
        b.scrim.animate().cancel()
        b.scrim.visibility = View.GONE
        b.scrim.alpha = 1f
        refreshEdgeHints()
    }

    private fun hideScrimIfNeeded() {
        if (channelPanelOpen || settingsPanelOpen) return
        b.scrim.animate().cancel()
        b.scrim.animate()
            .alpha(0f)
            .setDuration(170)
            .withEndAction {
                if (!channelPanelOpen && !settingsPanelOpen) {
                    b.scrim.visibility = View.GONE
                    b.scrim.alpha = 1f
                }
            }
            .start()
    }

    private fun onPanelClosed() {
        refreshEdgeHints()
        if (currentMode == PlayKind.LOCAL && currentItem != null &&
            (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED) &&
            !player.isPlaying && b.errorOverlay.visibility != View.VISIBLE
        ) {
            showVideoControls(false)
        }
    }

    private fun refreshEdgeHints() {
        val sidebar = isPanelOpen()
        val errorShown = b.errorOverlay.visibility == View.VISIBLE
        val touchWebEdges = currentMode == PlayKind.WEB && currentItem != null &&
            store.allowWebTouch && b.webView.visibility == View.VISIBLE
        // Cursor mode needs the same two pills on every playback kind so the
        // pointer can leave the page and open Channels/Settings.
        val showEdges = currentItem != null && !sidebar && !errorShown &&
            (touchWebEdges || store.cursorEnabled)
        b.webEdgeLeft.visibility = if (showEdges) View.VISIBLE else View.GONE
        b.webEdgeRight.visibility = if (showEdges) View.VISIBLE else View.GONE
        val showExit = currentMode == PlayKind.WEB && currentItem != null &&
            webFullscreenActive && !sidebar && !errorShown
        b.btnExitFullscreen.visibility = if (showExit) View.VISIBLE else View.GONE
    }

    /** D-pad focus lands on the current channel (or another useful control). */
    private fun focusChannelPanelInitial() {
        b.channelPanel.root.postDelayed({
            if (!channelPanelOpen || store.cursorEnabled) return@postDelayed
            // The WebView/PlayerView behind a side panel can otherwise keep
            // D-pad focus and swallow direction keys as page scrolling.
            b.webView.clearFocus()
            b.playerView.clearFocus()
            val list = b.channelPanel.channelList
            val target = if (list.childCount > 0) {
                list.getChildAt(currentIndex.coerceIn(0, list.childCount - 1)) ?: list.getChildAt(0)
            } else null
            if (target != null && (target.requestFocus() || target.requestFocusFromTouch())) return@postDelayed
            val rail = b.channelPanel.sectionRail
            if (rail.childCount > 0) {
                val idx = store.sections.indexOfFirst { it.id == currentSectionId }
                val railTarget = rail.getChildAt(idx.coerceIn(0, rail.childCount - 1)) ?: rail.getChildAt(0)
                if (railTarget != null && (railTarget.requestFocus() || railTarget.requestFocusFromTouch())) return@postDelayed
            }
            if (!b.channelPanel.btnAddLive.requestFocus()) b.channelPanel.btnAddLive.requestFocusFromTouch()
        }, 280)
    }

    /** D-pad focus starts at the first setting instead of nowhere. */
    private fun focusSettingsInitial() {
        b.settingsPanel.root.postDelayed({
            if (!settingsPanelOpen || store.cursorEnabled) return@postDelayed
            b.webView.clearFocus()
            b.playerView.clearFocus()
            val target = b.settingsPanel.languageRowSystem.getChildAt(0)
                ?: b.settingsPanel.languageRow1.getChildAt(0)
                ?: b.settingsPanel.btnCloseSettings
            if (!target.requestFocus()) target.requestFocusFromTouch()
        }, 280)
    }

    // ---------------------------------------------------------------------------------------------
    // Remote-control virtual cursor (TV D-pad moves pointer, OK clicks at it)
    // ---------------------------------------------------------------------------------------------
    private fun setupRemoteCursor() {
        val overlay = RemoteCursorView(this)
        overlay.visibility = View.GONE
        // Side panels use elevation for their shadows; a high Z keeps the
        // pointer above Settings/Channels panels and every control inside.
        overlay.elevation = 1000f
        b.root.addView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        remoteCursorView = overlay
        b.root.post {
            ensureCursorPosition()
            overlay.setPointer(cursorX, cursorY)
            overlay.visibility = if (store.cursorEnabled) View.VISIBLE else View.GONE
        }
    }

    private fun setupFocusRing() {
        val ring = FocusRingView(this)
        ring.elevation = 900f
        b.root.addView(
            ring,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun ensureCursorPosition() {
        val w = b.root.width
        val h = b.root.height
        if (w <= 0 || h <= 0) return
        val left = b.root.paddingLeft.toFloat()
        val right = (w - b.root.paddingRight - 1).toFloat()
        val top = b.root.paddingTop.toFloat()
        val bottom = (h - b.root.paddingBottom - 1).toFloat()
        if (!cursorPlaced) {
            cursorX = (left + right) / 2f
            cursorY = (top + bottom) / 2f
            cursorPlaced = true
        }
        cursorX = cursorX.coerceIn(left, maxOf(left, right))
        cursorY = cursorY.coerceIn(top, maxOf(top, bottom))
    }

    private fun applyCursorMode() {
        cursorClickPending = false
        val overlay = remoteCursorView ?: return
        val enabled = store.cursorEnabled
        if (enabled) {
            ensureCursorPosition()
            overlay.setPointer(cursorX, cursorY)
            overlay.visibility = View.VISIBLE
            currentFocus?.clearFocus()
        } else {
            overlay.visibility = View.GONE
            if (settingsPanelOpen) b.settingsPanel.switchRemoteCursor.requestFocus()
            else if (channelPanelOpen) focusChannelPanelInitial()
            else if (b.onboarding.root.visibility == View.VISIBLE) {
                if (!b.onboarding.btnOnboardLive.requestFocus()) {
                    b.onboarding.btnOnboardLive.requestFocusFromTouch()
                }
            }
        }
        refreshEdgeHints()
    }

    private fun moveCursorBy(dxDir: Int, dyDir: Int, repeatCount: Int) {
        ensureCursorPosition()
        val w = b.root.width
        if (w <= 0) return
        val left = b.root.paddingLeft.toFloat()
        val right = (w - b.root.paddingRight - 1).toFloat()
        val top = b.root.paddingTop.toFloat()
        val bottom = (b.root.height - b.root.paddingBottom - 1).toFloat()
        // Scale with screen width so one press covers a similar proportion on
        // a 1600px emulator and on a 3840px TV; holding OK repeats the event.
        val factors = floatArrayOf(0.65f, 1f, 1.6f, 2.4f)
        var step = w * 0.024f * factors[store.cursorSpeed.coerceIn(1, 4) - 1]
        if (repeatCount > 0) step *= 1.15f
        val nextX = (cursorX + dxDir * step).coerceIn(left, maxOf(left, right))
        var nextY = (cursorY + dyDir * step).coerceIn(top, maxOf(top, bottom))

        // Wheel-like edge scrolling. While there is more content in the list
        // under the pointer, keep it in the top/bottom hot zone and scroll the
        // list. Once the end is reached the pointer can leave the list (so the
        // fixed buttons below a channel list stay reachable as well).
        if (dyDir != 0 && isPanelOpen()) {
            val target = scrollableAtCursor()
            if (target != null) {
                val rect = viewBoundsInRoot(target)
                val hot = maxOf(UiKit.dp(this, 44).toFloat(), target.height * 0.12f)
                val edge = if (dyDir > 0) rect[3] - hot else rect[1] + hot
                val reachesEdge = if (dyDir > 0) nextY >= edge else nextY <= edge
                if (reachesEdge && target.canScrollVertically(dyDir)) {
                    scrollPanelBy(target, dyDir, repeatCount)
                    nextY = if (dyDir > 0) {
                        if (cursorY > edge) cursorY else minOf(nextY, edge)
                    } else {
                        if (cursorY < edge) cursorY else maxOf(nextY, edge)
                    }
                    nextY = nextY.coerceIn(rect[1], maxOf(rect[1], rect[3] - 1f))
                }
            }
        }

        cursorX = nextX
        cursorY = nextY
        remoteCursorView?.setPointer(cursorX, cursorY)
    }

    private fun viewBoundsInRoot(view: View): FloatArray {
        val loc = IntArray(2)
        val rootLoc = IntArray(2)
        view.getLocationInWindow(loc)
        b.root.getLocationInWindow(rootLoc)
        val x = (loc[0] - rootLoc[0]).toFloat()
        val y = (loc[1] - rootLoc[1]).toFloat()
        return floatArrayOf(x, y, x + view.width, y + view.height)
    }

    private fun cursorIsInView(view: View): Boolean {
        if (view.width <= 0 || view.height <= 0) return false
        val r = viewBoundsInRoot(view)
        return cursorX >= r[0] && cursorX < r[2] && cursorY >= r[1] && cursorY < r[3]
    }

    /** The scrollable list currently under the virtual cursor, if any. */
    private fun scrollableAtCursor(): View? {
        if (!store.cursorEnabled) return null
        if (settingsPanelOpen && cursorIsInView(b.settingsPanel.settingsScroll)) {
            return b.settingsPanel.settingsScroll
        }
        if (channelPanelOpen) {
            if (cursorIsInView(b.channelPanel.channelList)) return b.channelPanel.channelList
            if (cursorIsInView(b.channelPanel.sectionRail)) return b.channelPanel.sectionRail
        }
        return null
    }

    /** Fallback for wheel keys when the pointer is over a panel header/button. */
    private fun defaultPanelScrollable(): View? {
        if (settingsPanelOpen) return b.settingsPanel.settingsScroll
        if (!channelPanelOpen) return null
        val focused = currentFocus
        if (focused != null) {
            try {
                if (b.channelPanel.sectionRail.findContainingItemView(focused) != null) {
                    return b.channelPanel.sectionRail
                }
            } catch (_: Throwable) {}
        }
        return b.channelPanel.channelList
    }

    private fun scrollStepPx(target: View, repeatCount: Int = 0): Int {
        val factors = floatArrayOf(0.65f, 1f, 1.5f, 2.2f)
        val factor = factors[store.scrollSpeed.coerceIn(1, 4) - 1]
        val height = maxOf(target.height, UiKit.dp(this, 140))
        val base = height * 0.085f * factor
        val accel = 1f + minOf(repeatCount, 12) * 0.055f
        return maxOf(UiKit.dp(this, 22), (base * accel).toInt())
    }

    private fun scrollPanelBy(target: View, direction: Int, repeatCount: Int = 0) {
        if (!target.canScrollVertically(direction)) return
        val amount = scrollStepPx(target, repeatCount)
        Log.i("YunxiScroll", "panel scroll dir=$direction step=$amount target=${target.id}")
        target.scrollBy(0, direction * amount)
    }

    /**
     * Remote scroll-wheel keys (8/0 by default). Scrolls the panel/list under
     * the cursor when one is open, otherwise scrolls the current web page.
     */
    private fun scrollContentBy(direction: Int, repeatCount: Int) {
        if (channelPanelOpen || settingsPanelOpen) {
            val target = (if (store.cursorEnabled) scrollableAtCursor() else null)
                ?: defaultPanelScrollable()
                ?: return
            scrollPanelBy(target, direction, repeatCount)
            return
        }
        if (currentMode == PlayKind.WEB && b.webView.visibility == View.VISIBLE) {
            val factors = floatArrayOf(0.65f, 1f, 1.5f, 2.2f)
            val factor = factors[store.scrollSpeed.coerceIn(1, 4) - 1]
            val accel = 1f + minOf(repeatCount, 12) * 0.055f
            val height = maxOf(b.root.height, UiKit.dp(this, 300))
            val step = maxOf(UiKit.dp(this, 24), (height * 0.10f * factor * accel).toInt())
            Log.i("YunxiScroll", "web scroll dir=$direction step=$step")
            webController?.scrollBy(direction * step)
        }
    }

    /**
     * In the channel list a D-pad Right moves from the selected row to the
     * "设置" button, then to the three-dot menu. Left walks the same chain
     * backwards. Ordinary rows without a web-settings button skip straight
     * to the three-dot menu.
     */
    private fun handleChannelRowHorizontalFocus(keyCode: Int): Boolean {
        if (!channelPanelOpen || store.cursorEnabled) return false
        val focused = currentFocus ?: return false
        val row = try {
            b.channelPanel.channelList.findContainingItemView(focused)
        } catch (_: Throwable) {
            null
        } ?: return false
        val web = row.findViewById<View>(R.id.btnWebSettings)
        val more = row.findViewById<View>(R.id.btnMore)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (focused === web) {
                    if (more.visibility == View.VISIBLE && more.requestFocus()) return true
                } else if (focused !== more) {
                    if (web.visibility == View.VISIBLE && web.requestFocus()) return true
                    if (more.visibility == View.VISIBLE && more.requestFocus()) return true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (focused === more) {
                    if (web.visibility == View.VISIBLE && web.requestFocus()) return true
                    if (row.requestFocus()) return true
                } else if (focused === web) {
                    if (row.requestFocus()) return true
                }
            }
        }
        return false
    }

    private fun clickAtRemoteCursor() {
        if (cursorClickPending) return
        ensureCursorPosition()
        val x = cursorX
        val y = cursorY
        Log.d("YunxiCursor", "Click at ${x.toInt()},${y.toInt()}")
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        // Bypass the swipe/tap gesture router on purpose: OK at the pointer is
        // a real click on the view under it (WebView, pill, panel button...).
        dispatchCursorTouch(down)
        down.recycle()
        cursorClickPending = true
        mainHandler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            val up = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0)
            try {
                dispatchCursorTouch(up)
            } finally {
                up.recycle()
                cursorClickPending = false
            }
        }, 65)
    }

    private fun dispatchCursorTouch(event: MotionEvent): Boolean = super.dispatchTouchEvent(event)

    private fun rebuildChannelPanel() {
        val section = store.sectionById(currentSectionId)
        val metas = HashMap<String, String>()
        for (s in store.sections) {
            metas[s.id] = when (s.kind) {
                SectionKind.CHANNELS -> "${s.items.size} 个频道"
                SectionKind.VIDEO_FOLDER -> {
                    val scan = getFolderScan(s)
                    when {
                        scan.error != null -> "文件夹不可用"
                        scan.truncated -> "${scan.videos.size}+ 个视频"
                        else -> "${scan.videos.size} 个视频"
                    }
                }
            }
        }
        sectionAdapter.submit(store.sections.toList(), currentSectionId, metas)
        if (section == null) {
            b.channelPanel.tvCurrentSection.text = "还没有分区"
            b.channelPanel.tvSectionMeta.text = "从下方添加直播源、网页或视频分区"
            channelAdapter.submit(emptyList(), null)
            b.channelPanel.tvPaneEmpty.visibility = View.VISIBLE
            b.channelPanel.tvPaneEmpty.text = "从下方按钮开始添加内容"
            return
        }
        b.channelPanel.tvCurrentSection.text = section.name
        if (section.kind == SectionKind.CHANNELS) {
            val liveCount = section.items.count { it.kind == ChannelKind.LIVE }
            val webCount = section.items.count { it.kind == ChannelKind.WEB }
            b.channelPanel.tvSectionMeta.text = if (section.items.isEmpty()) {
                "还没有内容"
            } else {
                "$liveCount 个直播源 · $webCount 个网页"
            }
            b.channelPanel.tvPaneEmpty.text = "分区还是空的\n点击下方按钮添加直播源 / 网页，或用 TXT 导入"
        } else {
            val scan = getFolderScan(section)
            b.channelPanel.tvSectionMeta.text = when {
                scan.error != null -> "视频文件夹 · 暂时不可用"
                scan.truncated -> "视频文件夹 · 已显示前 ${scan.videos.size} 个"
                else -> "视频文件夹 · ${scan.videos.size} 个视频"
            }
            b.channelPanel.tvPaneEmpty.text = if (scan.error != null) {
                "文件夹不可用\n点右上角管理重新选择或重新扫描"
            } else {
                "文件夹里没有找到视频\n点右上角管理重新选择或重新扫描"
            }
        }
        b.channelPanel.tvPaneEmpty.visibility = if (currentItems.isEmpty()) View.VISIBLE else View.GONE
        val selectedKey = if (currentItem?.sectionId == section.id) currentItem?.key else null
        channelAdapter.submit(currentItems, selectedKey)
    }

    // ---------------------------------------------------------------------------------------------
    // Library <-> playback mapping
    // ---------------------------------------------------------------------------------------------

    private fun getFolderScan(section: TvSection, force: Boolean = false): ScanResult {
        if (section.kind != SectionKind.VIDEO_FOLDER) return ScanResult(emptyList())
        val cached = folderCache[section.id]
        if (!force && cached != null && cached.folder == section.folder) return cached.result
        val result = MediaScanner.scan(this, section.folder)
        folderCache[section.id] = FolderCache(section.folder, result)
        return result
    }

    private fun resolveItems(section: TvSection): List<PlayItem> {
        return if (section.kind == SectionKind.CHANNELS) {
            section.items.map { channel ->
                PlayItem(
                    key = "item:${channel.id}",
                    title = channel.name,
                    kind = if (channel.kind == ChannelKind.LIVE) PlayKind.LIVE else PlayKind.WEB,
                    url = channel.url,
                    sectionId = section.id,
                    sectionName = section.name,
                    sourceItemId = channel.id,
                    webPrefs = channel.web
                )
            }
        } else {
            getFolderScan(section).videos.map { video ->
                PlayItem(
                    key = "local:${section.id}:${video.uriString}",
                    title = video.name,
                    kind = PlayKind.LOCAL,
                    url = video.uriString,
                    sectionId = section.id,
                    sectionName = section.name
                )
            }
        }
    }

    private fun chooseInitialSection(): TvSection? {
        // Prefer the section that actually contains the most recently played
        // item (it may have been moved or the stored section id may be stale).
        findSectionForSavedItem(store.lastPlayedKey)?.let { return it }
        val preferred = store.sectionById(store.lastSectionId)
        if (preferred != null && resolveItems(preferred).isNotEmpty()) return preferred
        for (section in store.sections) {
            if (resolveItems(section).isNotEmpty()) return section
        }
        return preferred ?: store.sections.firstOrNull()
    }

    /** Resolve the last-played key against the current library without heavy work. */
    private fun findSectionForSavedItem(key: String?): TvSection? {
        if (key.isNullOrBlank()) return null
        if (key.startsWith("item:")) {
            return store.sections.firstOrNull { section -> section.items.any { "item:${it.id}" == key } }
        }
        if (key.startsWith("local:")) {
            val section = store.sections.firstOrNull { key.startsWith("local:${it.id}:") } ?: return null
            return section.takeIf { resolveItems(it).any { item -> item.key == key } }
        }
        return null
    }

    // ---------------------------------------------------------------------------------------------
    // Playback transitions
    // ---------------------------------------------------------------------------------------------

    private fun releasePlayback() {
        cancelAutoRetry()
        hideLoading()
        hideError()
        hideHud()
        cancelHideControls()
        b.videoOverlay.visibility = View.GONE
        b.speedMenu.visibility = View.GONE
        b.playerView.animate().cancel()
        player.stop()
        player.clearMediaItems()
        webController?.stop()
        b.webView.visibility = View.GONE
        webFullscreenActive = false
        b.btnExitFullscreen.visibility = View.GONE
        currentMode = null
        currentItem = null
        currentIndex = -1
        refreshEdgeHints()
    }

    private fun stopAllPlayback() {
        releasePlayback()
        currentItems = emptyList()
        currentIndex = -1
        currentItem = null
        currentMode = null
        channelAdapter.submit(emptyList(), null)
    }

    private fun showOnboarding() {
        cancelAutoRetry()
        releasePlayback()
        currentSectionId = null
        currentItems = emptyList()
        currentIndex = -1
        currentItem = null
        currentMode = null
        closePanelsNow()
        b.messageState.root.visibility = View.GONE
        b.onboarding.root.visibility = View.VISIBLE
        b.errorOverlay.visibility = View.GONE
        channelAdapter.submit(emptyList(), null)
        rebuildChannelPanel()
        refreshEdgeHints()
        if (!store.cursorEnabled) {
            b.onboarding.root.postDelayed({
                if (b.onboarding.root.visibility == View.VISIBLE && !store.cursorEnabled) {
                    b.webView.clearFocus()
                    b.playerView.clearFocus()
                    if (!b.onboarding.btnOnboardLive.requestFocus()) {
                        b.onboarding.btnOnboardLive.requestFocusFromTouch()
                    }
                }
            }, 320)
        }
    }

    private fun activateSection(sectionId: String, preferredItemKey: String? = null) {
        val section = store.sectionById(sectionId) ?: return
        currentSectionId = section.id
        store.lastSectionId = section.id
        store.save()
        b.onboarding.root.visibility = View.GONE
        b.messageState.root.visibility = View.GONE
        val items = resolveItems(section)
        if (items.isEmpty()) {
            currentItems = emptyList()
            currentIndex = -1
            showSectionEmptyState(section)
            rebuildChannelPanel()
            return
        }
        currentItems = items
        val preferredIndex = if (preferredItemKey != null) items.indexOfFirst { it.key == preferredItemKey } else -1
        currentIndex = if (preferredIndex >= 0) preferredIndex else 0
        playItem(items[currentIndex])
        rebuildChannelPanel()
    }

    private fun showSectionEmptyState(section: TvSection) {
        releasePlayback()
        currentItems = emptyList()
        currentIndex = -1
        channelAdapter.submit(emptyList(), null)
        if (section.kind == SectionKind.CHANNELS) {
            showMessageState(
                iconRes = R.drawable.ic_tv,
                tintRes = R.color.accent,
                title = "「${section.name}」还是空的",
                description = "这个分区里还没有频道。添加直播源或网页后，就会像普通电视频道一样播放。\n网页与直播源可以放在同一个分区。",
                primaryText = "＋ 添加直播源 / 网页",
                onPrimary = { openUnifiedSourceEditor() },
                secondaryText = "＋ 添加 TXT",
                onSecondary = { showAddTxtOptions() }
            )
        } else {
            val scan = getFolderScan(section)
            if (scan.error != null) {
                showMessageState(
                    iconRes = R.drawable.ic_folder,
                    tintRes = R.color.warning,
                    title = "无法读取视频文件夹",
                    description = "${scan.error}\n\n${section.folder}",
                    primaryText = "重新选择文件夹",
                    onPrimary = { requestReplaceFolder(section) },
                    secondaryText = "重新扫描",
                    onSecondary = {
                        folderCache.remove(section.id)
                        refreshFolderSection(section)
                    }
                )
            } else {
                showMessageState(
                    iconRes = R.drawable.ic_movie,
                    tintRes = R.color.warning,
                    title = "文件夹里还没有视频",
                    description = "在「${com.yunxi.tv.util.folderShortName(section.folder)}」及其子文件夹里没有找到可播放的视频。\n\n可以换一个文件夹，或把视频放进该文件夹后重新扫描。",
                    primaryText = "重新选择文件夹",
                    onPrimary = { requestReplaceFolder(section) },
                    secondaryText = "重新扫描",
                    onSecondary = {
                        folderCache.remove(section.id)
                        refreshFolderSection(section)
                    }
                )
            }
        }
    }

    private fun showMessageState(
        iconRes: Int,
        tintRes: Int,
        title: String,
        description: String,
        primaryText: String,
        onPrimary: () -> Unit,
        secondaryText: String? = null,
        onSecondary: (() -> Unit)? = null
    ) {
        b.messageState.msgIcon.setImageResource(iconRes)
        b.messageState.msgIcon.imageTintList = ColorStateList.valueOf(UiKit.color(this, tintRes))
        b.messageState.msgTitle.text = title
        b.messageState.msgDesc.text = description
        b.messageState.btnMsgPrimary.text = primaryText
        b.messageState.btnMsgPrimary.setOnClickListener { onPrimary() }
        if (secondaryText != null && onSecondary != null) {
            b.messageState.btnMsgSecondary.visibility = View.VISIBLE
            b.messageState.btnMsgSecondary.text = secondaryText
            b.messageState.btnMsgSecondary.setOnClickListener { onSecondary() }
        } else {
            b.messageState.btnMsgSecondary.visibility = View.GONE
            b.messageState.btnMsgSecondary.setOnClickListener(null)
        }
        b.onboarding.root.visibility = View.GONE
        b.messageState.root.visibility = View.VISIBLE
        b.errorOverlay.visibility = View.GONE
        refreshEdgeHints()
    }

    private fun playItem(
        item: PlayItem,
        sniffFallback: PlayItem? = null,
        playHeaders: Map<String, String> = emptyMap()
    ) {
        cancelAutoRetry()
        nativeSniffFallback = sniffFallback
        currentPlayHeaders = playHeaders
        sniffNudgeCount = 0
        cancelSniffNativeStallWatch()
        hideHud()
        hideLoading()
        hideError()
        cancelHideControls()
        b.speedMenu.visibility = View.GONE
        b.errorOverlay.visibility = View.GONE
        b.onboarding.root.visibility = View.GONE
        b.messageState.root.visibility = View.GONE

        currentItem = item
        val idx = currentItems.indexOfFirst { it.key == item.key }
        currentIndex = if (idx >= 0) idx else 0
        store.lastSectionId = item.sectionId
        store.lastPlayedKey = item.key
        store.save()
        currentMode = item.kind
        webFullscreenActive = false
        b.btnExitFullscreen.visibility = View.GONE

        if (item.kind == PlayKind.WEB) {
            sniffPrompted = sniffSuppressNextWebPlay
            sniffSuppressNextWebPlay = false
            player.stop()
            player.clearMediaItems()
            b.playerView.visibility = View.GONE
            b.videoOverlay.visibility = View.GONE
            b.webView.visibility = View.VISIBLE
            showLoading("正在打开网页…")
            webController?.load(item.url, item.webPrefs)
        } else {
            webController?.stop()
            b.webView.visibility = View.GONE
            b.playerView.visibility = View.VISIBLE
            b.playerView.animate().cancel()
            playbackErrors = 0
            b.speedMenu.visibility = View.GONE
            isScrubbing = false
            if (item.kind == PlayKind.LOCAL) {
                videoSpeed = 1.0f
                b.btnSpeed.text = speedLabel(videoSpeed)
                updateSpeedChips()
                player.setPlaybackSpeed(videoSpeed)
                b.videoOverlay.visibility = View.GONE
                b.seekBar.isEnabled = true
                b.seekBar.progress = 0
                b.tvCurrentTime.text = "00:00"
                b.tvDuration.text = "00:00"
                b.tvVideoTitle.text = item.title
                b.tvVideoSub.text = "${item.sectionName} · 本地视频"
                videoControlsShownForCurrent = false
                showLoading("正在打开本地视频…")
            } else {
                player.setPlaybackSpeed(1.0f)
                b.videoOverlay.visibility = View.GONE
                showLoading("正在连接直播源…")
            }
            prepareAndPlay(item, playHeaders)
        }
        refreshEdgeHints()
        channelAdapter.submit(currentItems, if (currentItem?.sectionId == currentSectionId) currentItem?.key else null)
    }

    // ---------------------------------------------------------------------------------------------
    // Onboarding / message-state
    // ---------------------------------------------------------------------------------------------

    private fun languageSelectionLabel(): String =
        if (store.language == I18n.SYSTEM_CODE) I18n.t("系统默认语言") else I18n.currentLanguage().nativeName

    private fun setupOnboarding() {
        b.onboarding.btnOnboardLive.setOnClickListener { openUnifiedSourceEditor() }
        b.onboarding.btnOnboardWeb.setOnClickListener { showAddTxtOptions() }
        b.onboarding.btnOnboardVideo.setOnClickListener { openVideoSectionDialog() }
        b.onboarding.btnOnboardImport.setOnClickListener { launchTextPickerOrBrowser(null) }
        b.onboarding.btnOnboardLanguage.text = "${languageSelectionLabel()}  ▾"
        b.onboarding.btnOnboardLanguage.setOnClickListener { showLanguageDialog() }
        if (AppThemeManager.isMc()) {
            b.onboarding.ivOnboardLogo.setImageResource(R.drawable.ic_creeper_mark)
        }
    }

    private fun showLanguageDialog() {
        val dialogBinding = DialogLanguageBinding.inflate(layoutInflater)
        val dialog = Dialogs.createWrapped(this, dialogBinding.root, 430)
        dialogBinding.btnLanguageClose.setOnClickListener { dialog.dismiss() }
        val list = dialogBinding.languageList
        list.removeAllViews()

        // "System default language" is always the first option.
        val systemSelected = store.language == I18n.SYSTEM_CODE
        val systemRow = TextView(this).apply {
            text = if (systemSelected) "${I18n.t("系统默认语言")}   ✓" else I18n.t("系统默认语言")
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            setPadding(UiKit.dp(this@MainActivity, 14), 0, UiKit.dp(this@MainActivity, 14), 0)
            background = UiKit.roundedBg(
                color = if (systemSelected) AppThemeManager.accentContainer(this@MainActivity) else Color.TRANSPARENT,
                radiusDp = if (AppThemeManager.isMc()) 0f else 11f,
                strokeColor = if (systemSelected) AppThemeManager.accent(this@MainActivity) else AppThemeManager.outline(this@MainActivity),
                strokeDp = if (systemSelected) 1.2f else 0.6f
            )
            setTextColor(
                if (systemSelected) AppThemeManager.accent(this@MainActivity)
                else UiKit.color(this@MainActivity, R.color.text_primary)
            )
            setOnClickListener {
                dialog.dismiss()
                changeAppLanguage(I18n.SYSTEM_CODE, reopenSettings = false)
            }
        }
        list.addView(systemRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 42)))

        // The eight concrete languages stay compact in two rows of four.
        val chipRows = listOf(LinearLayout(this), LinearLayout(this))
        for ((rowIndex, row) in chipRows.withIndex()) {
            row.orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = UiKit.dp(this, 8)
            list.addView(row, lp)
        }
        for ((index, language) in I18n.languages.withIndex()) {
            val selected = language.code == store.language
            val chip = UiKit.chip(this, language.nativeName, selected, 38f, 2f, true, 11.2f)
            chipRows[index / 4].addView(chip)
            UiKit.setMargins(chip, if (index % 4 == 0) 0 else UiKit.dp(this, 6), 0, 0, 0)
            chip.setOnClickListener {
                dialog.dismiss()
                changeAppLanguage(language.code, reopenSettings = false)
            }
        }
        dialog.show()
        I18n.localizeTree(dialogBinding.root)
    }

    private fun changeAppLanguage(code: String, reopenSettings: Boolean) {
        if (store.language == code) return
        store.language = code
        store.save()
        I18n.init(this, code)
        if (reopenSettings) intent?.putExtra(EXTRA_REOPEN_SETTINGS, true) else intent?.removeExtra(EXTRA_REOPEN_SETTINGS)
        recreate()
    }

    // ---------------------------------------------------------------------------------------------
    // Adding / editing content
    // ---------------------------------------------------------------------------------------------

    private fun openSourceEditor(
        kind: ChannelKind,
        editing: ChannelItem? = null,
        initialContent: String = "",
        initialSectionOverride: String? = null
    ) {
        val initialSection = initialSectionOverride ?: if (editing == null) {
            store.sectionById(currentSectionId)?.takeIf { it.kind == SectionKind.CHANNELS }?.name.orEmpty()
        } else {
            ""
        }
        val editor = if (editing != null) {
            SourceEditorDialog(
                activity = this,
                store = store,
                kind = editing.kind,
                initialSection = null,
                editing = editing,
                onAdded = { _, _, _ -> },
                onEdited = { changed -> onItemEdited(changed) }
            )
        } else {
            SourceEditorDialog(
                activity = this,
                store = store,
                kind = kind,
                initialSection = initialSection,
                initialContent = initialContent,
                onPickM3u = { dialog ->
                    launchTextPickerOrBrowser(dialog)
                },
                onAdded = { section, added, _ -> onSourcesAdded(section, added) }
            )
        }
        pendingEditorDialog = editor
        editor.show()
    }

    /** One add dialog for both live sources and webpages; kind is detected per line. */
    private fun openUnifiedSourceEditor(
        initialContent: String = "",
        initialSectionOverride: String? = null
    ) {
        val initialSection = initialSectionOverride
            ?: store.sectionById(currentSectionId)?.takeIf { it.kind == SectionKind.CHANNELS }?.name.orEmpty()
        val editor = SourceEditorDialog(
            activity = this,
            store = store,
            kind = null,
            initialSection = initialSection,
            initialContent = initialContent,
            onPickM3u = { dialog ->
                launchTextPickerOrBrowser(dialog)
            },
            onAdded = { section, added, _ -> onSourcesAdded(section, added) }
        )
        pendingEditorDialog = editor
        editor.show()
    }

    private fun showAddTxtOptions() {
        Dialogs.showActions(
            this,
            "添加 TXT 直播源 / 网页",
            "每行“频道名 链接”，自动识别直播源与网页 · 选择 TXT 来源",
            listOf(
                ActionSpec("从电视内部文件选择", R.drawable.ic_folder) {
                    launchTextPickerOrBrowser(null)
                },
                ActionSpec("通过网页传送到电视", R.drawable.ic_globe) {
                    showTxtTransferDialog()
                }
            )
        )
    }

    private fun showTxtTransferDialog() {
        val ip = localLanIpv4()
        if (ip == null) {
            UiKit.toast(this, "没有找到局域网地址，请确认电视已连接 Wi‑Fi")
            return
        }
        stopTxtTransferServer()
        txtTransferDialog?.dismiss()
        val server = TxtUploadServer { text ->
            mainHandler.post { onTxtUploaded(text) }
        }
        val port = try {
            server.start()
        } catch (t: Throwable) {
            UiKit.toast(this, "无法启动网页传输：${t.message ?: "端口不可用"}")
            return
        }
        txtUploadServer = server
        val db = DialogTxtTransferBinding.inflate(layoutInflater)
        db.tvTxtTransferUrl.text = "http://$ip:$port/"
        db.tvTxtTransferStatus.text = "等待手机上传 TXT…"
        val dialog = Dialogs.createWrapped(this, db.root, 560)
        txtTransferDialog = dialog
        db.btnTxtTransferClose.setOnClickListener { dialog.dismiss() }
        db.btnTxtTransferCancel.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            if (txtTransferDialog === dialog) {
                txtTransferDialog = null
                stopTxtTransferServer()
            }
        }
        dialog.show()
    }

    private fun stopTxtTransferServer() {
        txtUploadServer?.stop()
        txtUploadServer = null
    }

    private fun onTxtUploaded(text: String) {
        val dialog = txtTransferDialog
        if (dialog == null || !dialog.isShowing) return
        dialog.dismiss()
        UiKit.toast(this, "已收到 TXT，正在打开导入预览…")
        openUnifiedSourceEditor(initialContent = text)
    }

    private fun localLanIpv4(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()
        } catch (_: Throwable) {
            null
        } ?: return null
        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            if (!ni.isUp || ni.isLoopback) continue
            val score = when {
                ni.name.startsWith("wlan", ignoreCase = true) -> 0
                ni.name.startsWith("eth", ignoreCase = true) -> 1
                else -> 2
            }
            val addresses = try { java.util.Collections.list(ni.inetAddresses) } catch (_: Throwable) { continue }
            for (address in addresses) {
                if (address is Inet4Address && !address.isLoopbackAddress && address.isSiteLocalAddress) {
                    address.hostAddress?.let { candidates.add(score to it) }
                }
            }
        }
        return candidates.sortedBy { it.first }.firstOrNull()?.second
    }

    private fun onSourcesAdded(section: TvSection, added: List<ChannelItem>) {
        if (added.isEmpty()) return
        b.onboarding.root.visibility = View.GONE
        b.messageState.root.visibility = View.GONE
        closePanelsNow()
        currentSectionId = section.id
        store.lastSectionId = section.id
        store.save()
        val items = resolveItems(section)
        val targetKey = "item:${added.first().id}"
        currentItems = items
        val idx = items.indexOfFirst { it.key == targetKey }.coerceAtLeast(0)
        currentIndex = idx
        currentItem = items.getOrNull(idx)
        if (currentItem != null) {
            playItem(currentItem!!)
            val liveCount = added.count { it.kind == ChannelKind.LIVE }
            val webCount = added.count { it.kind == ChannelKind.WEB }
            val saved = when {
                liveCount > 0 && webCount > 0 -> "$liveCount 个直播源 · $webCount 个网页"
                webCount > 0 -> "$webCount 个网页"
                else -> "$liveCount 个直播源"
            }
            showHud(
                currentItem!!.title,
                "「${section.name}」· 已保存 $saved"
            )
        }
        rebuildChannelPanel()
    }

    private fun onItemEdited(item: ChannelItem) {
        val section = store.sectionById(currentSectionId)
        if (section != null && currentItems.any { it.sourceItemId == item.id }) {
            val wasCurrent = currentItem?.sourceItemId == item.id && currentItem?.kind != PlayKind.LOCAL
            val key = "item:${item.id}"
            currentItems = resolveItems(section)
            val newIndex = currentItems.indexOfFirst { it.key == key }
            if (newIndex >= 0) {
                currentIndex = newIndex
                currentItem = currentItems[newIndex]
                if (wasCurrent) {
                    playItem(currentItem!!)
                    showHud(currentItem!!.title, "修改已保存并重新加载")
                } else {
                    channelAdapter.submit(currentItems, currentItem?.key)
                }
            }
        }
        rebuildChannelPanel()
    }

    private fun openWebSettingsFor(item: PlayItem) {
        val section = store.sectionById(item.sectionId) ?: return
        val channel = section.items.firstOrNull { it.id == item.sourceItemId } ?: return
        val previousPrefs = channel.web
        val dialog = WebSettingsDialog(this, store, channel) { saved, modeChanged ->
            val activeSection = store.sectionById(currentSectionId)
            if (activeSection?.id == section.id) {
                val wasCurrent = currentItem?.sourceItemId == saved.id
                val nativeChanged = previousPrefs.nativePlayer != saved.web.nativePlayer
                currentItems = resolveItems(section)
                val index = currentItems.indexOfFirst { it.key == "item:${saved.id}" }
                if (wasCurrent && index >= 0) {
                    currentIndex = index
                    val updated = currentItems[index]
                    when {
                        currentMode == PlayKind.WEB -> {
                            currentItem = updated
                            if (nativeChanged) {
                                sniffPrompted = false
                                sniffSuppressNextWebPlay = false
                                cancelSniffNativeStallWatch()
                            }
                            webController?.applyEditedPreferences(saved.web, modeChanged || nativeChanged)
                            val extra = buildString {
                                if (saved.web.nativePlayer) append(" · 原生优先已开启")
                                if (saved.web.autoFullscreen) append(" · 自动全屏已开启")
                            }
                            showHud(saved.name, "网页设置已保存$extra")
                        }
                        currentMode == PlayKind.LIVE && nativeSniffFallback != null -> {
                            if (!saved.web.nativePlayer) {
                                playItem(updated)
                                UiKit.toast(this, "已切换回原网页播放")
                            } else {
                                nativeSniffFallback = updated
                                currentItem = currentItem?.copy(webPrefs = saved.web)
                                showHud(saved.name, "网页设置已保存")
                            }
                        }
                        else -> currentItem = updated
                    }
                }
                channelAdapter.submit(currentItems, currentItem?.key)
            }
            rebuildChannelPanel()
        }
        dialog.show()
    }

    private fun showItemActions(playItem: PlayItem) {
        val section = store.sectionById(playItem.sectionId) ?: return
        val channel = section.items.firstOrNull { it.id == playItem.sourceItemId } ?: return
        val index = section.items.indexOfFirst { it.id == channel.id }
        if (index < 0) return
        val actions = mutableListOf<ActionSpec>()
        if (index > 0) {
            actions.add(ActionSpec("上移频道", R.drawable.ic_arrow_up) { moveItemAndRefresh(section, channel, -1) })
        }
        if (index < section.items.lastIndex) {
            actions.add(ActionSpec("下移频道", R.drawable.ic_arrow_down) { moveItemAndRefresh(section, channel, 1) })
        }
        actions.add(ActionSpec("编辑名称和链接", R.drawable.ic_edit) {
            openSourceEditor(channel.kind, editing = channel)
        })
        if (channel.kind == ChannelKind.WEB) {
            actions.add(ActionSpec("网页浏览与全屏设置", R.drawable.ic_settings) {
                openWebSettingsFor(
                    PlayItem(
                        key = "item:${channel.id}", title = channel.name, kind = PlayKind.WEB,
                        url = channel.url, sectionId = section.id, sectionName = section.name,
                        sourceItemId = channel.id, webPrefs = channel.web
                    )
                )
            })
        }
        actions.add(ActionSpec("删除这个频道", R.drawable.ic_delete, R.color.danger) {
            confirmDeleteItem(section, channel)
        })
        Dialogs.showActions(
            this,
            channel.name,
            if (channel.kind == ChannelKind.WEB) "网页 · ${channel.url}" else "直播源 · ${channel.url}",
            actions
        )
    }

    private fun moveItemAndRefresh(section: TvSection, channel: ChannelItem, delta: Int) {
        if (!store.moveItem(section.id, channel.id, delta)) return
        store.save()
        if (currentSectionId == section.id) {
            val key = currentItem?.key
            currentItems = resolveItems(section)
            val newIndex = currentItems.indexOfFirst { it.key == key }
            if (newIndex >= 0) {
                currentIndex = newIndex
                currentItem = currentItems[newIndex]
                channelAdapter.submit(currentItems, currentItem?.key)
            }
        }
        rebuildChannelPanel()
    }

    private fun confirmDeleteItem(section: TvSection, channel: ChannelItem) {
        val kindLabel = if (channel.kind == ChannelKind.WEB) "网页" else "直播源"
        Dialogs.confirm(
            this,
            "删除「${channel.name}」？",
            "这个${kindLabel}会从「${section.name}」分区移除，不会影响源站或本地文件。此操作无法撤销。",
            positiveText = "删除",
            danger = true
        ) {
            val wasCurrent = currentSectionId == section.id && currentItem?.sourceItemId == channel.id
            val oldIndex = currentIndex
            store.removeItem(section.id, channel.id)
            store.save()
            if (currentSectionId == section.id) {
                val keyBefore = currentItem?.key
                val items = resolveItems(section)
                currentItems = items
                if (items.isEmpty()) {
                    showSectionEmptyState(section)
                } else if (wasCurrent) {
                    val target = oldIndex.coerceIn(0, items.size - 1)
                    currentIndex = target
                    currentItem = items[target]
                    playItem(currentItem!!)
                    showHud(currentItem!!.title, "「${section.name}」· 已删除一个频道")
                } else {
                    val newIndex = items.indexOfFirst { it.key == keyBefore }
                    currentIndex = newIndex.coerceAtLeast(0)
                    currentItem = items.getOrNull(currentIndex)
                    channelAdapter.submit(currentItems, currentItem?.key)
                }
            }
            rebuildChannelPanel()
        }
    }

    private fun onChannelRowPlayed(position: Int) {
        val item = currentItems.getOrNull(position) ?: return
        if (item.key == currentItem?.key && b.errorOverlay.visibility != View.VISIBLE) {
            closeChannels()
            return
        }
        playItem(item)
        closeChannels()
    }

    private fun onSectionTapped(section: TvSection) {
        if (section.id == currentSectionId) return
        activateSection(section.id)
    }

    private fun showCreateSectionDialog() {
        showNameDialog(
            activity = this,
            eyeline = "分区管理  /  新建",
            title = "新建频道分区",
            subtitle = "先给分区起个名字，再往里面添加直播源或网页。网页与直播源可以放在同一个分区。",
            initial = "",
            confirmText = "创建分区",
            existingNames = store.sections.map { it.name }.toSet()
        ) { name ->
            val section = store.addNamedSection(name, SectionKind.CHANNELS)
            store.lastSectionId = section.id
            store.save()
            activateSection(section.id)
            rebuildChannelPanel()
        }
    }

    private fun showRenameSectionDialog(section: TvSection) {
        showNameDialog(
            activity = this,
            eyeline = "分区管理  /  重命名",
            title = "重命名分区",
            subtitle = "新的名字会立即显示在频道列表与频道页中，分区内容不会改变。",
            initial = section.name,
            confirmText = "保存名称",
            existingNames = store.sections.map { it.name }.toSet(),
            ignoreName = section.name
        ) { name ->
            if (name == section.name) return@showNameDialog
            section.name = name
            store.save()
            if (currentSectionId == section.id) {
                val key = currentItem?.key
                currentItems = currentItems.map { it.copy(sectionName = name) }
                val newIndex = currentItems.indexOfFirst { it.key == key }
                if (newIndex >= 0) {
                    currentIndex = newIndex
                    currentItem = currentItems[newIndex]
                }
                channelAdapter.submit(currentItems, currentItem?.key)
            }
            rebuildChannelPanel()
            currentItem?.let { showHud(it.title, "分区已重命名为「$name」") }
        }
    }

    private fun showSectionActions(section: TvSection) {
        val index = store.sections.indexOfFirst { it.id == section.id }
        if (index < 0) return
        val actions = mutableListOf<ActionSpec>()
        if (index > 0) {
            actions.add(ActionSpec("分区上移", R.drawable.ic_arrow_up) { moveSectionAndRefresh(section, -1) })
        }
        if (index < store.sections.lastIndex) {
            actions.add(ActionSpec("分区下移", R.drawable.ic_arrow_down) { moveSectionAndRefresh(section, 1) })
        }
        actions.add(ActionSpec("重命名分区", R.drawable.ic_edit) { showRenameSectionDialog(section) })
        if (section.kind == SectionKind.CHANNELS && section.items.isNotEmpty()) {
            val liveLines = sectionCopyLines(section.items, ChannelKind.LIVE)
            val webLines = sectionCopyLines(section.items, ChannelKind.WEB)
            if (liveLines.isNotEmpty()) {
                actions.add(ActionSpec("复制全部直播源（名称+链接）", R.drawable.ic_link) {
                    copySectionLines("live", liveLines)
                })
            }
            if (webLines.isNotEmpty()) {
                actions.add(ActionSpec("复制全部网页（名称+链接）", R.drawable.ic_link) {
                    copySectionLines("web", webLines)
                })
            }
            if (liveLines.isNotEmpty() && webLines.isNotEmpty()) {
                actions.add(ActionSpec("复制全部（名称+链接）", R.drawable.ic_link) {
                    copySectionLines("all", sectionCopyLines(section.items))
                })
            }
        }
        if (section.kind == SectionKind.VIDEO_FOLDER) {
            actions.add(ActionSpec("重新扫描文件夹", R.drawable.ic_refresh) {
                folderCache.remove(section.id)
                if (currentSectionId == section.id) refreshFolderSection(section) else rebuildChannelPanel()
        UiKit.toast(this, "已重新扫描「${section.name}」")
            })
            actions.add(ActionSpec("重新选择文件夹", R.drawable.ic_folder, R.color.warning) {
                requestReplaceFolder(section)
            })
        } else if (section.items.isNotEmpty()) {
            actions.add(ActionSpec("清空分区内容", R.drawable.ic_delete, R.color.warning) {
                confirmClearSection(section)
            })
        }
        actions.add(ActionSpec("删除分区", R.drawable.ic_delete, R.color.danger) {
            confirmDeleteSection(section)
        })
        Dialogs.showActions(
            this,
            section.name,
            if (section.kind == SectionKind.CHANNELS) "直播源与网页分区 · ${section.items.size} 个频道"
            else "视频分区 · ${com.yunxi.tv.util.folderShortName(section.folder)}",
            actions,
            compact = true
        )
    }

    /** Copy "name URL" lines in section order; suitable for pasting back into 添加直播源. */
    private fun copySectionLines(kind: String, lines: List<String>) {
        val label = when (kind) {
            "live" -> "直播源"
            "web" -> "网页"
            else -> "全部"
        }
        try {
            val clipboard = getSystemService(ClipboardManager::class.java)
            if (clipboard == null) {
                Log.w("YunxiSectionCopy", "Clipboard service unavailable")
                UiKit.toast(this, "无法复制到剪贴板")
                return
            }
            clipboard.setPrimaryClip(ClipData.newPlainText("YunxiTV $label", lines.joinToString("\n")))
            Log.i("YunxiSectionCopy", "Copied ${lines.size} $kind entries (name + url)")
            UiKit.toast(
                this,
                when (kind) {
                    "live" -> "已复制全部直播源（名称+链接）"
                    "web" -> "已复制全部网页（名称+链接）"
                    else -> "已复制全部（名称+链接）"
                }
            )
        } catch (t: Throwable) {
            Log.w("YunxiSectionCopy", "Failed to copy section links", t)
            UiKit.toast(this, "无法复制到剪贴板")
        }
    }

    private fun moveSectionAndRefresh(section: TvSection, delta: Int) {
        if (!store.moveSection(section.id, delta)) return
        store.save()
        rebuildChannelPanel()
    }

    private fun confirmClearSection(section: TvSection) {
        Dialogs.confirm(
            this,
            "清空「${section.name}」的内容？",
            "分区里的所有直播源和网页记录会被移除，分区本身保留。源服务器和本地文件不会受影响。此操作无法撤销。",
            positiveText = "清空内容",
            danger = true
        ) {
            section.items.clear()
            store.save()
            if (currentSectionId == section.id) {
                showSectionEmptyState(section)
            }
            rebuildChannelPanel()
        }
    }

    private fun confirmDeleteSection(section: TvSection) {
        val wasCurrent = currentSectionId == section.id
        val index = store.sections.indexOfFirst { it.id == section.id }
        Dialogs.confirm(
            this,
            "删除分区「${section.name}」？",
            if (section.kind == SectionKind.CHANNELS) {
                "分区内的频道记录会一并删除，直播源服务器不会受影响。此操作无法撤销。"
            } else {
                "只会移除这个视频分区及其频道记录，设备里的视频文件不会被删除。此操作无法撤销。"
            },
            positiveText = "删除分区",
            danger = true
        ) {
            store.removeSection(section.id)
            folderCache.remove(section.id)
            store.save()
            if (wasCurrent) {
                val next = store.sections.getOrNull(index.coerceAtMost(store.sections.lastIndex))
                if (next != null) {
                    activateSection(next.id)
                } else {
                    closePanelsNow()
                    showOnboarding()
                }
            }
            rebuildChannelPanel()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Video folders / file pickers / permissions
    // ---------------------------------------------------------------------------------------------

    private fun openVideoSectionDialog() {
        val dialog = VideoSectionDialog(
            activity = this,
            store = store,
            onPickFolder = { d ->
                pendingVideoDialog = d
                try {
                    pickVideoTextFolderLauncher.launch(null)
                } catch (t: RuntimeException) {
                    UiKit.toast(this, "这台电视没有可用的系统文件夹选择器，可在对话框里手动填写视频文件夹路径")
                }
            },
            onRequestStorage = { requestStorageAccess() },
            onSaved = { touched -> onVideoSectionsSaved(touched) }
        )
        pendingVideoDialog = dialog
        dialog.show()
    }

    private fun onVideoSectionsSaved(touched: List<TvSection>) {
        if (touched.isEmpty()) return
        for (section in touched) folderCache.remove(section.id)
        closePanelsNow()
        val first = touched.first()
        store.lastSectionId = first.id
        store.save()
        val firstSection = store.sectionById(first.id) ?: return
        activateSection(firstSection.id)
        if (currentItem != null) {
            showHud(currentItem!!.title, "「${firstSection.name}」· 视频分区已添加")
        }
    }

    private fun requestReplaceFolder(section: TvSection) {
        pendingReplaceSectionId = section.id
        try {
            replaceFolderLauncher.launch(null)
        } catch (t: RuntimeException) {
            pendingReplaceSectionId = null
            UiKit.toast(this, "这台电视没有可用的系统文件夹选择器")
        }
    }

    private fun handleReplaceFolderResult(sectionId: String, uri: Uri) {
        val section = store.sectionById(sectionId) ?: return
        takePersistableFolderAccess(uri)
        section.folder = uri.toString()
        folderCache.remove(section.id)
        store.save()
        if (currentSectionId == section.id) {
            refreshFolderSection(section)
        } else {
            rebuildChannelPanel()
        }
        UiKit.toast(this, "已更新文件夹：${com.yunxi.tv.util.folderShortName(section.folder)}")
    }

    private fun refreshFolderSection(section: TvSection) {
        if (currentSectionId != section.id) {
            rebuildChannelPanel()
            return
        }
        val oldKey = currentItem?.key
        val oldIndex = currentIndex
        if (currentMode == PlayKind.WEB) {
            webController?.stop()
            b.webView.visibility = View.GONE
        } else {
            player.stop()
            player.clearMediaItems()
        }
        b.videoOverlay.visibility = View.GONE
        currentMode = null
        currentItem = null
        currentIndex = -1
        hideError()
        hideLoading()
        val items = resolveItems(section)
        currentItems = items
        b.onboarding.root.visibility = View.GONE
        b.messageState.root.visibility = View.GONE
        if (items.isEmpty()) {
            showSectionEmptyState(section)
        } else {
            val preserved = items.indexOfFirst { it.key == oldKey }
            val target = if (preserved >= 0) preserved else oldIndex.coerceIn(0, items.size - 1)
            currentIndex = target
            currentItem = items[target]
            playItem(currentItem!!)
        }
        rebuildChannelPanel()
    }

    private fun takePersistableFolderAccess(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (t: Throwable) {
            Log.w("YunxiTV", "Unable to persist folder permission", t)
        }
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (t: Throwable) {
                runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else {
            storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun onStorageAccessGained() {
        folderCache.clear()
        pendingVideoDialog?.takeIf { it.isShowing() }?.refreshStorageButton()
        if (pendingOpenTxtBrowser && !storageAccessNeeded(this)) {
            pendingOpenTxtBrowser = false
            showTxtFileBrowser()
        }
        val section = store.sectionById(currentSectionId)
        if (section != null && section.kind == SectionKind.VIDEO_FOLDER &&
            b.messageState.root.visibility == View.VISIBLE
        ) {
            refreshFolderSection(section)
        }
    }

    private fun handlePickedM3u(uri: Uri) {
        val text = readPickedTextOrToast(uri) ?: return
        applyPickedText(text)
    }

    private fun applyPickedText(text: String) {
        val editor = pendingEditorDialog
        if (editor != null && editor.isShowing()) {
            editor.applyLoadedM3u(text)
        } else {
            val group = SourceParser.inferGroupTitle(text)
            openUnifiedSourceEditor(initialContent = text, initialSectionOverride = group)
        }
    }

    /**
     * Prefer Android's document picker on phones. TCL Android 9 has no
     * DocumentsUI (launching OPEN_DOCUMENT throws ActivityNotFoundException and
     * kills the app), so fall back to an in-app TXT/M3U browser on TV.
     */
    private fun launchTextPickerOrBrowser(editor: SourceEditorDialog?) {
        pendingEditorDialog = editor
        val probe = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        val hasSystemPicker = try {
            probe.resolveActivity(packageManager) != null
        } catch (_: Throwable) {
            false
        }
        if (hasSystemPicker) {
            try {
                m3uFileLauncher.launch(arrayOf("*/*"))
                return
            } catch (_: ActivityNotFoundException) {
                // Fall through to the in-app browser.
            } catch (_: SecurityException) {
                // Fall through to the in-app browser.
            }
        }
        requestTxtBrowserWithPermission()
    }

    private fun requestTxtBrowserWithPermission() {
        if (storageAccessNeeded(this)) {
            pendingOpenTxtBrowser = true
            requestStorageAccess()
        } else {
            pendingOpenTxtBrowser = false
            showTxtFileBrowser()
        }
    }

    private data class TxtBrowserEntry(
        val label: String,
        val iconRes: Int,
        val tintRes: Int,
        val onClick: () -> Unit
    )

    /**
     * Dedicated scrollable file browser for TV (the generic actions dialog
     * centres tall content and clips its header, so it is unsuitable here).
     */
    private fun showTxtFileBrowser(directory: File = Environment.getExternalStorageDirectory()) {
        val dir = try {
            directory.canonicalFile
        } catch (_: Throwable) {
            directory
        }
        val children = try {
            dir.listFiles()
        } catch (_: Throwable) {
            null
        }
        if (children == null) {
            UiKit.toast(this, "无法读取文件夹：${dir.absolutePath}")
            return
        }
        val dirs = children.filter { it.isDirectory && !it.name.startsWith(".") }
            .sortedWith(compareBy(
                {
                    val n = it.name.lowercase()
                    if (n == "download" || n == "downloads" || n == "下载") 0 else 1
                },
                { it.name.lowercase() }
            ))
        val files = children.filter {
            it.isFile && it.name.lowercase().substringAfterLast('.', "") in setOf("txt", "m3u", "m3u8")
        }.sortedBy { it.name.lowercase() }
        val ui = DialogTxtBrowserBinding.inflate(layoutInflater)
        ui.tvTxtBrowserPath.text = dir.absolutePath
        val list = ui.txtBrowserList
        list.layoutManager = LinearLayoutManager(this)
        list.itemAnimator = null

        var dialog: Dialog? = null
        val entries = mutableListOf<TxtBrowserEntry>()
        for (child in dirs) {
            entries.add(TxtBrowserEntry("文件夹  ${child.name}", R.drawable.ic_folder, R.color.warning) {
                dialog?.dismiss()
                showTxtFileBrowser(child)
            })
        }
        for (file in files) {
            val size = when {
                file.length() >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", file.length() / 1048576f)
                file.length() >= 1024 -> "${file.length() / 1024} KB"
                else -> "${file.length()} B"
            }
            entries.add(TxtBrowserEntry("${file.name}  ·  $size", R.drawable.ic_import, R.color.accent) {
                dialog?.dismiss()
                val text = readLocalTextFileOrToast(file)
                if (text != null) applyPickedText(text)
            })
        }
        if (entries.isEmpty()) {
            UiKit.toast(this, "这个文件夹里没有 TXT / M3U 文件")
            return
        }
        list.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val binding = RowActionBinding.inflate(layoutInflater, parent, false)
                return object : RecyclerView.ViewHolder(binding.root) {}
            }

            override fun getItemCount(): Int = entries.size

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val entry = entries[position]
                val row = RowActionBinding.bind(holder.itemView)
                row.tvActionLabel.text = entry.label
                row.tvActionLabel.isSingleLine = true
                row.tvActionLabel.ellipsize = android.text.TextUtils.TruncateAt.END
                row.ivActionIcon.setImageResource(entry.iconRes)
                row.ivActionIcon.imageTintList = ColorStateList.valueOf(UiKit.themedColor(this@MainActivity, entry.tintRes))
                row.root.setOnClickListener { entry.onClick() }
            }
        }
        val d = Dialogs.createFilled(this, ui.root, 640)
        dialog = d
        ui.btnTxtBrowserClose.setOnClickListener { d.dismiss() }
        ui.btnTxtBrowserCancel.setOnClickListener { d.dismiss() }
        val parent = dir.parentFile
        val canGoUp = parent != null &&
            dir.absolutePath.startsWith("/storage/") && dir.absolutePath != "/storage"
        ui.btnTxtBrowserUp.visibility = if (canGoUp) View.VISIBLE else View.GONE
        ui.btnTxtBrowserUp.setOnClickListener {
            if (canGoUp) {
                d.dismiss()
                showTxtFileBrowser(parent!!)
            }
        }
        d.show()
        list.postDelayed({
            val first = list.findViewHolderForAdapterPosition(0)?.itemView
            if (first != null && !first.requestFocus()) first.requestFocusFromTouch()
            else if (first == null) ui.btnTxtBrowserCancel.requestFocus()
        }, 350)
    }

    private fun readLocalTextFileOrToast(file: File): String? {
        val maxBytes = 2 * 1024 * 1024
        if (file.length() > maxBytes) {
            UiKit.toast(this, "文件太大（上限 2 MB），请精简 TXT / M3U 文件后再导入", Toast.LENGTH_LONG)
            return null
        }
        return try {
            val text = file.readText(Charsets.UTF_8).trimStart('\uFEFF')
            if (text.isBlank()) {
                UiKit.toast(this, "这个文件是空的")
                null
            } else {
                text
            }
        } catch (t: Throwable) {
            UiKit.toast(this, "读取文件失败：${t.message ?: "未知错误"}")
            null
        }
    }

    private fun readPickedTextOrToast(uri: Uri): String? {
        val maxBytes = 2 * 1024 * 1024
        return try {
            val input = contentResolver.openInputStream(uri)
            if (input == null) {
                    UiKit.toast(this, "无法打开这个文件")
                null
            } else {
                input.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) {
                UiKit.toast(this, "文件太大（上限 2 MB），请精简 TXT / M3U 文件后再导入", Toast.LENGTH_LONG)
                            return null
                        }
                        out.write(buffer, 0, read)
                    }
                    val text = out.toByteArray().toString(Charsets.UTF_8)
                    if (text.isBlank()) {
                UiKit.toast(this, "这个文件是空的")
                        null
                    } else {
                        text
                    }
                }
            }
        } catch (t: Throwable) {
                    UiKit.toast(this, "读取文件失败：${t.message ?: "未知错误"}")
            null
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    private fun setupSettings() {
        resolutionChips.clear()
        aspectChips.clear()
        buildChipRow(
            b.settingsPanel.resolutionRow,
            listOf(0 to "自动", 1080 to "1080P", 720 to "720P", 480 to "480P"),
            resolutionChips
        ) { height ->
            if (store.resolutionHeight == height) return@buildChipRow
            store.resolutionHeight = height
            store.save()
            applyTrackSelection()
            refreshSettingsChips()
            showSettingsChipHud("分辨率上限已设为${if (height == 0) "自动" else "${height}P"}")
        }
        buildChipRow(
            b.settingsPanel.aspectRow1,
            listOf("fit" to "适应屏幕", "zoom" to "裁切铺满", "stretch" to "拉伸铺满"),
            aspectChips
        ) { key -> onAspectChosen(key) }
        b.settingsPanel.aspectRow2.removeAllViews()
        val labels = listOf("16:9" to "16:9", "4:3" to "4:3")
        for ((i, spec) in labels.withIndex()) {
            val chip = UiKit.chip(this, spec.second, store.aspectRatio == spec.first, 34f, 4f, true, 11.5f)
            b.settingsPanel.aspectRow2.addView(chip)
            UiKit.setMargins(chip, if (i == 0) 0 else UiKit.dp(this, 7), 0, 0, 0)
            chip.setOnClickListener { onAspectChosen(spec.first) }
            aspectChips.add(spec.first to chip)
        }
        UiKit.addSpacer(b.settingsPanel.aspectRow2)
        b.settingsPanel.switchAutoRetry.isChecked = store.autoReconnect
        b.settingsPanel.switchAutoRetry.setOnCheckedChangeListener { _, checked ->
            if (store.autoReconnect != checked) {
                store.autoReconnect = checked
                store.save()
            }
        }
        b.settingsPanel.switchWebTouch.isChecked = store.allowWebTouch
        b.settingsPanel.switchWebTouch.setOnCheckedChangeListener { _, checked ->
            if (store.allowWebTouch != checked) {
                store.allowWebTouch = checked
                store.save()
                refreshEdgeHints()
            }
        }
        b.settingsPanel.btnOpenSpeed.setOnClickListener { showSpeedTest() }
        b.settingsPanel.btnClearAll.setOnClickListener {
            if (store.sections.isEmpty()) {
                UiKit.toast(this, "现在没有可清空的数据")
            } else {
                Dialogs.confirm(
                    this,
                    "清空全部频道与分区？",
                    "所有直播源、网页、视频分区与分区设置都会被移除；设备里的视频文件不会被删除。此操作无法撤销。",
                    positiveText = "全部清空",
                    danger = true
                ) {
                    store.clearAll()
                    folderCache.clear()
                    SpeedTestCache.results.clear()
                    showOnboarding()
                }
            }
        }
        b.settingsPanel.tvVersion.text = "云汐电视 ${BuildConfig.VERSION_NAME}  ·  Android 8.0+"
        b.settingsPanel.tvUpdateStatus.text = "当前版本 ${currentVersionName()} · 点击检查 GitHub 最新版本"
        b.settingsPanel.btnCheckUpdate.setOnClickListener { checkForUpdates(manual = true) }
        setupLanguageSettings()
        setupThemeSettings()
        setupCursorSettings()
        setupScrollSettings()
        setupAuthorSection()
    }

    // ---------------------------------------------------------------------------------------------
    // GitHub updates
    // ---------------------------------------------------------------------------------------------

    private fun currentVersionName(): String = UpdateChecker.normalizeVersion(BuildConfig.VERSION_NAME)

    private fun checkForUpdates(manual: Boolean) {
        if (updateCheckRunning) {
            if (manual) UiKit.toast(this, "正在检查更新…")
            return
        }
        updateCheckRunning = true
        if (manual) b.settingsPanel.tvUpdateStatus.text = "正在检查 GitHub 最新版本…"
        Thread({
            val result = runCatching { UpdateClient.fetchLatest() }
            mainHandler.post {
                updateCheckRunning = false
                if (isFinishing || isDestroyed) return@post
                val info = result.getOrNull()
                if (info == null) {
                    Log.w("YunxiUpdate", "check failed manual=$manual: ${result.exceptionOrNull()?.message}")
                    if (manual) {
                        b.settingsPanel.tvUpdateStatus.text = "检查失败 · 请检查网络后重试"
                        UiKit.toast(this, "检查更新失败，请检查网络后重试", Toast.LENGTH_LONG)
                    }
                    return@post
                }
                val current = currentVersionName()
                val newer = UpdateChecker.isNewer(info.tagName, current)
                Log.i("YunxiUpdate", "manual=$manual current=$current latest=${info.tagName} newer=$newer")
                if (newer) {
                    b.settingsPanel.tvUpdateStatus.text = "发现新版本 ${info.versionName} · 点击查看"
                    if (manual || !updatePromptShown) {
                        updatePromptShown = true
                        showUpdateAvailableDialog(info)
                    }
                } else {
                    b.settingsPanel.tvUpdateStatus.text = "已是最新版本（$current）"
                    if (manual) UiKit.toast(this, "当前已是最新版本 $current")
                }
            }
        }, "YunxiUpdateCheck").apply { isDaemon = true }.start()
    }

    private fun showUpdateAvailableDialog(info: AvailableUpdate) {
        if (isFinishing || isDestroyed) return
        val current = currentVersionName()
        Dialogs.confirm(
            this,
            "发现新版本 ${info.versionName}",
            "当前版本：$current\n最新版本：${info.versionName}\n\n是否从 GitHub 下载并安装新版本？\n下载完成后会打开系统安装器，确认安装即可完成更新。",
            positiveText = "下载并更新"
        ) {
            startUpdateDownload(info)
        }
    }

    private fun startUpdateDownload(info: AvailableUpdate) {
        if (updateDownloadThread?.isAlive == true) {
            UiKit.toast(this, "正在下载更新…")
            return
        }
        val dir = File(cacheDir, "updates")
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val destination = File(dir, "YunxiTV-update-${info.versionName}.apk")
        val db = DialogUpdateProgressBinding.inflate(layoutInflater)
        val dialog = Dialogs.createWrapped(this, db.root, 430)
        db.progressUpdateDownload.max = 100
        db.progressUpdateDownload.progress = 0
        updateDownloadGeneration++
        val generation = updateDownloadGeneration
        updateDownloadCancelled = false
        updateDownloadDialog = dialog
        db.btnUpdateDownloadCancel.setOnClickListener { cancelUpdateDownload() }
        dialog.setOnCancelListener { cancelUpdateDownload() }
        dialog.show()
        val downloadWorker = Thread({
            try {
                val file = UpdateClient.downloadApk(info.apkUrl, destination, { downloaded, total ->
                    mainHandler.post {
                        if (generation != updateDownloadGeneration || !dialog.isShowing) return@post
                        if (total > 0) {
                            val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            db.progressUpdateDownload.progress = percent
                            db.tvUpdateDownloadStatus.text =
                                "正在下载更新 $percent% · ${formatUpdateSize(downloaded)} / ${formatUpdateSize(total)}"
                        } else {
                            db.tvUpdateDownloadStatus.text = "正在下载更新 · ${formatUpdateSize(downloaded)}"
                        }
                    }
                }, { updateDownloadCancelled || generation != updateDownloadGeneration })
                mainHandler.post {
                    if (generation != updateDownloadGeneration) return@post
                    updateDownloadThread = null
                    if (dialog.isShowing) dialog.dismiss()
                    updateDownloadDialog = null
                    if (isFinishing || isDestroyed) return@post
                    Log.i("YunxiUpdate", "download complete: ${file.length()} bytes")
                    installDownloadedApk(file)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    if (generation != updateDownloadGeneration) return@post
                    updateDownloadThread = null
                    if (dialog.isShowing) dialog.dismiss()
                    updateDownloadDialog = null
                    if (isFinishing || isDestroyed) return@post
                    if (updateDownloadCancelled) {
                        UiKit.toast(this, "已取消更新下载")
                    } else {
                        Log.w("YunxiUpdate", "download failed", t)
                        UiKit.toast(this, "下载更新失败：${updateDownloadErrorText(t)}", Toast.LENGTH_LONG)
                    }
                }
            }
        }, "YunxiUpdateDownload").apply { isDaemon = true }
        updateDownloadThread = downloadWorker
        downloadWorker.start()
    }

    private fun cancelUpdateDownload() {
        if (updateDownloadDialog == null && updateDownloadThread == null) return
        updateDownloadCancelled = true
        updateDownloadGeneration++
        updateDownloadThread = null
        updateDownloadDialog?.takeIf { it.isShowing }?.dismiss()
        updateDownloadDialog = null
        UiKit.toast(this, "已取消更新下载")
    }

    private fun updateDownloadErrorText(t: Throwable): String = when (t) {
        is java.net.SocketTimeoutException -> "连接超时，请检查网络后重试"
        is java.net.UnknownHostException -> "无法连接 GitHub，请检查网络"
        else -> t.message?.takeIf { it.isNotBlank() } ?: "未知错误"
    }

    private fun formatUpdateSize(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    private fun installDownloadedApk(file: File) {
        if (!file.exists() || file.length() < 100_000) {
            UiKit.toast(this, "更新安装包不存在或已损坏", Toast.LENGTH_LONG)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            pendingInstallApkPath = file.absolutePath
            UiKit.toast(this, "请允许云汐电视安装未知应用，授权后会自动继续", Toast.LENGTH_LONG)
            val opened = try {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                true
            } catch (_: Throwable) {
                try {
                    startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                    true
                } catch (_: Throwable) {
                    false
                }
            }
            if (!opened) {
                pendingInstallApkPath = null
                UiKit.toast(this, "无法打开安装权限设置，请手动允许安装未知应用后重试", Toast.LENGTH_LONG)
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.clipData = ClipData.newRawUri("YunxiTV update", uri)
            startActivity(intent)
        } catch (t: Throwable) {
            Log.w("YunxiUpdate", "install intent failed", t)
            UiKit.toast(this, "无法打开系统安装器：${t.message ?: "未知错误"}", Toast.LENGTH_LONG)
        }
    }

    private fun resumePendingUpdateInstallIfAllowed() {
        val path = pendingInstallApkPath ?: return
        pendingInstallApkPath = null
        val file = File(path)
        if (!file.exists()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            UiKit.toast(this, "未授予安装未知应用的权限，更新已取消")
            return
        }
        installDownloadedApk(file)
    }

    private fun setupCursorSettings() {
        val panel = b.settingsPanel
        panel.switchRemoteCursor.isChecked = store.cursorEnabled
        panel.switchRemoteCursor.setOnCheckedChangeListener { _, checked ->
            if (store.cursorEnabled != checked) {
                store.cursorEnabled = checked
                store.save()
                applyCursorMode()
            }
        }
        panel.cursorSpeedRow.removeAllViews()
        cursorSpeedChips.clear()
        val options = listOf(1 to "慢", 2 to "标准", 3 to "快", 4 to "很快")
        for ((index, option) in options.withIndex()) {
            val chip = UiKit.chip(this, option.second, store.cursorSpeed == option.first, 30f, 3f, true, 10.8f)
            panel.cursorSpeedRow.addView(chip)
            UiKit.setMargins(chip, if (index == 0) 0 else UiKit.dp(this, 5), 0, 0, 0)
            chip.setOnClickListener {
                if (store.cursorSpeed == option.first) return@setOnClickListener
                store.cursorSpeed = option.first
                store.save()
                refreshCursorSpeedChips()
            }
            cursorSpeedChips.add(option.first to chip)
        }
    }

    private fun refreshCursorSpeedChips() {
        for ((value, chip) in cursorSpeedChips) {
            UiKit.styleChip(this, chip, value == store.cursorSpeed)
        }
    }

    private fun setupScrollSettings() {
        val panel = b.settingsPanel
        panel.scrollKeyRow.removeAllViews()
        val up = UiKit.chip(this, "", false, 31f, 4f, true, 10.8f)
        val down = UiKit.chip(this, "", false, 31f, 4f, true, 10.8f)
        panel.scrollKeyRow.addView(up)
        panel.scrollKeyRow.addView(down)
        UiKit.setMargins(up, 0, 0, 0, 0)
        UiKit.setMargins(down, UiKit.dp(this, 6), 0, 0, 0)
        up.setOnClickListener { beginScrollKeyCapture(-1) }
        down.setOnClickListener { beginScrollKeyCapture(1) }
        scrollUpKeyChip = up
        scrollDownKeyChip = down

        panel.scrollSpeedRow.removeAllViews()
        scrollSpeedChips.clear()
        val options = listOf(1 to "慢", 2 to "标准", 3 to "快", 4 to "很快")
        for ((index, option) in options.withIndex()) {
            val chip = UiKit.chip(this, option.second, store.scrollSpeed == option.first, 30f, 3f, true, 10.8f)
            panel.scrollSpeedRow.addView(chip)
            UiKit.setMargins(chip, if (index == 0) 0 else UiKit.dp(this, 5), 0, 0, 0)
            chip.setOnClickListener {
                if (store.scrollSpeed != option.first) {
                    store.scrollSpeed = option.first
                    store.save()
                    refreshScrollControls()
                }
            }
            scrollSpeedChips.add(option.first to chip)
        }
        refreshScrollControls()
    }

    private fun scrollKeyHintDefault(): String =
        "默认按 8 向上滚动、按 0 向下滚动。点下面的按键，可以改成遥控器上其他未被占用的按键。"

    private fun refreshScrollControls() {
        val up = scrollUpKeyChip ?: return
        val down = scrollDownKeyChip ?: return
        up.text = when (pendingScrollKeyDir) {
            -1 -> "向上滚动：按遥控器按键…"
            else -> "向上滚动：${RemoteScroll.label(store.scrollUpKey)}"
        }
        down.text = when (pendingScrollKeyDir) {
            1 -> "向下滚动：按遥控器按键…"
            else -> "向下滚动：${RemoteScroll.label(store.scrollDownKey)}"
        }
        for ((value, chip) in scrollSpeedChips) {
            UiKit.styleChip(this, chip, value == store.scrollSpeed)
        }
    }

    private fun beginScrollKeyCapture(direction: Int) {
        if (!settingsPanelOpen) return
        pendingScrollKeyDir = if (direction < 0) -1 else 1
        val label = if (direction < 0) "向上滚动" else "向下滚动"
        b.settingsPanel.tvScrollKeyHint.text =
            "请按遥控器上想用作「$label」的按键；按返回或三道杠菜单键取消。方向键、OK、音量等已有功能的按键不能选用。"
        refreshScrollControls()
        UiKit.toast(this, "请按遥控器上的新${label}按键")
    }

    private fun cancelScrollKeyCapture() {
        if (pendingScrollKeyDir == 0) return
        pendingScrollKeyDir = 0
        b.settingsPanel.tvScrollKeyHint.text = scrollKeyHintDefault()
        refreshScrollControls()
    }

    private fun handleScrollKeyCapture(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0) return true
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU) {
            cancelScrollKeyCapture()
            UiKit.toast(this, "已取消设置滚轮按键")
            return true
        }
        if (!RemoteScroll.isBindable(code)) {
            UiKit.toast(this, "这个按键已经被方向键/系统功能占用，请换一个未使用的按键")
            return true
        }
        val dir = pendingScrollKeyDir
        if (dir < 0) {
            if (store.scrollDownKey == code) store.scrollDownKey = store.scrollUpKey
            store.scrollUpKey = code
        } else {
            if (store.scrollUpKey == code) store.scrollUpKey = store.scrollDownKey
            store.scrollDownKey = code
        }
        store.save()
        pendingScrollKeyDir = 0
        b.settingsPanel.tvScrollKeyHint.text = scrollKeyHintDefault()
        refreshScrollControls()
        UiKit.toast(this, "滚轮按键已设为「${RemoteScroll.label(code)}」")
        return true
    }

    private fun setupAuthorSection() {
        val panel = b.settingsPanel
        panel.tvAuthorBiliUrl.setOnClickListener { openExternalUrl(AuthorInfo.BILIBILI_SPACE_URL) }
        panel.tvAuthorDiscordUrl.setOnClickListener { openExternalUrl(AuthorInfo.DISCORD_URL) }
        panel.tvAuthorQq.setOnClickListener { copyAuthorQq() }
        val cached = AuthorAvatarLoader.loadCachedBitmap(this)
        if (cached != null) showAuthorAvatar(cached) else showAuthorAvatarPlaceholder()
        refreshAuthorAvatar()
    }

    private fun showAuthorAvatarPlaceholder() {
        val avatar = b.settingsPanel.ivAuthorAvatar
        avatar.setImageResource(R.drawable.ic_person)
        avatar.imageTintList = ColorStateList.valueOf(UiKit.color(this, R.color.text_muted))
        avatar.scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = UiKit.dp(this, 13)
        avatar.setPadding(pad, pad, pad, pad)
    }

    private fun showAuthorAvatar(bitmap: Bitmap) {
        val avatar = b.settingsPanel.ivAuthorAvatar
        avatar.imageTintList = null
        avatar.setPadding(0, 0, 0, 0)
        avatar.scaleType = ImageView.ScaleType.CENTER_CROP
        avatar.setImageBitmap(bitmap)
    }

    /**
     * Refresh the Bilibili avatar in the background on every app start/recreate.
     * The cached bitmap stays visible until a new one downloads successfully.
     */
    private fun refreshAuthorAvatar() {
        if (authorAvatarRefreshThread?.isAlive == true) return
        val appContext = applicationContext
        authorAvatarRefreshThread = Thread {
            val updated = AuthorAvatarLoader.fetchAndCacheAvatar(appContext)
            if (updated != null) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) showAuthorAvatar(updated)
                }
            }
        }.apply {
            isDaemon = true
            name = "YunxiAvatarRefresh"
            start()
        }
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            UiKit.toast(this, "无法打开浏览器")
        }
    }

    private fun copyAuthorQq() {
        try {
            val clipboard = getSystemService(ClipboardManager::class.java)
            if (clipboard == null) {
                Log.w("YunxiAuthor", "Clipboard service unavailable")
                UiKit.toast(this, "无法复制到剪贴板")
                return
            }
            clipboard.setPrimaryClip(ClipData.newPlainText("QQ群", AuthorInfo.QQ_GROUP))
            Log.d("YunxiAuthor", "QQ group number copied: ${AuthorInfo.QQ_GROUP}")
            UiKit.toast(this, "QQ群号已复制")
        } catch (t: Throwable) {
            Log.w("YunxiAuthor", "Clipboard copy failed", t)
            UiKit.toast(this, "无法复制到剪贴板")
        }
    }

    private fun setupLanguageSettings() {
        val systemSelected = store.language == I18n.SYSTEM_CODE
        val systemChip = UiKit.chip(this, I18n.t("系统默认语言"), systemSelected, 30f, 3f, true, 10.2f)
        b.settingsPanel.languageRowSystem.removeAllViews()
        b.settingsPanel.languageRowSystem.addView(systemChip)
        systemChip.setOnClickListener { changeAppLanguage(I18n.SYSTEM_CODE, reopenSettings = true) }
        languageChips.add(I18n.SYSTEM_CODE to systemChip)

        val rows = listOf(b.settingsPanel.languageRow1, b.settingsPanel.languageRow2)
        rows.forEach { it.removeAllViews() }
        languageChips.clear()
        for ((index, language) in I18n.languages.withIndex()) {
            val chip = UiKit.chip(
                this, language.nativeName, language.code == store.language,
                30f, 3f, true, 10.2f
            )
            rows[index / 4].addView(chip)
            UiKit.setMargins(chip, if (index % 4 == 0) 0 else UiKit.dp(this, 5), 0, 0, 0)
            chip.setOnClickListener { changeAppLanguage(language.code, reopenSettings = true) }
            languageChips.add(language.code to chip)
        }
    }

    private fun setupThemeSettings() {
        val rows = listOf(b.settingsPanel.themeRow1, b.settingsPanel.themeRow2)
        rows.forEach { it.removeAllViews() }
        themeItems.clear()
        val current = AppTheme.fromId(store.themeId)
        for ((index, theme) in AppTheme.all.withIndex()) {
            val selected = theme.id == current.id
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
            }
            val ringSize = UiKit.dp(this, 32)
            val ring = FrameLayout(this)
            ring.background = UiKit.ovalBg(
                color = Color.TRANSPARENT,
                strokeColor = if (selected) AppThemeManager.accent(this) else Color.TRANSPARENT,
                strokeDp = if (selected) 2f else 0f
            )
            val swatch: View = if (theme.isMc) {
                ImageView(this).apply {
                    setImageResource(R.drawable.ic_creeper_face_color)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = AppThemeManager.displayName(theme)
                }
            } else {
                View(this).apply {
                    background = UiKit.ovalBg(
                        color = AppThemeManager.swatchColor(theme),
                        strokeColor = if (theme.id == "black") Color.parseColor("#FF6B7280") else Color.parseColor("#33FFFFFF"),
                        strokeDp = 1f
                    )
                    contentDescription = AppThemeManager.displayName(theme)
                }
            }
            val swatchSize = UiKit.dp(this, if (theme.isMc) 27 else 24)
            ring.addView(swatch, FrameLayout.LayoutParams(swatchSize, swatchSize, Gravity.CENTER))
            item.addView(ring, LinearLayout.LayoutParams(ringSize, ringSize))
            val label = TextView(this).apply {
                text = AppThemeManager.displayName(theme)
                textSize = 9f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                includeFontPadding = false
                setTextColor(
                    if (selected) AppThemeManager.accent(this@MainActivity)
                    else UiKit.color(this@MainActivity, R.color.text_secondary)
                )
            }
            item.addView(
                label,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = UiKit.dp(this@MainActivity, 3)
                }
            )
            item.setOnClickListener { changeAppTheme(theme.id) }
            rows[index / 7].addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            themeItems.add(theme to item)
        }
    }

    private fun changeAppTheme(id: String) {
        val theme = AppTheme.fromId(id)
        if (store.themeId == theme.id) return
        store.themeId = theme.id
        store.save()
        if (AppThemeManager.enableLauncherAlias(applicationContext, theme.id)) {
            // A task is owned by the launcher alias that started it. Disabling
            // that alias removes the task, so first open a fresh task through
            // the new alias, then retire the old icon entries.
            val launch = Intent()
                .setComponent(AppThemeManager.launcherComponent(applicationContext, theme.id))
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                )
                .putExtra(EXTRA_REOPEN_SETTINGS, true)
            startActivity(launch)
            AppThemeManager.disableOtherLauncherAliases(applicationContext, theme.id)
        } else {
            intent?.putExtra(EXTRA_REOPEN_SETTINGS, true)
            recreate()
        }
    }

    private fun <T> buildChipRow(
        row: LinearLayout,
        options: List<Pair<T, String>>,
        target: MutableList<Pair<T, TextView>>,
        onPick: (T) -> Unit
    ) {
        row.removeAllViews()
        for ((i, option) in options.withIndex()) {
            val selected = when (option.first) {
                is Int -> store.resolutionHeight == option.first
                is String -> store.aspectRatio == option.first
                else -> false
            }
            val chip = UiKit.chip(this, option.second, selected, 34f, 4f, true, 11.5f)
            row.addView(chip)
            UiKit.setMargins(chip, if (i == 0) 0 else UiKit.dp(this, 7), 0, 0, 0)
            chip.setOnClickListener { onPick(option.first) }
            target.add(option.first to chip)
        }
    }

    private fun onAspectChosen(key: String) {
        if (store.aspectRatio == key) return
        store.aspectRatio = key
        store.save()
        applyAspectRatio()
        refreshSettingsChips()
        val label = when (key) {
            "zoom" -> "裁切铺满"
            "stretch" -> "拉伸铺满"
            "16:9" -> "16:9"
            "4:3" -> "4:3"
            else -> "适应屏幕"
        }
        showSettingsChipHud("画面比例已设为$label")
    }

    private fun refreshSettingsChips() {
        for ((value, chip) in resolutionChips) {
            UiKit.styleChip(this, chip, value == store.resolutionHeight)
        }
        for ((key, chip) in aspectChips) {
            UiKit.styleChip(this, chip, key == store.aspectRatio)
        }
    }

    private fun showSettingsChipHud(text: String) {
        UiKit.toast(this, "$text · 设置已自动保存")
    }

    private fun refreshSettingsUi() {
        b.settingsPanel.switchAutoRetry.isChecked = store.autoReconnect
        b.settingsPanel.switchWebTouch.isChecked = store.allowWebTouch
        b.settingsPanel.switchRemoteCursor.isChecked = store.cursorEnabled
        refreshSettingsChips()
        refreshCursorSpeedChips()
        refreshScrollControls()
    }

    private fun showSpeedTest() {
        SpeedTestDialog(this, store, currentItem).show()
    }

    // ---------------------------------------------------------------------------------------------
    // In-player HUD, error overlay, loading
    // ---------------------------------------------------------------------------------------------

    private fun showHud(title: String, subtitle: String, durationMs: Long = 2600) {
        hideHud()
        b.hudTitle.text = title
        b.hudSub.text = subtitle
        I18n.localizeTree(b.hudContainer)
        b.hudContainer.visibility = View.VISIBLE
        b.hudContainer.alpha = 0f
        b.hudContainer.animate().alpha(1f).setDuration(160).start()
        val runnable = Runnable {
            if (b.hudContainer.visibility == View.VISIBLE) {
                b.hudContainer.animate()
                    .alpha(0f)
                    .setDuration(220)
                    .withEndAction {
                        b.hudContainer.visibility = View.GONE
                        b.hudContainer.alpha = 1f
                    }
                    .start()
            }
        }
        hideHudRunnable = runnable
        mainHandler.postDelayed(runnable, durationMs)
    }

    private fun hideHud() {
        hideHudRunnable?.let { mainHandler.removeCallbacks(it) }
        hideHudRunnable = null
        b.hudContainer.animate().cancel()
        b.hudContainer.visibility = View.GONE
        b.hudContainer.alpha = 1f
    }

    private fun showLoading(label: String) {
        b.loadingLabel.text = I18n.t(label)
        b.loadingBox.visibility = View.VISIBLE
    }

    private fun hideLoading() {
        b.loadingBox.visibility = View.GONE
    }

    private fun showError(title: String, detail: String, testAvailable: Boolean) {
        hideHud()
        cancelHideControls()
        b.videoOverlay.visibility = View.GONE
        b.speedMenu.visibility = View.GONE
        b.tvErrorTitle.text = title
        b.tvErrorDetail.text = detail
        b.btnErrorSpeed.visibility = if (testAvailable) View.VISIBLE else View.GONE
        b.btnErrorRetry.text = if (currentMode == PlayKind.LOCAL) "重新打开" else "重新连接"
        b.errorOverlay.visibility = View.VISIBLE
        hideLoading()
        b.btnExitFullscreen.visibility = View.GONE
        b.webEdgeLeft.visibility = View.GONE
        b.webEdgeRight.visibility = View.GONE
        I18n.localizeTree(b.errorOverlay)
    }

    private fun hideError() {
        b.errorOverlay.visibility = View.GONE
    }

    private fun retryCurrent() {
        val item = currentItem ?: return
        hideHud()
        hideError()
        refreshEdgeHints()
        when (item.kind) {
            PlayKind.WEB -> {
                showLoading("正在重新加载网页…")
                webController?.reload()
            }
            PlayKind.LIVE -> {
                cancelAutoRetry()
                playbackErrors = 0
                showLoading("正在重新连接直播源…")
                b.videoOverlay.visibility = View.GONE
                prepareAndPlay(item, currentPlayHeaders)
                if (nativeSniffFallback != null) armSniffNativeStallWatch()
            }
            PlayKind.LOCAL -> {
                playbackErrors = 0
                showLoading("正在重新打开视频…")
                b.videoOverlay.visibility = View.GONE
                videoControlsShownForCurrent = false
                prepareAndPlay(item)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Local video controls
    // ---------------------------------------------------------------------------------------------

    private fun setupVideoControls() {
        b.btnErrorRetry.setOnClickListener { retryCurrent() }
        b.btnErrorSpeed.setOnClickListener { showSpeedTest() }
        b.btnCenterPlay.setOnClickListener { onCenterPlayButton() }
        b.btnSpeed.setOnClickListener {
            if (b.speedMenu.visibility == View.VISIBLE) {
                b.speedMenu.visibility = View.GONE
                if (player.isPlaying && !isScrubbing) scheduleHideControls(3500)
            } else {
                updateSpeedChips()
                b.speedMenu.visibility = View.VISIBLE
                cancelHideControls()
            }
        }
        val speeds = listOf(
            0.5f to "0.5x",
            0.75f to "0.75x",
            1.0f to "1.0x",
            1.25f to "1.25x",
            1.5f to "1.5x",
            2.0f to "2.0x"
        )
        speedChips.clear()
        b.speedMenu.removeAllViews()
        for ((index, entry) in speeds.withIndex()) {
            val chip = UiKit.chip(this, entry.second, entry.first == videoSpeed, 32f, 10f, false, 12f)
            b.speedMenu.addView(chip)
            UiKit.setMargins(chip, if (index == 0) 0 else UiKit.dp(this, 4), 0, 0, 0)
            chip.setOnClickListener {
                setVideoSpeed(entry.first)
                b.speedMenu.visibility = View.GONE
                if (player.isPlaying && !isScrubbing) scheduleHideControls(3200)
            }
            speedChips.add(entry.first to chip)
        }
        b.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || currentMode != PlayKind.LOCAL) return
                val duration = player.duration
                if (duration != C.TIME_UNSET && duration > 0) {
                    b.tvCurrentTime.text = com.yunxi.tv.util.formatPlaybackTime(duration * progress / 1000L)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                if (currentMode != PlayKind.LOCAL) return
                isScrubbing = true
                cancelHideControls()
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (currentMode != PlayKind.LOCAL) return
                isScrubbing = false
                val duration = player.duration
                if (seekBar != null && duration != C.TIME_UNSET && duration > 0) {
                    player.seekTo(duration * seekBar.progress / 1000L)
                }
                if (player.isPlaying) scheduleHideControls(3200)
            }
        })
    }

    private fun speedLabel(speed: Float): String = when (speed) {
        0.5f -> "0.5x"
        0.75f -> "0.75x"
        1.0f -> "1.0x"
        1.25f -> "1.25x"
        1.5f -> "1.5x"
        2.0f -> "2.0x"
        else -> String.format(Locale.US, "%.2fx", speed)
    }

    private fun updateSpeedChips() {
        for ((speed, chip) in speedChips) {
            UiKit.styleChip(this, chip, abs(speed - videoSpeed) < 0.001f)
        }
    }

    private fun setVideoSpeed(speed: Float) {
        videoSpeed = speed
        player.setPlaybackSpeed(speed)
        b.btnSpeed.text = speedLabel(speed)
        updateSpeedChips()
    }

    private fun onCenterPlayButton() {
        if (currentMode != PlayKind.LOCAL) return
        videoControlsShownForCurrent = true
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
            player.playWhenReady = true
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.playWhenReady = true
            player.play()
        }
        updatePlayPauseIcon()
        showVideoControls(player.isPlaying)
    }

    private fun updatePlayPauseIcon() {
        val playing = player.playbackState != Player.STATE_ENDED && player.playWhenReady && player.isPlaying
        b.btnCenterPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
    }

    private fun updateVideoProgressUi() {
        if (currentMode != PlayKind.LOCAL) return
        val duration = player.duration
        val position = player.currentPosition.coerceAtLeast(0L)
        if (duration != C.TIME_UNSET && duration > 0) {
            b.seekBar.isEnabled = true
            b.seekBar.progress = ((position * 1000L) / duration).toInt().coerceIn(0, 1000)
            b.tvDuration.text = com.yunxi.tv.util.formatPlaybackTime(duration)
            b.tvCurrentTime.text = com.yunxi.tv.util.formatPlaybackTime(position)
        } else {
            b.seekBar.isEnabled = false
            b.seekBar.progress = 0
            b.tvDuration.text = "--:--"
            b.tvCurrentTime.text = com.yunxi.tv.util.formatPlaybackTime(position)
        }
        val item = currentItem
        if (item != null) {
            b.tvVideoTitle.text = item.title
            b.tvVideoSub.text = "「${item.sectionName}」· 第 ${currentIndex + 1}/${currentItems.size} 个 · 本地视频"
        }
    }

    private fun showVideoControls(autoHide: Boolean) {
        if (currentMode != PlayKind.LOCAL || currentItem == null) return
        cancelHideControls()
        if (b.videoOverlay.visibility != View.VISIBLE) {
            b.videoOverlay.visibility = View.VISIBLE
            b.videoOverlay.alpha = 0f
            b.videoOverlay.animate().alpha(1f).setDuration(150).start()
        }
        updateVideoProgressUi()
        updatePlayPauseIcon()
        if (autoHide && player.isPlaying && !isScrubbing && b.speedMenu.visibility != View.VISIBLE) {
            scheduleHideControls(4000)
        }
    }

    private fun hideVideoControls() {
        cancelHideControls()
        b.speedMenu.visibility = View.GONE
        b.videoOverlay.animate().cancel()
        b.videoOverlay.visibility = View.GONE
        b.videoOverlay.alpha = 1f
    }

    private fun scheduleHideControls(delayMs: Long) {
        cancelHideControls()
        val task = Runnable {
            if (currentMode == PlayKind.LOCAL && player.isPlaying && !isScrubbing &&
                b.speedMenu.visibility != View.VISIBLE && !isPanelOpen() &&
                b.errorOverlay.visibility != View.VISIBLE
            ) {
                hideVideoControls()
            }
        }
        hideControlsTask = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelHideControls() {
        hideControlsTask?.let { mainHandler.removeCallbacks(it) }
        hideControlsTask = null
    }

    private fun setupProgressTicker() {
        val ticker = object : Runnable {
            override fun run() {
                if (currentMode == PlayKind.LOCAL && currentItem != null) {
                    if (b.videoOverlay.visibility == View.VISIBLE) {
                        if (!isScrubbing) updateVideoProgressUi()
                        updatePlayPauseIcon()
                    }
                }
                I18n.localizeTree(b.root)
                // Keep ticking regardless of the current content type. The ticker
                // must still be alive when a live/web channel is later replaced
                // by a local video.
                if (!isFinishing && !isDestroyed) mainHandler.postDelayed(this, 400)
            }
        }
        mainHandler.postDelayed(ticker, 400)
    }

    // ---------------------------------------------------------------------------------------------
    // Channel switching
    // ---------------------------------------------------------------------------------------------

    private fun switchItem(direction: Int) {
        if (currentItems.isEmpty()) {
            switchToAdjacentSection(direction)
            return
        }
        if (currentItems.size <= 1) {
            showHud("这个分区只有一个频道", "点左侧打开频道页，可以继续添加直播源、网页或视频")
            return
        }
        val size = currentItems.size
        val base = if (currentIndex in 0 until size) currentIndex else 0
        val next = ((base + direction) % size + size) % size
        val item = currentItems[next]
        currentIndex = next
        currentItem = item
        playItem(item)
        val kind = when (item.kind) {
            PlayKind.LIVE -> "直播"
            PlayKind.WEB -> "网页"
            PlayKind.LOCAL -> "本地视频"
        }
        showHud(item.title, "「${item.sectionName}」· ${next + 1}/$size · $kind")
    }

    private fun switchToAdjacentSection(direction: Int) {
        if (store.sections.isEmpty()) return
        val start = store.sections.indexOfFirst { it.id == currentSectionId }.coerceAtLeast(0)
        val n = store.sections.size
        for (step in 1..n) {
            val idx = ((start + direction * step) % n + n) % n
            val section = store.sections[idx]
            val items = resolveItems(section)
            if (items.isNotEmpty()) {
                activateSection(section.id)
                showHud(items[0].title, "已切换到「${section.name}」· 1/${items.size}")
                return
            }
        }
        showHud("还没有可播放的频道", "点左侧打开频道页，添加直播源或网页")
    }

    // ---------------------------------------------------------------------------------------------
    // Touch gestures & taps
    // ---------------------------------------------------------------------------------------------

    private fun isPointInView(view: View, x: Float, y: Float): Boolean {
        if (view.visibility != View.VISIBLE) return false
        val location = IntArray(2)
        view.getLocationInWindow(location)
        return x >= location[0] && x < location[0] + view.width &&
            y >= location[1] && y < location[1] + view.height
    }

    private fun shouldPassToChild(x: Float, y: Float): Boolean {
        if (b.messageState.root.visibility == View.VISIBLE) {
            if (isPointInView(b.messageState.btnMsgPrimary, x, y) ||
                isPointInView(b.messageState.btnMsgSecondary, x, y)
            ) return true
        }
        if (b.errorOverlay.visibility == View.VISIBLE) {
            return isPointInView(b.btnErrorRetry, x, y) || isPointInView(b.btnErrorSpeed, x, y)
        }
        when (currentMode) {
            PlayKind.LOCAL -> {
                if (b.videoOverlay.visibility == View.VISIBLE) {
                    return isPointInView(b.btnCenterPlay, x, y) ||
                        isPointInView(b.videoControlBar, x, y) ||
                        isPointInView(b.speedMenu, x, y)
                }
            }
            PlayKind.WEB -> {
                if (isPointInView(b.btnExitFullscreen, x, y)) return true
                if (b.webView.visibility == View.VISIBLE && store.allowWebTouch) {
                    // Hand the whole screen to WebView and the two clickable
                    // floating pills. Taps anywhere else must never open a side
                    // panel; vertical drags scroll the page instead of zapping.
                    return true
                }
            }
            else -> Unit
        }
        return false
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (channelPanelOpen || settingsPanelOpen) {
            return super.dispatchTouchEvent(ev)
        }
        if (b.onboarding.root.visibility == View.VISIBLE) {
            return super.dispatchTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = ev.x
                val y = ev.y
                if (shouldPassToChild(x, y)) {
                    gestureTracking = false
                    return super.dispatchTouchEvent(ev)
                }
                gestureTracking = true
                gesturePointerId = ev.getPointerId(0)
                gestureStartX = x
                gestureStartY = y
                gestureLastX = x
                gestureLastY = y
                gestureStartTime = SystemClock.uptimeMillis()
                gestureSwiped = false
                gestureMovedFar = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gestureTracking) return super.dispatchTouchEvent(ev)
                val index = ev.findPointerIndex(gesturePointerId)
                if (index >= 0) {
                    gestureLastX = ev.getX(index)
                    gestureLastY = ev.getY(index)
                    val dx = abs(gestureLastX - gestureStartX)
                    val dy = abs(gestureLastY - gestureStartY)
                    if (dx > touchSlop * 2f || dy > touchSlop * 2f) gestureMovedFar = true
                    if (dy > swipeThreshold && dy > dx * 1.25f) gestureSwiped = true
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!gestureTracking) return super.dispatchTouchEvent(ev)
                val index = ev.findPointerIndex(gesturePointerId)
                val x = if (index >= 0) ev.getX(index) else gestureLastX
                val y = if (index >= 0) ev.getY(index) else gestureLastY
                val dx = x - gestureStartX
                val dy = y - gestureStartY
                val elapsed = SystemClock.uptimeMillis() - gestureStartTime
                val isSwipe = gestureSwiped || (abs(dy) > swipeThreshold && abs(dy) > abs(dx) * 1.25f)
                gestureTracking = false
                gestureSwiped = false
                if (isSwipe) {
                    if (abs(dy) >= swipeThreshold) {
                        switchItem(if (dy < 0f) 1 else -1)
                    }
                } else if (!gestureMovedFar && elapsed < 650L) {
                    handleTap(x, y)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (!gestureTracking) return super.dispatchTouchEvent(ev)
                gestureTracking = false
                return true
            }
            else -> {
                return if (gestureTracking) true else super.dispatchTouchEvent(ev)
            }
        }
    }

    private var gestureLastX = 0f
    private var gestureLastY = 0f

    private fun handleTap(x: Float, y: Float) {
        val contentLeft = b.root.paddingLeft.toFloat()
        val contentRight = (b.root.width - b.root.paddingRight).toFloat()
        val contentWidth = contentRight - contentLeft
        val leftLimit = contentLeft + contentWidth * 0.30f
        val rightLimit = contentRight - contentWidth * 0.30f
        if (x < leftLimit) {
            openChannels()
            return
        }
        if (x > rightLimit) {
            openSettings()
            return
        }
        if (b.errorOverlay.visibility == View.VISIBLE) return
        val contentTop = b.root.paddingTop.toFloat()
        val contentBottom = (b.root.height - b.root.paddingBottom).toFloat()
        val contentHeight = contentBottom - contentTop
        val centerY = contentTop + contentHeight / 2f
        val inCenterY = abs(y - centerY) < contentHeight * 0.34f
        when (currentMode) {
            PlayKind.LOCAL -> {
                if (b.videoOverlay.visibility == View.VISIBLE) {
                    if (inCenterY) {
                        if (player.isPlaying) {
                            player.pause()
                            showVideoControls(false)
                            updatePlayPauseIcon()
                        }
                    } else if (player.isPlaying) {
                        hideVideoControls()
                    }
                } else {
                    if (player.isPlaying) player.pause()
                    videoControlsShownForCurrent = true
                    showVideoControls(false)
                    updatePlayPauseIcon()
                }
            }
            PlayKind.LIVE -> {
                val item = currentItem ?: return
                showHud(item.title, "「${item.sectionName}」· ${currentIndex + 1}/${currentItems.size} · 上滑下一个 / 下滑上一个")
            }
            PlayKind.WEB -> {
                val item = currentItem ?: return
                if (!store.allowWebTouch) {
                    showHud(item.title, "网页触摸已锁定 · 点右侧设置可开启「允许触摸网页」")
                }
            }
            null -> Unit
        }
    }

    private fun handleRemoteCenter() {
        if (b.errorOverlay.visibility == View.VISIBLE) {
            retryCurrent()
            return
        }
        if (currentMode == PlayKind.LOCAL && b.videoOverlay.visibility == View.VISIBLE) {
            onCenterPlayButton()
            return
        }
        val contentLeft = b.root.paddingLeft.toFloat()
        val contentRight = (b.root.width - b.root.paddingRight).toFloat()
        val contentTop = b.root.paddingTop.toFloat()
        val contentBottom = (b.root.height - b.root.paddingBottom).toFloat()
        handleTap((contentLeft + contentRight) / 2f, (contentTop + contentBottom) / 2f)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        // Dialogs are separate windows with their own focus tree; never let
        // main-screen shortcuts switch channels underneath an open dialog.
        if (I18n.hasVisibleDialog()) return super.dispatchKeyEvent(event)
        if (pendingScrollKeyDir != 0) return handleScrollKeyCapture(event)

        // The three-line menu key on TV remotes (not the TV's gear/settings
        // key) opens/closes our right-hand Settings panel.
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
                b.onboarding.root.visibility != View.VISIBLE
            ) {
                if (settingsPanelOpen) closeSettings() else openSettings()
            }
            return true
        }

        val scrollDir = when (keyCode) {
            store.scrollUpKey -> -1
            store.scrollDownKey -> 1
            else -> 0
        }
        if (scrollDir != 0) {
            if (event.action == KeyEvent.ACTION_DOWN &&
                b.onboarding.root.visibility != View.VISIBLE
            ) {
                scrollContentBy(scrollDir, event.repeatCount)
            }
            return true
        }

        val cursorKey = keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_SPACE
        if (store.cursorEnabled && cursorKey) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> moveCursorBy(0, -1, event.repeatCount)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveCursorBy(0, 1, event.repeatCount)
                    KeyEvent.KEYCODE_DPAD_LEFT -> moveCursorBy(-1, 0, event.repeatCount)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> moveCursorBy(1, 0, event.repeatCount)
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> {
                        if (event.repeatCount == 0) clickAtRemoteCursor()
                    }
                }
            }
            return true
        }

        if (channelPanelOpen && !store.cursorEnabled &&
            (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_LEFT) &&
            event.action == KeyEvent.ACTION_DOWN
        ) {
            if (handleChannelRowHorizontalFocus(keyCode)) return true
        }

        val isHandledKey = keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_SPACE
        if (!isHandledKey) return super.dispatchKeyEvent(event)
        if (channelPanelOpen || settingsPanelOpen || b.onboarding.root.visibility == View.VISIBLE) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0 && keyCode != KeyEvent.KEYCODE_DPAD_UP && keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                return true
            }
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (event.repeatCount == 0) switchItem(-1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (event.repeatCount == 0) switchItem(1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (event.repeatCount == 0) openChannels()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (event.repeatCount == 0) openSettings()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> {
                    // Remote OK opens Channels; side pills and the three-line
                    // menu key cover Settings. (Cursor mode is handled above.)
                    if (event.repeatCount == 0) openChannels()
                    return true
                }
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
