package com.zenecran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.Config
import com.zenecran.data.Store
import com.zenecran.data.fmtClock
import com.zenecran.data.fmtMin
import com.zenecran.data.fmtMs
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale

/** Ce que fait la prochaine plage horaire, pour l'accueil. */
fun scheduleStatus(cfg: Config): Pair<String, String> {
    val cal = Calendar.getInstance()
    val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val dow = LocalDate.now().dayOfWeek.value
    val on = cfg.schedules.filter { it.enabled }
    if (on.isEmpty()) return "Aucune" to "plage horaire"
    on.firstOrNull { it.covers(dow, minute) }?.let {
        return "${it.emoji} ${it.name}" to if (it.startMin == it.endMin) "en cours toute la journée" else "en cours jusqu'à ${fmtClock(it.endMin)}"
    }
    val today = on.filter { dow in it.days && it.startMin > minute }.minByOrNull { it.startMin }
    if (today != null) return "${today.emoji} ${today.name}" to "à ${fmtClock(today.startMin)}"
    val tomorrow = if (dow == 7) 1 else dow + 1
    val next = on.filter { tomorrow in it.days }.minByOrNull { it.startMin }
    return if (next != null) "${next.emoji} ${next.name}" to "demain ${fmtClock(next.startMin)}" else "Aucune" to "plage aujourd'hui"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, goTab: (Int) -> Unit) {
    val ui by vm.ui.collectAsState()
    val cfg by Store.config.collectAsState()
    val daily by Store.daily.collectAsState()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000)
            value = System.currentTimeMillis()
        }
    }
    var limitFor by remember { mutableStateOf<String?>(null) }
    var focusSheet by remember { mutableStateOf(false) }
    var goalSheet by remember { mutableStateOf(false) }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 5 -> "Bonne nuit"
        hour < 12 -> "Bonjour"
        hour < 18 -> "Bon après-midi"
        else -> "Bonsoir"
    }
    val dateText = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)).replaceFirstChar { it.uppercase() }
    }
    val labels = remember {
        val today = LocalDate.now()
        (6 downTo 0).map {
            today.minusDays(it.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH).take(1).uppercase()
        }
    }
    val goalMs = cfg.goalMin * 60_000L
    val labelOf = remember(ui.installed) { ui.installed.associate { it.pkg to it.label } }
    val top = ui.perApp.entries
        .filter { it.key in labelOf && it.value >= 60_000L }
        .sortedByDescending { it.value }
        .take(cfg.topCount)
    val topMax = (top.firstOrNull()?.value ?: 1L).coerceAtLeast(1L)
    val yesterday = ui.week.getOrElse(5) { 0L }
    val avg = ui.week.take(6).filter { it > 0 }.let { if (it.isEmpty()) 0L else it.average().toLong() }
    val delta = ui.total - yesterday

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text(dateText, color = Z.textLo, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("$greeting 👋", color = Z.textHi, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (cfg.isPaused(now)) {
            item {
                ZenCard(highlight = Z.amber) {
                    Text("⏸ Blocages en pause", color = Z.amber, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tout reprend dans ${fmtMin(((cfg.pauseUntil - now) / 60_000L).toInt() + 1)}.",
                        color = Z.textLo, fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { vm.stopPause() },
                        colors = ButtonDefaults.buttonColors(containerColor = Z.amber, contentColor = Z.onTeal),
                    ) { Text("Reprendre maintenant", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        if (ui.loaded) item { StatusCard(ui, alwaysShow = false) }
        item { UpdateCard(vm, onlyWhenAvailable = true) }

        // ---------- anneau du jour
        item {
            ZenCard(highlight = if (ui.total > goalMs) Z.red else Z.teal) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    UsageRing(
                        progress = if (goalMs > 0) ui.total.toFloat() / goalMs else 0f,
                        center = fmtMs(ui.total),
                        caption = if (ui.total > goalMs) "${fmtMs(ui.total - goalMs)} de trop" else "reste ${fmtMs(goalMs - ui.total)}",
                    )
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable { goalSheet = true }.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Objectif ${fmtMin(cfg.goalMin)}", color = Z.textLo, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Edit, "Modifier l'objectif", tint = Z.textLo, modifier = Modifier.padding(top = 1.dp).width(14.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MiniStat("Hier", fmtMs(yesterday), Z.textHi)
                        MiniStat("Moyenne", fmtMs(avg), Z.textHi)
                        MiniStat(
                            "vs hier",
                            (if (delta >= 0) "+" else "−") + fmtMs(kotlin.math.abs(delta)),
                            if (delta > 0) Z.red else Z.green,
                        )
                    }
                }
            }
        }

        // ---------- tuiles
        if ("stats" in cfg.homeCards) {
            item {
                val (schedA, schedB) = scheduleStatus(cfg)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Rounded.Block, "${daily.blocks.values.sum()}", "blocages\naujourd'hui", Z.red, Modifier.weight(1f)) { goTab(3) }
                    StatTile(Icons.Rounded.Timer, "${cfg.limits.count { it.value > 0 }}", "applis\nlimitées", Z.amber, Modifier.weight(1f)) { goTab(1) }
                    StatTile(Icons.Rounded.Schedule, schedA, schedB, Z.violet, Modifier.weight(1f)) { goTab(2) }
                }
            }
        }

        // ---------- concentration
        if ("focus" in cfg.homeCards) {
            item {
                FocusCard(vm, cfg, now) { focusSheet = true }
            }
        }

        // ---------- semaine
        if ("week" in cfg.homeCards) {
            item {
                ZenCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("7 derniers jours", color = Z.textHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Pointillés : ton objectif · rouge : dépassé", color = Z.textLo, fontSize = 12.sp)
                        }
                        Pill("total ${fmtMs(ui.week.sum())}", Z.cardHi, Z.textLo)
                    }
                    Spacer(Modifier.height(14.dp))
                    WeekChart(ui.week, labels, goalMs)
                }
            }
        }

        // ---------- applis du jour
        if ("top" in cfg.homeCards && top.isNotEmpty()) {
            item { SectionTitle("Applis les plus utilisées aujourd'hui") }
            item {
                ZenCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                    top.forEachIndexed { i, (pkg, ms) ->
                        val lim = cfg.limitFor(pkg, LocalDate.now().dayOfWeek.value)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { limitFor = pkg }.padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(pkg, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(labelOf[pkg] ?: pkg, color = Z.textHi, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(fmtMs(ms), color = Z.textHi, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                                Spacer(Modifier.height(6.dp))
                                val p = if (lim > 0) ms / (lim * 60_000f) else ms.toFloat() / topMax
                                LinearProgressIndicator(
                                    progress = { p.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = if (lim > 0 && p >= 1f) Z.red else if (lim > 0 && p > 0.7f) Z.amber else if (lim > 0) Z.teal else Z.violet,
                                    trackColor = Z.cardHi,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (lim > 0) "limite ${fmtMin(lim)} · reste ${fmtMs(maxOf(0L, lim * 60_000L - ms))}" else "pas de limite · toucher pour en mettre une",
                                    color = Z.textLo, fontSize = 11.sp,
                                )
                            }
                        }
                        if (i < top.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Z.line.copy(alpha = 0.5f)))
                    }
                }
            }
        }
        if (!cfg.isPaused(now) && cfg.pauseMaxPerDay > 0) {
            item {
                ZenCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    SettingRow(
                        "Pause d'urgence",
                        if (cfg.pauseMaxPerDay >= 99) "Suspendre tous les blocages un moment" else "${vm.pausesLeft()} sur ${cfg.pauseMaxPerDay} restante(s) aujourd'hui",
                        Icons.Rounded.PauseCircle, Z.amber, onClick = { Store.openPause.value = true },
                    )
                }
            }
        }
    }

    limitFor?.let { pkg -> AppLimitSheet(vm, pkg) { limitFor = null } }

    if (goalSheet) {
        ModalBottomSheet(onDismissRequest = { goalSheet = false }, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
            Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 32.dp)) {
                Text("Objectif quotidien", color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Le temps d'écran total que tu vises par jour.", color = Z.textLo, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                DurationPicker(cfg.goalMin, { vm.setGoal(it) }, min = 30, max = 720, step = 15, presets = listOf(60, 120, 180, 240))
            }
        }
    }

    if (focusSheet) {
        ModalBottomSheet(onDismissRequest = { focusSheet = false }, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
            var minutes by remember { mutableStateOf(cfg.focusDefaultMin) }
            Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 32.dp)) {
                Text("Concentration", color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (cfg.focusScope == "custom") "Bloque les ${cfg.focusPkgs.size} applis choisies dans Réglages → Concentration."
                    else "Bloque toutes les applis de tes limites et horaires.",
                    color = Z.textLo, fontSize = 13.sp,
                )
                Spacer(Modifier.height(16.dp))
                ValueSlider(minutes, 5, 240, 5, { fmtMin(it) }, label = "Durée") { minutes = it }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        vm.startFocus(minutes)
                        focusSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                ) { Text("Lancer ${fmtMin(minutes)}", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = Z.textLo, fontSize = 12.sp)
    }
}

@Composable
private fun StatTile(icon: ImageVector, value: String, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Z.card)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        IconBubble(icon, color, 32.dp)
        Spacer(Modifier.height(10.dp))
        Text(value, color = Z.textHi, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = Z.textLo, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
    }
}

@Composable
private fun FocusCard(vm: MainViewModel, cfg: Config, now: Long, onCustom: () -> Unit) {
    ZenCard(highlight = if (cfg.isFocus(now)) Z.violet else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Rounded.Bolt, Z.violet)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Concentration", color = Z.textHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (cfg.focusScope == "custom") "${cfg.focusPkgs.size} applis choisies" else "Toutes tes applis surveillées",
                    color = Z.textLo, fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (cfg.isFocus(now)) {
            val left = ((cfg.focusUntil - now) / 60_000L).toInt() + 1
            Text("${fmtMin(left)} restantes", color = Z.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (left / cfg.focusDefaultMin.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = Z.violet, trackColor = Z.cardHi,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { vm.stopFocus() }, enabled = !cfg.isStrict()) { Text(if (cfg.isStrict()) "Verrouillé (engagement)" else "Arrêter") }
        } else {
            ChoiceChips(
                listOf("15 min" to 15, "30 min" to 30, "1 h" to 60, "2 h" to 120, "Autre…" to -1),
                null,
            ) { if (it < 0) onCustom() else vm.startFocus(it) }
        }
    }
}
