package com.mushka.aether

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mushka.aether.media.ExerciseAnimations
import com.mushka.aether.media.FigureDemo
import com.mushka.aether.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Debug builds only: `adb shell am start -n com.mushka.aether/.MainActivity --es demo lateral-raise` previews a demo.
        val demo = if (BuildConfig.DEBUG) intent.getStringExtra("demo") else null
        setContent { WorkoutTheme { if (demo != null) DemoPreview(demo) else AppNav() } }
    }
}

@Composable
private fun DemoPreview(id: String) {
    Column(Modifier.fillMaxSize().background(Palette.Bg).padding(20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        ToneDownedMedia {
            val anim = ExerciseAnimations[id]
            if (anim != null) FigureDemo(anim, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            else Text("No figure for \"$id\"", Modifier.padding(40.dp), color = Palette.Text)
        }
        Spacer(Modifier.height(24.dp))
        Text(id.replace('-', ' ').uppercase(), fontFamily = Cinzel, fontSize = 26.sp, letterSpacing = 3.sp, color = Palette.Text)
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
    NavHost(
        nav, "home",
        enterTransition = { fadeIn(tween(300)) }, exitTransition = { fadeOut(tween(300)) },
        popEnterTransition = { fadeIn(tween(300)) }, popExitTransition = { fadeOut(tween(300)) },
    ) {
        composable("home") { HomeScreen(nav) }
        composable("workout") { WorkoutScreen(nav) }
        composable("warmup") { WarmupScreen(nav) }
        composable("exercises") { ExercisesScreen(nav) }
    }
}

fun NavHostController.back() { if (previousBackStackEntry != null) popBackStack() }
