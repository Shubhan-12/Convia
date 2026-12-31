package com.shubhan.convia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shubhan.convia.core.FileRegistry
import com.shubhan.convia.core.SessionStore
import com.shubhan.convia.core.TransferManager
import com.shubhan.convia.network.NetworkManager
import com.shubhan.convia.network.TransferService
import com.shubhan.convia.ui.about.AboutScreen
import com.shubhan.convia.ui.components.QrDialog
import com.shubhan.convia.ui.configure.ConfigureScreen
import com.shubhan.convia.ui.files.FilesScreen
import com.shubhan.convia.ui.help.HelpScreen
import com.shubhan.convia.ui.onboarding.OnboardingScreen
import com.shubhan.convia.ui.quickshare.QuickShareScreen
import com.shubhan.convia.ui.settings.SettingsScreen
import com.shubhan.convia.ui.splash.SplashScreen
import com.shubhan.convia.ui.theme.ConviaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Splash, Onboarding, Configure, Files, QuickShare, Settings, About, Help }

class MainActivity : ComponentActivity() {

    private lateinit var transferManager: TransferManager
    private var onPickResult: ((List<android.net.Uri>) -> Unit)? = null

    private var resumeRequested by mutableStateOf(false)
    private var appVisible by mutableStateOf(false)

    private val pickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            onPickResult?.invoke(uris)
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* nothing to do */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        transferManager = TransferManager(this)
        enableEdgeToEdge()

        resumeRequested = intent?.action == TransferService.ACTION_RESUME_SHARING

        setContent {
            val context = LocalContext.current
            var themeMode by remember { mutableIntStateOf(SessionStore.getThemeMode(context)) }
            var useDynamicColor by remember { mutableStateOf(SessionStore.getUseDynamicColor(context)) }

            val darkTheme = when (themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }

            ConviaTheme(
                darkTheme = darkTheme,
                useDynamicColor = useDynamicColor
            ) {
                ConviaMainFlow(
                    transferManager = transferManager,
                    visible = appVisible,
                    resumeRequested = resumeRequested,
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        SessionStore.setThemeMode(context, mode)
                    },
                    useDynamicColor = useDynamicColor,
                    onDynamicColorChange = { useDynamic ->
                        useDynamicColor = useDynamic
                        SessionStore.setUseDynamicColor(context, useDynamic)
                    },
                    onResumeHandled = { resumeRequested = false },
                    onRequestPick = { callback ->
                        onPickResult = callback
                        pickerLauncher.launch("*/*")
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appVisible = true
    }

    override fun onStop() {
        appVisible = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == TransferService.ACTION_RESUME_SHARING) {
            resumeRequested = true
        }
    }
}

private fun screenToPageIndex(screen: Screen): Int = when (screen) {
    Screen.Configure -> 0
    Screen.Files -> 1
    Screen.QuickShare -> 2
    Screen.Settings -> 3
    else -> 0
}

private fun pageIndexToScreen(index: Int): Screen = when (index) {
    0 -> Screen.Configure
    1 -> Screen.Files
    2 -> Screen.QuickShare
    3 -> Screen.Settings
    else -> Screen.Configure
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConviaMainFlow(
    transferManager: TransferManager,
    visible: Boolean,
    resumeRequested: Boolean,
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    useDynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    onResumeHandled: () -> Unit,
    onRequestPick: (callback: (List<android.net.Uri>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val resources = context.resources

    var currentScreen by remember { mutableStateOf(Screen.Splash) }
    var running       by remember { mutableStateOf(false) }
    var showQr        by remember { mutableStateOf(false) }
    var netData       by remember { mutableStateOf(NetworkManager.currentResult) }
    var port          by remember { mutableIntStateOf(0) }
    var selectedIp    by remember { mutableStateOf<String?>(null) }
    var files         by remember { mutableStateOf(FileRegistry.getAllMetadata()) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    var sessionDurationHours by remember { mutableIntStateOf(SessionStore.getSessionDurationHours(context)) }

    var pausedByLimit by remember { mutableStateOf(SessionStore.isPaused(context)) }

    val pagerState = rememberPagerState(
        initialPage = screenToPageIndex(if (currentScreen == Screen.Configure || currentScreen == Screen.Files || currentScreen == Screen.QuickShare || currentScreen == Screen.Settings) currentScreen else Screen.Configure),
        pageCount = { 4 }
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(currentScreen) {
        if (currentScreen == Screen.Configure || currentScreen == Screen.Files || currentScreen == Screen.QuickShare || currentScreen == Screen.Settings) {
            val targetPage = screenToPageIndex(currentScreen)
            if (pagerState.currentPage != targetPage) {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (currentScreen == Screen.Configure || currentScreen == Screen.Files || currentScreen == Screen.QuickShare || currentScreen == Screen.Settings) {
            val newScreen = pageIndexToScreen(pagerState.currentPage)
            if (currentScreen != newScreen) {
                currentScreen = newScreen
            }
        }
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        while (true) {
            val freshNetData = withContext(Dispatchers.IO) { NetworkManager.refreshNetworkData() }
            val isCurrentlyRunning = TransferService.isEngineRunning

            netData       = freshNetData
            port          = TransferService.activePort
            running       = isCurrentlyRunning
            pausedByLimit = !isCurrentlyRunning && SessionStore.isPaused(context)
            files         = FileRegistry.getAllMetadata()

            delay(2000)
        }
    }

    LaunchedEffect(resumeRequested) {
        if (resumeRequested) {
            resumeTrigger++
            onResumeHandled()
        }
    }

    LaunchedEffect(resumeTrigger) {
        if (resumeTrigger == 0) return@LaunchedEffect
        val saved = SessionStore.loadPaused(context) ?: return@LaunchedEffect
        if (TransferService.isEngineRunning) return@LaunchedEffect

        val fresh = withContext(Dispatchers.IO) { NetworkManager.refreshNetworkData() }
        val currentIps = listOfNotNull(fresh.hotspotIp, fresh.wifiIp, fresh.unknownIp)
        val ip = if (saved.ip in currentIps) saved.ip
        else selectedIp ?: fresh.hotspotIp ?: fresh.wifiIp ?: fresh.unknownIp
        if (ip != null) {
            TransferService.start(context, ip, saved.port, saved.sessionId)
            if (ip != saved.ip) {
                Toast.makeText(context, R.string.toast_resume_new_link, Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, R.string.toast_no_network, Toast.LENGTH_SHORT).show()
        }
    }

    val effectiveIp = selectedIp
        ?: netData.hotspotIp ?: netData.wifiIp ?: netData.unknownIp

    val linkHost = TransferService.boundIp ?: effectiveIp
    val shareUrl = if (running && port > 0 && linkHost != null && TransferService.currentSessionId != null) {
        "http://$linkHost:$port/share/${TransferService.currentSessionId}"
    } else null
    val currentPin = TransferService.currentPin

    when (currentScreen) {
        Screen.Splash -> {
            SplashScreen(
                onSplashFinished = {
                    val onboardingCompleted = SessionStore.isOnboardingCompleted(context)
                    currentScreen = if (onboardingCompleted) Screen.Configure else Screen.Onboarding
                }
            )
        }
        Screen.Onboarding -> {
            OnboardingScreen(
                onFinished = {
                    SessionStore.setOnboardingCompleted(context, true)
                    currentScreen = Screen.Configure
                }
            )
        }
        Screen.About -> {
            AboutScreen(
                onBack = { currentScreen = Screen.Settings }
            )
        }
        Screen.Help -> {
            HelpScreen(
                onBack = { currentScreen = Screen.Configure }
            )
        }
        Screen.Configure, Screen.Files, Screen.QuickShare, Screen.Settings -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    ConviaBottomBar(
                        current = currentScreen,
                        onSelect = { screen ->
                            currentScreen = screen
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(screenToPageIndex(screen))
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (pageIndexToScreen(page)) {
                            Screen.Configure -> ConfigureScreen(
                                netData = netData,
                                port = port,
                                running = running,
                                shareUrl = shareUrl,
                                pin = currentPin,
                                selectedIp = selectedIp,
                                pausedByLimit = pausedByLimit,
                                onResume = { resumeTrigger++ },
                                onSelectIp = { ip -> if (!running) selectedIp = if (selectedIp == ip) null else ip },
                                onStartStop = {
                                    if (running) {
                                        TransferService.stop(context)
                                    } else if (effectiveIp != null) {
                                        TransferService.start(context, effectiveIp)
                                    } else {
                                        Toast.makeText(context, R.string.toast_no_network, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onShowQr = { showQr = true },
                                onShowHelp = { currentScreen = Screen.Help }
                            )
                            Screen.Files -> FilesScreen(
                                files = files,
                                serverRunning = running,
                                shareUrl = shareUrl,
                                onPickFiles = {
                                    onRequestPick { uris ->
                                        if (uris.isNotEmpty()) {
                                            val skipped = transferManager.appendTransferSession(uris)
                                            files = FileRegistry.getAllMetadata()
                                            if (skipped > 0) {
                                                Toast.makeText(
                                                    context,
                                                    resources.getString(R.string.toast_files_skipped, skipped),
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                onRemoveFile = { id ->
                                    FileRegistry.removeFile(id)
                                    files = FileRegistry.getAllMetadata()
                                },
                                onClearAll = {
                                    FileRegistry.clear()
                                    files = FileRegistry.getAllMetadata()
                                }
                            )
                            Screen.QuickShare -> QuickShareScreen(
                                serverRunning = running,
                                shareUrl = shareUrl,
                                pin = currentPin,
                                onShowQr = { showQr = true }
                            )
                            Screen.Settings -> SettingsScreen(
                                useDynamicColor = useDynamicColor,
                                onDynamicColorChange = onDynamicColorChange,
                                selectedThemeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                sessionDurationHours = sessionDurationHours,
                                onSessionDurationChange = { hours ->
                                    sessionDurationHours = hours
                                    SessionStore.setSessionDurationHours(context, hours)
                                    TransferService.setDuration(hours)
                                },
                                onNavigateAbout = { currentScreen = Screen.About }
                            )
                            else -> {}
                        }
                    }
                }
            }
        }
    }

    if (showQr && shareUrl != null) {
        QrDialog(url = shareUrl, pin = currentPin, onDismiss = { showQr = false })
    }
}

@Composable
private fun ConviaBottomBar(current: Screen, onSelect: (Screen) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.border(BorderStroke(1.dp, colors.outline))
    ) {
        listOf(
            Quad(Screen.Configure, Icons.Outlined.Home, "Dashboard"),
            Quad(Screen.Files, Icons.Default.Folder, "Files"),
            Quad(Screen.QuickShare, Icons.Outlined.ContentPaste, "Quick Share"),
            Quad(Screen.Settings, Icons.Outlined.Settings, "Settings")
        ).forEach { (screenTarget, iconVector, labelText) ->
            NavigationBarItem(
                selected = current == screenTarget,
                onClick = { onSelect(screenTarget) },
                icon = { Icon(iconVector, null) },
                label = { Text(labelText, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.surfaceVariant,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                )
            )
        }
    }
}

private data class Quad<A, B, C>(val first: A, val second: B, val third: C)
