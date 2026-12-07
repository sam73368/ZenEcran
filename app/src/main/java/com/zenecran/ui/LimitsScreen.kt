package com.zenecran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    val daily by Store.daily.collectAsState()
    val label = ui.installed.firstOrNull { it.pkg == pkg }?.label ?: Presets.appLabel(pkg) ?: pkg
    val has = pkg in cfg.limits
    val base = cfg.limits[pkg] ?: 0
    val prefs = cfg.prefs(pkg)
    val locked = cfg.isStrict()
    val used = ui.perApp[pkg] ?: 0L
    val dow = LocalDate.now().dayOfWeek.value
    val today = cfg.limitFor(pkg, dow)
    val extras = daily.extras[pkg] ?: 0
    val allowed = if (today > 0) today + extras * cfg.extMinutes else 0
    var weekendTab by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Z.bg) {
        Column(
            Modifier.fillMaxHeight(0.92f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------- en-tête : appli + utilisation du jour
            ZenCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, size = 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                !has -> "${fmtMs(used)} aujourd'hui · pas de limite"
                                allowed == 0 -> "${fmtMs(used)} aujourd'hui · surveillée sans limite"
                                used >= allowed * 60_000L -> "Limite atteinte · ${fmtMs(used)} sur ${fmtMin(allowed)}"
                                else -> "${fmtMs(used)} sur ${fmtMin(allowed)} · reste ${fmtMs(allowed * 60_000L - used)}"
                            },
                            color = if (allowed > 0 && used >= allowed * 60_000L) Z.red else Z.textLo, fontSize = 13.sp,
                        )
                    }
                }
                if (allowed > 0) {
                    Spacer(Modifier.height(12.dp))
                    val p = (used / (allowed * 60_000f)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { p }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (p < 0.7f) Z.teal else if (p < 1f) Z.amber else Z.red, trackColor = Z.cardHi,
                    )
                    if (extras > 0) {
                        Text("dont +${extras * cfg.extMinutes} min accordées aujourd'hui", color = Z.textLo, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                if (locked) {
                    Spacer(Modifier.height(10.dp))
                    Pill("🔒 Engagement : tu peux seulement être plus strict", Z.amber.copy(alpha = 0.15f), Z.amber)
                }
            }

            if (!has) {
                Button(
                    onClick = { vm.addApp(pkg) }, modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                ) { Text("Limiter cette appli", fontWeight = FontWeight.SemiBold) }
                return@Column
            }

            // ---------- temps permis (semaine / week-end)
            ZenCard {
                Text("Temps permis par jour", color = Z.textHi, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                ChoiceChips(listOf("Même limite tous les jours" to false, "Week-end à part" to true), prefs.weekendMin != null) { we ->
                    if (we) {
                        if (prefs.weekendMin == null) vm.setAppPrefs(pkg, prefs.copy(weekendMin = base))
                        weekendTab = true
                    } else {
                        vm.setAppPrefs(pkg, prefs.copy(weekendMin = null))
                        weekendTab = false
                    }
                }
                if (prefs.weekendMin != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DayTab("Lun – ven", fmtLimit(base), !weekendTab, Modifier.weight(1f)) { weekendTab = false }
                        DayTab("Sam – dim", fmtLimit(prefs.weekendMin), weekendTab, Modifier.weight(1f)) { weekendTab = true }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (weekendTab && prefs.weekendMin != null) {
                    DurationPicker(prefs.weekendMin, { vm.setAppPrefs(pkg, prefs.copy(weekendMin = it)) })
                } else {
                    DurationPicker(base, { vm.setLimit(pkg, it) })
                }
            }

            // ---------- options
            ZenCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                val extraOn = cfg.extMax > 0
                SwitchRow(
                    "Bouton « + ${cfg.extMinutes} min »",
                    when {
                        !extraOn -> "Désactivé pour toutes les applis (Réglages → + minutes)"
                        prefs.allowExtra -> "Jusqu'à ${cfg.extMax} fois par jour quand la limite est atteinte"
                        else -> "Jamais pour cette appli"
                    },
                    prefs.allowExtra && extraOn, enabled = extraOn, icon = Icons.Rounded.AddAlarm, iconColor = Z.amber,
                ) { vm.setAppPrefs(pkg, prefs.copy(allowExtra = it)) }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    IconBubble(Icons.Rounded.NotificationsActive, Z.teal)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Prévenir avant la fin", color = Z.textHi, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Un message quand il reste peu de temps", color = Z.textLo, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                    ChoiceChips(
                        listOf("Par défaut (${if (cfg.warnMin == 0) "jamais" else "${cfg.warnMin} min"})" to -1, "Jamais" to 0, "2 min" to 2, "5 min" to 5, "10 min" to 10, "15 min" to 15),
                        prefs.warnMin ?: -1,
                    ) { vm.setAppPrefs(pkg, prefs.copy(warnMin = if (it < 0) null else it)) }
                }
            }

            // ---------- horaires liés
            val inSchedules = cfg.schedules.filter { pkg in it.pkgs }
            if (inSchedules.isNotEmpty()) {
                SectionTitle("Aussi bloquée par ces horaires")
                ZenCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    inSchedules.forEach {
                        SettingRow(
                            "${it.emoji} ${it.name}",
                            "${com.zenecran.data.fmtClock(it.startMin)} → ${com.zenecran.data.fmtClock(it.endMin)} · ${com.zenecran.data.daysSummary(it.days)}",
                            value = if (it.enabled) "active" else "coupée",
                        )
                    }
                }
            }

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

private fun fmtLimit(m: Int) = if (m == 0) "aucune" else fmtMin(m)

@Composable
private fun DayTab(title: String, value: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Z.teal.copy(alpha = 0.16f) else Z.cardHi)
            .border(1.dp, if (selected) Z.teal else Z.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Z.textLo, fontSize = 12.sp)
        Text(value, color = if (selected) Z.teal else Z.textHi, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
