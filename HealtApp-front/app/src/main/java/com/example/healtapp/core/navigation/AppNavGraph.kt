package com.example.healtapp.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.BuildConfig
import com.example.healtapp.R
import com.example.healtapp.MainActivity
import com.example.healtapp.features.receptoria.ReceptoriaLinkScreen
import com.example.healtapp.features.receptoria.ReceptoriaRecipeScreen
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.ui.animation.AppNavTransitions
import com.example.healtapp.core.ui.seasonal.FestiveGarland
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.LocalSeasonalAppearance
import com.example.healtapp.core.ui.theme.screenBackgroundGradient
import kotlinx.coroutines.flow.collectLatest
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.features.actionplan.ui.ActionPlanScreen
import com.example.healtapp.features.aicoach.ui.AiAssistantScreen
import com.example.healtapp.features.activity.ui.ActivityScreen
import com.example.healtapp.features.auth.ui.ForgotPasswordScreen
import com.example.healtapp.features.auth.ui.LoginScreen
import com.example.healtapp.features.auth.ui.RegisterScreen
import com.example.healtapp.features.dashboard.ui.DashboardScreen
import com.example.healtapp.features.health.ui.HealthVitalsScreen
import com.example.healtapp.features.hydration.ui.HydrationScreen
import com.example.healtapp.features.onboarding.ui.OnboardingScreen
import com.example.healtapp.features.profile.ui.ProfileScreen
import com.example.healtapp.features.recommendations.ui.RecommendationsScreen
import com.example.healtapp.features.settings.ui.DataImportScreen
import com.example.healtapp.features.settings.ui.DataPrivacyScreen
import com.example.healtapp.features.settings.ui.IntegrationsScreen
import com.example.healtapp.features.settings.ui.ServerConnectionScreen
import com.example.healtapp.features.miband.ui.MiBandConnectionScreen
import com.example.healtapp.features.settings.ui.NotificationsScreen
import com.example.healtapp.notifications.HealthNotificationHelper
import com.example.healtapp.features.sleep.ui.SleepScreen
import com.example.healtapp.features.timeline.ui.TimelineScreen
import com.example.healtapp.features.achievements.ui.AchievementUnlockOverlay
import com.example.healtapp.features.social.ui.ClubNotificationOverlay
import com.example.healtapp.features.achievements.ui.AchievementsScreen
import com.example.healtapp.features.social.ui.FriendsScreen
import com.example.healtapp.features.social.ui.ClubsScreen
import com.example.healtapp.features.social.ui.ClubDetailScreen
import com.example.healtapp.features.social.ui.ClubDetailSection
import com.example.healtapp.features.social.ui.FriendProfileScreen
import com.example.healtapp.features.social.ui.OwnSocialProfileScreen
import com.example.healtapp.features.social.ui.OwnSocialProfileEditScreen
import com.example.healtapp.features.activity.ui.components.QaWorkoutMapPreviewScreen
import com.example.healtapp.features.cycle.ui.CycleScreen
import com.example.healtapp.features.pills.ui.PillsScreen
import com.example.healtapp.features.fasting.ui.FastingScreen
import com.example.healtapp.features.insights.ui.InfluenceFactorsScreen
import com.example.healtapp.features.weekly.ui.WeeklyReviewScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.healtapp.core.ui.components.AppBottomNavigation
import com.example.healtapp.core.ui.components.GlobalLanTunnelBanner
import com.example.healtapp.core.ui.components.GlobalPendingSyncBanner
import com.example.healtapp.features.sync.GlobalPendingSyncViewModel

@Composable
fun AppNavGraph(whiteBottomBar: Boolean) {
    val navController = rememberNavController()
    val onSelectSocialTab: (String) -> Unit = select@{ route ->
        val activeRoute = navController.currentDestination?.route ?: return@select
        val existingRoot = if (activeRoute in socialDetailRoutes) {
            (socialTabRoutes + socialDetailRoutes).firstOrNull { candidate ->
                runCatching { navController.getBackStackEntry(candidate) }.isSuccess
            }
        } else null
        val plan = planSocialTab(activeRoute, route, existingRoot) ?: return@select
        if (plan.keepExisting) {
            navController.popBackStack(plan.popRoute, inclusive = false)
        } else {
            navController.navigate(route) {
                popUpTo(plan.popRoute) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    val syncViewModel: GlobalPendingSyncViewModel = hiltViewModel()
    val pendingSyncCount by syncViewModel.pendingCount.collectAsStateWithLifecycle()
    val heldSyncCount by syncViewModel.heldCount.collectAsStateWithLifecycle()
    val ageReviewSyncCount by syncViewModel.ageReviewCount.collectAsStateWithLifecycle()
    val isSyncFlushing by syncViewModel.isFlushing.collectAsStateWithLifecycle()
    val needsTunnel by syncViewModel.needsTunnel.collectAsStateWithLifecycle()

    val activity = LocalContext.current as ComponentActivity
    val mainActivity = activity as? MainActivity
    val fallbackRecipeFlow = remember { MutableStateFlow<String?>(null) }
    val pendingRecipe by (mainActivity?.pendingReceptoriaRecipe ?: fallbackRecipeFlow).collectAsStateWithLifecycle()
    LaunchedEffect(activity.intent) {
        val route = activity.intent.getStringExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE) ?: return@LaunchedEffect
        activity.intent.removeExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE)
        val dest = when (route) {
            NavRoutes.Dashboard.route,
            NavRoutes.Activity.route,
            NavRoutes.Hydration.route,
            NavRoutes.Nutrition.route,
            NavRoutes.Recommendations.route,
            NavRoutes.Notifications.route,
            NavRoutes.WeeklyReview.route,
            NavRoutes.InfluenceFactors.route,
            NavRoutes.Pills.route,
            NavRoutes.Friends.route,
            NavRoutes.Profile.route,
            NavRoutes.DataImport.route,
            NavRoutes.ServerConnection.route -> route
            else -> null
        }
        if (dest != null && navController.currentDestination?.route != dest) {
            navController.navigate(dest) { launchSingleTop = true }
        }
    }

    LaunchedEffect(navController) {
        AppRefreshBus.sessionExpired.collectLatest {
            val loginRoute = NavRoutes.Login.route
            if (navController.currentDestination?.route == NavRoutes.ReceptoriaRecipe.route) {
                mainActivity?.retainRecipeAfterLogin(navController.currentBackStackEntry?.arguments?.getString("recipeId"))
            }
            if (navController.currentDestination?.route != loginRoute) {
                navController.navigate(loginRoute) {
                    popUpTo(navController.graph.id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    val bottomBarRoutes = AppDestinations.bottomNavItems.map { it.route }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    LaunchedEffect(pendingRecipe, currentRoute) {
        val id = pendingRecipe ?: return@LaunchedEffect
        if (currentRoute != null && currentRoute !in setOf(
            NavRoutes.Splash.route, NavRoutes.Login.route, NavRoutes.Register.route,
            NavRoutes.ForgotPassword.route, NavRoutes.RegisterSetup.route, NavRoutes.Onboarding.route
        )) {
            val same = currentRoute == NavRoutes.ReceptoriaRecipe.route &&
                navBackStackEntry?.arguments?.getString("recipeId") == id
            if (!same) navController.navigate(NavRoutes.ReceptoriaRecipe.route(id))
            mainActivity?.consumeRecipe(id)
        }
    }
    LaunchedEffect(currentRoute) {
        // QA app has a distinct package and fixed isolated backend. Never bypass login.
        if (BuildConfig.UI_AUDIT && currentRoute == NavRoutes.Dashboard.route) {
            val requested = activity.intent.getStringExtra("healthapp_ui_audit_route")
            activity.intent.removeExtra("healthapp_ui_audit_route")
            qaAuditDestination(requested)?.let { destination ->
                navController.navigate(destination) { launchSingleTop = true }
            }
        }
    }
    var hideBottomBar by remember { mutableStateOf(false) }
    var profileRootRequested by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != NavRoutes.Activity.route) hideBottomBar = false
    }

    val seasonal = LocalSeasonalAppearance.current
    val showGarland = seasonal.enabled && seasonal.garland &&
        (currentRoute in bottomBarRoutes || currentRoute in socialScreenRoutes) &&
        !(currentRoute == NavRoutes.Activity.route && hideBottomBar)
    val rootBackground = screenBackgroundGradient()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(rootBackground))
    ) {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            val showBanners = (needsTunnel || pendingSyncCount > 0) && currentRoute !in setOf(
                NavRoutes.Splash.route,
                NavRoutes.Login.route,
                NavRoutes.Register.route,
                NavRoutes.ForgotPassword.route,
                NavRoutes.Onboarding.route,
                NavRoutes.RegisterSetup.route,
            )
            if (showBanners || showGarland) {
                Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                    if (showBanners) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GlobalLanTunnelBanner(
                                visible = needsTunnel,
                                onTap = { navController.navigate(NavRoutes.ServerConnection.route) { launchSingleTop = true } },
                            )
                            GlobalPendingSyncBanner(
                                count = pendingSyncCount,
                                heldCount = heldSyncCount,
                                ageReviewCount = ageReviewSyncCount,
                                isFlushing = isSyncFlushing,
                                onTap = { syncViewModel.flushNow() },
                            )
                        }
                    }
                    if (showGarland) {
                        FestiveGarland(
                            appearance = seasonal,
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .padding(horizontal = Dimens.ScreenPadding),
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (currentRoute in bottomBarRoutes && !hideBottomBar) {
                AppBottomNavigation(
                    items = AppDestinations.bottomNavItems,
                    currentRoute = currentRoute,
                    white = whiteBottomBar,
                    onItemClick = { item ->
                        if (item.route == NavRoutes.Profile.route && currentRoute == NavRoutes.Profile.route) {
                            profileRootRequested = true
                        } else {
                            if (item.route == NavRoutes.Profile.route) profileRootRequested = true
                            navController.navigateBottomTab(item.route)
                        }
                    },
                )
            }
        },
        // Экраны получают только оставшиеся после панелей системные отступы.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        CompositionLocalProvider(
            com.example.healtapp.core.ui.components.LocalFloatingNavPadding provides
                innerPadding.calculateBottomPadding()
        ) {
        NavHost(
            navController = navController,
            startDestination = NavRoutes.Splash.route,
            modifier = Modifier
                .padding(top = innerPadding.calculateTopPadding())
                // Нижняя навигация уже закрывает область системной панели, поэтому
                // внутри экранов этот инсет не должен учитываться повторно.
                .consumeWindowInsets(innerPadding),
            enterTransition = AppNavTransitions.enterTransition,
            exitTransition = AppNavTransitions.exitTransition,
            popEnterTransition = AppNavTransitions.popEnterTransition,
            popExitTransition = AppNavTransitions.popExitTransition,
        ) {
            composable(NavRoutes.Splash.route) {
                val viewModel: SplashViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.nextRoute) {
                    val next = uiState.nextRoute ?: return@LaunchedEffect
                    navController.navigate(next) {
                        popUpTo(NavRoutes.Splash.route) { inclusive = true }
                    }
                }

                val splashGradient = screenBackgroundGradient()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(splashGradient)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.healthapp_auth_brand),
                            contentDescription = null,
                            modifier = Modifier.size(42.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "HealthApp",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Твой ассистент здоровья",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    if (uiState.isResolving) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else {
                        Text(
                            text = "Почти готово…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            composable(NavRoutes.Login.route) {
                LoginScreen(
                    onLoginSuccess = {
                        navController.navigate(NavRoutes.Dashboard.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onRegisterClick = {
                        navController.navigate(NavRoutes.Register.route)
                    },
                    onForgotPassword = {
                        navController.navigate(NavRoutes.ForgotPassword.route)
                    },
                )
            }

            composable(NavRoutes.ForgotPassword.route) {
                ForgotPasswordScreen(
                    onBack = { navController.popBackStack() },
                )
            }

            composable(NavRoutes.Register.route) {
                RegisterScreen(
                    onRegisterSuccess = {
                        navController.navigate(NavRoutes.Dashboard.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            composable(NavRoutes.RegisterSetup.route) {
                IntegrationsScreen(
                    onBack = { navController.popBackStack() },
                    registrationMode = true,
                    onContinueToApp = {
                        navController.navigate(NavRoutes.Onboarding.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(NavRoutes.Onboarding.route) {
                OnboardingScreen(
                    onFinish = {
                        navController.navigate(NavRoutes.Dashboard.route) {
                            popUpTo(NavRoutes.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(NavRoutes.Dashboard.route) {
                DashboardScreen(
                    onOpenSleep = { navController.navigateFeature(NavRoutes.Sleep.route) },
                    onOpenHydration = { navController.navigateFeature(NavRoutes.Hydration.route) },
                    onOpenNutrition = { navController.navigateFeature(NavRoutes.Nutrition.route) },
                    onOpenActivity = { navController.navigateFeature(NavRoutes.Activity.route) },
                    onOpenTimeline = { navController.navigateFeature(NavRoutes.Timeline.route) },
                    onOpenAiAssistant = { navController.navigateFeature(NavRoutes.AiAssistant.route) },
                    onOpenHealthVitals = { navController.navigateFeature(NavRoutes.HealthVitals.route) },
                    onOpenWeeklyReview = { navController.navigateFeature(NavRoutes.WeeklyReview.route) },
                    onOpenInfluenceFactors = { navController.navigateFeature(NavRoutes.InfluenceFactors.route) },
                )
            }
            composable(NavRoutes.Profile.route) {
                ProfileScreen(
                    rootRequested = profileRootRequested,
                    onRootRequestHandled = { profileRootRequested = false },
                    onOpenDataPrivacy = { navController.navigateFeature(NavRoutes.DataPrivacy.route) },
                    onOpenIntegrations = { navController.navigateFeature(NavRoutes.Integrations.route) },
                    onOpenNotifications = { navController.navigateFeature(NavRoutes.Notifications.route) },
                    onOpenAchievements = { navController.navigateFeature(NavRoutes.Achievements.route) },
                    onOpenPills = { navController.navigateFeature(NavRoutes.Pills.route) },
                    onOpenCycle = { navController.navigateFeature(NavRoutes.Cycle.route) },
                    onOpenServerConnection = { navController.navigateFeature(NavRoutes.ServerConnection.route) },
                    onLogout = { AppRefreshBus.notifyLogout() },
                )
            }
            composable(NavRoutes.ServerConnection.route) {
                ServerConnectionScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.DataPrivacy.route) {
                DataPrivacyScreen(
                    onBack = { navController.popBackStack() },
                    onAccountDeleted = {
                        navController.navigate(NavRoutes.Login.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(NavRoutes.DataImport.route) {
                DataImportScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Integrations.route) {
                IntegrationsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMiBandBle = { navController.navigate(NavRoutes.MiBandBle.route) },
                    onOpenReceptoria = { navController.navigate(NavRoutes.ReceptoriaLink.route) },
                )
            }
            composable(NavRoutes.ReceptoriaLink.route) {
                ReceptoriaLinkScreen(onBack = { navController.popBackStack() },
                    onRecipe = { id -> navController.navigate(NavRoutes.ReceptoriaRecipe.route(id)) })
            }
            composable(NavRoutes.ReceptoriaRecipe.route,
                arguments = listOf(navArgument("recipeId") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("recipeId").orEmpty()
                ReceptoriaRecipeScreen(id, onBack = { navController.popBackStack() },
                    onConnect = { navController.navigate(NavRoutes.ReceptoriaLink.route) { launchSingleTop = true } })
            }
            composable(NavRoutes.MiBandBle.route) {
                MiBandConnectionScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.HealthVitals.route) {
                HealthVitalsScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.WeeklyReview.route) {
                WeeklyReviewScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.InfluenceFactors.route) {
                InfluenceFactorsScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Notifications.route) {
                NotificationsScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Sleep.route) {
                SleepScreen(
                    onOpenProfile = {
                        navController.navigate(NavRoutes.Profile.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(NavRoutes.Nutrition.route) {
                com.example.healtapp.features.nutrition.ui.NutritionHubScreen(
                    initialTab = 0,
                    onOpenPlanner = { navController.navigate(NavRoutes.MealPlanner.route) { launchSingleTop = true } }
                )
            }
            composable(NavRoutes.NutritionPhoto.route) {
                com.example.healtapp.features.nutrition.ui.NutritionHubScreen(
                    initialTab = 0,
                    openFoodCamera = true,
                    onOpenPlanner = { navController.navigate(NavRoutes.MealPlanner.route) { launchSingleTop = true } }
                )
            }
            composable(NavRoutes.Activity.route) {
                ActivityScreen(
                    onOpenProfile = {
                        navController.navigate(NavRoutes.Profile.route) {
                            launchSingleTop = true
                        }
                    },
                    onImmersiveChanged = { hideBottomBar = it },
                )
            }

            // оставляем вне нижней панели
            composable(NavRoutes.Hydration.route) {
                com.example.healtapp.features.nutrition.ui.NutritionHubScreen(initialTab = 2)
            }
            composable(NavRoutes.Recommendations.route) {
                RecommendationsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = NavRoutes.Timeline.route,
            ) {
                TimelineScreen(
                    onBack = { navController.popBackStack() },
                    onOpenFriend = { userId ->
                        navController.navigate(NavRoutes.FriendProfile.route(userId)) {
                            launchSingleTop = true
                        }
                    },
                    onSelectSocialTab = onSelectSocialTab,
                    whiteBottomBar = whiteBottomBar,
                    onOpenClub = { clubId ->
                        navController.navigate(NavRoutes.ClubDetail.route(clubId)) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(NavRoutes.MealPlanner.route) {
                com.example.healtapp.features.meal.ui.MealPlannerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenReceptoria = { navController.navigate(NavRoutes.ReceptoriaLink.route) { launchSingleTop = true } },
                )
            }
            composable(NavRoutes.MealPlanning.route) {
                com.example.healtapp.features.mealplanning.MealPlanningScreen(
                    onBack = { navController.popBackStack() },
                    onOpenReceptoria = { navController.navigate(NavRoutes.ReceptoriaLink.route) { launchSingleTop = true } },
                )
            }
            composable(
                route = NavRoutes.ActionPlan.route,
            ) {
                ActionPlanScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = NavRoutes.AiAssistant.route,
            ) {
                AiAssistantScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Achievements.route) {
                AchievementsScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Friends.route) {
                FriendsScreen(
                    onBack = { navController.popBackStack() },
                    onSelectSocialTab = onSelectSocialTab,
                    whiteBottomBar = whiteBottomBar,
                    onOpenFriend = { id ->
                        navController.navigate(NavRoutes.FriendProfile.route(id))
                    },
                )
            }
            if (BuildConfig.UI_AUDIT) {
                composable("qa_workout_map") {
                    QaWorkoutMapPreviewScreen(onBack = { navController.popBackStack() })
                }
            }
            composable(NavRoutes.OwnSocialProfile.route) {
                OwnSocialProfileScreen(
                    onBack = { navController.popBackStack() },
                    onSelectSocialTab = onSelectSocialTab,
                    whiteBottomBar = whiteBottomBar,
                    onEditProfile = { navController.navigateFeature(NavRoutes.OwnSocialProfileEdit.route) },
                )
            }
            composable(NavRoutes.OwnSocialProfileEdit.route) {
                OwnSocialProfileEditScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Clubs.route) {
                ClubsScreen(
                    onBack = { navController.popBackStack() },
                    onSelectSocialTab = onSelectSocialTab,
                    whiteBottomBar = whiteBottomBar,
                    onOpenClub = { id ->
                        navController.navigate(NavRoutes.ClubDetail.route(id))
                    },
                )
            }
            listOf(
                NavRoutes.ClubDetail.route to ClubDetailSection.Feed,
                NavRoutes.ClubMembers.route to ClubDetailSection.Members,
                NavRoutes.ClubSettings.route to ClubDetailSection.Settings,
            ).forEach { (route, section) ->
                composable(
                    route = route,
                    arguments = listOf(navArgument("clubId") { type = NavType.IntType }),
                ) {
                    val clubId = it.arguments?.getInt("clubId") ?: return@composable
                    // Members/settings retain the channel's scoped state while its entry exists.
                    val clubEntry = remember(it, clubId, section) {
                        if (section == ClubDetailSection.Feed) it else
                            runCatching { navController.getBackStackEntry(NavRoutes.ClubDetail.route(clubId)) }.getOrNull() ?: it
                    }
                    ClubDetailScreen(
                        clubId = clubId,
                        section = section,
                        viewModel = hiltViewModel(clubEntry),
                        onBack = { navController.popBackStack() },
                        onSelectSocialTab = onSelectSocialTab,
                        whiteBottomBar = whiteBottomBar,
                        onOpenMembers = {
                            navController.navigate(NavRoutes.ClubMembers.route(clubId)) { launchSingleTop = true }
                        },
                        onOpenSettings = {
                            navController.navigate(NavRoutes.ClubSettings.route(clubId)) { launchSingleTop = true }
                        },
                        onOpenMember = { userId ->
                            navController.navigate(NavRoutes.FriendProfile.route(userId)) { launchSingleTop = true }
                        },
                    )
                }
            }
            composable(NavRoutes.Cycle.route) {
                CycleScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Pills.route) {
                PillsScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoutes.Fasting.route) {
                FastingScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = NavRoutes.FriendProfile.route,
                arguments = listOf(navArgument("userId") { type = NavType.IntType }),
            ) {
                FriendProfileScreen(
                    onBack = { navController.popBackStack() },
                    onSelectSocialTab = onSelectSocialTab,
                    whiteBottomBar = whiteBottomBar,
                )
            }
        }
    }

        }
        AchievementUnlockOverlay(currentRoute = currentRoute)
        ClubNotificationOverlay(currentRoute = currentRoute)
    }
}
