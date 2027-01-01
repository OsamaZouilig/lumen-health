package com.pulsevault.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.data.healthconnect.HealthConnectIntents
import com.pulsevault.app.domain.ai.AiConfig
import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.ui.components.AddFoodSheet
import com.pulsevault.app.ui.components.CalculationExplanation
import com.pulsevault.app.ui.components.NutritionTargetsSheet
import com.pulsevault.app.ui.components.ScoreCalculationSheet
import com.pulsevault.app.ui.crash.CrashReportBanner
import com.pulsevault.app.ui.health.HealthScreen
import com.pulsevault.app.ui.home.HomeScreen
import com.pulsevault.app.ui.privacy.PrivacyScreen
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.viewmodel.DashboardViewModel
import kotlinx.coroutines.launch

private enum class PulseVaultTab {
    HOME,
    HEALTH,
    PRIVACY
}

@Composable
fun PulseVaultApp(
    viewModel: DashboardViewModel
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val localizedRes = LocalLocalizedResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val palette = LocalPulseVaultColors.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dayHistoryState by viewModel.dayHistoryState.collectAsStateWithLifecycle()
    val waterSummary by viewModel.waterSummary.collectAsStateWithLifecycle()
    val nutritionTargets by viewModel.nutritionTargets.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val permissionStatuses by viewModel.permissionStatuses.collectAsStateWithLifecycle()
    val pendingCrash by viewModel.pendingCrashReport.collectAsStateWithLifecycle()
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(PulseVaultTab.HOME) }
    var activeExplanation by remember { mutableStateOf<CalculationExplanation?>(null) }
    var showAddFoodSheet by remember { mutableStateOf(false) }
    var showNutritionTargetsSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showSnackbar: (String) -> Unit = remember(scope, snackbarHostState) {
        { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }

    val openManagePermissions: () -> Unit = remember(context, localizedRes, showSnackbar) {
        {
            HealthConnectIntents.launchManagePermissions(context)
                .onFailure { error ->
                    val detail = error.message ?: localizedRes.getString(R.string.snack_no_handler)
                    showSnackbar(localizedRes.getString(R.string.snack_hc_settings_error, detail))
                }
            Unit
        }
    }

    val openProviderUpdate: () -> Unit = remember(context, localizedRes, showSnackbar) {
        {
            HealthConnectIntents.launchProviderUpdate(context)
                .onFailure { error ->
                    val detail = error.message ?: localizedRes.getString(R.string.snack_no_handler)
                    showSnackbar(localizedRes.getString(R.string.snack_hc_update_error, detail))
                }
            Unit
        }
    }

    val onRequestPermissions: () -> Unit = remember(permissionLauncher, viewModel, openManagePermissions) {
        {
            runCatching {
                permissionLauncher.launch(viewModel.requiredPermissions)
            }.onFailure {
                openManagePermissions()
            }
            Unit
        }
    }

    val onShowExplanation: (CalculationExplanation) -> Unit = remember {
        { explanation -> activeExplanation = explanation }
    }

    val onSaveAiConfig: (AiConfig) -> Unit = remember(viewModel, localizedRes, showSnackbar) {
        { config ->
            viewModel.saveAiConfig(config)
            showSnackbar(localizedRes.getString(R.string.snack_ai_saved))
        }
    }

    val onDeleteAllData: () -> Unit = remember(viewModel, localizedRes, showSnackbar) {
        {
            viewModel.deleteAllLocalData()
            showSnackbar(localizedRes.getString(R.string.snack_data_deleted))
        }
    }

    val onLogWaterForDay: (Int, java.time.LocalDate) -> Unit = remember(viewModel) {
        { amount, date -> viewModel.logWater(amount, date) }
    }

    val onUndoWaterForDay: (java.time.LocalDate) -> Unit = remember(viewModel) {
        { date -> viewModel.undoLastWaterEntry(date) }
    }

    val onOpenAddFood: () -> Unit = remember {
        { showAddFoodSheet = true }
    }

    val onOpenNutritionTargets: () -> Unit = remember {
        { showNutritionTargetsSheet = true }
    }

    val onDeleteFoodForDay: (Long, java.time.LocalDate) -> Unit = remember(viewModel, localizedRes, showSnackbar) {
        { id, date ->
            viewModel.deleteFoodLog(id, date)
            showSnackbar(localizedRes.getString(R.string.snack_food_deleted))
        }
    }

    val onSaveNutritionProfile: (NutritionProfile) -> Unit = remember(viewModel, localizedRes, showSnackbar) {
        { profile ->
            viewModel.updateNutritionProfile(profile)
            showSnackbar(localizedRes.getString(R.string.snack_targets_saved))
        }
    }

    val displayLocale = remember(appSettings.language) {
        com.pulsevault.app.core.i18n.LocaleHelper.resolveLocale(appSettings.language)
    }

    if (activeExplanation != null) {
        ScoreCalculationSheet(
            explanation = activeExplanation!!,
            onDismiss = { activeExplanation = null }
        )
    }

    if (showAddFoodSheet) {
        val activeDate = dayHistoryState.selectedDate
        val activeFood = dayHistoryState.foodByDate[activeDate] ?: DailyFoodSummary(date = activeDate)
        AddFoodSheet(
            date = activeDate,
            locale = displayLocale,
            foodSummary = activeFood,
            recentFoods = dayHistoryState.recentFoods,
            onAddFood = { mealType: MealType, name: String, calories: Int, p: Float, c: Float, f: Float, serving: String? ->
                viewModel.logFood(
                    date = activeDate,
                    mealType = mealType,
                    name = name,
                    calories = calories,
                    proteinG = p,
                    carbsG = c,
                    fatG = f,
                    servingLabel = serving
                )
                showSnackbar(localizedRes.getString(R.string.snack_food_logged))
            },
            onDeleteFood = { id -> onDeleteFoodForDay(id, activeDate) },
            onDismiss = { showAddFoodSheet = false }
        )
    }

    if (showNutritionTargetsSheet) {
        NutritionTargetsSheet(
            currentProfile = appSettings.nutritionProfile,
            unitSystem = appSettings.unitSystem,
            onSaveProfile = onSaveNutritionProfile,
            onDismiss = { showNutritionTargetsSheet = false }
        )
    }

    val homeLabel = lString(R.string.nav_home)
    val healthLabel = lString(R.string.nav_health)
    val privacyLabel = lString(R.string.nav_privacy)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.navBarSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                NavigationBar(
                    containerColor = palette.navBarSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = palette.accent,
                        selectedTextColor = palette.accent,
                        indicatorColor = palette.accentContainer,
                        unselectedIconColor = palette.inkMuted,
                        unselectedTextColor = palette.inkSecondary
                    )
                    NavigationBarItem(
                        selected = activeTab == PulseVaultTab.HOME,
                        onClick = { activeTab = PulseVaultTab.HOME },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = homeLabel) },
                        label = { Text(homeLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                        colors = itemColors
                    )
                    NavigationBarItem(
                        selected = activeTab == PulseVaultTab.HEALTH,
                        onClick = { activeTab = PulseVaultTab.HEALTH },
                        icon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = healthLabel) },
                        label = { Text(healthLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                        colors = itemColors
                    )
                    NavigationBarItem(
                        selected = activeTab == PulseVaultTab.PRIVACY,
                        onClick = { activeTab = PulseVaultTab.PRIVACY },
                        icon = { Icon(Icons.Outlined.Lock, contentDescription = privacyLabel) },
                        label = { Text(privacyLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                        colors = itemColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isDemoMode) {
                    Surface(
                        color = palette.warningBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lString(R.string.demo_mode_banner),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.warningText,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center
                                )
                            }
                            HorizontalDivider(
                                color = palette.warningText.copy(alpha = 0.25f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        PulseVaultTab.HOME -> HomeScreen(
                            uiState = uiState,
                            dayHistoryState = dayHistoryState,
                            waterGoalMl = waterSummary.goalMl,
                            unitSystem = appSettings.unitSystem,
                            hideCalorieTargets = appSettings.hideCalorieAndWeightTargets,
                            nutritionTargets = nutritionTargets,
                            appLanguage = appSettings.language,
                            requiredPermissions = viewModel.requiredPermissions,
                            permissionStatuses = permissionStatuses,
                            onSelectDate = viewModel::selectDate,
                            onSelectToday = viewModel::selectToday,
                            onSyncNow = viewModel::syncNow,
                            onLogWater = onLogWaterForDay,
                            onUndoWater = onUndoWaterForDay,
                            onUpdateWaterGoal = viewModel::updateWaterGoalMl,
                            onOpenAddFood = onOpenAddFood,
                            onOpenNutritionTargets = onOpenNutritionTargets,
                            onRequestPermissions = onRequestPermissions,
                            onOpenSettings = openManagePermissions,
                            onUpdateProvider = openProviderUpdate,
                            onShowExplanation = onShowExplanation,
                            applyTopStatusBarPadding = !isDemoMode
                        )
                        PulseVaultTab.HEALTH -> HealthScreen(
                            uiState = uiState,
                            dayHistoryState = dayHistoryState,
                            hideCalorieTargets = appSettings.hideCalorieAndWeightTargets,
                            nutritionTargets = nutritionTargets,
                            appLanguage = appSettings.language,
                            aiUiState = aiUiState,
                            onSelectDate = viewModel::selectDate,
                            onSelectToday = viewModel::selectToday,
                            onSyncNow = viewModel::syncNow,
                            onOpenAddFood = onOpenAddFood,
                            onOpenNutritionTargets = onOpenNutritionTargets,
                            onDeleteFood = onDeleteFoodForDay,
                            onToggleJournalHabit = viewModel::toggleJournalHabit,
                            onGenerateInsight = viewModel::generateInsight,
                            onSendFollowUp = viewModel::sendInsightFollowUp,
                            onClearInsightSession = viewModel::clearInsightSession,
                            onShowExplanation = onShowExplanation,
                            applyTopStatusBarPadding = !isDemoMode
                        )
                        PulseVaultTab.PRIVACY -> PrivacyScreen(
                            permissionStatuses = permissionStatuses,
                            aiUiState = aiUiState,
                            appSettings = appSettings,
                            onUpdateThemeMode = viewModel::updateThemeMode,
                            onUpdateLanguage = viewModel::updateLanguage,
                            onUpdateUnitSystem = viewModel::updateUnitSystem,
                            onToggleBlockScreenshots = viewModel::setBlockScreenshots,
                            onToggleAppLock = viewModel::setAppLockEnabled,
                            onToggleAllowWidgetsWhileLocked = viewModel::setAllowWidgetsWhileLocked,
                            onToggleHideCalorieTargets = viewModel::setHideCalorieAndWeightTargets,
                            onOpenNutritionTargets = onOpenNutritionTargets,
                            onExportJson = viewModel::exportLocalDataJson,
                            onExportCsv = viewModel::exportLocalDataCsv,
                            onExportBackupBundle = viewModel::exportBackupBundle,
                            onRestoreBackupBundle = viewModel::restoreBackupBundle,
                            isDemoMode = isDemoMode,
                            onToggleDemoMode = viewModel::setDemoMode,
                            onSaveAiConfig = onSaveAiConfig,
                            onTestAiConnection = viewModel::testAiConnection,
                            onInspectOutgoingJson = viewModel::buildOutgoingJsonPreview,
                            onManageAccess = openManagePermissions,
                            onDeleteAllData = onDeleteAllData,
                            onNotify = showSnackbar,
                            applyTopStatusBarPadding = !isDemoMode
                        )
                    }
                }
            }

            if (pendingCrash != null) {
                CrashReportBanner(
                    report = pendingCrash!!,
                    onDiscard = viewModel::discardCrashReport,
                    onNotify = showSnackbar,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .then(if (isDemoMode) Modifier else Modifier.statusBarsPadding())
                )
            }
        }
    }
}
