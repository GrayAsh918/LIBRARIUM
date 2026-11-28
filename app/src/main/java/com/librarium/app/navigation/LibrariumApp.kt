package com.librarium.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.feature.bookdetail.WorkDetailScreen
import com.librarium.app.feature.bookedit.WorkEditScreen
import com.librarium.app.feature.catalog.CatalogueScreen
import com.librarium.app.feature.grouping.GroupDetailScreen
import com.librarium.app.feature.grouping.GroupEditScreen
import com.librarium.app.feature.home.HomeScreen
import com.librarium.app.feature.library.LibraryScreen
import com.librarium.app.feature.reading.ReadingScreen
import com.librarium.app.feature.settings.SettingsScreen
import com.librarium.app.feature.statistics.StatisticsScreen

@Composable
fun LibrariumApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = topLevelDestinations.any { destination ->
        currentDestination?.hierarchy?.any { it.route == destination.route } == true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                LibrariumBottomBar(
                    currentRoute = currentDestination?.route,
                    onNavigate = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LibrariumNavHost(navController = navController)
        }
    }
}

@Composable
private fun LibrariumBottomBar(
    currentRoute: String?,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    val colors = LocalLibrariumColors.current
    NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
        topLevelDestinations.forEach { destination ->
            NavigationBarItem(
                selected = currentRoute == destination.route,
                onClick = { onNavigate(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.labelRes)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.accent,
                    selectedTextColor = colors.ink,
                    indicatorColor = colors.accentSoft,
                    unselectedIconColor = colors.inkSecondary,
                    unselectedTextColor = colors.inkSecondary,
                ),
            )
        }
    }
}


@Composable
private fun LibrariumNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenReading = { navController.navigate(Routes.readingRecord(it)) },
                onOpenWork = { navController.navigate(Routes.workDetail(it)) },
                onAddWork = { navController.navigate(Routes.workEdit(null)) },
                onOpenCatalog = { navController.navigate(Routes.CATALOG) },
            )
        }
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpenWork = { navController.navigate(Routes.workDetail(it)) },
                onOpenSeries = { navController.navigate(Routes.seriesDetail(it)) },
                onOpenCollection = { navController.navigate(Routes.collectionDetail(it)) },
                onAddWork = { navController.navigate(Routes.workEdit(null)) },
                onAddSeries = { navController.navigate(Routes.seriesEdit(null)) },
                onAddCollection = { navController.navigate(Routes.collectionEdit(null)) },
                onOpenCatalog = { navController.navigate(Routes.CATALOG) },
            )
        }
        composable(Routes.STATISTICS) { StatisticsScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }

        composable(
            route = Routes.WORK_DETAIL,
            arguments = listOf(navArgument("workId") { type = NavType.StringType }),
        ) { entry ->
            val workId = entry.arguments?.getString("workId").orEmpty()
            WorkDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.workEdit(workId)) },
                onOpenReading = { navController.navigate(Routes.readingRecord(it)) },
                onOpenSeries = { navController.navigate(Routes.seriesDetail(it)) },
                onOpenCollection = { navController.navigate(Routes.collectionDetail(it)) },
            )
        }

        composable(
            route = Routes.WORK_EDIT,
            arguments = listOf(navArgument("workId") { type = NavType.StringType; defaultValue = "" }),
        ) {
            WorkEditScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.READING_RECORD,
            arguments = listOf(navArgument("recordId") { type = NavType.StringType }),
        ) {
            ReadingScreen(onBack = { navController.popBackStack() })
        }


        composable(
            route = Routes.SERIES_DETAIL,
            arguments = listOf(navArgument("seriesId") { type = NavType.StringType }),
        ) { entry ->
            GroupDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = {
                    navController.navigate(Routes.seriesEdit(entry.arguments?.getString("seriesId")))
                },
                onOpenWork = { navController.navigate(Routes.workDetail(it)) },
            )
        }

        composable(
            route = Routes.COLLECTION_DETAIL,
            arguments = listOf(navArgument("collectionId") { type = NavType.StringType }),
        ) { entry ->
            GroupDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = {
                    navController.navigate(Routes.collectionEdit(entry.arguments?.getString("collectionId")))
                },
                onOpenWork = { navController.navigate(Routes.workDetail(it)) },
            )
        }

        composable(
            route = Routes.SERIES_EDIT,
            arguments = listOf(navArgument("seriesId") { type = NavType.StringType; defaultValue = "" }),
        ) {
            GroupEditScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.COLLECTION_EDIT,
            arguments = listOf(navArgument("collectionId") { type = NavType.StringType; defaultValue = "" }),
        ) {
            GroupEditScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable(Routes.CATALOG) {
            CatalogueScreen(
                onBack = { navController.popBackStack() },
                onImported = { workId ->
                    navController.navigate(Routes.workDetail(workId)) {
                        popUpTo(Routes.CATALOG) { inclusive = true }
                    }
                },
                onAddManually = {
                    navController.navigate(Routes.workEdit(null)) {
                        popUpTo(Routes.CATALOG) { inclusive = true }
                    }
                },
            )
        }
    }
}
