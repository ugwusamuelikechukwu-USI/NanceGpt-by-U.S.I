package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOutUser
import com.example.ui.navigation.NanceRoutes
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianSurface
import com.example.viewmodel.NanceViewModel
import kotlinx.coroutines.CoroutineScope

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    viewModel: NanceViewModel,
    authScope: CoroutineScope,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: NanceRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbar.collectAsStateWithLifecycle()
    val pendingTool by viewModel.pendingTool.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val topItems = remember {
        listOf(
            TopNavItem(NanceRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
            TopNavItem(NanceRoutes.NANCY, "Nancy", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
            TopNavItem(NanceRoutes.CREATE, "Create", Icons.Filled.Palette, Icons.Outlined.Palette),
            TopNavItem(NanceRoutes.HUB, "Hub", Icons.Filled.Apps, Icons.Outlined.Apps),
        )
    }

    val isVoiceLive = currentRoute == NanceRoutes.VOICE_LIVE
    val isTopLevel = topItems.any { it.route == currentRoute }
    val routeTitle = when (currentRoute) {
        NanceRoutes.HOME -> "NANCEGPT"
        NanceRoutes.NANCY -> "Nancy"
        NanceRoutes.VOICE_LIVE -> "Live Voice"
        NanceRoutes.CREATE -> "Create Studio"
        NanceRoutes.HUB -> "Workspaces"
        NanceRoutes.CLASSROOM -> "Classroom"
        NanceRoutes.RESEARCH -> "Research"
        NanceRoutes.CODE -> "Code Builder"
        NanceRoutes.BUSINESS -> "Business"
        NanceRoutes.TASKS -> "Tasks"
        NanceRoutes.DEVICES -> "Devices"
        NanceRoutes.RECEPTION -> "Reception"
        NanceRoutes.AVATAR -> "Avatar & Memory"
        NanceRoutes.ADMIN -> "Admin Routes"
        else -> "NANCEGPT"
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(NanceRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && !isVoiceLive) {
                NavigationRail(
                    containerColor = DeepCharcoal,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    topItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTop(item.route) },
                            icon = {
                                Icon(
                                    if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MidnightBlack,
                contentWindowInsets = if (isVoiceLive) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!isVoiceLive) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = routeTitle,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (currentRoute == NanceRoutes.HOME) MetallicGold else MaterialTheme.colorScheme.onBackground,
                                )
                            },
                            navigationIcon = {
                                if (!isTopLevel) {
                                    IconButton(onClick = { navController.popBackStack() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MetallicGold)
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = DeepCharcoal,
                            ),
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !isVoiceLive) {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            topItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTop(item.route) },
                                    icon = {
                                        Icon(
                                            if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MetallicGold,
                                        selectedTextColor = MetallicGold,
                                        indicatorColor = MetallicGold.copy(alpha = 0.16f),
                                        unselectedIconColor = MutedText,
                                        unselectedTextColor = MutedText,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isVoiceLive) androidx.compose.foundation.layout.PaddingValues() else innerPadding),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = NanceRoutes.HOME,
                    ) {
                        composable(NanceRoutes.HOME) {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                                onOpenConversation = { convId ->
                                    viewModel.selectConversation(convId)
                                    navController.navigate(NanceRoutes.NANCY) { launchSingleTop = true }
                                },
                            )
                        }
                        composable(NanceRoutes.NANCY) {
                            NancyChatScreen(
                                viewModel = viewModel,
                                onOpenLiveVoice = {
                                    navController.navigate(NanceRoutes.VOICE_LIVE) { launchSingleTop = true }
                                },
                            )
                        }
                        composable(NanceRoutes.VOICE_LIVE) {
                            BackHandler {
                                viewModel.endLiveVoiceSession()
                                navController.popBackStack()
                            }
                            VoiceLiveScreen(
                                viewModel = viewModel,
                                onClose = { navController.popBackStack() },
                            )
                        }
                        composable(NanceRoutes.CREATE) {
                            CreateStudioScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.HUB) {
                            HubScreen(
                                isAdmin = viewModel.isAuthorizedAdmin,
                                onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                            )
                        }
                        composable(NanceRoutes.CLASSROOM) {
                            BackHandler { navController.popBackStack() }
                            ClassroomScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.RESEARCH) {
                            BackHandler { navController.popBackStack() }
                            ResearchScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.CODE) {
                            BackHandler { navController.popBackStack() }
                            CodeBuilderScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.TASKS) {
                            BackHandler { navController.popBackStack() }
                            TasksScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.BUSINESS) {
                            BackHandler { navController.popBackStack() }
                            BusinessScreen()
                        }
                        composable(NanceRoutes.DEVICES) {
                            BackHandler { navController.popBackStack() }
                            DevicesScreen(viewModel = viewModel)
                        }
                        composable(NanceRoutes.RECEPTION) {
                            BackHandler { navController.popBackStack() }
                            ReceptionScreen(onOpenChat = { navController.navigate(NanceRoutes.NANCY) })
                        }
                        composable(NanceRoutes.AVATAR) {
                            BackHandler { navController.popBackStack() }
                            AvatarSettingsScreen(
                                viewModel = viewModel,
                                onSignOut = {
                                    signOutUser(credentialManager, authScope, onSignedOut)
                                },
                            )
                        }
                        composable(NanceRoutes.ADMIN) {
                            BackHandler { navController.popBackStack() }
                            if (viewModel.isAuthorizedAdmin) {
                                AdminRoutesScreen(viewModel = viewModel)
                            } else {
                                Text(
                                    "Admin access required.",
                                    modifier = Modifier.padding(24.dp),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog for consequential tool actions
    val tool = pendingTool
    if (tool != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingTool() },
            containerColor = ObsidianSurface,
            title = { Text("Confirm Tool Action (${tool.toolName})") },
            text = { Text(tool.summary) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingTool() }) {
                    Text("Confirm & Log", color = MetallicGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingTool() }) {
                    Text("Cancel")
                }
            },
        )
    }
}
