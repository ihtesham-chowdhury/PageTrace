package rocks.ndot.widgets.pagetrace

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import rocks.ndot.widgets.MainActivity
import rocks.ndot.widgets.app.AppPrefs
import rocks.ndot.widgets.app.LocalAskNotifications
import rocks.ndot.widgets.app.LocalLightChrome
import rocks.ndot.widgets.instruments.folio.BookStore
import rocks.ndot.widgets.instruments.folio.FolioScreen
import rocks.ndot.widgets.instruments.pomodoro.Device
import rocks.ndot.widgets.instruments.pomodoro.PomodoroScreen
import rocks.ndot.widgets.kit.Ink

class PageTraceActivity : MainActivity() {
    @Composable
    override fun AppContent(request: MutableState<String?>) {
        PageTrace(request)
    }
}

@Composable
private fun PageTrace(request: MutableState<String?>) {
    val context = LocalContext.current
    val view = LocalView.current
    val lightChrome = remember { mutableStateOf(false) }
    var pageTraceLightMode by rememberSaveable { mutableStateOf(AppPrefs.pageTraceLightMode(context)) }
    var pocket by rememberSaveable {
        mutableStateOf(BookStore.getActiveReadingBook(context) != null)
    }
    var readingTab by rememberSaveable { mutableStateOf(-1) }
    var returnBook by rememberSaveable { mutableStateOf<String?>(null) }
    var sessionMinutes by rememberSaveable { mutableStateOf<Int?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val askNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 && !AppPrefs.askedNotifications(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            AppPrefs.setAskedNotifications(context)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(request.value) {
        when (request.value) {
            "pomodoro" -> pocket = BookStore.getActiveReadingBook(context) != null
            "folio" -> pocket = false
        }
        request.value = null
    }
    val useLightBars = pageTraceLightMode
    SideEffect {
        lightChrome.value = pageTraceLightMode
        Ink.setPageTraceLightMode(pageTraceLightMode)
        val activity = context as? android.app.Activity
        if (activity != null) {
            val bars = WindowCompat.getInsetsController(activity.window, view)
            bars.isAppearanceLightStatusBars = useLightBars
            bars.isAppearanceLightNavigationBars = useLightBars
        }
    }
    BackHandler(enabled = pocket) { pocket = false }

    CompositionLocalProvider(LocalLightChrome provides lightChrome, LocalAskNotifications provides askNotifications) {
        Box(Modifier.fillMaxSize().background(Ink.Black)) {
            if (pocket) {
                PomodoroScreen(
                    fixedDevice = Device.POCKET,
                    onFinishBookFocusSession = { bookId, minutes, _, _ ->
                        returnBook = bookId
                        sessionMinutes = minutes
                        readingTab = 1
                        pocket = false
                    }
                )
            } else {
                FolioScreen(
                    initialTab = readingTab,
                    initialBookId = returnBook,
                    prefilledMinutes = sessionMinutes,
                    onNavigateToPomodoro = { book ->
                        askNotifications()
                        BookStore.setActiveReadingBook(context, book)
                        returnBook = book.id
                        sessionMinutes = null
                        readingTab = 0
                        pocket = true
                    },
                    pageTraceLightMode = pageTraceLightMode,
                    onPageTraceLightModeChanged = { enabled ->
                        pageTraceLightMode = enabled
                        AppPrefs.setPageTraceLightMode(context, enabled)
                    }
                )
            }
        }
    }
}
