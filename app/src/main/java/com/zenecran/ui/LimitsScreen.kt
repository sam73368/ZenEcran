package com.zenecran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.Presets
import com.zenecran.data.Store
import com.zenecran.data.fmtMin
import com.zenecran.data.fmtMs
import java.time.LocalDate

private fun limitLabel(m: Int) = if (m == 0) "Pas de limite" else fmtMin(m)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LimitsScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    val daily by Store.daily.collectAsState()
    var addSheet by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<String?>(null) }
    val labelOf = remember(ui.installed) { ui.installed.associate { it.pkg to it.label } }
    val dow = LocalDate.now().dayOfWeek.value
    val monitored = cfg.limits.keys.sortedByDescending { ui.perApp[it] ?: 0L }
    val suggestions = Presets.apps.mapNotNull { a -> ui.installedPkgFor(a.pkg)?.takeIf { it !in cfg.limits }?.let { it to a.label } }.take(10)
    val totalLeft = monitored.sumOf { p ->
        val l = cfg.limitFor(p, dow)
        if (l > 0) maxOf(0L, l * 60_000L - (ui.perApp[p] ?: 0L)) else 0L
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PageHeader(
                "Limites",
                if (monitored.isEmpty()) "Un temps maximum par jour, pour chaque appli."
                else "${monitored.size} appli${if (monitored.size > 1) "s" else ""} · il te reste ${fmtMs(totalLeft)} au total aujourd'hui",
            )
        }
        if (ui.loaded) item { StatusCard(ui, alwaysShow = false) }

        if (monitored.isEmpty()) {
            item {
                ZenCard {
                    EmptyState("⏳", "Aucune limite pour l'instant", "Choisis une suggestion ci-dessous ou ajoute n'importe quelle appli.")
                }
            }
        }

        items(monitored, key = { it }) { pkg ->
            val limit = cfg.limitFor(pkg, dow)
            val used = ui.perApp[pkg] ?: 0L
            val p = if (limit > 0) (used / (limit * 60_000f)) else 0f
            val prefs = cfg.prefs(pkg)
            val extras = daily.extras[pkg] ?: 0
            ZenCard(onClick = { editFor = pkg }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, size = 46.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(labelOf[pkg] ?: pkg, color = Z.textHi, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (limit == 0) "${fmtMs(used)} aujourd'hui · surveillée"
                            else if (p >= 1f) "Limite atteinte · ${fmtMs(used)}"
                            else "${fmtMs(used)} sur ${fmtMin(limit)} · reste ${fmtMs(limit * 60_000L - used)}",
                            color = if (p >= 1f) Z.red else Z.textLo, fontSize = 13.sp,
                        )
                    }
                    Text(limitLabel(limit), color = if (limit == 0) Z.textLo else Z.teal, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                if (limit > 0) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { p.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (p < 0.7f) Z.teal else if (p < 1f) Z.amber else Z.red,
                        trackColor = Z.cardHi,
                    )
                }
                val tags = buildList {
                    prefs.weekendMin?.let { add("week-end ${limitLabel(it)}") }
                    if (!prefs.allowExtra) add("sans + minutes")
                    if (extras > 0) add("+${extras * cfg.extMinutes} min aujourd'hui")
                    prefs.warnMin?.let { add(if (it == 0) "sans avertissement" else "alerte $it min avant") }
                    cfg.schedules.filter { it.enabled && pkg in it.pkgs }.forEach { add("${it.emoji} ${it.name}") }
                }
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { Pill(it, Z.cardHi, Z.textLo) }
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            item { SectionTitle("Suggestions · 30 min par défaut") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { (pkg, label) ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Z.card)
                                .clickable { vm.addApp(pkg); editFor = pkg }
                                .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(pkg, size = 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(label, color = Z.textHi, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { addSheet = true },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Ajouter une appli", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    editFor?.let { pkg -> AppLimitSheet(vm, pkg) { editFor = null } }

    if (addSheet) {
        AppPickerSheet(
            title = "Quelle appli limiter ?",
            apps = ui.installed.filter { it.pkg !in cfg.limits },
            onDismiss = { addSheet = false },
        ) {
            vm.addApp(it)
            addSheet = false
            editFor = it
        }
    }
}

/** Liste d'applis installées avec recherche. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(title: String, apps: List<com.zenecran.data.InstalledApp>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
        var query by remember { mutableStateOf("") }
        val list = apps.filter { it.label.contains(query, ignoreCase = true) }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(title, color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Rechercher") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(list, key = { it.pkg }) { app ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(app.pkg) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app.pkg, size = 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(app.label, color = Z.textHi)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Tous les réglages d'une appli limitée, au même endroit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitSheet(vm: MainViewModel, pkg: String, onDismiss: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    val label = ui.installed.firstOrNull { it.pkg == pkg }?.label ?: Presets.appLabel(pkg) ?: pkg
    val has = pkg in cfg.limits
    val base = cfg.limits[pkg] ?: 0
    val prefs = cfg.prefs(pkg)
    val locked = cfg.isStrict()
    val used = ui.perApp[pkg] ?: 0L

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
        Column(
            Modifier.fillMaxHeight(0.9f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(pkg, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${fmtMs(used)} aujourd'hui", color = Z.textLo, fontSize = 13.sp)
                }
            }
            if (locked) {
                Spacer(Modifier.height(10.dp))
                Pill("🔒 Engagement : tu peux seulement être plus strict", Z.amber.copy(alpha = 0.15f), Z.amber)
            }
            if (!has) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { vm.addApp(pkg) }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                ) { Text("Limiter cette appli (30 min)") }
                return@Column
            }

            FieldLabel("Limite par jour")
            ValueSlider(
                base, 0, 480, 5, { limitLabel(it) },
                isLooseningAllowed(locked, base),
            ) { vm.setLimit(pkg, it) }
            ChoiceChips(
                listOf("15 min" to 15, "30 min" to 30, "45 min" to 45, "1 h" to 60, "1 h 30" to 90, "2 h" to 120, "Aucune" to 0),
                base, isEnabled = { !locked || (it in 1..base) },
            ) { vm.setLimit(pkg, it) }

            Spacer(Modifier.height(12.dp))
            SwitchRow(
                "Limite différente le week-end", "Samedi et dimanche",
                prefs.weekendMin != null, icon = Icons.Rounded.Weekend, iconColor = Z.violet,
            ) { on -> vm.setAppPrefs(pkg, prefs.copy(weekendMin = if (on) base else null)) }
            if (prefs.weekendMin != null) {
                ValueSlider(prefs.weekendMin, 0, 480, 5, { limitLabel(it) }, label = "Week-end") {
                    vm.setAppPrefs(pkg, prefs.copy(weekendMin = it))
                }
            }
            SwitchRow(
                "Bouton « + ${cfg.extMinutes} minutes »",
                if (prefs.allowExtra) "Jusqu'à ${cfg.extMax} fois par jour (réglable dans Réglages)" else "Désactivé pour cette appli",
                prefs.allowExtra, icon = Icons.Rounded.AddAlarm, iconColor = Z.amber,
            ) { vm.setAppPrefs(pkg, prefs.copy(allowExtra = it)) }

            FieldLabel("Prévenir avant la limite")
            ChoiceChips(
                listOf("Réglage général (${if (cfg.warnMin == 0) "non" else "${cfg.warnMin} min"})" to -1, "Non" to 0, "5 min" to 5, "10 min" to 10, "15 min" to 15),
                prefs.warnMin ?: -1,
            ) { vm.setAppPrefs(pkg, prefs.copy(warnMin = if (it < 0) null else it)) }

            val inSchedules = cfg.schedules.filter { pkg in it.pkgs }
            if (inSchedules.isNotEmpty()) {
                FieldLabel("Aussi dans les horaires")
                inSchedules.forEach {
                    SettingRow(
                        "${it.emoji} ${it.name}",
                        "${com.zenecran.data.fmtClock(it.startMin)} → ${com.zenecran.data.fmtClock(it.endMin)} · ${com.zenecran.data.daysSummary(it.days)}",
                        icon = Icons.Rounded.NotificationsActive, iconColor = Z.tag(it.color),
                        value = if (it.enabled) "active" else "coupée",
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            OutlinedButton(
                onClick = {
                    vm.removeApp(pkg)
                    if (!locked) onDismiss()
                },
                enabled = !locked,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Retirer cette appli des limites", color = if (locked) Z.textLo else Z.red) }
        }
    }
}

/** En mode engagement, le curseur ne peut que baisser une limite existante. */
private fun isLooseningAllowed(locked: Boolean, base: Int) = !locked || base > 5
