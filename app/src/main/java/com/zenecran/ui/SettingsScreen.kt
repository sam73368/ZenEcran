package com.zenecran.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.CaptureRepo
import com.zenecran.data.Store
import com.zenecran.data.fmtMin
import com.zenecran.update.Updater
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(vm: MainViewModel) {
    var page by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = page.isNotEmpty()) { page = "" }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            if (targetState.isNotEmpty()) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith fadeOut()
            else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
        },
        label = "settings",
    ) { p ->
        val back = { page = "" }
        when (p) {
            "goal" -> GoalPage(vm, back)
            "home" -> HomeCardsPage(vm, back)
            "overlay" -> OverlayPage(vm, back)
            "extra" -> ExtraPage(vm, back)
            "warn" -> WarnPage(vm, back)
            "focus" -> FocusPage(vm, back)
            "pause" -> PausePage(vm, back)
            "appearance" -> AppearancePage(vm, back)
            "strict" -> StrictPage(vm, back)
            "captures" -> CapturesPage(vm, back)
            "privacy" -> PrivacyPage(back)
            else -> SettingsHome(vm) { page = it }
        }
    }
}

// ============================================================================  page principale

@Composable
private fun SettingsHome(vm: MainViewModel, open: (String) -> Unit) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    val strictUntil = if (cfg.isStrict()) SimpleDateFormat("EEE d MMM HH:mm", Locale.FRENCH).format(Date(cfg.strictUntil)) else null

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageHeader("Réglages") }
        item { StatusCard(ui, alwaysShow = true) }
        item { UpdateCard(vm, onlyWhenAvailable = false) }

        item { SectionTitle("Général") }
        item {
            ZenCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingRow("Objectif quotidien", "Pour l'anneau et le graphique", Icons.Rounded.Flag, Z.teal, fmtMin(cfg.goalMin), onClick = { open("goal") })
                SettingRow("Page d'accueil", "Cartes affichées, nombre d'applis", Icons.Rounded.Dashboard, Z.violet, "${cfg.homeCards.size}/4", onClick = { open("home") })
            }
        }

        item { SectionTitle("Blocage") }
        item {
            ZenCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingRow("Écran de blocage", "Style, message, citations, fermeture", Icons.Rounded.Shield, Z.red, if (cfg.overlayStyle == "minimal") "Minimal" else "Complet", onClick = { open("overlay") })
                SettingRow("Bouton « + minutes »", "Attente, durée, nombre par jour", Icons.Rounded.AddAlarm, Z.amber, if (cfg.extMax == 0) "Désactivé" else "+${cfg.extMinutes} ×${cfg.extMax}", onClick = { open("extra") })
                SettingRow("Avertissements", "Prévenir avant la fin d'une limite", Icons.Rounded.NotificationsActive, Z.teal, if (cfg.warnMin == 0) "Non" else "${cfg.warnMin} min avant", onClick = { open("warn") })
                SettingRow("Concentration", "Durée par défaut, applis bloquées", Icons.Rounded.Bolt, Z.violet, fmtMin(cfg.focusDefaultMin), onClick = { open("focus") })
                SettingRow(
                    "Pause d'urgence", "Contourner tous les blocages un moment", Icons.Rounded.PauseCircle, Z.amber,
                    when {
                        cfg.pauseMaxPerDay == 0 -> "Désactivée"
                        cfg.pauseMaxPerDay >= 99 -> "Illimitée"
                        else -> "${cfg.pauseMaxPerDay}/jour"
                    },
                    onClick = { open("pause") },
                )
            }
        }

        item { SectionTitle("Apparence et sécurité") }
        item {
            ZenCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingRow("Thème", "Couleur, noir AMOLED, taille du texte", Icons.Rounded.Palette, Z.teal, Z.accentNames[cfg.accent.coerceIn(0, Z.accentNames.size - 1)], onClick = { open("appearance") })
                SettingRow("Mode engagement", "Verrouiller tes règles pour un temps", Icons.Rounded.Lock, Z.amber, if (strictUntil != null) "jusqu'à $strictUntil" else "Désactivé", onClick = { open("strict") })
            }
        }

        item { SectionTitle("Outils") }
        item {
            ZenCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                SettingRow("Bulle de capture 📸", "Bloquer un écran précis, captures récentes", Icons.Rounded.CameraAlt, Z.amber, if (cfg.captureMode) "affichée" else null, onClick = { open("captures") })
                SettingRow("Confidentialité", "Ce que l'appli fait (et ne fait pas)", Icons.Rounded.PrivacyTip, Z.textLo, onClick = { open("privacy") })
            }
        }
        item {
            Text(
                "Zen Écran 1.${Updater.currentBuild}", color = Z.textLo, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

// ============================================================================  gabarit de sous-page

@Composable
private fun SubPage(title: String, subtitle: String?, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                IconButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", tint = Z.textHi)
                }
                PageHeader(title, subtitle)
            }
        }
        content()
    }
}

private fun LazyListScope.card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    item { ZenCard(content = content) }
}

// ============================================================================  sous-pages

@Composable
private fun GoalPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    SubPage("Objectif quotidien", "Le temps d'écran total que tu vises chaque jour.", onBack) {
        card {
            DurationPicker(cfg.goalMin, { vm.setGoal(it) }, min = 30, max = 720, step = 15, presets = listOf(60, 90, 120, 180, 240))
        }
    }
}

@Composable
private fun HomeCardsPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    fun toggle(k: String, on: Boolean) = vm.set { it.copy(homeCards = if (on) it.homeCards + k else it.homeCards - k) }
    SubPage("Page d'accueil", "Choisis ce qui s'affiche sous l'anneau.", onBack) {
        card {
            SwitchRow("Tuiles du jour", "Blocages, applis limitées, prochaine plage", "stats" in cfg.homeCards) { toggle("stats", it) }
            SwitchRow("Concentration", "Lancer un blocage en un tap", "focus" in cfg.homeCards) { toggle("focus", it) }
            SwitchRow("Graphique 7 jours", null, "week" in cfg.homeCards) { toggle("week", it) }
            SwitchRow("Applis les plus utilisées", null, "top" in cfg.homeCards) { toggle("top", it) }
        }
        card {
            FieldLabel("Nombre d'applis dans le classement")
            ChoiceChips(listOf("3" to 3, "5" to 5, "8" to 8, "10" to 10), cfg.topCount) { n -> vm.set { it.copy(topCount = n) } }
        }
    }
}

@Composable
private fun OverlayPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    SubPage("Écran de blocage", "Ce que tu vois quand une appli est bloquée.", onBack) {
        card {
            FieldLabel("Style")
            ChoiceChips(listOf("Complet (animé, citation)" to "full", "Minimal (sobre)" to "minimal"), cfg.overlayStyle) { s -> vm.set { it.copy(overlayStyle = s) } }
            Spacer(Modifier.height(6.dp))
            SwitchRow("Citations", "Une phrase pour te faire réfléchir", cfg.quotes, enabled = cfg.overlayStyle == "full") { on -> vm.set { it.copy(quotes = on) } }
            FieldLabel("Ton message (remplace les citations)")
            OutlinedTextField(
                value = cfg.quote, onValueChange = { vm.setQuote(it) }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ex. Va plutôt marcher 10 minutes") }, shape = RoundedCornerShape(16.dp), maxLines = 3,
            )
            FieldLabel("Fermeture automatique")
            ChoiceChips(listOf("15 s" to 15, "30 s" to 30, "45 s" to 45, "1 min" to 60, "2 min" to 120), cfg.overlayCloseSec) { s -> vm.set { it.copy(overlayCloseSec = s) } }
        }
    }
}

@Composable
private fun ExtraPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val locked = cfg.isStrict()
    SubPage("Bouton « + minutes »", "Quand une limite est atteinte, il permet un petit délai supplémentaire.", onBack) {
        if (locked) item { Pill("🔒 Verrouillé par le mode engagement", Z.amber.copy(alpha = 0.15f), Z.amber) }
        card {
            FieldLabel("Attente avant de pouvoir l'utiliser")
            ChoiceChips(listOf("Aucune" to 0, "15 s" to 15, "30 s" to 30, "1 min" to 60, "2 min" to 120), cfg.extWaitSec, !locked) { vm.setExt(waitSec = it) }
            FieldLabel("Minutes accordées")
            ChoiceChips(listOf("2 min" to 2, "5 min" to 5, "10 min" to 10, "15 min" to 15), cfg.extMinutes, !locked) { vm.setExt(minutes = it) }
            FieldLabel("Maximum par jour et par appli")
            ChoiceChips(listOf("Désactivé" to 0, "1" to 1, "2" to 2, "3" to 3, "5" to 5), cfg.extMax, !locked) { vm.setExt(max = it) }
        }
        item { Text("Tu peux aussi le désactiver pour une seule appli : Limites → l'appli → « + minutes ».", color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)) }
    }
}

@Composable
private fun WarnPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    SubPage("Avertissements", "Un petit message avant que la limite d'une appli soit atteinte.", onBack) {
        card {
            FieldLabel("Prévenir")
            ChoiceChips(listOf("Jamais" to 0, "2 min avant" to 2, "5 min avant" to 5, "10 min avant" to 10, "15 min avant" to 15), cfg.warnMin) { vm.setWarn(it) }
        }
        item { Text("Chaque appli peut avoir son propre réglage : Limites → l'appli.", color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)) }
    }
}

@Composable
private fun FocusPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val ui by vm.ui.collectAsState()
    var query by remember { mutableStateOf("") }
    SubPage("Concentration", "Bloquer d'un coup pendant un moment.", onBack) {
        card {
            ValueSlider(cfg.focusDefaultMin, 5, 240, 5, { fmtMin(it) }, label = "Durée proposée") { m -> vm.set { it.copy(focusDefaultMin = m) } }
            FieldLabel("Applis bloquées")
            ChoiceChips(listOf("Mes limites et horaires" to "monitored", "Applis choisies" to "custom"), cfg.focusScope) { s -> vm.set { it.copy(focusScope = s) } }
        }
        if (cfg.focusScope == "custom") {
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Rechercher (${cfg.focusPkgs.size} choisies)") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = RoundedCornerShape(16.dp),
                )
            }
            val list = ui.installed.filter { it.label.contains(query, true) }.sortedByDescending { it.pkg in cfg.focusPkgs }
            items(list, key = { it.pkg }) { app ->
                val on = app.pkg in cfg.focusPkgs
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable { vm.set { c -> c.copy(focusPkgs = if (on) c.focusPkgs - app.pkg else c.focusPkgs + app.pkg) } }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.pkg, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(app.label, color = Z.textHi, modifier = Modifier.weight(1f))
                    Checkbox(
                        checked = on,
                        onCheckedChange = { v -> vm.set { c -> c.copy(focusPkgs = if (v) c.focusPkgs + app.pkg else c.focusPkgs - app.pkg) } },
                        colors = CheckboxDefaults.colors(checkedColor = Z.teal, checkmarkColor = Z.onTeal),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    SubPage("Thème", null, onBack) {
        card {
            FieldLabel("Couleur d'accent : ${Z.accentNames[cfg.accent.coerceIn(0, Z.accentNames.size - 1)]}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Z.accents.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(c)
                            .then(if (cfg.accent == i) Modifier.border(3.dp, Z.textHi, CircleShape) else Modifier)
                            .clickable { vm.setAccent(i) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow("Noir AMOLED", "Fond noir pur, économise la batterie", cfg.amoled) { vm.setAmoled(it) }
            FieldLabel("Taille du texte")
            ChoiceChips(listOf("Compacte" to 0, "Normale" to 1, "Grande" to 2), cfg.textSize) { t -> vm.set { it.copy(textSize = t) } }
        }
    }
}

@Composable
private fun StrictPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    var choice by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    SubPage(
        "Mode engagement",
        "Pendant la durée choisie, tu ne peux plus assouplir tes règles : augmenter une limite, retirer une appli, " +
            "couper un blocage ou une plage, arrêter la concentration. Le bouton « + minutes » disparaît. Tu peux toujours être plus strict.",
        onBack,
    ) {
        card {
            if (cfg.isStrict()) {
                val until = SimpleDateFormat("EEEE d MMMM 'à' HH:mm", Locale.FRENCH).format(Date(cfg.strictUntil))
                Text("🔒 Actif jusqu'à $until", color = Z.amber, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            } else {
                FieldLabel("Durée")
                ChoiceChips(listOf("Jusqu'à minuit" to 0, "24 h" to 1, "3 jours" to 2, "7 jours" to 3), choice) { choice = it }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Z.amber, contentColor = Z.onTeal),
                ) { Text("Activer l'engagement", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = Z.card,
            title = { Text("Activer l'engagement ?") },
            text = { Text("Tu ne pourras pas l'annuler avant la fin de la durée choisie. Tes règles actuelles seront verrouillées.") },
            confirmButton = { TextButton(onClick = { vm.enableStrict(listOf(0, 24, 72, 168)[choice]); confirm = false }) { Text("Oui, je m'engage") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun CapturesPage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val ctx = LocalContext.current
    val openCap by Store.openCapture.collectAsState()
    val captures by produceState(emptyList<com.zenecran.data.Capture>(), openCap) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CaptureRepo.list(ctx) }
    }
    SubPage(
        "Bulle de capture 📸",
        "Active la bulle, va sur l'écran à bloquer, touche 📸, puis touche sur la capture la zone à bloquer. " +
            "Le blocage de contenu est en pause tant que la bulle est affichée.",
        onBack,
    ) {
        card {
            SwitchRow("Afficher la bulle", null, cfg.captureMode, icon = Icons.Rounded.CameraAlt, iconColor = Z.amber) { vm.setCaptureMode(it) }
        }
        if (captures.isNotEmpty()) {
            item { SectionTitle("Captures récentes") }
            item {
                ZenCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    captures.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Store.openCapture.value = c.id }.padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(c.pkg, size = 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.label, color = Z.textHi, fontSize = 14.sp)
                                Text("${c.activityShort} · ${CaptureRepo.when_(c)}", color = Z.textLo, fontSize = 11.sp, maxLines = 1)
                            }
                            Text("Ouvrir", color = Z.teal, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPage(onBack: () -> Unit) {
    SubPage("Confidentialité", null, onBack) {
        card {
            Text(
                "• Zen Écran n'utilise Internet que pour vérifier et télécharger ses mises à jour sur GitHub. Aucune donnée ne quitte ton téléphone.\n\n" +
                    "• Le service d'accessibilité sert uniquement à savoir quelle appli est ouverte et à repérer les écrans que tu as choisi de bloquer.\n\n" +
                    "• Les captures restent dans l'appli ; elles ne sont envoyées que si tu appuies sur « Envoyer à Claude ».\n\n" +
                    "• Limite honnête : si tu désactives le service d'accessibilité ou désinstalles l'appli, plus rien n'est bloqué. " +
                    "Pour un vrai verrou, fais garder le code de ton téléphone par quelqu'un de confiance.",
                color = Z.textLo, fontSize = 14.sp, lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun PausePage(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val locked = cfg.isStrict()
    SubPage(
        "Pause d'urgence",
        "Suspend tous les blocages pendant quelques minutes quand tu as vraiment besoin d'une appli. " +
            "Accessible depuis l'accueil et depuis l'écran de blocage.",
        onBack,
    ) {
        if (locked) item { Pill("🔒 Réglages verrouillés par le mode engagement", Z.amber.copy(alpha = 0.15f), Z.amber) }
        card {
            Button(
                onClick = { Store.openPause.value = true },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Z.amber, contentColor = Z.onTeal),
            ) { Text("Prendre une pause maintenant", fontWeight = FontWeight.SemiBold) }
        }
        card {
            FieldLabel("Nombre de pauses par jour")
            ChoiceChips(listOf("Désactivée" to 0, "1" to 1, "2" to 2, "3" to 3, "5" to 5, "Illimitée" to 99), cfg.pauseMaxPerDay, !locked) { n ->
                vm.setLoosening { it.copy(pauseMaxPerDay = n) }
            }
            FieldLabel("Durée maximum d'une pause")
            ChoiceChips(listOf("5 min" to 5, "10 min" to 10, "15 min" to 15, "30 min" to 30, "1 h" to 60), cfg.pauseMaxMin, !locked) { m ->
                vm.setLoosening { it.copy(pauseMaxMin = m) }
            }
            FieldLabel("Temps de réflexion avant de pouvoir confirmer")
            ChoiceChips(listOf("Aucun" to 0, "10 s" to 10, "20 s" to 20, "45 s" to 45, "90 s" to 90), cfg.pauseWaitSec, !locked) { w ->
                vm.setLoosening { it.copy(pauseWaitSec = w) }
            }
            Spacer(Modifier.height(6.dp))
            SwitchRow(
                "Permise pendant le mode engagement",
                "Avec un temps de réflexion doublé",
                cfg.pauseInStrict, enabled = !locked,
            ) { on -> vm.setLoosening { it.copy(pauseInStrict = on) } }
        }
    }
}
