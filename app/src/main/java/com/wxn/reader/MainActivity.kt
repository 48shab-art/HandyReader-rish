package com.wxn.reader

import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.wxn.base.ui.BaseActivity
import com.wxn.base.util.Logger
import com.wxn.base.util.ToastUtil
import com.wxn.base.util.launchIO
import com.wxn.bookread.data.source.local.ReadTipPreferencesUtil
import com.wxn.bookread.data.source.local.ReaderPreferencesUtil
import com.wxn.bookread.provider.ChapterProvider
import com.wxn.bookread.ui.RenderResources
import com.wxn.reader.data.source.local.AnalysisPrefUtil
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.data.source.local.ExternalIntentBridge
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.events.VolumeEventBus
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.PurchaseHelperController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.navigation.SetupNavGraph
import com.wxn.reader.service.TtsStateHolder
import com.wxn.reader.ui.theme.ReadTheme
import com.wxn.reader.util.PurchaseHelper
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject


@AndroidEntryPoint
class MainActivity : BaseActivity() {

    val viewModel: SplashViewModel by viewModels()

    @Inject
    lateinit var readerPreferencesUtil: ReaderPreferencesUtil

    @Inject
    lateinit var readTipPreferencesUtil: ReadTipPreferencesUtil

    @Inject
    lateinit var appPreferencesUtil: AppPreferencesUtil

    @Inject
    lateinit var analysisPrefUtil: AnalysisPrefUtil

    @Inject
    lateinit var externalIntentBridge: ExternalIntentBridge

    @Inject
    lateinit var ttsStateHolder: TtsStateHolder

    @Inject
    lateinit var booksRepository: BooksRepository

    @Volatile
    private var firstRoomEmissionComplete = false

    private val pendingNavRoute = MutableStateFlow<String?>(null)

    private val purchaseHelper: PurchaseHelper by lazy(LazyThreadSafetyMode.NONE) {
        PurchaseHelper(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) {
            val sinceApp = if (BookApplication.appStartElapsedMs > 0L) {
                splashStartMs - BookApplication.appStartElapsedMs
            } else {
                0L
            }
            Log.d("StartupPerf", "MainActivity.onCreate @ +${sinceApp}ms")
        }
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        lifecycleScope.launch(Dispatchers.IO) {
            withTimeoutOrNull(2500L) {
                runCatching { booksRepository.getRecentlyReadBooks(1).firstOrNull() }
            }
            firstRoomEmissionComplete = true
            if (BuildConfig.DEBUG) {
                val base = if (BookApplication.appStartElapsedMs > 0L) BookApplication.appStartElapsedMs else splashStartMs
                Log.d("StartupPerf", "MainActivity firstRoomEmission @ +${SystemClock.elapsedRealtime() - base}ms")
            }
        }

        var splashDismissLogged = false
        splashScreen.setKeepOnScreenCondition {
            val timedOut = SystemClock.elapsedRealtime() - splashStartMs >= 2500L
            val keep = !timedOut && (
                viewModel.isLoading.value ||
                    viewModel.startDestination.value == null ||
                    !firstRoomEmissionComplete
                )
            if (!keep && BuildConfig.DEBUG && !splashDismissLogged) {
                splashDismissLogged = true
                val base = if (BookApplication.appStartElapsedMs > 0L) BookApplication.appStartElapsedMs else splashStartMs
                Log.d("StartupPerf", "Splash dismissed (timedOut=$timedOut) @ +${SystemClock.elapsedRealtime() - base}ms")
            }
            keep
        }

        // Defer non-first-frame reader engine initialization until after first frame
        window.decorView.post {
            ChapterProvider.init(this, readTipPreferencesUtil, readerPreferencesUtil)
            RenderResources.init(this)
        }

        // 记录首次启动时间戳（幂等，仅首次启动写入一次）
        lifecycleScope.launchIO {
            val isFirstLaunch = appPreferencesUtil.appPrefsFlow.firstOrNull()?.isFirstLaunch ?: true
            analysisPrefUtil.recordFirstLaunchIfNeeded(isFirstLaunch)
        }

        setContent {
            val screen by viewModel.startDestination.collectAsStateWithLifecycle()
            val pendingRoute by pendingNavRoute.collectAsStateWithLifecycle()

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            // Ensure status bar is always visible on Home, Library, Mine, and all settings/sub-pages
            LaunchedEffect(currentRoute) {
                val isReaderRoute = currentRoute?.startsWith(Screens.MainReaderScreen.route) == true ||
                    currentRoute?.startsWith(Screens.PdfReaderScreen.route) == true ||
                    currentRoute?.startsWith(Screens.BookReaderScreen.route) == true
                if (!isReaderRoute) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.show(WindowInsetsCompat.Type.statusBars())
                    controller.show(WindowInsetsCompat.Type.navigationBars())
                }
            }

            LaunchedEffect(Unit) {
                launch {
                    externalIntentBridge.navigationRoute.receiveAsFlow().collect { route ->
                        navController.navigate(route) {
                            popUpTo(Screens.HomeScreen.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                launch {
                    externalIntentBridge.navigationError.receiveAsFlow().collect { message ->
                        ToastUtil.show(message)
                    }
                }
            }

            CompositionLocalProvider(LocalNavController provides navController,
                PurchaseHelperController provides purchaseHelper) {
                ReadTheme {
                    screen?.let {
                        SetupNavGraph(
                            startDestination = it,
                            pendingNavRoute = pendingRoute,
                            onPendingNavRouteConsumed = { pendingNavRoute.value = null },
                        )
                    }
                }
            }
        }

        handleExternalIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(TtsDownloadPriorityCoordinator.EXTRA_OPEN_OFFLINE_DOWNLOADS, false) == true) {
            intent.removeExtra(TtsDownloadPriorityCoordinator.EXTRA_OPEN_OFFLINE_DOWNLOADS)
            pendingNavRoute.value = Screens.AudioOfflineManagerScreen.route
        }
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri: Uri? = intent.data ?: intent.clipData?.getItemAt(0)?.uri
                if (uri != null) {
                    externalIntentBridge.submit(uri)
                }
            }
            Intent.ACTION_SEND -> {
                val uri: Uri? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                } ?: intent.clipData?.getItemAt(0)?.uri
                if (uri != null) {
                    externalIntentBridge.submit(uri)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = ArrayList<Uri>()
                val extraList: ArrayList<Uri>? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!extraList.isNullOrEmpty()) {
                    uris.addAll(extraList)
                } else {
                    val clip = intent.clipData
                    if (clip != null) {
                        for (i in 0 until clip.itemCount) {
                            clip.getItemAt(i)?.uri?.let { uris.add(it) }
                        }
                    }
                }
                if (uris.size == 1) {
                    externalIntentBridge.submit(uris.first())
                } else if (uris.size > 1) {
                    pendingSharedUrisFlow.value = uris.toList()
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        val isTtsActivelyPlaying = ttsStateHolder.state.value.ttsPlayerStatus.isPlaying ||
            com.wxn.reader.util.translation.TranslatedAudioPlayer.isPlaying()
        if (isVolumeKey && isTtsActivelyPlaying) {
            return super.onKeyDown(keyCode, event)
        }
        lifecycleScope.launch(
            Dispatchers.IO + CoroutineExceptionHandler { _, throwable ->
                Logger.e(throwable) }
        ) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> VolumeEventBus.emitVolumeUp()
                KeyEvent.KEYCODE_VOLUME_DOWN -> VolumeEventBus.emitVolumeDown()
            }
        }
        Logger.d("MainActivity::onKeyDown keyCode:$keyCode, inReadPage;$inReadPage")
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN ->
                inReadPage && VolumeEventBus.volumeKeyPageTurning && !isTtsActivelyPlaying
            else -> super.onKeyDown(keyCode, event)
        }
    }

    companion object {
        var inReadPage = false
        val pendingSharedUrisFlow = kotlinx.coroutines.flow.MutableStateFlow<List<Uri>>(emptyList())
    }
}
