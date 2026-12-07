package com.zenecran.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.InstalledApp
import com.zenecran.data.Presets
import com.zenecran.data.Schedule
import com.zenecran.data.Store
import com.zenecran.data.daysSummary
import com.zenecran.data.fmtClock
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Calendar

private val emojis = listOf("🌙", "📚", "💼", "🍽️", "🏃", "😴", "🎮", "⛔", "🧘", "☀️")

private fun nowMinute(): Int {
    val c = Calendar.getInstance()
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

private fun windowText(s: Schedule) = if (s.startMin == s.endMin) "Toute la journée" else "${fmtClock(s.startMin)} → ${fmtClock(s.endMin)}"

/** Modèles proposés : nom, emoji, couleur, début, fin, jours. */
private data class Template(val name: String, val emoji: String, val color: Int, val start: Int, val end: Int, val days: Set<Int>)

private val templates = listOf(
    Template("Nuit", "🌙", 0, 22 * 60, 7 * 60, (1..7).toSet()),
    Template("Cours", "📚", 1, 8 * 60, 16 * 60, setOf(1, 2, 3, 4, 5)),
    Template("Repas", "🍽️", 2, 18 * 60, 19 * 60, (1..7).toSet()),
    Template("Matin calme", "☀️", 4, 7 * 60, 9 * 60, (1..7).toSet()),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchedulesScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    var editing by remember { mutableStateOf<Schedule?>(null) }
    val minute by produceState(nowMinute()) {
        while (true) {
            delay(30_000)
            value = nowMinute()
        }
    }
    val dow = LocalDate.now().dayOfWeek.value
    val labelOf = remember(ui.installed) { ui.installed.associate { it.pkg to it.label } }
    val active = cfg.schedules.filter { it.enabled && it.covers(dow, minute) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PageHeader(
                "Horaires",
                when {
                    active.isNotEmpty() -> "En cours : ${active.joinToString { it.emoji + " " + it.name }}"
                    cfg.schedules.isEmpty() -> "Des plages où certaines applis sont interdites."
                    else -> "${cfg.schedules.count { it.enabled }} plage(s) active(s) sur ${cfg.schedules.size}"
                },
            )
        }

        items(cfg.schedules, key = { it.id }) { s ->
            val running = s.enabled && s.covers(dow, minute)
            val color = Z.tag(s.color)
            ZenCard(onClick = { editing = s }, highlight = if (running) color else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(color.copy(alpha = if (s.enabled) 0.2f else 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) { Text(s.emoji, fontSize = 22.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, color = if (s.enabled) Z.textHi else Z.textLo, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (s.lockWhileActive) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.Lock, "Verrouillée", tint = Z.textLo, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            "${windowText(s)} · ${daysSummary(s.days)}",
                            color = if (s.enabled) color else Z.textLo, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        )
                    }
                    Switch(checked = s.enabled, onCheckedChange = { vm.toggleSchedule(s.id, it) }, colors = zenSwitchColors())
                }
                Spacer(Modifier.height(12.dp))
                TimelineBar(s.startMin, s.endMin, if (s.enabled) color else Z.textLo.copy(alpha = 0.4f), if (dow in s.days || s.startMin > s.endMin) minute else null)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (running) Pill("● En cours", color.copy(alpha = 0.18f), color)
                    else if (!s.enabled) Pill("Coupée", Z.cardHi, Z.textLo)
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        s.pkgs.take(7).forEach { AppIcon(it, size = 24.dp) }
                    }
                    Text(
                        if (s.pkgs.isEmpty()) "aucune appli" else "${s.pkgs.size} appli${if (s.pkgs.size > 1) "s" else ""}",
                        color = if (s.pkgs.isEmpty()) Z.amber else Z.textLo, fontSize = 12.sp,
                    )
                }
                if (s.pkgs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(s.pkgs.mapNotNull { labelOf[it] }.sorted().joinToString(", "), color = Z.textLo, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item { SectionTitle(if (cfg.schedules.isEmpty()) "Commencer avec un modèle" else "Ajouter") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                templates.forEach { t ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Z.card)
                            .border(1.dp, Z.line, RoundedCornerShape(16.dp))
                            .clickable {
                                editing = Schedule(
                                    id = vm.newScheduleId(), name = t.name, emoji = t.emoji, color = t.color,
                                    startMin = t.start, endMin = t.end, days = t.days,
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.emoji, fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(t.name, color = Z.textHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${fmtClock(t.start)}–${fmtClock(t.end)}", color = Z.textLo, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = { editing = Schedule(id = vm.newScheduleId(), name = "Nouvelle plage") },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Plage vide", fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Text(
                "Jamais bloqués : Téléphone, Réglages, l'écran d'accueil et Zen Écran, pour que tu ne sois jamais coincé.",
                color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    editing?.let { initial ->
        val exists = cfg.schedules.any { it.id == initial.id }
        val lockedNow = exists && initial.lockWhileActive && initial.enabled && initial.covers(dow, minute)
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Z.card,
        ) {
            ScheduleEditor(
                vm = vm,
                initial = initial,
                exists = exists,
                locked = (cfg.isStrict() && exists) || lockedNow,
                lockReason = if (lockedNow) "Plage verrouillée tant qu'elle est en cours." else "Mode engagement actif : cette plage ne peut pas être modifiée.",
                installed = ui.installed,
                aliases = ui.aliases,
                onClose = { editing = null },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditor(
    vm: MainViewModel,
    initial: Schedule,
    exists: Boolean,
    locked: Boolean,
    lockReason: String,
    installed: List<InstalledApp>,
    aliases: Map<String, String>,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var start by remember { mutableStateOf(initial.startMin) }
    var end by remember { mutableStateOf(initial.endMin) }
    var days by remember { mutableStateOf(initial.days) }
    var pkgs by remember { mutableStateOf(initial.pkgs) }
    var emoji by remember { mutableStateOf(initial.emoji) }
    var color by remember { mutableStateOf(initial.color) }
    var lock by remember { mutableStateOf(initial.lockWhileActive) }
    var query by remember { mutableStateOf("") }
    val social = remember(installed, aliases) {
        installed.filter { a -> Presets.apps.any { it.pkg == a.pkg } || a.pkg in aliases }.map { it.pkg }.toSet()
    }
    val shown = installed.filter { it.label.contains(query, ignoreCase = true) }
        .sortedWith(compareByDescending<InstalledApp> { it.pkg in initial.pkgs }.thenByDescending { it.pkg in social })

    val save = {
        when {
            pkgs.isEmpty() -> vm.say("Coche au moins une appli.")
            days.isEmpty() -> vm.say("Choisis au moins un jour.")
            else -> {
                vm.saveSchedule(
                    initial.copy(
                        name = name.trim().ifEmpty { "Plage" }, startMin = start, endMin = end, days = days,
                        pkgs = pkgs, emoji = emoji, color = color, lockWhileActive = lock,
                        enabled = if (exists) initial.enabled else true,
                    )
                )
                onClose()
            }
        }
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
    // En-tête fixe : titre + Enregistrer toujours visibles
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (exists) "Modifier la plage" else "Nouvelle plage", color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (locked) Text(lockReason, color = Z.amber, fontSize = 13.sp)
        }
        TextButton(onClick = save, enabled = !locked) { Text("Enregistrer", fontWeight = FontWeight.SemiBold) }
    }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, label = { Text("Nom") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), enabled = !locked,
            )
        }
        item {
            Column {
                FieldLabel("Icône et couleur")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    emojis.forEach { e ->
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                                .background(if (e == emoji) Z.tag(color).copy(alpha = 0.3f) else Z.cardHi)
                                .clickable(enabled = !locked) { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 20.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Z.tags.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(c)
                                .then(if (i == color) Modifier.border(3.dp, Z.textHi, CircleShape) else Modifier)
                                .clickable(enabled = !locked) { color = i }
                        )
                    }
                }
            }
        }
        item {
            Column {
                FieldLabel("Interdit de … à …")
                TimeRange(start, end, !locked) { a, b -> start = a; end = b }
                Spacer(Modifier.height(10.dp))
                TimelineBar(start, end, Z.tag(color), null)
                Text(
                    when {
                        start == end -> "Début = fin : bloqué toute la journée."
                        start > end -> "Passe minuit : jusqu'au lendemain ${fmtClock(end)}."
                        else -> "Dans la même journée."
                    },
                    color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        item {
            Column {
                FieldLabel("Jours")
                DayPicker(days, !locked) { days = it }
            }
        }
        item {
            SwitchRow(
                "Verrouiller pendant la plage",
                "Impossible de la couper ou de la modifier tant qu'elle est en cours",
                lock, enabled = !locked, icon = Icons.Rounded.Lock, iconColor = Z.amber,
            ) { lock = it }
        }
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Applis interdites (${pkgs.size})", color = Z.textHi, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { pkgs = pkgs + social }, enabled = !locked) { Text("+ Réseaux sociaux", fontSize = 12.sp) }
                    TextButton(onClick = { pkgs = pkgs + shown.map { it.pkg } }, enabled = !locked) { Text("Tout cocher", fontSize = 12.sp) }
                    TextButton(onClick = { pkgs = emptySet() }, enabled = !locked) { Text("Tout décocher", fontSize = 12.sp) }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Rechercher une appli") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = RoundedCornerShape(16.dp),
                )
            }
        }
        items(shown, key = { it.pkg }) { app ->
            val checked = app.pkg in pkgs
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !locked) { pkgs = if (checked) pkgs - app.pkg else pkgs + app.pkg }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app.pkg, size = 38.dp)
                Spacer(Modifier.width(14.dp))
                Text(app.label, color = Z.textHi, modifier = Modifier.weight(1f))
                Checkbox(
                    checked = checked, enabled = !locked,
                    onCheckedChange = { pkgs = if (it) pkgs + app.pkg else pkgs - app.pkg },
                    colors = CheckboxDefaults.colors(checkedColor = Z.teal, checkmarkColor = Z.onTeal),
                )
            }
        }
        if (exists) {
            item {
                OutlinedButton(enabled = !locked, onClick = { vm.deleteSchedule(initial.id); onClose() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Supprimer cette plage", color = if (locked) Z.textLo else Z.red)
                }
            }
        }
    }
    // Barre du bas fixe : on peut enregistrer sans faire défiler la liste d'applis
    Box(
        Modifier.fillMaxWidth().background(Z.card).padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Button(
            enabled = !locked,
            onClick = save,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
        ) { Text("Enregistrer · ${pkgs.size} appli${if (pkgs.size > 1) "s" else ""}", fontWeight = FontWeight.SemiBold) }
    }
    }
}
