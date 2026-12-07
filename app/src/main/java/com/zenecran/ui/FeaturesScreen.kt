package com.zenecran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.CustomRule
import com.zenecran.data.FeatureDef
import com.zenecran.data.InstalledApp
import com.zenecran.data.Presets
import com.zenecran.data.RuleConfig
import com.zenecran.data.Store
import com.zenecran.data.daysSummary
import com.zenecran.data.fmtClock
import com.zenecran.data.fmtMin

private fun budgetText(b: Int) = if (b == 0) "Bloqué" else "$b min/jour"

private fun destText(rc: RuleConfig) = when (rc.action) {
    "back" -> "→ Retour"
    "leave" -> "→ Quitter l'appli"
    "click" -> "→ « ${rc.targetName ?: "bouton"} »"
    else -> "→ Accueil de l'appli"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturesScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    val daily by Store.daily.collectAsState()
    var showEditor by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<FeatureDef?>(null) }
    var showOthers by remember { mutableStateOf(false) }

    val feats = cfg.allFeatures()
    val customIds = cfg.customRules.map { it.id }.toSet()
    val order = Presets.apps.map { it.pkg }
    val pkgs = feats.map { it.pkg }.distinct().sortedBy { p -> order.indexOf(p).let { if (it < 0) 999 else it } }
    val installedSet = ui.installed.map { it.pkg }.toSet()
    fun shownPkg(p: String) = ui.installedPkgFor(p) ?: p.takeIf { it in installedSet }
    val installedGroups = pkgs.filter { shownPkg(it) != null }
    val others = pkgs.filter { shownPkg(it) == null }
    var expanded by remember { mutableStateOf(feats.filter { cfg.rules[it.id]?.enabled == true }.map { it.pkg }.toSet()) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageHeader("Contenu", "Bloque seulement la partie qui t'aspire (Reels, Stories, Spotlight, Shorts), garde le reste.") }
        if (ui.loaded) item { StatusCard(ui, alwaysShow = false) }

        item {
            ZenCard(highlight = if (cfg.captureMode) Z.amber else null) {
                SwitchRow(
                    "Bloquer un écran précis",
                    if (cfg.captureMode) "Bulle 📸 affichée · blocage de contenu en pause" else "Bulle 📸 : capture l'écran voulu, touche la zone, c'est bloqué",
                    cfg.captureMode, icon = Icons.Rounded.CameraAlt, iconColor = Z.amber,
                ) { vm.setCaptureMode(it) }
            }
        }

        items(installedGroups, key = { it }) { pkg ->
            AppContentCard(
                vm = vm, pkg = pkg, shown = shownPkg(pkg) ?: pkg,
                label = ui.installed.firstOrNull { it.pkg == shownPkg(pkg) }?.label ?: Presets.appLabel(pkg) ?: pkg,
                defs = feats.filter { it.pkg == pkg }, cfgRules = cfg.rules, usedSec = daily.featureSec, customIds = customIds,
                locked = cfg.isStrict(), expanded = pkg in expanded,
                onToggle = { expanded = if (pkg in expanded) expanded - pkg else expanded + pkg },
                onPick = { pickFor = it },
            )
        }

        if (others.isNotEmpty()) {
            item {
                ZenCard {
                    Expandable(showOthers, { showOthers = !showOthers }, header = {
                        Column {
                            Text("Applis non installées (${others.size})", color = Z.textHi, fontWeight = FontWeight.SemiBold)
                            Text(others.mapNotNull { Presets.appLabel(it) }.joinToString(", "), color = Z.textLo, fontSize = 12.sp)
                        }
                    }) {
                        Text(
                            "Leurs blocages s'activeront tout seuls si tu les installes (versions modifiées comprises, ex. YouTube ReVanced).",
                            color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = { showEditor = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Z.cardHi, contentColor = Z.textHi),
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Règle manuelle (avancé)", fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            ZenCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.Lightbulb, Z.amber, 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("À savoir", color = Z.textHi, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "• La détection lit l'écran de l'appli : après une mise à jour d'Instagram, Snapchat… un blocage peut cesser de marcher. " +
                        "La bulle 📸 permet de le refaire en 20 secondes.\n" +
                        "• Chaque blocage a ses options : temps permis, heures, destination, message.\n" +
                        "• La limite de l'appli entière (onglet Limites) marche toujours, quoi qu'il arrive.",
                    color = Z.textLo, fontSize = 13.sp, lineHeight = 19.sp,
                )
            }
        }
    }

    pickFor?.let { f -> PickTargetSheet(vm, f) { pickFor = null } }

    if (showEditor) {
        ModalBottomSheet(onDismissRequest = { showEditor = false }, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
            CustomRuleEditor(vm, ui.installed) { showEditor = false }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppContentCard(
    vm: MainViewModel,
    pkg: String,
    shown: String,
    label: String,
    defs: List<FeatureDef>,
    cfgRules: Map<String, RuleConfig>,
    usedSec: Map<String, Int>,
    customIds: Set<String>,
    locked: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPick: (FeatureDef) -> Unit,
) {
    val active = defs.filter { cfgRules[it.id]?.enabled == true }
    ZenCard(highlight = if (active.isNotEmpty()) Z.teal else null) {
        Expandable(expanded, onToggle, header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(shown, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(label, color = Z.textHi, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (active.isEmpty()) "${defs.size} blocage${if (defs.size > 1) "s" else ""} possible${if (defs.size > 1) "s" else ""}"
                        else active.joinToString(" · ") { it.title + " " + budgetText(cfgRules[it.id]?.budgetMin ?: 0).lowercase() },
                        color = if (active.isEmpty()) Z.textLo else Z.teal, fontSize = 12.sp,
                    )
                }
            }
        }) {
            defs.forEach { f ->
                RuleBlock(
                    vm, f, cfgRules[f.id] ?: RuleConfig(), usedSec[f.id] ?: 0, locked,
                    onPick = { onPick(f) },
                    onDelete = if (f.id in customIds) ({ vm.deleteCustomRule(f.id) }) else null,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleBlock(
    vm: MainViewModel,
    f: FeatureDef,
    rc: RuleConfig,
    usedSec: Int,
    locked: Boolean,
    onPick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var options by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 14.dp)) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(Z.line.copy(alpha = 0.6f)))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.title, color = Z.textHi, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    if (f.experimental) {
                        Spacer(Modifier.width(8.dp))
                        Pill("bêta", Z.amber.copy(alpha = 0.15f), Z.amber)
                    }
                }
                Text(f.subtitle, color = Z.textLo, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(
                checked = rc.enabled,
                onCheckedChange = { vm.setRule(f.id, it, rc.budgetMin) },
                enabled = !(locked && rc.enabled),
                colors = zenSwitchColors(),
            )
        }
        if (rc.enabled) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(budgetText(rc.budgetMin), Z.teal.copy(alpha = 0.15f), Z.teal)
                Pill(if (rc.windowOn) "${fmtClock(rc.winStart)}–${fmtClock(rc.winEnd)} · ${daysSummary(rc.winDays).lowercase()}" else "tout le temps", Z.cardHi, Z.textLo)
                Pill(destText(rc), Z.cardHi, Z.textLo)
                if (!rc.toast) Pill("sans message", Z.cardHi, Z.textLo)
            }
            if (rc.budgetMin > 0) {
                Spacer(Modifier.height(8.dp))
                val p = (usedSec / (rc.budgetMin * 60f)).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { p }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (p < 1f) Z.violet else Z.red, trackColor = Z.cardHi,
                )
                Text("${usedSec / 60} / ${rc.budgetMin} min aujourd'hui", color = Z.textLo, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            }
            TextButton(onClick = { options = !options }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(if (options) "Masquer les options" else "Options du blocage", color = Z.teal, fontSize = 13.sp)
            }
            if (options) {
                FieldLabel("Temps permis par jour")
                ChoiceChips(
                    listOf("Bloqué" to 0, "5 min" to 5, "10 min" to 10, "15 min" to 15, "30 min" to 30, "1 h" to 60),
                    rc.budgetMin, isEnabled = { !locked || it <= rc.budgetMin },
                ) { vm.setRule(f.id, true, it) }
                ValueSlider(rc.budgetMin, 0, 120, 1, { budgetText(it) }, label = "Réglage fin") { vm.setRule(f.id, true, it) }

                FieldLabel("Quand bloquer")
                ChoiceChips(listOf("Tout le temps" to false, "Seulement certaines heures" to true), rc.windowOn) { on ->
                    vm.updateRule(f.id) { it.copy(windowOn = on) }
                }
                if (rc.windowOn) {
                    Spacer(Modifier.height(10.dp))
                    TimeRange(rc.winStart, rc.winEnd) { a, b -> vm.updateRule(f.id) { it.copy(winStart = a, winEnd = b) } }
                    Spacer(Modifier.height(8.dp))
                    DayPicker(rc.winDays) { d -> vm.updateRule(f.id) { it.copy(winDays = d) } }
                }

                FieldLabel("Ensuite, aller sur")
                val opts = buildList {
                    add("Accueil de l'appli" to "auto")
                    if (rc.targetName != null) add("« ${rc.targetName.take(18)} »" to "click")
                    add("Choisir un bouton…" to "pick")
                    add("Retour" to "back")
                    add("Quitter l'appli" to "leave")
                }
                ChoiceChips(opts, rc.action) { a ->
                    when (a) {
                        "pick" -> onPick()
                        else -> vm.setRuleAction(f.id, a)
                    }
                }
                Spacer(Modifier.height(6.dp))
                SwitchRow("Message à l'écran", "« ${f.title} est bloqué » quand ça se déclenche", rc.toast) { on ->
                    vm.updateRule(f.id) { it.copy(toast = on) }
                }
            }
        }
        if (onDelete != null) {
            TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text("Supprimer cette règle", color = Z.red, fontSize = 12.sp)
            }
        }
    }
}

/** Choisir où aller après le blocage : sur une capture existante, ou via une nouvelle capture. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTargetSheet(vm: MainViewModel, f: FeatureDef, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val ui by vm.ui.collectAsState()
    val pkgs = setOfNotNull(f.pkg, ui.installedPkgFor(f.pkg))
    val caps by produceState(emptyList<com.zenecran.data.Capture>(), f.pkg) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.zenecran.data.CaptureRepo.list(ctx).filter { it.pkg in pkgs }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Où aller quand « ${f.title} » est bloqué ?", color = Z.textHi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Choisis une capture de l'appli où le bouton voulu est visible (ex. l'onglet Chat), puis touche ce bouton sur la capture.",
                color = Z.textLo, fontSize = 13.sp,
            )
            Spacer(Modifier.height(12.dp))
            caps.take(6).forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { vm.startPickTarget(f.id, c.id); onDismiss() }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(c.pkg, size = 32.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("${c.activityShort} · ${com.zenecran.data.CaptureRepo.when_(c)}", color = Z.textHi, modifier = Modifier.weight(1f))
                    Text("Choisir", color = Z.teal)
                }
            }
            if (caps.isEmpty()) Text("Aucune capture de cette appli pour l'instant.", color = Z.amber, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { vm.startPickTarget(f.id, null); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
            ) { Text("Faire une nouvelle capture avec la bulle 📸") }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun CustomRuleEditor(vm: MainViewModel, installed: List<InstalledApp>, onClose: () -> Unit) {
    var pkg by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var labels by remember { mutableStateOf("") }
    var ids by remember { mutableStateOf("") }
    var acts by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val shown = installed.filter { it.label.contains(query, ignoreCase = true) }
    val chosen = installed.firstOrNull { it.pkg == pkg }

    LazyColumn(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f),
        contentPadding = PaddingValues(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Règle personnalisée", color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Bloque un onglet ou un écran d'une appli. Pour trouver les bons mots ou identifiants, " +
                        "active le Mode diagnostic dans les Réglages, ouvre l'appli sur l'écran voulu, puis copie la capture.",
                    color = Z.textLo, fontSize = 13.sp,
                )
            }
        }
        item {
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Nom (ex. Stories)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = labels, onValueChange = { labels = it },
                label = { Text("Onglet actif contient… (séparés par des virgules)") },
                placeholder = { Text("ex. reels, vidéos") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = ids, onValueChange = { ids = it },
                label = { Text("Identifiants d'éléments (optionnel)") },
                placeholder = { Text("ex. reel_recycler, clips_tab") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = acts, onValueChange = { acts = it },
                label = { Text("Nom de l'écran (activité) contient… (optionnel)") },
                placeholder = { Text("ex. StoryViewerActivity") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            Column {
                Text(
                    if (chosen == null) "Choisis l'appli concernée" else "Appli : ${chosen.label}",
                    color = Z.textHi, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Rechercher une appli") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
            }
        }
        items(shown, key = { it.pkg }) { app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { pkg = app.pkg }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app.pkg, size = 40.dp)
                Spacer(Modifier.width(14.dp))
                Text(app.label, color = Z.textHi, modifier = Modifier.weight(1f))
                RadioButton(
                    selected = pkg == app.pkg,
                    onClick = { pkg = app.pkg },
                    colors = RadioButtonDefaults.colors(selectedColor = Z.teal),
                )
            }
        }
        item {
            Column {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val l = labels.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                        val i = ids.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val a = acts.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val p = pkg
                        when {
                            p == null -> vm.say("Choisis une appli.")
                            title.isBlank() -> vm.say("Donne un nom à la règle.")
                            l.isEmpty() && i.isEmpty() && a.isEmpty() -> vm.say("Indique au moins un mot, un identifiant ou un écran.")
                            else -> {
                                vm.addCustomRule(CustomRule(vm.newScheduleId(), p, title.trim(), l, i, a))
                                vm.say("Règle ajoutée : active-la dans la liste.")
                                onClose()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                ) { Text("Ajouter la règle", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
