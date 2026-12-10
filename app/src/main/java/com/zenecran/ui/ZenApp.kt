package com.zenecran.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.zenecran.data.Store
import kotlinx.coroutines.delay

/** Espace en bas des listes pour que la barre flottante ne cache rien. */
val NavSpace = 110.dp

/** Marges standard des pages. */
fun pagePadding(top: androidx.compose.ui.unit.Dp = 12.dp) = PaddingValues(start = 18.dp, end = 18.dp, top = top, bottom = NavSpace)

@Composable
fun ZenApp(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snack.showSnackbar(it) } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.visible = true
        vm.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.visible = false }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            if (vm.visible) vm.refresh()
        }
    }

    val openCapture by Store.openCapture.collectAsState()
    openCapture?.let { id ->
        CaptureScreen(vm, id) { Store.openCapture.value = null }
        return
    }

    val openPause by Store.openPause.collectAsState()

    val items = listOf(
        NavItem("Accueil", Icons.Rounded.Home),
        NavItem("Limites", Icons.Rounded.Timer),
        NavItem("Horaires", Icons.Rounded.Schedule),
        NavItem("Contenu", Icons.Rounded.VideoLibrary),
        NavItem("Réglages", Icons.Rounded.Settings),
    )

    Scaffold(
        containerColor = Z.bg,
        snackbarHost = { SnackbarHost(snack, modifier = Modifier.padding(bottom = 90.dp)) },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tab",
            ) { t ->
                Box(Modifier.fillMaxSize()) {
                    when (t) {
                        0 -> HomeScreen(vm) { tab = it }
                        1 -> LimitsScreen(vm)
                        2 -> SchedulesScreen(vm)
                        3 -> FeaturesScreen(vm)
                        else -> SettingsScreen(vm)
                    }
                }
            }
            FloatingNav(items, tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
            if (openPause) PauseSheet(vm) { Store.openPause.value = false }
        }
    }
}

data class NavItem(val label: String, val icon: ImageVector)

/** Barre de navigation flottante, arrondie, avec la pastille de l'onglet actif. */
@Composable
private fun FloatingNav(items: List<NavItem>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(Z.card)
                .border(1.dp, Z.line, RoundedCornerShape(30.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEachIndexed { i, it ->
                val sel = i == selected
                val w by animateDpAsState(if (sel) 54.dp else 40.dp, label = "pill")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .height(32.dp)
                            .size(width = w, height = 32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Z.teal.copy(alpha = 0.18f) else Z.card),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(it.icon, contentDescription = it.label, tint = if (sel) Z.teal else Z.textLo, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        it.label, fontSize = 11.sp, maxLines = 1,
                        color = if (sel) Z.teal else Z.textLo,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
