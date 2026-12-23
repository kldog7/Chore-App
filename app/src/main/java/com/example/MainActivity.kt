package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ChoreRepository
import com.example.data.EmailInviteRecord
import com.example.data.HouseholdRepository
import com.example.data.PartnerId
import com.example.data.ThemeMode
import com.example.data.UserProfileRecord
import com.example.data.configureAppCheck
import com.example.ui.components.AiScoreConfirmationSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HouseholdSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WeeklyWinnerDialog
import com.example.ui.theme.ChoreDuelTheme
import com.example.ui.theme.LocalChoreDuelColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge rendering
        enableEdgeToEdge()

        setContent {
            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = auth.currentUser)

            val user = currentUser
            if (user == null) {
                ChoreDuelTheme(themeMode = ThemeMode.SYSTEM) {
                    AuthScreen(onAuthSuccess = { })
                }
            } else {
                // Scope Compose tree AND Household state strictly by authenticated UID
                key(user.uid) {
                    AuthenticatedHouseholdGate(user = user)
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedHouseholdGate(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val db = remember(context) {
        val databaseId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
    }
    val householdRepository = remember(db) { HouseholdRepository(db = db) }

    val profileState by remember(user.uid, householdRepository) {
        householdRepository.observeUserProfile(user.uid)
    }.collectAsStateWithLifecycle(initialValue = null)

    var hasResolvedInitialProfile by remember(user.uid) { mutableStateOf(false) }
    var migrationError by remember(user.uid) { mutableStateOf<String?>(null) }
    var migrationRetryKey by remember(user.uid) { mutableStateOf(0) }
    var localProfileOverride by remember(user.uid) { mutableStateOf<UserProfileRecord?>(null) }
    var pendingInvite by remember(user.uid) { mutableStateOf<EmailInviteRecord?>(null) }
    var setupBusy by remember(user.uid) { mutableStateOf(false) }
    var setupError by remember(user.uid) { mutableStateOf<String?>(null) }

    // Clear optimistic override once Firestore snapshot listener delivers live profile
    LaunchedEffect(profileState) {
        if (profileState != null) {
            localProfileOverride = null
        } else if (hasResolvedInitialProfile) {
            householdRepository.fetchPendingEmailInvite(user.email)
                .onSuccess { pendingInvite = it }
        }
    }

    // One-time startup check: migrate legacy solo data if present, otherwise look up pending Gmail invite
    LaunchedEffect(user.uid, migrationRetryKey) {
        migrationError = null
        val migrationResult = householdRepository.checkAndMigrateLegacyData(user.uid, user.email)
        migrationResult
            .onSuccess { migrated ->
                if (migrated != null) {
                    localProfileOverride = migrated
                } else {
                    householdRepository.fetchPendingEmailInvite(user.email)
                        .onSuccess { pendingInvite = it }
                }
                hasResolvedInitialProfile = true
            }
            .onFailure { e ->
                migrationError = e.localizedMessage ?: "Couldn't load or migrate your household data."
                hasResolvedInitialProfile = true
            }
    }

    val activeProfile = profileState ?: localProfileOverride
    when {
        !hasResolvedInitialProfile -> {
            ChoreDuelTheme(themeMode = ThemeMode.SYSTEM) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Text(
                            text = "Loading your household...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        migrationError != null && activeProfile == null -> {
            ChoreDuelTheme(themeMode = ThemeMode.SYSTEM) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Couldn't load household",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = migrationError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                hasResolvedInitialProfile = false
                                migrationRetryKey++
                            },
                            modifier = Modifier.testTag("retry_household_load_button")
                        ) {
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = { signOut(credentialManager, scope) }
                        ) {
                            Text("Sign out")
                        }
                    }
                }
            }
        }

        activeProfile == null || activeProfile.householdId.isBlank() -> {
            ChoreDuelTheme(themeMode = ThemeMode.SYSTEM) {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    HouseholdSetupScreen(
                        accountEmail = user.email,
                        displayName = user.displayName,
                        pendingInvite = pendingInvite,
                        isBusy = setupBusy,
                        errorMessage = setupError,
                        onAcceptInvite = { invite ->
                            setupBusy = true
                            setupError = null
                            scope.launch {
                                householdRepository.acceptEmailInvite(user.uid, user.email, invite)
                                    .onSuccess { profile ->
                                        pendingInvite = null
                                        localProfileOverride = profile
                                    }
                                    .onFailure { e ->
                                        setupError = e.localizedMessage ?: "Couldn't accept invite."
                                    }
                                setupBusy = false
                            }
                        },
                        onJoinWithCode = { rawCode ->
                            setupBusy = true
                            setupError = null
                            scope.launch {
                                householdRepository.joinHouseholdByCode(user.uid, user.email, rawCode)
                                    .onSuccess { profile ->
                                        localProfileOverride = profile
                                    }
                                    .onFailure { e ->
                                        setupError = e.localizedMessage ?: "Couldn't join household."
                                    }
                                setupBusy = false
                            }
                        },
                        onCreateHousehold = { partnerA, partnerB ->
                            setupBusy = true
                            setupError = null
                            scope.launch {
                                householdRepository.createHousehold(user.uid, user.email, partnerA, partnerB)
                                    .onSuccess { profile ->
                                        localProfileOverride = profile
                                    }
                                    .onFailure { e ->
                                        setupError = e.localizedMessage ?: "Couldn't create household."
                                    }
                                setupBusy = false
                            }
                        },
                        onSignOut = { signOut(credentialManager, scope) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }

        else -> {
            // Re-scope ViewModel & snapshot listeners cleanly whenever householdId changes
            key(user.uid, activeProfile.householdId) {
                val vm: MainViewModel = viewModel(
                    key = "${user.uid}_${activeProfile.householdId}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val instanceDb = FirebaseFirestore.getInstance(databaseId)
                            MainViewModel(
                                repository = ChoreRepository(db = instanceDb),
                                householdRepository = HouseholdRepository(db = instanceDb),
                                currentUserId = user.uid,
                                currentUserEmail = user.email,
                                householdId = activeProfile.householdId,
                                defaultPartnerSlot = PartnerId.fromKey(activeProfile.partnerSlot)
                            )
                        }
                    }
                )
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val themeMode = ThemeMode.fromKey(uiState.settings.themeMode)

                ChoreDuelTheme(themeMode = themeMode) {
                    if (uiState.accessRevoked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Removed from Household",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "You no longer have access to this shared scoreboard. You can rejoin with a new invite or start your own household.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(onClick = vm::returnToHouseholdSetup) {
                                    Text("Return to Household Setup")
                                }
                            }
                        }
                    } else {
                        ChoreDuelApp(
                            viewModel = vm,
                            currentUserId = user.uid,
                            accountEmail = user.email
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoreDuelApp(
    viewModel: MainViewModel,
    currentUserId: String,
    accountEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val quickInput by viewModel.quickInput.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()
    val isSavingChore by viewModel.isSavingChore.collectAsStateWithLifecycle()
    val saveChoreError by viewModel.saveChoreError.collectAsStateWithLifecycle()
    val celebrationData by viewModel.celebrationData.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.BOARD) }
    var showConfirmEndWeek by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val speechUnavailableMsg = stringResource(R.string.speech_not_available)
    val undoLabel = stringResource(R.string.undo_action)

    // Re-check automatic weekly reset whenever the app returns to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkScheduledReset()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle transient snackbars & undo-delete
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is UiMessage.Info -> {
                    snackbarHostState.showSnackbar(
                        message = message.text,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiMessage.UndoDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = message.text,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDelete(message.chore)
                    }
                }
            }
        }
    }

    // Back handler on secondary tabs returns cleanly to Board
    BackHandler(enabled = currentTab != AppTab.BOARD && celebrationData == null) {
        currentTab = AppTab.BOARD
    }

    val duelColors = LocalChoreDuelColors.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val (selectedIcon, unselectedIcon, labelRes) = tabMeta(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = stringResource(labelRes)
                                    )
                                },
                                label = { Text(stringResource(labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = duelColors.partnerA,
                                    selectedTextColor = duelColors.partnerA,
                                    indicatorColor = duelColors.partnerAContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val (selectedIcon, unselectedIcon, labelRes) = tabMeta(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = stringResource(labelRes)
                                    )
                                },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    modifier = Modifier.weight(1f),
                    label = "tab_crossfade"
                ) { tab ->
                    when (tab) {
                        AppTab.BOARD -> HomeScreen(
                            uiState = uiState,
                            quickInput = quickInput,
                            aiState = aiState,
                            onQuickInputChanged = viewModel::onQuickInputChanged,
                            onSubmitAiScore = { viewModel.submitChoreForAiScoring() },
                            onVoiceTextReceived = viewModel::setVoiceInputText,
                            onVoiceUnavailable = { viewModel.postMessage(speechUnavailableMsg) },
                            onSelectPartner = viewModel::selectActivePartner,
                            onOpenEditChore = viewModel::openEditChore,
                            onDeleteChore = viewModel::deleteChore,
                            onDismissAiError = viewModel::dismissAiError,
                            onOpenManualEntry = { viewModel.openManualEntry() },
                            onEndWeekClicked = { showConfirmEndWeek = true }
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            uiState = uiState,
                            onOpenPastWeek = viewModel::openPastWeekCelebration
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            currentUserId = currentUserId,
                            accountEmail = accountEmail,
                            onSaveNames = viewModel::updatePartnerNames,
                            onSaveReward = viewModel::updateWeeklyReward,
                            onUpdateResetSchedule = viewModel::updateResetSchedule,
                            onSelectTheme = viewModel::updateThemeMode,
                            onEndWeekAndCrown = viewModel::endWeekAndCrownWinner,
                            onInviteByEmail = viewModel::invitePartnerByEmail,
                            onCancelInvite = viewModel::cancelEmailInvite,
                            onRegenerateCode = viewModel::regenerateJoinCode,
                            onJoinDifferentHousehold = viewModel::joinDifferentHousehold,
                            onRemovePartner = viewModel::removePartner,
                            onLeaveHousehold = viewModel::leaveHousehold,
                            onShowMessage = viewModel::postMessage,
                            onSignOut = { signOut(credentialManager, scope) }
                        )
                    }
                }
            }
        }
    }

    if (showConfirmEndWeek) {
        val snap = uiState.currentWeekSnapshot
        val settings = uiState.settings
        AlertDialog(
            onDismissRequest = { showConfirmEndWeek = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = duelColors.victoryGold
                )
            },
            title = { Text("End Week ${settings.currentWeekNumber} & Crown Winner?") },
            text = {
                Text(
                    "Finalize ${settings.partnerAName} (${snap.partnerAScore} pts) vs ${settings.partnerBName} (${snap.partnerBScore} pts), celebrate with confetti, archive this week to History, and start fresh at 0–0."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmEndWeek = false
                        viewModel.endWeekAndCrownWinner()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = duelColors.victoryGold,
                        contentColor = Color(0xFF2B1C00)
                    ),
                    modifier = Modifier.testTag("home_confirm_end_week_button")
                ) {
                    Text("Crown Winner!")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmEndWeek = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    // AI Score Confirmation / Edit Chore Bottom Sheet
    AiScoreConfirmationSheet(
        sheetState = sheetState,
        partnerAName = uiState.settings.partnerAName,
        partnerBName = uiState.settings.partnerBName,
        isSaving = isSavingChore,
        saveError = saveChoreError,
        onDismiss = viewModel::dismissSheet,
        onSaveNew = viewModel::saveNewChore,
        onUpdateExisting = viewModel::updateExistingChore,
        onDeleteExisting = viewModel::deleteChore
    )

    // Celebratory Weekly Winner Modal (with live confetti physics!)
    celebrationData?.let { data ->
        WeeklyWinnerDialog(
            data = data,
            onDismiss = viewModel::dismissCelebration
        )
    }
}

private fun tabMeta(tab: AppTab) = when (tab) {
    AppTab.BOARD -> Triple(Icons.Rounded.Home, Icons.Outlined.Home, R.string.nav_home)
    AppTab.HISTORY -> Triple(Icons.Rounded.History, Icons.Outlined.History, R.string.nav_history)
    AppTab.SETTINGS -> Triple(Icons.Rounded.Settings, Icons.Outlined.Settings, R.string.nav_settings)
}
