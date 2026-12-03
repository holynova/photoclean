package com.photoclean.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.photoclean.app.ui.theme.DarkroomTokens
import kotlinx.coroutines.launch
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.ui.AppRoute
import com.photoclean.app.ui.MainViewModel
import com.photoclean.app.ui.components.CoverPickerSheet
import com.photoclean.app.ui.components.LightboxOverlay
import com.photoclean.app.ui.components.ProfileSheet
import com.photoclean.app.ui.screens.AnnualReportScreen
import com.photoclean.app.ui.screens.ArcCleanupScreen
import com.photoclean.app.ui.screens.CustomBooksScreen
import com.photoclean.app.ui.screens.DiagnosticsScreen
import com.photoclean.app.ui.screens.FlipBookScreen
import com.photoclean.app.ui.screens.OnThisDayScreen
import com.photoclean.app.ui.screens.StackCompareScreen
import com.photoclean.app.ui.screens.StampCompleteScreen
import com.photoclean.app.ui.screens.YearbookShelfScreen
import com.photoclean.app.ui.theme.PhotoCleanTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            PhotoCleanTheme {
                PhotoCleanRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun PhotoCleanRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Shared pending trash IDs for the active cleanup session (synced with StackCompare)
    var sessionPendingTrashIds by remember { mutableStateOf(emptySet<Long>()) }

    val requiredPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun hasLocationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    var locationGranted by remember { mutableStateOf(hasLocationPermission()) }

    fun hasAnyPhotoPermission(): Boolean {
        return requiredPermissions.any { perm ->
            perm != Manifest.permission.ACCESS_MEDIA_LOCATION &&
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        locationGranted = granted || hasLocationPermission()
        if (locationGranted) {
            viewModel.onLocationPermissionGranted()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        locationGranted = hasLocationPermission()
        viewModel.onPermissionStatusChanged(hasAnyPhotoPermission())
        if (locationGranted) {
            viewModel.onLocationPermissionGranted()
        }
    }

    // Android 11+ Native System Trash Confirmation Dialog Launcher
    val trashIntentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val approved = result.resultCode == Activity.RESULT_OK
        if (approved) {
            sessionPendingTrashIds = emptySet()
        }
        viewModel.onSystemTrashResult(approved)
    }

    LaunchedEffect(Unit) {
        val granted = hasAnyPhotoPermission()
        locationGranted = hasLocationPermission()
        viewModel.onPermissionStatusChanged(granted)
        // Crucial for upgrades from v1.0.0: if media permission is already held, request ACCESS_MEDIA_LOCATION
        // so Android 10-15 doesn't redact EXIF GPS coordinates!
        if (granted && !locationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        }
    }

    LaunchedEffect(state.pendingTrashSender) {
        val sender = state.pendingTrashSender
        if (sender != null) {
            trashIntentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg != null) {
            showMessage(msg)
            viewModel.clearToast()
        }
    }

    // Handle system back button cleanly across all routes & overlays
    BackHandler(enabled = state.lightbox != null || state.route != AppRoute.Shelf) {
        when {
            state.lightbox != null -> viewModel.closeLightbox()
            state.route is AppRoute.StackCompare -> viewModel.returnToCleanup()
            state.route is AppRoute.ArcCleanup -> {
                val r = state.route as AppRoute.ArcCleanup
                sessionPendingTrashIds = emptySet()
                if (r.specialMode != null) {
                    viewModel.openDiagnostics()
                } else {
                    viewModel.openYearbook(r.year, r.month)
                }
            }
            state.route is AppRoute.StampComplete -> {
                val r = state.route as AppRoute.StampComplete
                viewModel.openYearbook(r.result.year, r.result.month)
            }
            else -> viewModel.navigateToShelf()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state.route,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "route_transition"
        ) { route ->
            when (route) {
                is AppRoute.Shelf -> {
                    YearbookShelfScreen(
                        yearbooks = state.yearbooks,
                        recommendedCleanup = state.recommendedCleanup,
                        diagnostics = state.diagnostics,
                        isLoading = state.isLoading,
                        hasPermission = state.hasMediaPermission,
                        useDemoMode = state.useDemoMode,
                        onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                        onEnableDemoMode = { viewModel.enableDemoMode() },
                        onOpenYearbook = { year -> viewModel.openYearbook(year) },
                        onStartCleanup = { year, month ->
                            sessionPendingTrashIds = emptySet()
                            viewModel.startCleanup(year, month)
                        },
                        onOpenDiagnostics = { viewModel.openDiagnostics() },
                        onStartRandomBlindBox = {
                            sessionPendingTrashIds = emptySet()
                            viewModel.startSpecialCleanup(SpecialCleanupMode.RANDOM_20)
                        },
                        onOpenProfile = { viewModel.setProfileSheetOpen(true) }
                    )
                }

                is AppRoute.Diagnostics -> {
                    val diag = state.diagnostics
                    if (diag != null) {
                        DiagnosticsScreen(
                            diagnostics = diag,
                            onStartSpecialCleanup = { mode ->
                                sessionPendingTrashIds = emptySet()
                                viewModel.startSpecialCleanup(mode)
                            },
                            onBack = { viewModel.navigateToShelf() }
                        )
                    }
                }

                is AppRoute.AnnualReport -> {
                    val report = state.annualReport
                    if (report != null) {
                        AnnualReportScreen(
                            report = report,
                            availableYears = state.yearbooks.map { it.year }.sortedDescending(),
                            onChangeYear = { y -> viewModel.openAnnualReport(y) },
                            onOpenLightbox = { photos, idx -> viewModel.openLightbox(photos, idx) },
                            onClose = { viewModel.navigateToShelf() },
                            onShowMessage = { msg -> showMessage(msg) }
                        )
                    }
                }

                is AppRoute.FlipBook -> {
                    val detail = state.activeYearbookDetail
                    if (detail != null) {
                        FlipBookScreen(
                            detail = detail,
                            initialMonth = route.initialMonth,
                            onBack = { viewModel.navigateToShelf() },
                            onOpenCoverPicker = { viewModel.openCoverPicker(detail.yearbook.year) },
                            onRenameYearbook = { newTitle -> viewModel.saveYearbookTitle(detail.yearbook.year, newTitle) },
                            onStartCleanup = { year, month ->
                                sessionPendingTrashIds = emptySet()
                                viewModel.startCleanup(year, month)
                            },
                            onOpenAnnualReport = { year -> viewModel.openAnnualReport(year) },
                            onOpenDayLightbox = { photos, idx -> viewModel.openLightbox(photos, idx) },
                            onShowMessage = { msg -> showMessage(msg) }
                        )
                    }
                }

                is AppRoute.ArcCleanup -> {
                    ArcCleanupScreen(
                        year = route.year,
                        month = route.month,
                        specialMode = route.specialMode,
                        deck = state.cleanupDeck,
                        customBooks = state.customBooks,
                        isLoading = state.cleanupDeckLoading,
                        sortMode = state.cleanupSortMode,
                        pendingTrashIds = sessionPendingTrashIds,
                        onUpdatePendingTrash = { sessionPendingTrashIds = it },
                        onChangeSort = { mode ->
                            if (route.specialMode == null) {
                                sessionPendingTrashIds = emptySet()
                                viewModel.changeCleanupSort(route.year, route.month, mode)
                            }
                        },
                        onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                        onActivePhotoChanged = { photo -> viewModel.resolveLocationIfNeeded(photo) },
                        onArchiveToBook = { bookId, title, photoId ->
                            viewModel.archivePhotoToBook(bookId, title, photoId)
                        },
                        onQuickCreateBookAndArchive = { title, photoId ->
                            viewModel.quickCreateBookAndArchive(title, photoId)
                        },
                        onOpenFullscreen = { photos, idx -> viewModel.openLightbox(photos, idx) },
                        onOpenStackCompare = { item ->
                            viewModel.openStackCompare(item, sessionPendingTrashIds)
                        },
                        onCommitTrash = { photos ->
                            if (state.useDemoMode) {
                                sessionPendingTrashIds = emptySet()
                            }
                            viewModel.commitCleanup(route.year, route.month, photos)
                        },
                        onBack = {
                            sessionPendingTrashIds = emptySet()
                            if (route.specialMode != null) {
                                viewModel.openDiagnostics()
                            } else {
                                viewModel.openYearbook(route.year, route.month)
                            }
                        }
                    )
                }

                is AppRoute.StackCompare -> {
                    StackCompareScreen(
                        item = route.item,
                        initialPendingTrashIds = sessionPendingTrashIds,
                        onPhotoFocused = { photo -> viewModel.resolveLocationIfNeeded(photo) },
                        onOpenFullscreen = { photos, idx -> viewModel.openLightbox(photos, idx) },
                        onApplyDecision = { keepIds, trashIds ->
                            val next = sessionPendingTrashIds.toMutableSet().apply {
                                removeAll(keepIds.toSet())
                                addAll(trashIds)
                            }
                            sessionPendingTrashIds = next
                            viewModel.returnToCleanup()
                        },
                        onBack = { viewModel.returnToCleanup() }
                    )
                }

                is AppRoute.StampComplete -> {
                    StampCompleteScreen(
                        result = route.result,
                        onContinueCleanup = {
                            sessionPendingTrashIds = emptySet()
                            viewModel.startCleanup(route.result.year, route.result.month)
                        },
                        onClose = { viewModel.openYearbook(route.result.year, route.result.month) },
                        onShowMessage = { msg -> showMessage(msg) }
                    )
                }

                is AppRoute.OnThisDay -> {
                    OnThisDayScreen(
                        month = route.month,
                        day = route.day,
                        groups = state.onThisDayGroups,
                        onShiftDay = { delta -> viewModel.shiftOnThisDay(route.month, route.day, delta) },
                        onOpenLightbox = { photos, idx -> viewModel.openLightbox(photos, idx) },
                        onBack = { viewModel.navigateToShelf() }
                    )
                }

                is AppRoute.CustomBooks -> {
                    CustomBooksScreen(
                        books = state.customBooks,
                        allPhotos = state.allPhotos,
                        onCreateBook = { title, hex, ids -> viewModel.createCustomBook(title, hex, ids) },
                        onDeleteBook = { id -> viewModel.deleteCustomBook(id) },
                        onOpenLightbox = { photos, idx -> viewModel.openLightbox(photos, idx) },
                        onBack = { viewModel.navigateToShelf() }
                    )
                }
            }
        }

        // Profile / Stats / Library Sheet
        if (state.profileSheetOpen) {
            ProfileSheet(
                stats = state.stats,
                useDemoMode = state.useDemoMode,
                hasMediaPermission = state.hasMediaPermission,
                hasLocationPermission = locationGranted,
                soundEnabled = state.soundEnabled,
                onDismiss = { viewModel.setProfileSheetOpen(false) },
                onOpenDiagnostics = { viewModel.openDiagnostics() },
                onOpenAnnualReport = { viewModel.openAnnualReport() },
                onOpenOnThisDay = { viewModel.openOnThisDay() },
                onOpenCustomBooks = { viewModel.openCustomBooks() },
                onSwitchToDemo = { viewModel.enableDemoMode() },
                onSwitchToDevice = {
                    if (hasAnyPhotoPermission()) {
                        viewModel.switchToDevicePhotos()
                        if (!hasLocationPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
                        }
                    } else {
                        viewModel.setProfileSheetOpen(false)
                        permissionLauncher.launch(requiredPermissions)
                    }
                },
                onRequestLocationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
                    }
                },
                onToggleSound = { viewModel.toggleSound() },
                onResetDemo = { viewModel.resetDemoData() }
            )
        }

        // Cover Picker Sheet
        val coverYear = state.coverPickerYear
        if (coverYear != null) {
            val detail = state.activeYearbookDetail
            val yearPhotos = state.allPhotos.filter { it.year == coverYear }
            CoverPickerSheet(
                year = coverYear,
                currentCover = detail?.yearbook?.coverPhoto,
                currentAccentHex = detail?.yearbook?.customAccentHex,
                yearPhotos = yearPhotos,
                onSave = { photoId, hex -> viewModel.saveYearbookCover(coverYear, photoId, hex) },
                onDismiss = { viewModel.openCoverPicker(null) }
            )
        }

        // Fullscreen Zoomable Lightbox Overlay
        val lightbox = state.lightbox
        if (lightbox != null) {
            LightboxOverlay(
                photos = lightbox.photos,
                initialIndex = lightbox.initialIndex,
                onPhotoVisible = { photo -> viewModel.resolveLocationIfNeeded(photo) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onDeletePhoto = { photo ->
                    if (state.route is AppRoute.ArcCleanup || state.route is AppRoute.StackCompare) {
                        sessionPendingTrashIds = sessionPendingTrashIds + photo.id
                        viewModel.removePhotoFromLightbox(photo.id)
                        showMessage("已加入待删列表（退出全屏后可统一删除）")
                    } else {
                        viewModel.deletePhotoFromLightboxImmediate(photo)
                    }
                },
                onClose = { viewModel.closeLightbox() }
            )
        }

        // Native Material 3 Darkroom SnackbarHost
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = DarkroomTokens.SurfaceLevel2,
                contentColor = Color.White,
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}
