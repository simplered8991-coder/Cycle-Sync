package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.CycleRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOut
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.LogEntrySheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PrivacyAndSharingScreen
import com.example.ui.theme.CycleSyncTheme
import com.example.ui.viewmodel.CycleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_CALENDAR = "calendar"
const val ROUTE_SHARING = "sharing"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val CycleNavTabs = listOf(
    NavTab(
        route = ROUTE_DASHBOARD,
        label = "Dashboard",
        selectedIcon = Icons.Rounded.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_dashboard"
    ),
    NavTab(
        route = ROUTE_CALENDAR,
        label = "Calendar",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_calendar"
    ),
    NavTab(
        route = ROUTE_SHARING,
        label = "Privacy",
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_sharing"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CycleSyncTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            CycleSyncMainShell(
                currentUserId = user.uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "CycleSync User",
                email = user.email
            )
        }
    }
}

@Composable
private fun CycleSyncMainShell(
    currentUserId: String,
    displayName: String,
    email: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CycleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CycleViewModel(
                    repository = CycleRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    var loggingDateKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    // Clear modal if auth switches
    DisposableEffect(currentUserId) {
        onDispose { loggingDateKey = null }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        CycleNavTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CycleNavTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = uiState) {
                        UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Syncing securely...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Unable to load cycle data",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_DASHBOARD
                            ) {
                                composable(ROUTE_DASHBOARD) {
                                    DashboardScreen(
                                        data = data,
                                        displayName = displayName,
                                        isBusy = isBusy,
                                        onOpenLogSheet = { dateKey ->
                                            viewModel.selectDate(dateKey)
                                            loggingDateKey = dateKey
                                        },
                                        onDeleteLog = { dateKey -> viewModel.deleteDailyLog(dateKey) },
                                        onSaveBaseline = { name, cycleLen, periodLen, lastStart ->
                                            viewModel.saveCycleProfile(name, cycleLen, periodLen, lastStart)
                                        },
                                        onSwitchRole = { role ->
                                            viewModel.switchRole(role, data.partnerCycle?.ownerUid)
                                        },
                                        onClaimInviteCode = { code -> viewModel.claimInviteCode(code) },
                                        onNavigateToSharing = {
                                            navController.navigate(ROUTE_SHARING) {
                                                popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    )
                                }

                                composable(ROUTE_CALENDAR) {
                                    CalendarScreen(
                                        data = data,
                                        selectedDateKey = selectedDateKey,
                                        onSelectDate = { viewModel.selectDate(it) },
                                        onOpenLogSheet = { dateKey -> loggingDateKey = dateKey }
                                    )
                                }

                                composable(ROUTE_SHARING) {
                                    PrivacyAndSharingScreen(
                                        data = data,
                                        userEmail = email,
                                        isBusy = isBusy,
                                        onSwitchRole = { role ->
                                            viewModel.switchRole(role, data.partnerCycle?.ownerUid)
                                        },
                                        onGenerateInvite = { profile -> viewModel.generateInviteCode(profile) },
                                        onRevokePartner = { profile -> viewModel.revokePartner(profile) },
                                        onClaimInvite = { code -> viewModel.claimInviteCode(code) },
                                        onUpdatePrivacy = { profile, pred, sym, mood, notes ->
                                            viewModel.updatePrivacySettings(profile, pred, sym, mood, notes)
                                        },
                                        onSaveBaseline = { name, cycleLen, periodLen, lastStart ->
                                            viewModel.saveCycleProfile(name, cycleLen, periodLen, lastStart)
                                        },
                                        onNotifyCopied = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Invite code copied to clipboard")
                                            }
                                        },
                                        onSignOut = {
                                            signOut(credentialManager, scope)
                                        }
                                    )
                                }
                            }

                            val activeSheetDate = loggingDateKey
                            val ownerCycle = data.ownerCycle
                            if (activeSheetDate != null && ownerCycle != null && data.activeRole == UserRole.OWNER) {
                                val existingLog = data.ownerLogs.firstOrNull { it.dateKey == activeSheetDate }
                                LogEntrySheet(
                                    dateKey = activeSheetDate,
                                    existingLog = existingLog,
                                    shareNotesEnabled = ownerCycle.shareNotes,
                                    isBusy = isBusy,
                                    onDismiss = { loggingDateKey = null },
                                    onSave = { flow, symptoms, mood, energy, pain, privNote, partNote, markStart ->
                                        viewModel.saveDailyLog(
                                            cycleProfile = ownerCycle,
                                            dateKey = activeSheetDate,
                                            periodFlow = flow,
                                            symptoms = symptoms,
                                            mood = mood,
                                            energyLevel = energy,
                                            painLevel = pain,
                                            privateNote = privNote,
                                            partnerNote = partNote,
                                            markAsCycleStart = markStart,
                                            onDone = { loggingDateKey = null }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
