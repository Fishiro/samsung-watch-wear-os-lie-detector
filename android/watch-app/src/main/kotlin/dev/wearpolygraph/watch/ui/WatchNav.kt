package dev.wearpolygraph.watch.ui

import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import dev.wearpolygraph.watch.AppGraph

object Routes {
    const val HOME = "home"
    const val NEW_SESSION = "new_session"
    const val SESSION = "session"
    const val STOP_CONFIRM = "stop_confirm"
    const val DIAGNOSTICS = "diagnostics"
    const val HISTORY = "history"
}

@Composable
fun WatchNav(graph: AppGraph, missingPermissions: List<String>, onRequestPermissions: () -> Unit) {
    val nav = rememberSwipeDismissableNavController()
    MaterialTheme {
        AppScaffold {
            SwipeDismissableNavHost(navController = nav, startDestination = Routes.HOME) {
                composable(Routes.HOME) {
                    HomeScreen(graph, missingPermissions, onRequestPermissions) { nav.navigate(it) }
                }
                composable(Routes.NEW_SESSION) {
                    NewSessionScreen(graph, missingPermissions.isEmpty()) {
                        nav.navigate(Routes.SESSION) { popUpTo(Routes.HOME) }
                    }
                }
                composable(Routes.SESSION) {
                    SessionScreen(graph, onStop = { nav.navigate(Routes.STOP_CONFIRM) }, onFinished = { nav.popBackStack(Routes.HOME, false) })
                }
                composable(Routes.STOP_CONFIRM) {
                    StopConfirmScreen(graph, onCancel = { nav.popBackStack() }, onStopped = { nav.popBackStack(Routes.HOME, false) })
                }
                composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(graph) }
                composable(Routes.HISTORY) { HistoryScreen(graph) }
            }
        }
    }
}
