package com.mushka.aether.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.mushka.aether.App
import com.mushka.aether.back
import com.mushka.aether.media.ExerciseMediaView

/** Every exercise in the plan, sorted by name; tap one to see its demo. Back from a demo returns to the list, then home. */
@Composable
fun ExercisesScreen(nav: NavHostController) {
    val exercises = rememberFlow(Unit, emptyList()) { App.dao.exercises() }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = exercises.firstOrNull { it.id == selectedId }
    BackHandler(selected != null) { selectedId = null }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.CenterStart) {
                IconButton({ if (selected != null) selectedId = null else nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Exercises", Modifier.align(Alignment.Center), fontFamily = Cinzel, fontSize = 16.sp, letterSpacing = 3.sp, color = Palette.Secondary)
            }
            if (selected == null) {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    items(exercises, key = { it.id }) { e ->
                        Card(Modifier.clickable { selectedId = e.id }) {
                            Text(e.name, Modifier.fillMaxWidth().padding(16.dp), fontSize = 18.sp, color = Palette.Text)
                        }
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(14.dp))
                    ToneDownedMedia { ExerciseMediaView(selected) }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        selected.name.uppercase(), style = MaterialTheme.typography.headlineMedium, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp, textAlign = TextAlign.Center, color = Palette.Text,
                    )
                    Spacer(Modifier.height(12.dp))
                    GoldLine(40.dp)
                }
            }
        }
    }
}
