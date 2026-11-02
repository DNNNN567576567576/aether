package com.mushka.aether

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mushka.aether.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WorkoutTheme { AppNav() } }
    }
}

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    // After the app was closed or the phone restarted, go straight back into an unfinished workout (once per launch).
    var resumeChecked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!resumeChecked) {
            resumeChecked = true
            if (App.dao.activeSessionNow() != null) nav.navigate("workout")
        }
    }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    androidx.compose.foundation.layout.Box {
        NavHost(
            nav, "home",
            enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None },
        ) {
            composable("home") { HomeScreen(nav) }
            composable("workout") { WorkoutScreen(nav) }
        }
        // screens change in big pixel blocks: a cover of blocks is there on the first frame and dissolves away
        if (route != null) PixelDissolve(route)
    }
}

fun NavHostController.back() { if (previousBackStackEntry != null) popBackStack() }
