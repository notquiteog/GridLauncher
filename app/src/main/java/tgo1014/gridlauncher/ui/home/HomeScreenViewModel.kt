package tgo1014.gridlauncher.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tgo1014.gridlauncher.data.withoutAccents
import tgo1014.gridlauncher.domain.AppsManager
import tgo1014.gridlauncher.domain.SettingsRepository
import tgo1014.gridlauncher.domain.models.App
import tgo1014.gridlauncher.domain.usecases.AddToGridUseCase
import tgo1014.gridlauncher.domain.usecases.GetAppListUseCase
import tgo1014.gridlauncher.domain.usecases.MoveGridItemUseCase
import tgo1014.gridlauncher.domain.usecases.RemoveFromGridUseCase
import tgo1014.gridlauncher.domain.usecases.wallpaper.OnSystemThemeChangedUseCase
import tgo1014.gridlauncher.domain.usecases.wallpaper.RemoveWallpaperUseCase
import tgo1014.gridlauncher.domain.usecases.wallpaper.StoreWallpaperPickedUseCase
import tgo1014.gridlauncher.domain.usecases.wallpaper.UpdateWallpaperBasedOnThemeUseCase
import tgo1014.gridlauncher.ui.models.GridItem
import tgo1014.gridlauncher.ui.models.SettingsEvent
import tgo1014.gridlauncher.ui.models.TileEvent
import javax.inject.Inject
import tgo1014.gridlauncher.ui.MainActivity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@HiltViewModel
class HomeScreenViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val profiles: tgo1014.gridlauncher.data.LayoutProfiles,
    private val getAppListUseCase: GetAppListUseCase,
    private val addToGridUseCase: AddToGridUseCase,
    private val moveGridItemUseCase: MoveGridItemUseCase,
    private val removeFromGridUseCase: RemoveFromGridUseCase,
    private val appsManager: AppsManager,
    private val settingsRepository: SettingsRepository,
    private val storeWallpaperPickedUseCase: StoreWallpaperPickedUseCase,
    private val onRemoveWallpaperUseCase: RemoveWallpaperUseCase,
    private val onSystemThemeChangedUseCase: OnSystemThemeChangedUseCase,
    private val updateWallpaperBasedOnThemeUseCase: UpdateWallpaperBasedOnThemeUseCase,
    private val usage: tgo1014.gridlauncher.data.UsageTracker,
) : ViewModel() {

    private var fullAppList: List<App> = emptyList()
    private var searchJob: kotlinx.coroutines.Job? = null

    /** Package names by how often you open them, for the drawer's Frequent and Recent sorts. */
    val frequentApps = usage.frequent
    val recentApps = usage.recent

    fun pinToHotseat(packageName: String) = viewModelScope.launch {
        val settings = settingsRepository.tileSettingsFlow.first()
        if (settings.hotseat.contains(packageName)) return@launch
        settingsRepository.updateSettings(settings.copy(hotseat = (settings.hotseat + packageName).take(4)))
    }

    private val _stateFlow = MutableStateFlow(HomeState())
    val stateFlow = combine(_stateFlow, settingsRepository.tileSettingsFlow, profiles.active, profiles.layouts) { state, settings, profile, layouts ->
        state.copy(tileSettings = settings, profile = profile, layouts = tgo1014.gridlauncher.data.orderLayouts(layouts, settings.layoutOrder))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    init {
        init()
        viewModelScope.launch {
            while (true) {
                val settings = settingsRepository.tileSettingsFlow.first()
                if (settings.workSchedule) {
                    val due = tgo1014.gridlauncher.data.scheduledProfile(java.time.LocalDateTime.now(), settings.workStartHour, settings.workEndHour,
                        settings.workLayout, settings.personalLayout)
                    // The schedule names layouts, and a name it names can since have been renamed or
                    // deleted, so what it lands on is resolved against the layouts that are really there.
                    val target = tgo1014.gridlauncher.data.resolveScheduledLayout(due, profiles.layouts.first())
                    if (target != profiles.active.first()) profiles.select(target)
                }
                delay(60_000)
            }
        }
    }

    fun selectProfile(name: String) = viewModelScope.launch {
        val settings = settingsRepository.tileSettingsFlow.first()
        if (settings.workSchedule) settingsRepository.updateSettings(settings.copy(workSchedule = false))
        profiles.select(name)
        resetState()
    }
    fun copyProfile(name: String) = viewModelScope.launch { runCatching { profiles.duplicateInto(name) }.onFailure(::toast) }

    fun createLayout(name: String, copyCurrent: Boolean) = viewModelScope.launch {
        if (runCatching { profiles.create(name, copyCurrent) }.onFailure(::toast).isFailure) return@launch
        _stateFlow.update { it.copy(goToHome = true) }
        resetState()
    }
    fun renameLayout(current: String, name: String) = viewModelScope.launch {
        if (runCatching { profiles.rename(current, name) }.onFailure(::toast).isFailure) return@launch
        // The schedule and the bar's order both name layouts, so a rename has to reach them too.
        val settings = settingsRepository.tileSettingsFlow.first()
        val renamed = tgo1014.gridlauncher.data.renameLayoutRefs(settings, current, name)
        if (renamed != settings) {
            settingsRepository.updateSettings(renamed)
            if (settings.workSchedule) say("The weekday schedule now uses $name")
        }
        resetState()
    }
    fun onHandoffFocusHandled() { _stateFlow.update { it.copy(handoffFocus = null) } }

    fun deleteLayout(name: String) = viewModelScope.launch {
        val layouts = profiles.layouts.first()
        // A layout is never pulled out from under the one being shown, so the launcher moves off it
        // first. The confirmation says which layout that will be before the tap, not after.
        val fallback = tgo1014.gridlauncher.data.resolveScheduledLayout(tgo1014.gridlauncher.data.defaultProfileName, layouts.filterNot { it == name })
        val deleted = runCatching {
            if (profiles.active.first() == name) profiles.select(fallback)
            profiles.delete(name)
        }.onFailure(::toast).isSuccess
        if (!deleted) return@launch
        val settings = settingsRepository.tileSettingsFlow.first()
        val dropped = tgo1014.gridlauncher.data.dropLayoutRefs(settings, name, fallback)
        if (dropped != settings) {
            settingsRepository.updateSettings(dropped)
            if (settings.workSchedule) say("The weekday schedule now uses $fallback")
        }
        resetState()
    }
    /** Replaces a folder's contents from its edit sheet. */
    fun onFolderChanged(folder: GridItem) = viewModelScope.launch {
        val grid = appsManager.homeGridFlow.first()
        val columns = settingsRepository.tileSettingsFlow.first().gridColumns
        appsManager.setGrid(tgo1014.gridlauncher.domain.GridPlacement.update(grid, folder, columns))
    }
    private fun toast(cause: Throwable) = say(cause.message ?: "Cannot change layouts")
    private fun say(message: String) = android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()

    /** Saves the order the layout bar was dragged into. Names, not indexes, so it survives a rename. */
    fun reorderLayouts(order: List<String>) = viewModelScope.launch {
        val settings = settingsRepository.tileSettingsFlow.first()
        if (settings.layoutOrder == order) return@launch
        settingsRepository.updateSettings(settings.copy(layoutOrder = order))
    }

    /** A handed-off layout name is only honoured when this device still has it. */
    fun adoptHandoffLayout(name: String, focus: Int? = null) = viewModelScope.launch {
        if (!profiles.exists(name)) { toast(IllegalArgumentException("That layout is not on this device")); return@launch }
        profiles.select(name)
        _stateFlow.update { it.copy(handoffFocus = focus) }
        resetState()
    }

    fun setEditingLayout(editing: Boolean) { _stateFlow.update { it.copy(isEditingLayout = editing, itemBeingEdited = null) } }

    fun onGoToHome() {
        resetState()
        _stateFlow.update { it.copy(goToHome = true) }
    }

    fun onOpenApp(app: App) {
        viewModelScope.launch { usage.record(app.packageName) }
        viewModelScope.launch {
            delay(200)
            _stateFlow.update { it.copy(goToHome = true) }
            resetState()
        }
        viewModelScope.launch { (context as? MainActivity)?.onAppLaunched(); appsManager.openApp(app) }
    }

    fun onGridItemClicked(gridItem: GridItem) = viewModelScope.launch {
        if (_stateFlow.value.isEditingLayout) _stateFlow.update { it.copy(itemBeingEdited = gridItem) }
        else if (!tgo1014.gridlauncher.live.openDestination(context, gridItem)) onOpenApp(gridItem.app)
    }

    fun toggleHotseat(packageName: String) = viewModelScope.launch {
        val settings = settingsRepository.tileSettingsFlow.first()
        val next = if (packageName in settings.hotseat) settings.hotseat - packageName
        else (settings.hotseat + packageName).take(4)
        settingsRepository.updateSettings(settings.copy(hotseat = next))
    }

    fun onTileDropped(item: GridItem, dx: Int, dy: Int) = viewModelScope.launch {
        val grid = appsManager.homeGridFlow.first()
        val current = grid.firstOrNull { it.id == item.id } ?: return@launch
        val columns = settingsRepository.tileSettingsFlow.first().gridColumns
        val updated = tgo1014.gridlauncher.domain.TileDrop.apply(grid, current.id, dx, dy, columns)
        appsManager.setGrid(updated)
        // Offer a name immediately after creating the folder, using the normal folder editor.
        updated.firstOrNull { tile -> tile.app.packageName == tgo1014.gridlauncher.live.BuiltInTiles.FOLDER &&
            grid.firstOrNull { it.id == tile.id }?.app?.packageName != tgo1014.gridlauncher.live.BuiltInTiles.FOLDER
        }?.let { folder -> _stateFlow.update { it.copy(itemBeingEdited = folder) } }
    }

    fun onGridItemLongClicked(gridItem: GridItem) {
        _stateFlow.update { it.copy(itemBeingEdited = gridItem) }
    }


    fun onSwitchedToHome() {
        _stateFlow.update { it.copy(goToHome = false) }
    }

    fun onAddToGrid(app: App) = viewModelScope.launch {
        addToGridUseCase(app, settingsRepository.tileSettingsFlow.first().gridColumns)
        _stateFlow.update { it.copy(goToHome = true) }
    }

    fun addSpecialTile(item: GridItem) = viewModelScope.launch {
        val grid = appsManager.homeGridFlow.first()
        val newItem = item.copy(id = (grid.maxOfOrNull { it.id } ?: -1) + 1)
        appsManager.setGrid(grid + tgo1014.gridlauncher.domain.GridPlacement.place(newItem, grid, settingsRepository.tileSettingsFlow.first().gridColumns))
    }


    fun uninstallApp(app: App) {
        appsManager.uninstallApp(app)
    }

    fun onFilterTextChanged(filter: String) {
        if (filter.isBlank()) {
            onFilterCleared()
            return
        }
        val appList = fullAppList.filter {
            it.name.withoutAccents.contains(filter.withoutAccents.trim(), true)
        }
        _stateFlow.update { it.copy(filterString = filter, appList = appList) }
        search(filter)
    }

    fun onFilterCleared() {
        searchJob?.cancel()
        searchJob = null
        _stateFlow.update { it.copy(filterString = "", appList = fullAppList, searchResults = emptyList()) }
    }

    /** People, notifications and calendar for the same query the app names were filtered with. */
    private fun search(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val hits = tgo1014.gridlauncher.live.StartSearchIndex.search(query)
            if (_stateFlow.value.filterString != query) return@launch
            _stateFlow.update { it.copy(searchResults = hits) }
        }
    }

    fun onSearchRowClicked(row: tgo1014.gridlauncher.live.SearchRow) {
        tgo1014.gridlauncher.live.StartSearchIndex.open(context, row)
    }

    fun onSettingsEvent(event: SettingsEvent) = viewModelScope.launch {
        when (event) {
            SettingsEvent.OnSettingsIconClicked -> _stateFlow.update {
                it.copy(
                    isSettingsSheetShowing = true
                )
            }

            SettingsEvent.OnSettingsSheetDismissed -> _stateFlow.update {
                it.copy(
                    isSettingsSheetShowing = false
                )
            }

            is SettingsEvent.OnSettingsUpdated -> runCatching { settingsRepository.updateSettings(event.tileSettings) }
                .onSuccess { tgo1014.gridlauncher.live.StartSearchIndex.refresh(context) }
                .onFailure { android.widget.Toast.makeText(context, it.message ?: "Cannot update layout", android.widget.Toast.LENGTH_LONG).show() }
            is SettingsEvent.OnWallpaperPicked -> storeWallpaperPickedUseCase(event.uri, settingsRepository.tileSettingsFlow.first().darkTheme)
                ?.let { settingsRepository.updateSettings(settingsRepository.tileSettingsFlow.first().copy(wallpaperPath = it)) }
            SettingsEvent.OnWallpaperRemoved -> onRemoveWallpaperUseCase()
        }
    }

    fun onTileEvent(event: TileEvent) = viewModelScope.launch {
        // The badges on a tile name their own tile, so they work with no sheet open.
        if (event is TileEvent.OnQuickUnpin) {
            removeFromGridUseCase(event.item, settingsRepository.tileSettingsFlow.first().gridColumns).onSuccess {
                if (event.item.widgetId >= 0 && !profiles.widgetInUse(event.item.widgetId)) android.appwidget.AppWidgetHost(context, 1701).deleteAppWidgetId(event.item.widgetId)
            }.onFailure(::toast)
            return@launch
        }
        if (event is TileEvent.OnQuickResize) {
            val grid = appsManager.homeGridFlow.first()
            val current = grid.firstOrNull { it.id == event.item.id } ?: return@launch
            val columns = settingsRepository.tileSettingsFlow.first().gridColumns
            val (width, height) = tgo1014.gridlauncher.domain.TileSizes.next(current.width, current.height, columns)
            runCatching { appsManager.setGrid(tgo1014.gridlauncher.domain.GridPlacement.settle(tgo1014.gridlauncher.domain.GridPlacement.update(grid, current.copy(width = width, height = height), columns))) }.onFailure(::toast)
            return@launch
        }
        val item = _stateFlow.value.itemBeingEdited ?: return@launch
        when (event) {
            is TileEvent.OnQuickUnpin, is TileEvent.OnQuickResize -> Unit
            is TileEvent.OnCellSize -> {
                val grid = appsManager.homeGridFlow.first()
                appsManager.setGrid(tgo1014.gridlauncher.domain.GridPlacement.update(grid, item.copy(width = event.width, height = event.height), settingsRepository.tileSettingsFlow.first().gridColumns))
            }
            is TileEvent.OnTileColorChanged -> {
                val grid = appsManager.homeGridFlow.first()
                appsManager.setGrid(grid.map { if (it.id == item.id) it.copy(tileColor = event.color) else it })
            }
            TileEvent.OnTogglePositionPin -> {
                val grid = appsManager.homeGridFlow.first()
                appsManager.setGrid(grid.map { if (it.id == item.id) it.copy(positionPinned = !it.positionPinned) else it })
            }
            is TileEvent.OnTileMoved -> moveGridItemUseCase(item.id, event.direction, settingsRepository.tileSettingsFlow.first().gridColumns)
            TileEvent.OnTileSettingsSheetDismissed -> _stateFlow.update { it.copy(itemBeingEdited = null) }
            TileEvent.OnRemoveClicked -> removeFromGridUseCase(item, settingsRepository.tileSettingsFlow.first().gridColumns).onSuccess {
                if (item.widgetId >= 0 && !profiles.widgetInUse(item.widgetId)) android.appwidget.AppWidgetHost(context, 1701).deleteAppWidgetId(item.widgetId)
                _stateFlow.update { it.copy(itemBeingEdited = null) }
            }
        }
    }

    private fun init() = viewModelScope.launch {
        observeSystemTheme()
        getAppListUseCase()
            .onEach { appList ->
                fullAppList = appList
                _stateFlow.update { state -> state.copy(appList = if (state.filterString.isBlank()) appList else
                    appList.filter { it.name.withoutAccents.contains(state.filterString.withoutAccents.trim(), true) }) }
            }
            .launchIn(this)
        appsManager.homeGridFlow
            .onEach { grid -> _stateFlow.update { state -> state.copy(grid = grid, itemBeingEdited = grid.firstOrNull { it.id == state.itemBeingEdited?.id }) } }
            .launchIn(this)
    }

    private fun observeSystemTheme() {
        onSystemThemeChangedUseCase()
            .onEach { updateWallpaperBasedOnThemeUseCase() }
            .launchIn(viewModelScope)
        // Toggling Dark background must swap the wallpaper too, not just the colours.
        settingsRepository.tileSettingsFlow
            .map { it.darkTheme to it.wallpaperPath }
            .distinctUntilChanged()
            .onEach { updateWallpaperBasedOnThemeUseCase() }
            .launchIn(viewModelScope)
    }

    private fun resetState() {
        _stateFlow.update { it.copy(itemBeingEdited = null, isEditingLayout = false) }
        onFilterCleared()
    }

}
