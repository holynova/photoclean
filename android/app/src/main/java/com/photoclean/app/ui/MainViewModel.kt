package com.photoclean.app.ui

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.photoclean.app.data.db.PhotoCleanDatabase
import com.photoclean.app.data.model.AnnualReportData
import com.photoclean.app.data.model.CleanupDeckItem
import com.photoclean.app.data.model.CleanupSessionResult
import com.photoclean.app.data.model.CleanupSortMode
import com.photoclean.app.data.model.CleanupStats
import com.photoclean.app.data.model.CustomBookSummary
import com.photoclean.app.data.model.DiagnosticsSummary
import com.photoclean.app.data.model.OnThisDayGroup
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.RecommendedCleanup
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.data.model.YearbookDetail
import com.photoclean.app.data.model.YearbookSummary
import com.photoclean.app.data.repository.PhotoRepository
import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.SoundEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface AppRoute {
    data object Shelf : AppRoute
    data object Diagnostics : AppRoute
    data class FlipBook(val year: Int, val initialMonth: Int? = null) : AppRoute
    data class ArcCleanup(
        val year: Int,
        val month: Int,
        val specialMode: SpecialCleanupMode? = null
    ) : AppRoute
    data class StackCompare(val item: CleanupDeckItem, val pendingTrashIds: Set<Long>) : AppRoute
    data class StampComplete(val result: CleanupSessionResult) : AppRoute
    data class AnnualReport(val year: Int) : AppRoute
    data class OnThisDay(val month: Int, val day: Int) : AppRoute
    data object CustomBooks : AppRoute
}

data class LightboxState(
    val photos: List<PhotoItem>,
    val initialIndex: Int
)

data class PendingTrashContext(
    val year: Int,
    val month: Int,
    val photosToDelete: List<PhotoItem>,
    val fromLightbox: Boolean = false
)

data class PhotoCleanUiState(
    val route: AppRoute = AppRoute.Shelf,
    val isLoading: Boolean = true,
    val hasMediaPermission: Boolean = false,
    val useDemoMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val allPhotos: List<PhotoItem> = emptyList(),
    val yearbooks: List<YearbookSummary> = emptyList(),
    val activeYearbookDetail: YearbookDetail? = null,
    val recommendedCleanup: RecommendedCleanup? = null,
    val diagnostics: DiagnosticsSummary? = null,
    val annualReport: AnnualReportData? = null,
    val cleanupDeck: List<CleanupDeckItem> = emptyList(),
    val cleanupDeckLoading: Boolean = false,
    val cleanupSortMode: CleanupSortMode = CleanupSortMode.DATE,
    val onThisDayGroups: List<OnThisDayGroup> = emptyList(),
    val customBooks: List<CustomBookSummary> = emptyList(),
    val stats: CleanupStats = CleanupStats(0L, 0, 0, 0),
    val profileSheetOpen: Boolean = false,
    val coverPickerYear: Int? = null,
    val lightbox: LightboxState? = null,
    val pendingTrashSender: IntentSender? = null,
    val toastMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = PhotoCleanDatabase.getInstance(application)
    private val repo = PhotoRepository(application, db.dao())

    private val _uiState = MutableStateFlow(PhotoCleanUiState())
    val uiState: StateFlow<PhotoCleanUiState> = _uiState.asStateFlow()

    private var pendingTrashContext: PendingTrashContext? = null
    private var lastCleanupRoute: AppRoute.ArcCleanup? = null
    private var deckRefineJob: Job? = null
    private var diagnosticsJob: Job? = null
    private val resolvedLocationIds = HashSet<Long>()

    fun onPermissionStatusChanged(granted: Boolean) {
        _uiState.update { it.copy(hasMediaPermission = granted) }
        if (granted && !_uiState.value.useDemoMode) {
            refreshLibrary(useDemo = false)
        } else if (!granted && _uiState.value.allPhotos.isEmpty()) {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun enableDemoMode() {
        _uiState.update { it.copy(useDemoMode = true, profileSheetOpen = false) }
        refreshLibrary(useDemo = true)
    }

    fun switchToDevicePhotos() {
        _uiState.update { it.copy(useDemoMode = false, profileSheetOpen = false) }
        refreshLibrary(useDemo = false)
    }

    fun refreshLibrary(useDemo: Boolean = _uiState.value.useDemoMode) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val photos = repo.loadPhotos(useDemoMode = useDemo)
            val yearbooks = repo.buildYearbooks(photos)
            val recommended = repo.findRecommendedCleanup(photos)
            val stats = repo.loadStats(photos)
            val customBooks = repo.loadCustomBooks(photos)

            val currentDetailYear = _uiState.value.activeYearbookDetail?.yearbook?.year
            val updatedDetail = currentDetailYear?.let { repo.buildYearbookDetail(it, photos) }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    allPhotos = photos,
                    yearbooks = yearbooks,
                    recommendedCleanup = recommended,
                    activeYearbookDetail = updatedDetail,
                    stats = stats,
                    customBooks = customBooks
                )
            }

            // Compute diagnostics asynchronously so shelf startup is instantaneous
            diagnosticsJob?.cancel()
            diagnosticsJob = viewModelScope.launch(Dispatchers.Default) {
                val diag = repo.buildDiagnostics(photos)
                _uiState.update { it.copy(diagnostics = diag) }
            }
        }
    }

    fun openYearbook(year: Int, initialMonth: Int? = null) {
        viewModelScope.launch {
            val detail = repo.buildYearbookDetail(year, _uiState.value.allPhotos)
            _uiState.update {
                it.copy(
                    activeYearbookDetail = detail,
                    route = AppRoute.FlipBook(year, initialMonth)
                )
            }
        }
    }

    fun openDiagnostics() {
        viewModelScope.launch {
            val diag = repo.buildDiagnostics(_uiState.value.allPhotos)
            _uiState.update {
                it.copy(
                    profileSheetOpen = false,
                    diagnostics = diag,
                    route = AppRoute.Diagnostics
                )
            }
        }
    }

    fun startSpecialCleanup(mode: SpecialCleanupMode) {
        deckRefineJob?.cancel()
        val cleanupRoute = AppRoute.ArcCleanup(year = 0, month = 0, specialMode = mode)
        lastCleanupRoute = cleanupRoute
        val immediateDeck = repo.buildSpecialDeckImmediate(_uiState.value.allPhotos, mode, limit = 20)
        _uiState.update {
            it.copy(
                route = cleanupRoute,
                cleanupDeck = immediateDeck,
                cleanupDeckLoading = false
            )
        }
        if (mode == SpecialCleanupMode.SIMILAR_BURSTS) {
            refineDeckInBackground(year = 0, month = 0, specialMode = mode, sortMode = CleanupSortMode.SIZE)
        }
    }

    fun openAnnualReport(year: Int? = null) {
        val targetYear = year
            ?: _uiState.value.yearbooks.lastOrNull()?.year
            ?: LocalDate.now().year
        viewModelScope.launch {
            val report = repo.buildAnnualReport(targetYear, _uiState.value.allPhotos)
            _uiState.update {
                it.copy(
                    profileSheetOpen = false,
                    annualReport = report,
                    route = AppRoute.AnnualReport(targetYear)
                )
            }
        }
    }

    fun archivePhotoToBook(bookId: Long, bookTitle: String, photoId: Long) {
        viewModelScope.launch {
            repo.addPhotoToCustomBook(bookId, photoId)
            val books = repo.loadCustomBooks(_uiState.value.allPhotos)
            _uiState.update { it.copy(customBooks = books, toastMessage = "已归档至「$bookTitle」") }
        }
    }

    fun quickCreateBookAndArchive(title: String, photoId: Long) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repo.createCustomBook(clean, "#F7C600", listOf(photoId))
            val books = repo.loadCustomBooks(_uiState.value.allPhotos)
            _uiState.update { it.copy(customBooks = books, toastMessage = "已新建并归档至「$clean」") }
        }
    }

    fun startCleanup(year: Int, month: Int, sortMode: CleanupSortMode = CleanupSortMode.DATE) {
        deckRefineJob?.cancel()
        val cleanupRoute = AppRoute.ArcCleanup(year, month)
        lastCleanupRoute = cleanupRoute
        // Build deck INSTANTLY (< 15ms) with zero blocking bitmap decode — fixes long/infinite loading!
        val immediateDeck = repo.buildCleanupDeckImmediate(year, month, _uiState.value.allPhotos, sortMode)
        _uiState.update {
            it.copy(
                route = cleanupRoute,
                cleanupSortMode = sortMode,
                cleanupDeck = immediateDeck,
                cleanupDeckLoading = false
            )
        }
        refineDeckInBackground(year = year, month = month, specialMode = null, sortMode = sortMode)
    }

    private fun refineDeckInBackground(
        year: Int,
        month: Int,
        specialMode: SpecialCleanupMode?,
        sortMode: CleanupSortMode
    ) {
        deckRefineJob?.cancel()
        deckRefineJob = viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                val targetPhotos = if (specialMode == null) {
                    _uiState.value.allPhotos.filter { it.year == year && it.month == month }
                } else {
                    _uiState.value.allPhotos.take(120)
                }
                val updatedMap = repo.analyzeBatchInBackground(targetPhotos, maxAnalyzeCount = 60)
                if (updatedMap.isEmpty()) return@runCatching

                val mergedAll = _uiState.value.allPhotos.map { p ->
                    val u = updatedMap[p.id]
                    if (u != null) {
                        p.copy(
                            dHash = u.dHash,
                            sharpness = u.sharpness,
                            cityName = u.cityName ?: p.cityName,
                            latitude = u.latitude ?: p.latitude,
                            longitude = u.longitude ?: p.longitude
                        )
                    } else p
                }

                val refinedDeck = if (specialMode != null) {
                    repo.buildSpecialDeckImmediate(mergedAll, specialMode, limit = 20)
                } else {
                    repo.buildCleanupDeckImmediate(year, month, mergedAll, sortMode)
                }

                _uiState.update { state ->
                    val stillOnSameRoute = state.route is AppRoute.ArcCleanup &&
                        (state.route as AppRoute.ArcCleanup).year == year &&
                        (state.route as AppRoute.ArcCleanup).month == month &&
                        (state.route as AppRoute.ArcCleanup).specialMode == specialMode
                    state.copy(
                        allPhotos = mergedAll,
                        cleanupDeck = if (stillOnSameRoute) refinedDeck else state.cleanupDeck
                    )
                }
            }
        }
    }

    /**
     * Clears failed location resolution cache when ACCESS_MEDIA_LOCATION is granted (e.g. after upgrading from v1.0.0)
     * and immediately re-resolves visible photos.
     */
    fun onLocationPermissionGranted() {
        synchronized(resolvedLocationIds) {
            resolvedLocationIds.clear()
        }
        val state = _uiState.value
        state.lightbox?.photos?.getOrNull(state.lightbox.initialIndex)?.let { resolveLocationIfNeeded(it) }
        state.cleanupDeck.take(6).forEach { resolveLocationIfNeeded(it.bestPhoto) }
    }

    /**
     * Lazily resolves EXIF GPS -> offline city name for a photo currently viewed by the user.
     */
    fun resolveLocationIfNeeded(photo: PhotoItem) {
        if (photo.isDemo || !photo.cityName.isNullOrBlank()) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                getApplication(),
                android.Manifest.permission.ACCESS_MEDIA_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        synchronized(resolvedLocationIds) {
            if (!resolvedLocationIds.add(photo.id)) return
        }
        viewModelScope.launch {
            val loc = repo.resolveCityForPhoto(photo) ?: return@launch
            val city = loc.first ?: return@launch
            _uiState.update { state ->
                val patch: (PhotoItem) -> PhotoItem = { p ->
                    if (p.id == photo.id) p.copy(cityName = city, latitude = loc.second, longitude = loc.third) else p
                }
                state.copy(
                    allPhotos = state.allPhotos.map(patch),
                    cleanupDeck = state.cleanupDeck.map { item ->
                        item.copy(bestPhoto = patch(item.bestPhoto), photos = item.photos.map(patch))
                    },
                    lightbox = state.lightbox?.let { lb -> lb.copy(photos = lb.photos.map(patch)) }
                )
            }
        }
    }

    fun changeCleanupSort(year: Int, month: Int, sortMode: CleanupSortMode) {
        startCleanup(year, month, sortMode)
    }

    fun openStackCompare(item: CleanupDeckItem, pendingTrashIds: Set<Long>) {
        _uiState.update {
            it.copy(route = AppRoute.StackCompare(item, pendingTrashIds))
        }
    }

    fun returnToCleanup() {
        val target = lastCleanupRoute
        if (target != null) {
            _uiState.update { it.copy(route = target) }
        } else {
            navigateToShelf()
        }
    }

    fun navigateToShelf() {
        _uiState.update { it.copy(route = AppRoute.Shelf) }
    }

    fun openOnThisDay(month: Int? = null, day: Int? = null) {
        val today = LocalDate.now()
        val m = month ?: today.monthValue
        val d = day ?: today.dayOfMonth
        val groups = repo.getOnThisDayGroups(m, d, _uiState.value.allPhotos)
        _uiState.update {
            it.copy(
                profileSheetOpen = false,
                onThisDayGroups = groups,
                route = AppRoute.OnThisDay(m, d)
            )
        }
    }

    fun shiftOnThisDay(currentMonth: Int, currentDay: Int, deltaDays: Long) {
        val base = LocalDate.of(2024, currentMonth.coerceIn(1, 12), currentDay.coerceIn(1, 28))
        val shifted = base.plusDays(deltaDays)
        openOnThisDay(shifted.monthValue, shifted.dayOfMonth)
    }

    fun openCustomBooks() {
        viewModelScope.launch {
            val books = repo.loadCustomBooks(_uiState.value.allPhotos)
            _uiState.update {
                it.copy(
                    profileSheetOpen = false,
                    customBooks = books,
                    route = AppRoute.CustomBooks
                )
            }
        }
    }

    fun createCustomBook(title: String, accentHex: String, photoIds: List<Long>) {
        viewModelScope.launch {
            repo.createCustomBook(title, accentHex, photoIds)
            val books = repo.loadCustomBooks(_uiState.value.allPhotos)
            _uiState.update { it.copy(customBooks = books, toastMessage = "已装订「$title」") }
        }
    }

    fun deleteCustomBook(id: Long) {
        viewModelScope.launch {
            repo.deleteCustomBook(id)
            val books = repo.loadCustomBooks(_uiState.value.allPhotos)
            _uiState.update { it.copy(customBooks = books) }
        }
    }

    fun setProfileSheetOpen(open: Boolean) {
        _uiState.update { it.copy(profileSheetOpen = open) }
    }

    fun openCoverPicker(year: Int?) {
        _uiState.update { it.copy(coverPickerYear = year) }
    }

    fun saveYearbookTitle(year: Int, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repo.updateYearbookConfig(year = year, title = trimmed)
            refreshLibrary()
        }
    }

    fun saveYearbookCover(year: Int, coverPhotoId: Long, accentHex: String? = null) {
        viewModelScope.launch {
            repo.updateYearbookConfig(year = year, coverPhotoId = coverPhotoId, accentHex = accentHex)
            _uiState.update { it.copy(coverPickerYear = null) }
            refreshLibrary()
        }
    }

    fun toggleFavorite(photo: PhotoItem) {
        viewModelScope.launch {
            val nextFav = repo.toggleFavorite(photo)
            _uiState.update { state ->
                val updatedPhotos = state.allPhotos.map {
                    if (it.id == photo.id) it.copy(isFavorite = nextFav) else it
                }
                val updatedDeck = state.cleanupDeck.map { item ->
                    item.copy(
                        bestPhoto = if (item.bestPhoto.id == photo.id) item.bestPhoto.copy(isFavorite = nextFav) else item.bestPhoto,
                        photos = item.photos.map { p -> if (p.id == photo.id) p.copy(isFavorite = nextFav) else p }
                    )
                }
                val updatedLightbox = state.lightbox?.let { lb ->
                    lb.copy(photos = lb.photos.map { p -> if (p.id == photo.id) p.copy(isFavorite = nextFav) else p })
                }
                state.copy(
                    allPhotos = updatedPhotos,
                    cleanupDeck = updatedDeck,
                    lightbox = updatedLightbox
                )
            }
        }
    }

    fun openLightbox(photos: List<PhotoItem>, index: Int) {
        if (photos.isEmpty()) return
        _uiState.update {
            it.copy(lightbox = LightboxState(photos, index.coerceIn(0, photos.lastIndex)))
        }
    }

    fun closeLightbox() {
        _uiState.update { it.copy(lightbox = null) }
    }

    /**
     * Removes a photo from the currently open Lightbox (e.g. marked as pending trash during cleanup).
     */
    fun removePhotoFromLightbox(photoId: Long) {
        _uiState.update { state ->
            val lb = state.lightbox ?: return@update state
            val remaining = lb.photos.filterNot { it.id == photoId }
            if (remaining.isEmpty()) {
                state.copy(lightbox = null)
            } else {
                state.copy(lightbox = lb.copy(photos = remaining, initialIndex = lb.initialIndex.coerceIn(0, remaining.lastIndex)))
            }
        }
    }

    /**
     * Initiates safe deletion of a single photo directly from Full-Screen Lightbox outside a cleanup deck.
     */
    fun deletePhotoFromLightboxImmediate(photo: PhotoItem) {
        val sender = repo.createSystemTrashIntentSender(listOf(photo))
        if (sender != null) {
            pendingTrashContext = PendingTrashContext(
                year = photo.year,
                month = photo.month,
                photosToDelete = listOf(photo),
                fromLightbox = true
            )
            _uiState.update { it.copy(pendingTrashSender = sender) }
        } else {
            viewModelScope.launch {
                repo.executeTrashFallbackOrDemo(listOf(photo))
                finalizeLightboxSingleDelete(photo)
            }
        }
    }

    private fun finalizeLightboxSingleDelete(photo: PhotoItem) {
        viewModelScope.launch {
            repo.recordMonthCleanup(0, 0, listOf(photo), emptyList())
            val photos = repo.loadPhotos(useDemoMode = _uiState.value.useDemoMode)
            val yearbooks = repo.buildYearbooks(photos)
            val recommended = repo.findRecommendedCleanup(photos)
            val stats = repo.loadStats(photos)
            val diagnostics = repo.buildDiagnostics(photos)
            val currentDetailYear = _uiState.value.activeYearbookDetail?.yearbook?.year
            val updatedDetail = currentDetailYear?.let { repo.buildYearbookDetail(it, photos) }

            _uiState.update { state ->
                val nextLb = state.lightbox?.let { lb ->
                    val remaining = lb.photos.filterNot { it.id == photo.id }
                    if (remaining.isEmpty()) null
                    else lb.copy(photos = remaining, initialIndex = lb.initialIndex.coerceIn(0, remaining.lastIndex))
                }
                state.copy(
                    allPhotos = photos,
                    yearbooks = yearbooks,
                    recommendedCleanup = recommended,
                    activeYearbookDetail = updatedDetail,
                    stats = stats,
                    diagnostics = diagnostics,
                    lightbox = nextLb,
                    toastMessage = "已移入回收站 · 释放 ${CalendarUtils.formatBytes(photo.sizeBytes)}"
                )
            }
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        SoundEngine.soundEnabled = next
        _uiState.update { it.copy(soundEnabled = next) }
    }

    /**
     * Initiates safe deletion into Android System Trash (API 30+) or Demo/Legacy safe delete.
     */
    fun commitCleanup(year: Int, month: Int, photosToDelete: List<PhotoItem>) {
        if (photosToDelete.isEmpty()) {
            // Complete month with 0 deleted (marks month reviewed & stamped)
            finalizeCleanupAfterTrash(year, month, emptyList())
            return
        }

        val sender = repo.createSystemTrashIntentSender(photosToDelete)
        if (sender != null) {
            pendingTrashContext = PendingTrashContext(year, month, photosToDelete)
            _uiState.update { it.copy(pendingTrashSender = sender) }
        } else {
            // Demo mode or Android 8–10 fallback
            viewModelScope.launch {
                repo.executeTrashFallbackOrDemo(photosToDelete)
                finalizeCleanupAfterTrash(year, month, photosToDelete)
            }
        }
    }

    fun onSystemTrashResult(approved: Boolean) {
        val ctx = pendingTrashContext
        pendingTrashContext = null
        _uiState.update { it.copy(pendingTrashSender = null) }

        if (approved && ctx != null) {
            if (ctx.fromLightbox && ctx.photosToDelete.size == 1) {
                finalizeLightboxSingleDelete(ctx.photosToDelete.first())
            } else {
                finalizeCleanupAfterTrash(ctx.year, ctx.month, ctx.photosToDelete)
            }
        } else if (!approved) {
            _uiState.update { it.copy(toastMessage = "已取消删除，照片均保留") }
        }
    }

    private fun finalizeCleanupAfterTrash(year: Int, month: Int, deletedPhotos: List<PhotoItem>) {
        viewModelScope.launch {
            val isSpecial = year == 0 || month == 0
            val result = if (!isSpecial) {
                val monthPhotos = _uiState.value.allPhotos.filter { it.year == year && it.month == month }
                repo.recordMonthCleanup(year, month, deletedPhotos, monthPhotos)
            } else {
                // Record special session stats under (0, 0) without stamping a calendar month
                repo.recordMonthCleanup(0, 0, deletedPhotos, emptyList())
            }

            // Reload fresh library
            val photos = repo.loadPhotos(useDemoMode = _uiState.value.useDemoMode)
            val yearbooks = repo.buildYearbooks(photos)
            val recommended = repo.findRecommendedCleanup(photos)
            val stats = repo.loadStats(photos)
            val diagnostics = repo.buildDiagnostics(photos)
            val detail = if (!isSpecial) repo.buildYearbookDetail(year, photos) else _uiState.value.activeYearbookDetail

            _uiState.update {
                it.copy(
                    allPhotos = photos,
                    yearbooks = yearbooks,
                    recommendedCleanup = recommended,
                    diagnostics = diagnostics,
                    activeYearbookDetail = detail,
                    stats = stats,
                    route = if (isSpecial) AppRoute.Diagnostics else AppRoute.StampComplete(result),
                    toastMessage = if (isSpecial) {
                        "已安全清理 ${deletedPhotos.size} 项 · 释放 ${com.photoclean.app.util.CalendarUtils.formatBytes(result.freedBytes)}"
                    } else null
                )
            }
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repo.resetDemoLibrary()
            refreshLibrary(useDemo = true)
            _uiState.update { it.copy(profileSheetOpen = false, toastMessage = "演示相册已还原") }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
