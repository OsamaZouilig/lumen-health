package com.pulsevault.app.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pulsevault.app.core.crash.CrashLogStore
import com.pulsevault.app.core.crash.CrashReport
import com.pulsevault.app.core.crash.CrashReportRepository
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.data.HealthRepository
import com.pulsevault.app.data.HealthSdkStatus
import com.pulsevault.app.data.ai.AiConfigStore
import com.pulsevault.app.data.ai.EncryptedAiConfigStore
import com.pulsevault.app.data.ai.InMemoryAiConfigStore
import com.pulsevault.app.data.healthconnect.HealthConnectManager
import com.pulsevault.app.data.local.PulseVaultDatabase
import com.pulsevault.app.data.local.RoomBiometricStore
import com.pulsevault.app.data.settings.AppLanguage
import com.pulsevault.app.data.settings.AppSettings
import com.pulsevault.app.data.settings.AppSettingsStore
import com.pulsevault.app.data.settings.AppThemeMode
import com.pulsevault.app.data.settings.InMemoryAppSettingsStore
import com.pulsevault.app.data.settings.SharedPrefsAppSettingsStore
import com.pulsevault.app.domain.ai.AiBackendMode
import com.pulsevault.app.domain.ai.AiConfig
import com.pulsevault.app.domain.ai.AnonymizedBiometricPayload
import com.pulsevault.app.domain.ai.ByokOpenAiProvider
import com.pulsevault.app.domain.ai.HealthInsightProvider
import com.pulsevault.app.domain.ai.HttpTransport
import com.pulsevault.app.domain.ai.HttpUrlConnectionTransport
import com.pulsevault.app.domain.ai.InsightChatMessage
import com.pulsevault.app.domain.ai.PayloadAnonymizer
import com.pulsevault.app.domain.ai.RuleBasedInsightProvider
import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.domain.nutrition.NutritionCalculator
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.domain.nutrition.NutritionTargets
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyWaterSummary
import com.pulsevault.app.model.PermissionStatus
import com.pulsevault.app.model.RecentFoodTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

@Immutable
data class DayHistoryState(
    val today: LocalDate,
    val selectedDate: LocalDate = today,
    val availableDates: List<LocalDate> = listOf(today),
    val datesWithData: Set<LocalDate> = emptySet(),
    val snapshotsByDate: Map<LocalDate, DailyTelemetryRecord> = emptyMap(),
    val waterByDate: Map<LocalDate, DailyWaterSummary> = emptyMap(),
    val foodByDate: Map<LocalDate, DailyFoodSummary> = emptyMap(),
    val recentFoods: List<RecentFoodTemplate> = emptyList(),
    val journalByDate: Map<LocalDate, DailyJournal> = emptyMap()
) {
    val isViewingToday: Boolean get() = selectedDate == today
    val selectedSnapshot: DailyTelemetryRecord? get() = snapshotsByDate[selectedDate]
}

class DashboardViewModel(
    private val repository: HealthRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val aiConfigStore: AiConfigStore = InMemoryAiConfigStore(),
    private val crashReportRepo: CrashReportRepository? = null,
    private val httpTransport: HttpTransport = HttpUrlConnectionTransport(),
    private val appSettingsStore: AppSettingsStore = InMemoryAppSettingsStore(),
    private val onWidgetsNeedRefresh: (() -> Unit)? = null,
    private val onFullLocalWipe: (() -> Unit)? = null,
    private val allowLoopbackCleartext: Boolean = true,
    private val includeSpo2AndBp: Boolean = true
) : ViewModel() {

    val requiredPermissions: Set<String> = repository.requiredPermissions()
    private val metricPermissionMap = repository.metricPermissionMap()

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.CheckingSdk)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val initialToday = LocalDate.now(clock)
    private val _appSettings = MutableStateFlow(appSettingsStore.load())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    val nutritionTargets: StateFlow<NutritionTargets> = _appSettings
        .map { NutritionCalculator.calculateTargets(it.nutritionProfile) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = NutritionCalculator.calculateTargets(_appSettings.value.nutritionProfile)
        )

    private val _dayHistoryState = MutableStateFlow(
        DayHistoryState(
            today = initialToday,
            selectedDate = initialToday,
            availableDates = buildAvailableDates(initialToday, emptySet())
        )
    )
    val dayHistoryState: StateFlow<DayHistoryState> = _dayHistoryState.asStateFlow()

    private val _waterSummary = MutableStateFlow(
        DailyWaterSummary(
            date = initialToday,
            goalMl = _appSettings.value.dailyWaterGoalMl
        )
    )
    val waterSummary: StateFlow<DailyWaterSummary> = _waterSummary.asStateFlow()

    private val initialConfig = aiConfigStore.load()
    private val _aiUiState = MutableStateFlow(
        AiUiState(
            config = initialConfig,
            activeBadge = initialConfig.resolveBadge()
        )
    )
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _pendingCrashReport = MutableStateFlow<CrashReport?>(crashReportRepo?.getLatestCrash())
    val pendingCrashReport: StateFlow<CrashReport?> = _pendingCrashReport.asStateFlow()

    val permissionStatuses: StateFlow<List<PermissionStatus>> = _uiState
        .map { state ->
            val granted = state.grantedPermissionsSet()
            metricPermissionMap.entries.map { (metric, permissionId) ->
                PermissionStatus(
                    metric = metric,
                    permissionId = permissionId,
                    isGranted = permissionId in granted
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = metricPermissionMap.entries.map { (metric, permissionId) ->
                PermissionStatus(
                    metric = metric,
                    permissionId = permissionId,
                    isGranted = false
                )
            }
        )

    private var permissionPromptDismissCount: Int = 0
    private var lastKnownGranted: Set<String> = emptySet()

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    private var savedRealUiState: DashboardUiState? = null
    private var savedRealDayHistory: DayHistoryState? = null
    private var savedRealWaterSummary: DailyWaterSummary? = null
    private var savedRealAiUiState: AiUiState? = null

    init {
        loadInitialState()
    }

    /**
     * Loads any persisted encrypted snapshot from Room immediately before checking Health Connect.
     * Never auto-invokes any AI network request.
     */
    private fun loadInitialState() {
        viewModelScope.launch {
            val legacyNutrition = appSettingsStore.consumeLegacyNutritionProfile()
            if (legacyNutrition != null) {
                repository.saveNutritionProfile(legacyNutrition)
            }
            val storedNutrition = repository.loadNutritionProfile()
            _appSettings.update { it.copy(nutritionProfile = storedNutrition) }

            val today = LocalDate.now(clock)
            val cached = repository.loadPersistedDashboard(today)
            refreshHistoryFromStore(today = today, keepSelectedDate = false)

            when (repository.checkSdkStatus()) {
                HealthSdkStatus.UNAVAILABLE -> {
                    lastKnownGranted = emptySet()
                    if (cached.telemetry != null) {
                        _uiState.value = DashboardUiState.Ready(
                            telemetry = cached.telemetry,
                            trendHistory = cached.trendHistory,
                            grantedPermissions = emptySet(),
                            lastSyncTimestamp = cached.telemetry.lastSyncedInstant,
                            isFromCache = true
                        )
                    } else {
                        _uiState.value = DashboardUiState.SdkUnavailable
                    }
                    return@launch
                }
                HealthSdkStatus.UPDATE_REQUIRED -> {
                    lastKnownGranted = emptySet()
                    if (cached.telemetry != null) {
                        _uiState.value = DashboardUiState.Ready(
                            telemetry = cached.telemetry,
                            trendHistory = cached.trendHistory,
                            grantedPermissions = emptySet(),
                            lastSyncTimestamp = cached.telemetry.lastSyncedInstant,
                            isFromCache = true
                        )
                    } else {
                        _uiState.value = DashboardUiState.UpdateRequired
                    }
                    return@launch
                }
                HealthSdkStatus.AVAILABLE -> Unit
            }

            val granted = repository.getGrantedPermissions()
                .getOrDefault(emptySet())
                .intersect(requiredPermissions)
            lastKnownGranted = granted

            if (cached.telemetry != null) {
                _uiState.value = DashboardUiState.Ready(
                    telemetry = cached.telemetry,
                    trendHistory = cached.trendHistory,
                    grantedPermissions = granted,
                    lastSyncTimestamp = cached.telemetry.lastSyncedInstant,
                    settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
                    isFromCache = true
                )
            } else if (granted.isEmpty()) {
                _uiState.value = DashboardUiState.PermissionsRequired(
                    requiredPermissions = requiredPermissions,
                    grantedPermissions = emptySet(),
                    settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS
                )
            } else {
                syncNow()
            }
        }
    }

    fun syncNow() {
        if (_isDemoMode.value) return
        val currentState = _uiState.value
        val previousLastSync = currentState.lastSyncInstant()
        val cachedTelemetry = currentState.activeTelemetry()
        val cachedTrends = currentState.activeTrendHistory()

        when (repository.checkSdkStatus()) {
            HealthSdkStatus.UNAVAILABLE -> {
                lastKnownGranted = emptySet()
                _uiState.value = DashboardUiState.SdkUnavailable
                return
            }
            HealthSdkStatus.UPDATE_REQUIRED -> {
                lastKnownGranted = emptySet()
                _uiState.value = DashboardUiState.UpdateRequired
                return
            }
            HealthSdkStatus.AVAILABLE -> Unit
        }

        _uiState.value = DashboardUiState.Loading(
            grantedPermissions = lastKnownGranted,
            lastSyncTimestamp = previousLastSync,
            cachedTelemetry = cachedTelemetry,
            trendHistory = cachedTrends
        )

        viewModelScope.launch {
            val grantedResult = repository.getGrantedPermissions()
            val granted = grantedResult.getOrElse { error ->
                _uiState.value = DashboardUiState.Error(
                    message = error.message ?: "Unable to verify Health Connect permissions.",
                    grantedPermissions = lastKnownGranted,
                    lastSyncTimestamp = previousLastSync,
                    cachedTelemetry = cachedTelemetry,
                    trendHistory = cachedTrends
                )
                return@launch
            }.intersect(requiredPermissions)

            lastKnownGranted = granted
            if (granted.containsAll(requiredPermissions)) {
                permissionPromptDismissCount = 0
            }

            if (granted.isEmpty()) {
                _uiState.value = DashboardUiState.PermissionsRequired(
                    requiredPermissions = requiredPermissions,
                    grantedPermissions = emptySet(),
                    settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
                    cachedTelemetry = cachedTelemetry,
                    trendHistory = cachedTrends
                )
                return@launch
            }

            _uiState.value = DashboardUiState.Loading(
                grantedPermissions = granted,
                lastSyncTimestamp = previousLastSync,
                cachedTelemetry = cachedTelemetry,
                trendHistory = cachedTrends
            )

            val today = LocalDate.now(clock)
            repository.syncDate(today)
                .onSuccess { data ->
                    refreshHistoryFromStore(today = today, keepSelectedDate = true)
                    _uiState.value = DashboardUiState.Ready(
                        telemetry = data.telemetry,
                        trendHistory = data.trendHistory,
                        grantedPermissions = granted,
                        lastSyncTimestamp = data.telemetry?.lastSyncedInstant,
                        settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
                        isFromCache = false
                    )
                }
                .onFailure { error ->
                    _uiState.value = DashboardUiState.Error(
                        message = error.message ?: "Failed to read Health Connect data.",
                        grantedPermissions = granted,
                        lastSyncTimestamp = previousLastSync,
                        cachedTelemetry = cachedTelemetry,
                        trendHistory = cachedTrends
                    )
                }
        }
    }

    fun onPermissionResult(grantedRaw: Set<String>) {
        val currentState = _uiState.value
        val granted = grantedRaw.intersect(requiredPermissions)
        val newlyGranted = granted - lastKnownGranted
        val allGranted = granted.containsAll(requiredPermissions)

        when {
            allGranted || newlyGranted.isNotEmpty() -> permissionPromptDismissCount = 0
            else -> permissionPromptDismissCount += 1
        }

        lastKnownGranted = granted

        if (granted.isEmpty()) {
            _uiState.value = DashboardUiState.PermissionsRequired(
                requiredPermissions = requiredPermissions,
                grantedPermissions = emptySet(),
                settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
                cachedTelemetry = currentState.activeTelemetry(),
                trendHistory = currentState.activeTrendHistory()
            )
        } else {
            syncNow()
        }
    }

    fun refreshPermissionStatus() {
        val sdkStatus = repository.checkSdkStatus()
        if (sdkStatus != HealthSdkStatus.AVAILABLE) {
            if (_uiState.value !is DashboardUiState.CheckingSdk) {
                syncNow()
            }
            return
        }

        viewModelScope.launch {
            val granted = repository.getGrantedPermissions()
                .getOrNull()
                ?.intersect(requiredPermissions)
                ?: return@launch

            if (granted != lastKnownGranted) {
                lastKnownGranted = granted
                if (granted.containsAll(requiredPermissions)) {
                    permissionPromptDismissCount = 0
                }
                syncNow()
            }
        }
    }

    private suspend fun refreshHistoryFromStore(today: LocalDate, keepSelectedDate: Boolean) {
        val snapshotsByDate = repository.loadStoredSnapshotsMap(HealthRepository.MAX_HISTORY_DAYS)
        val availableDates = buildAvailableDates(today, snapshotsByDate.keys)
        val waterByDate = repository.loadWaterSummariesMap(
            dates = availableDates,
            goalMl = _appSettings.value.dailyWaterGoalMl,
            snapshotsByDate = snapshotsByDate
        )
        val foodByDate = repository.loadFoodSummariesMap(availableDates)
        val recentFoods = repository.loadRecentUniqueFoods()
        val journalByDate = repository.loadJournalMap(availableDates)
        val currentSelected = _dayHistoryState.value.selectedDate
        val targetDate = if (keepSelectedDate && currentSelected in availableDates) {
            currentSelected
        } else {
            today
        }
        _dayHistoryState.value = DayHistoryState(
            today = today,
            selectedDate = targetDate,
            availableDates = availableDates,
            datesWithData = snapshotsByDate.keys,
            snapshotsByDate = snapshotsByDate,
            waterByDate = waterByDate,
            foodByDate = foodByDate,
            recentFoods = recentFoods,
            journalByDate = journalByDate
        )
        _waterSummary.value = waterByDate[targetDate]
            ?: DailyWaterSummary(date = targetDate, goalMl = _appSettings.value.dailyWaterGoalMl)
        onWidgetsNeedRefresh?.invoke()
    }

    fun selectDate(date: LocalDate) {
        val state = _dayHistoryState.value
        val minDate = state.availableDates.firstOrNull() ?: state.today
        val maxDate = state.today
        val clamped = when {
            date.isBefore(minDate) -> minDate
            date.isAfter(maxDate) -> maxDate
            else -> date
        }
        if (clamped == state.selectedDate) return
        _dayHistoryState.value = state.copy(selectedDate = clamped)
        _waterSummary.value = state.waterByDate[clamped]
            ?: DailyWaterSummary(date = clamped, goalMl = _appSettings.value.dailyWaterGoalMl)
    }

    fun selectToday() {
        selectDate(LocalDate.now(clock))
    }

    fun selectPreviousDay() {
        selectDate(_dayHistoryState.value.selectedDate.minusDays(1))
    }

    fun selectNextDay() {
        selectDate(_dayHistoryState.value.selectedDate.plusDays(1))
    }

    fun deleteAllLocalData() {
        if (_isDemoMode.value) return
        viewModelScope.launch {
            repository.deleteAllLocalData()
            aiConfigStore.clear()
            crashReportRepo?.discardAll()
            _pendingCrashReport.value = null
            appSettingsStore.clear()
            val resetSettings = appSettingsStore.load()
            _appSettings.value = resetSettings
            onFullLocalWipe?.invoke()
            val today = LocalDate.now(clock)
            val resetConfig = AiConfig()
            val granted = lastKnownGranted
            _uiState.value = when {
                granted.isEmpty() -> DashboardUiState.PermissionsRequired(
                    requiredPermissions = requiredPermissions,
                    grantedPermissions = emptySet(),
                    settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS
                )
                else -> DashboardUiState.Ready(
                    telemetry = null,
                    trendHistory = emptyList(),
                    grantedPermissions = granted,
                    lastSyncTimestamp = null,
                    settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
                    isFromCache = false
                )
            }
            _aiUiState.value = AiUiState(
                config = resetConfig,
                activeBadge = resetConfig.resolveBadge()
            )
            _dayHistoryState.value = DayHistoryState(
                today = today,
                selectedDate = today,
                availableDates = buildAvailableDates(today, emptySet())
            )
            _waterSummary.value = DailyWaterSummary(
                date = today,
                goalMl = resetSettings.dailyWaterGoalMl
            )
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun logWater(amountMl: Int, date: LocalDate = _dayHistoryState.value.selectedDate) {
        if (_isDemoMode.value) return
        viewModelScope.launch {
            val goal = _appSettings.value.dailyWaterGoalMl
            val updated = repository.logWater(date, amountMl, goal)
            _dayHistoryState.update { state ->
                state.copy(waterByDate = state.waterByDate + (date to updated))
            }
            if (date == _dayHistoryState.value.selectedDate) {
                _waterSummary.value = updated
            }
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun undoLastWaterEntry(date: LocalDate = _dayHistoryState.value.selectedDate) {
        viewModelScope.launch {
            val goal = _appSettings.value.dailyWaterGoalMl
            val updated = repository.undoLastWaterEntry(date, goal)
            _dayHistoryState.update { state ->
                state.copy(waterByDate = state.waterByDate + (date to updated))
            }
            if (date == _dayHistoryState.value.selectedDate) {
                _waterSummary.value = updated
            }
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun updateWaterGoalMl(goalMl: Int) {
        val safeGoal = goalMl.coerceIn(500, 10_000)
        val updated = _appSettings.value.copy(dailyWaterGoalMl = safeGoal)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        _waterSummary.update { it.copy(goalMl = safeGoal) }
        _dayHistoryState.update { state ->
            state.copy(waterByDate = state.waterByDate.mapValues { (_, s) -> s.copy(goalMl = safeGoal) })
        }
        onWidgetsNeedRefresh?.invoke()
    }

    fun logFood(
        date: LocalDate = _dayHistoryState.value.selectedDate,
        mealType: MealType,
        name: String,
        calories: Int,
        proteinG: Float = 0f,
        carbsG: Float = 0f,
        fatG: Float = 0f,
        servingLabel: String? = null
    ) {
        if (_isDemoMode.value || name.isBlank()) return
        viewModelScope.launch {
            val summary = repository.logFood(
                date = date,
                mealType = mealType,
                name = name,
                calories = calories,
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG,
                servingLabel = servingLabel
            )
            val recent = repository.loadRecentUniqueFoods()
            _dayHistoryState.update { state ->
                state.copy(
                    foodByDate = state.foodByDate + (date to summary),
                    recentFoods = recent
                )
            }
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun deleteFoodLog(id: Long, date: LocalDate = _dayHistoryState.value.selectedDate) {
        viewModelScope.launch {
            val summary = repository.deleteFoodLog(id, date)
            val recent = repository.loadRecentUniqueFoods()
            _dayHistoryState.update { state ->
                state.copy(
                    foodByDate = state.foodByDate + (date to summary),
                    recentFoods = recent
                )
            }
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun toggleJournalHabit(date: LocalDate = _dayHistoryState.value.selectedDate, habit: JournalHabit) {
        if (_isDemoMode.value) return
        viewModelScope.launch {
            val updated = repository.toggleJournalHabit(date, habit)
            _dayHistoryState.update { state ->
                state.copy(journalByDate = state.journalByDate + (date to updated))
            }
        }
    }

    fun updateNutritionProfile(profile: NutritionProfile) {
        val updated = _appSettings.value.copy(nutritionProfile = profile)
        _appSettings.value = updated
        viewModelScope.launch {
            repository.saveNutritionProfile(profile)
            onWidgetsNeedRefresh?.invoke()
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        val updated = _appSettings.value.copy(themeMode = mode)
        appSettingsStore.save(updated)
        _appSettings.value = updated
    }

    fun updateLanguage(language: AppLanguage) {
        val updated = _appSettings.value.copy(language = language)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        if (_isDemoMode.value) {
            applyDemoBundle()
        }
        onWidgetsNeedRefresh?.invoke()
    }

    fun updateUnitSystem(unitSystem: UnitSystem) {
        val updated = _appSettings.value.copy(unitSystem = unitSystem)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        onWidgetsNeedRefresh?.invoke()
    }

    private fun effectiveLanguageTag(): String =
        LocaleHelper.resolveEffectiveLanguageTag(_appSettings.value.language)

    fun setBlockScreenshots(enabled: Boolean) {
        val updated = _appSettings.value.copy(blockScreenshots = enabled)
        appSettingsStore.save(updated)
        _appSettings.value = updated
    }

    fun setAppLockEnabled(enabled: Boolean) {
        val updated = _appSettings.value.copy(appLockEnabled = enabled)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        onWidgetsNeedRefresh?.invoke()
    }

    fun setAllowWidgetsWhileLocked(enabled: Boolean) {
        val updated = _appSettings.value.copy(allowWidgetsWhileLocked = enabled)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        onWidgetsNeedRefresh?.invoke()
    }

    fun acceptAdultAttestation() {
        val updated = _appSettings.value.copy(adultAttestationAccepted = true)
        appSettingsStore.save(updated)
        _appSettings.value = updated
    }

    fun setHideCalorieAndWeightTargets(enabled: Boolean) {
        val updated = _appSettings.value.copy(hideCalorieAndWeightTargets = enabled)
        appSettingsStore.save(updated)
        _appSettings.value = updated
        onWidgetsNeedRefresh?.invoke()
    }

    suspend fun exportLocalDataJson(): String = repository.exportAllAsJson()

    suspend fun exportLocalDataCsv(): String = repository.exportAllAsCsv()

    suspend fun exportBackupBundle(): com.pulsevault.app.data.local.BackupBundle =
        repository.exportBackupBundle()

    suspend fun restoreBackupBundle(
        bundle: com.pulsevault.app.data.local.BackupBundle,
        replaceExisting: Boolean
    ): Result<Int> = runCatching {
        val count = repository.restoreBackupBundle(bundle, replaceExisting)
        val today = LocalDate.now(clock)
        val storedNutrition = repository.loadNutritionProfile()
        _appSettings.update { it.copy(nutritionProfile = storedNutrition) }
        val cached = repository.loadPersistedDashboard(today)
        refreshHistoryFromStore(today = today, keepSelectedDate = false)
        _uiState.value = DashboardUiState.Ready(
            telemetry = cached.telemetry,
            trendHistory = cached.trendHistory,
            grantedPermissions = lastKnownGranted,
            lastSyncTimestamp = cached.telemetry?.lastSyncedInstant,
            settingsFallbackRequired = permissionPromptDismissCount >= MAX_PROMPT_DISMISSALS,
            isFromCache = true
        )
        onWidgetsNeedRefresh?.invoke()
        count
    }

    private fun applyDemoBundle() {
        val today = LocalDate.now(clock)
        val bundle = com.pulsevault.app.data.DemoBiometricData.build(
            today = today,
            waterGoalMl = _appSettings.value.dailyWaterGoalMl,
            includeSpo2AndBp = includeSpo2AndBp,
            languageTag = effectiveLanguageTag()
        )
        _isDemoMode.value = true
        _uiState.value = DashboardUiState.Ready(
            telemetry = bundle.todayTelemetry,
            trendHistory = bundle.trendHistory,
            grantedPermissions = requiredPermissions,
            lastSyncTimestamp = bundle.todayTelemetry.lastSyncedInstant,
            settingsFallbackRequired = false,
            isFromCache = true
        )
        _dayHistoryState.value = DayHistoryState(
            today = today,
            selectedDate = _dayHistoryState.value.selectedDate.takeIf { it in bundle.snapshotsByDate } ?: today,
            availableDates = buildAvailableDates(today, bundle.snapshotsByDate.keys),
            datesWithData = bundle.snapshotsByDate.keys,
            snapshotsByDate = bundle.snapshotsByDate,
            waterByDate = bundle.waterByDate,
            foodByDate = bundle.foodByDate,
            journalByDate = bundle.journalByDate
        )
        _waterSummary.value = bundle.todayWater
    }

    /**
     * Switches between real persisted encrypted data and synthetic in-memory demo data.
     * Demo Mode NEVER writes to Room, SQLCipher, or SharedPreferences.
     */
    fun setDemoMode(enabled: Boolean) {
        if (_isDemoMode.value == enabled) return
        if (enabled) {
            savedRealUiState = _uiState.value
            savedRealDayHistory = _dayHistoryState.value
            savedRealWaterSummary = _waterSummary.value
            savedRealAiUiState = _aiUiState.value
            applyDemoBundle()
        } else {
            _isDemoMode.value = false
            savedRealUiState?.let { _uiState.value = it }
            savedRealDayHistory?.let { _dayHistoryState.value = it }
            savedRealWaterSummary?.let { _waterSummary.value = it }
            savedRealAiUiState?.let { _aiUiState.value = it }
            savedRealUiState = null
            savedRealDayHistory = null
            savedRealWaterSummary = null
            savedRealAiUiState = null
        }
    }

    /**
     * Manual on-demand insight generation using the configured [HealthInsightProvider].
     * Never invoked automatically on app launch or sync.
     */
    private fun activeInsightTelemetry(): DailyTelemetryRecord? {
        val history = _dayHistoryState.value
        return history.selectedSnapshot
            ?: if (history.isViewingToday) _uiState.value.activeTelemetry() else null
    }

    fun generateInsight() {
        val telemetry = activeInsightTelemetry()
        val langTag = effectiveLanguageTag()
        if (telemetry == null) {
            val msg = if (langTag == "fr") {
                "Synchronisez au moins une journée avant de générer une analyse."
            } else {
                "Sync at least one day of data before generating insights."
            }
            _aiUiState.update { it.copy(insightError = msg) }
            return
        }

        val config = _aiUiState.value.config
        val provider: HealthInsightProvider = when (config.backendMode) {
            AiBackendMode.OFFLINE_RULE_BASED -> RuleBasedInsightProvider()
            AiBackendMode.BYOK_OPENAI -> ByokOpenAiProvider(
                config = config,
                transport = httpTransport,
                allowLoopbackCleartext = allowLoopbackCleartext
            )
        }
        val payload = PayloadAnonymizer.fromTelemetry(telemetry)

        _aiUiState.update {
            it.copy(
                activeBadge = config.resolveBadge(),
                isGenerating = true,
                insightError = null,
                followUpError = null
            )
        }

        viewModelScope.launch {
            provider.generateInsight(payload, languageTag = langTag)
                .onSuccess { text ->
                    _aiUiState.update {
                        it.copy(
                            insightText = text,
                            insightGeneratedAt = Instant.now(clock),
                            chatMessages = listOf(InsightChatMessage(InsightChatMessage.ROLE_ASSISTANT, text)),
                            isGenerating = false,
                            insightError = null,
                            followUpError = null
                        )
                    }
                }
                .onFailure { error ->
                    _aiUiState.update {
                        it.copy(
                            isGenerating = false,
                            insightError = error.message ?: "Unable to generate insight."
                        )
                    }
                }
        }
    }

    /**
     * Sends an ephemeral in-memory follow-up reply to the active [HealthInsightProvider].
     * Never writes free-text messages or replies to Room, SharedPreferences, Logcat, or crash logs.
     */
    fun sendInsightFollowUp(rawMessage: String) {
        val trimmed = rawMessage.trim()
        if (trimmed.isEmpty()) return

        val langTag = effectiveLanguageTag()
        val telemetry = activeInsightTelemetry()
        if (telemetry == null) {
            val msg = if (langTag == "fr") {
                "Synchronisez au moins une journée avant d'envoyer une question."
            } else {
                "Sync at least one day of data before sending a follow-up."
            }
            _aiUiState.update { it.copy(followUpError = msg) }
            return
        }

        val config = _aiUiState.value.config
        val provider: HealthInsightProvider = when (config.backendMode) {
            AiBackendMode.OFFLINE_RULE_BASED -> RuleBasedInsightProvider()
            AiBackendMode.BYOK_OPENAI -> ByokOpenAiProvider(
                config = config,
                transport = httpTransport,
                allowLoopbackCleartext = allowLoopbackCleartext
            )
        }
        val payload = PayloadAnonymizer.fromTelemetry(telemetry)
        val priorHistory = _aiUiState.value.chatMessages

        _aiUiState.update {
            it.copy(
                activeBadge = config.resolveBadge(),
                isSendingFollowUp = true,
                followUpError = null
            )
        }

        viewModelScope.launch {
            provider.sendFollowUp(
                context = payload,
                history = priorHistory,
                userMessage = trimmed,
                languageTag = langTag
            )
                .onSuccess { reply ->
                    _aiUiState.update {
                        it.copy(
                            chatMessages = it.chatMessages +
                                InsightChatMessage(InsightChatMessage.ROLE_USER, trimmed) +
                                InsightChatMessage(InsightChatMessage.ROLE_ASSISTANT, reply),
                            insightText = it.insightText ?: reply,
                            isSendingFollowUp = false,
                            followUpError = null
                        )
                    }
                }
                .onFailure { error ->
                    _aiUiState.update {
                        it.copy(
                            isSendingFollowUp = false,
                            followUpError = error.message ?: "Unable to send follow-up."
                        )
                    }
                }
        }
    }

    fun clearInsightSession() {
        _aiUiState.update {
            it.copy(
                insightText = null,
                insightGeneratedAt = null,
                chatMessages = emptyList(),
                insightError = null,
                followUpError = null,
                isSendingFollowUp = false
            )
        }
    }

    fun saveAiConfig(newConfig: AiConfig) {
        aiConfigStore.save(newConfig)
        _aiUiState.update {
            it.copy(
                config = newConfig,
                activeBadge = newConfig.resolveBadge(),
                insightError = null,
                testConnectionResult = null,
                testConnectionSuccess = null
            )
        }
    }

    fun testAiConnection(candidateConfig: AiConfig) {
        _aiUiState.update {
            it.copy(
                isTestingConnection = true,
                testConnectionResult = null,
                testConnectionSuccess = null
            )
        }

        viewModelScope.launch {
            ByokOpenAiProvider(
                config = candidateConfig,
                transport = httpTransport,
                allowLoopbackCleartext = allowLoopbackCleartext
            )
                .testConnection()
                .onSuccess { reply ->
                    _aiUiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testConnectionSuccess = true,
                            testConnectionResult = "Connected: ${reply.take(60)}"
                        )
                    }
                }
                .onFailure { error ->
                    _aiUiState.update {
                        it.copy(
                            isTestingConnection = false,
                            testConnectionSuccess = false,
                            testConnectionResult = error.message ?: "Connection failed."
                        )
                    }
                }
        }
    }

    fun buildOutgoingJsonPreview(): String {
        val telemetry = activeInsightTelemetry()
        val payload = if (telemetry != null) {
            PayloadAnonymizer.fromTelemetry(telemetry)
        } else {
            AnonymizedBiometricPayload()
        }
        return PayloadAnonymizer.toCanonicalJson(payload, pretty = true)
    }

    fun discardCrashReport() {
        crashReportRepo?.discardAll()
        _pendingCrashReport.value = null
    }

    companion object {
        const val MAX_PROMPT_DISMISSALS = 2

        internal fun buildAvailableDates(
            today: LocalDate,
            storedDates: Set<LocalDate>
        ): List<LocalDate> {
            val minDefault = today.minusDays((HealthRepository.MIN_HISTORY_WINDOW_DAYS - 1).toLong())
            val maxCap = today.minusDays((HealthRepository.MAX_HISTORY_DAYS - 1).toLong())
            val earliestStored = storedDates.filter { !it.isAfter(today) }.minOrNull()
            val start = listOfNotNull(minDefault, earliestStored)
                .minOrNull()
                ?.let { if (it.isBefore(maxCap)) maxCap else it }
                ?: minDefault
            val result = ArrayList<LocalDate>()
            var cursor = start
            while (!cursor.isAfter(today)) {
                result.add(cursor)
                cursor = cursor.plusDays(1)
            }
            return result
        }

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val dataSource = HealthConnectManager(appContext)
                    val localStore = RoomBiometricStore {
                        PulseVaultDatabase.getInstance(appContext).pulseVaultDao()
                    }
                    val repository = HealthRepository(dataSource, localStore)
                    val aiStore = EncryptedAiConfigStore(appContext)
                    val crashStore = CrashLogStore(appContext)
                    val settingsStore = SharedPrefsAppSettingsStore(appContext)
                    return DashboardViewModel(
                        repository = repository,
                        aiConfigStore = aiStore,
                        crashReportRepo = crashStore,
                        appSettingsStore = settingsStore,
                        onWidgetsNeedRefresh = {
                            com.pulsevault.app.widget.WidgetRefreshHelper.refreshAllAsync(appContext)
                        },
                        onFullLocalWipe = {
                            PulseVaultDatabase.resetCorruptedDatabase(appContext)
                        },
                        allowLoopbackCleartext = com.pulsevault.app.BuildConfig.ALLOW_LOOPBACK_CLEARTEXT,
                        includeSpo2AndBp = com.pulsevault.app.BuildConfig.INCLUDE_SPO2_AND_BP
                    ) as T
                }
            }
        }
    }
}
