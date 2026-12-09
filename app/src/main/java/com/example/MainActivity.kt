package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GeminiStoryboardService
import com.example.data.StoryboardRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.AuthScreen
import com.example.ui.BrainstormChatScreen
import com.example.ui.BridgesScreen
import com.example.ui.LibraryAndProjectsScreen
import com.example.ui.MixerScreen
import com.example.ui.theme.FlowWhiskStudioTheme
import com.example.viewmodel.StudioTab
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FlowWhiskStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FlowWhiskRoot()
                }
            }
        }
    }
}

@Composable
private fun FlowWhiskRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            FlowWhiskStudioShell(
                currentUserId = uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

private data class NavDestination(
    val tab: StudioTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val STUDIO_DESTINATIONS = listOf(
    NavDestination(StudioTab.MIXER, R.string.nav_mixer, Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_mixer"),
    NavDestination(StudioTab.BRIDGES, R.string.nav_bridges, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_bridges"),
    NavDestination(StudioTab.CHAT, R.string.nav_writers_room, Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_chat"),
    NavDestination(StudioTab.LIBRARY, R.string.nav_library, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_library")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlowWhiskStudioShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                StudioViewModel(
                    repository = StoryboardRepository(context.applicationContext),
                    geminiService = GeminiStoryboardService()
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allShots by viewModel.allShots.collectAsStateWithLifecycle()
    val savedStoryboardsState by viewModel.savedStoryboardsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Back gesture from secondary studio tabs returns to the primary 4-Quadrant Mixer
    BackHandler(enabled = uiState.activeTab != StudioTab.MIXER) {
        viewModel.selectTab(StudioTab.MIXER)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (uiState.activeTab) {
                                StudioTab.MIXER -> stringResource(R.string.app_name)
                                StudioTab.BRIDGES -> "In-Between Bridges"
                                StudioTab.CHAT -> "Writers' Room"
                                StudioTab.LIBRARY -> "Flow & Whisk Library"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        STUDIO_DESTINATIONS.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        STUDIO_DESTINATIONS.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.activeTab) {
                        StudioTab.MIXER -> MixerScreen(
                            state = uiState,
                            allShots = allShots,
                            resolveShot = viewModel::resolveShot,
                            onApplyLayoutRows = { rows -> viewModel.applyLayoutRows(rows) },
                            onAdjustRowColumns = viewModel::adjustRowColumnCount,
                            onAddRow = viewModel::addLayoutRow,
                            onRemoveRow = viewModel::removeLayoutRow,
                            onShuffleUnpinned = viewModel::shuffleUnpinnedQuadrants,
                            onSynthesizeAll = viewModel::synthesizeAllBridges,
                            onTogglePin = viewModel::togglePinQuadrant,
                            onCycleTake = viewModel::cycleQuadrantTake,
                            onAssignShot = viewModel::assignShotToQuadrant,
                            onOpenBridge = { bridgeIdx ->
                                viewModel.selectBridge(bridgeIdx)
                                viewModel.selectTab(StudioTab.BRIDGES)
                            },
                            onSaveProject = viewModel::saveCurrentStoryboard,
                            onExportMarkdown = viewModel::buildExportMarkdown
                        )

                        StudioTab.BRIDGES -> BridgesScreen(
                            state = uiState,
                            resolveShot = viewModel::resolveShot,
                            onSelectBridge = viewModel::selectBridge,
                            onSelectBranch = viewModel::selectBridgeBranch,
                            onCycleBlank = viewModel::cycleBlankSlot,
                            onEditBlank = viewModel::updateBlankSlotValue,
                            onEditScript = viewModel::updateBridgeScriptManually,
                            onSynthesizeBridge = viewModel::synthesizeBridge,
                            onNotifyCopied = { msg ->
                                // Surface quick feedback through snackbar via coroutine
                                viewModel.clearStatusBanner()
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )

                        StudioTab.CHAT -> BrainstormChatScreen(
                            state = uiState,
                            resolveShot = viewModel::resolveShot,
                            onSendMessage = viewModel::sendChatMessage,
                            onApplyToBridge = { bridgeIdx, reply ->
                                viewModel.applyChatReplyToBridge(bridgeIdx, reply)
                                viewModel.selectTab(StudioTab.BRIDGES)
                            }
                        )

                        StudioTab.LIBRARY -> LibraryAndProjectsScreen(
                            state = uiState,
                            allShots = allShots,
                            savedStoryboardsState = savedStoryboardsState,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            onCategoryChange = viewModel::updateCategoryFilter,
                            onOriginFilterChange = viewModel::updateOriginFilter,
                            onSearchChange = viewModel::updateSearchQuery,
                            onAssignToQuadrant = { qIdx, shotId ->
                                viewModel.assignShotToQuadrant(qIdx, shotId)
                            },
                            onImportPhotos = viewModel::importLocalPhotos,
                            onImportJsonSeed = viewModel::importJsonSeedManifest,
                            onAddCustomShot = viewModel::addCustomShotToCloud,
                            onDeleteCustomShot = viewModel::deleteCustomShot,
                            onLoadProject = viewModel::loadStoryboardProject,
                            onDeleteProject = viewModel::deleteStoryboardProject,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
