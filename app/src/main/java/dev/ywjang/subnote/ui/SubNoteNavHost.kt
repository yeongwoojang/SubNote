package dev.ywjang.subnote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.ywjang.subnote.SubNoteApplication
import dev.ywjang.subnote.ui.edit.SubscriptionEditRoute
import dev.ywjang.subnote.ui.edit.SubscriptionEditViewModel
import dev.ywjang.subnote.ui.list.SubscriptionListRoute
import dev.ywjang.subnote.ui.list.SubscriptionListViewModel
import dev.ywjang.subnote.ui.settings.ReminderSettingsRoute
import dev.ywjang.subnote.ui.settings.ReminderSettingsViewModel

private const val ROUTE_LIST = "list"
private const val ROUTE_SETTINGS = "settings"
private const val ARG_ID = "id"
private const val NO_ID = -1L
private const val ROUTE_EDIT = "edit?$ARG_ID={$ARG_ID}"

private fun editRoute(id: Long?) = "edit?$ARG_ID=${id ?: NO_ID}"

@Composable
fun SubNoteNavHost() {
    val navController = rememberNavController()
    val container = (LocalContext.current.applicationContext as SubNoteApplication).container

    NavHost(navController = navController, startDestination = ROUTE_LIST) {
        composable(ROUTE_LIST) {
            SubscriptionListRoute(
                viewModel = viewModel {
                    SubscriptionListViewModel(container.subscriptionRepository, container.reminderStore, container.clock)
                },
                onAdd = { navController.navigate(editRoute(null)) },
                onOpen = { navController.navigate(editRoute(it)) },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
            )
        }
        composable(ROUTE_SETTINGS) {
            ReminderSettingsRoute(
                viewModel = viewModel { ReminderSettingsViewModel(container.reminderCoordinator) },
                onBack = { navController.popBackStack(ROUTE_LIST, inclusive = false) },
            )
        }
        composable(
            route = ROUTE_EDIT,
            arguments = listOf(
                navArgument(ARG_ID) {
                    type = NavType.LongType
                    defaultValue = NO_ID
                },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong(ARG_ID)?.takeIf { it != NO_ID }
            SubscriptionEditRoute(
                viewModel = viewModel {
                    SubscriptionEditViewModel(
                        repository = container.subscriptionRepository,
                        catalog = container.serviceCatalog,
                        clock = container.clock,
                        subscriptionId = id,
                    )
                },
                onClose = { navController.popBackStack(ROUTE_LIST, inclusive = false) },
            )
        }
    }
}
