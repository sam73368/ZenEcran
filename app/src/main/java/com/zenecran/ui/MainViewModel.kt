package com.zenecran.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zenecran.data.CustomRule
import com.zenecran.update.UpdateInfo
import com.zenecran.update.Updater
import com.zenecran.data.InstalledApp
import com.zenecran.data.Schedule
import com.zenecran.data.RuleConfig
import com.zenecran.data.Store
import com.zenecran.data.UsageRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class UiState(
    val hasUsage: Boolean = true,
    val hasAccessibility: Boolean = true,
    val batteryOk: Boolean = true,
    val perApp: Map<String, Long> = emptyMap(),
    val total: Long = 0L,
    val week: List<Long> = List(7) { 0L },
    val installed: List<InstalledApp> = emptyList(),
    val loaded: Boolean = false,
    /** Version modifiée installée → appli d'origine (ex. YouTube ReVanced → YouTube). */
    val aliases: Map<String, String> = emptyMap(),
) {
    /** Paquet réellement installé pour une appli prédéfinie (l'originale, ou sa version modifiée). */
    fun installedPkgFor(pkg: String): String? =
        if (installed.any { it.pkg == pkg }) pkg else aliases.entries.firstOrNull { it.value == pkg }?.key
}

sealed interface UpdState {
    data object Idle : UpdState
    data object Checking : UpdState
    data object UpToDate : UpdState
    data class Available(val info: UpdateInfo) : UpdState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdState
    data class Error(val msg: String) : UpdState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    /** Messages courts affichés dans une Snackbar. */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    @Volatile
    var visible = false

    // ------------------------------------------------------------ mises à jour

    private val _upd = MutableStateFlow<UpdState>(UpdState.Idle)
    val upd: StateFlow<UpdState> = _upd.asStateFlow()

    init {
        checkUpdate(silent = true)
    }

    fun checkUpdate(silent: Boolean = false) {
        if (_upd.value is UpdState.Checking || _upd.value is UpdState.Downloading) return
        _upd.value = UpdState.Checking
        viewModelScope.launch {
            _upd.value = try {
                Updater.check()?.let { UpdState.Available(it) } ?: UpdState.UpToDate
            } catch (e: Exception) {
                if (silent) UpdState.Idle else UpdState.Error(e.message ?: "Pas de connexion")
            }
        }
    }

    fun installUpdate(info: UpdateInfo) {
        if (!Updater.canInstall(ctx)) {
            messages.tryEmit("Autorise Zen Écran à installer des applis, puis appuie de nouveau sur Installer.")
            Updater.openInstallPermission(ctx)
            return
        }
        _upd.value = UpdState.Downloading(info, 0f)
        viewModelScope.launch {
            try {
                val apk = Updater.download(ctx, info) { p -> _upd.value = UpdState.Downloading(info, p) }
                Updater.install(ctx, apk)
                _upd.value = UpdState.Available(info)
            } catch (e: Exception) {
                _upd.value = UpdState.Error(e.message ?: "Échec du téléchargement")
            }
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.Default) {
            val usage = UsageRepo.hasUsageAccess(ctx)
            val acc = UsageRepo.isAccessibilityOn(ctx)
            val battery = UsageRepo.isBatteryUnrestricted(ctx)
            val countable = UsageRepo.userPackages(ctx)
            var perApp: Map<String, Long> = emptyMap()
            var week: List<Long> = List(7) { 0L }
            if (usage) {
                val fromLog = UsageRepo.perApp(ctx, UsageRepo.dayStart(LocalDate.now()), System.currentTimeMillis())
                val own = Store.daily().appMs
                perApp = (fromLog.keys + own.keys).filter { it in countable }
                    .associateWith { maxOf(fromLog[it] ?: 0L, (own[it] ?: 0).toLong()) }
                week = UsageRepo.weekTotals(ctx, countable)
                week = week.dropLast(1) + maxOf(week.last(), perApp.values.sum())
            }
            val installed = _ui.value.installed.ifEmpty { UsageRepo.launchableApps(ctx) }
            val aliases = com.zenecran.data.Presets.aliasMap(installed)
            _ui.value = UiState(usage, acc, battery, perApp, perApp.values.sum(), week, installed, true, aliases)
        }
    }

    // ------------------------------------------------------------ verrouillage « engagement »

    private fun locked() = Store.config.value.isStrict()

    private fun deny() {
        messages.tryEmit("Mode engagement actif : impossible d'assouplir tes règles pour le moment.")
    }

    // ------------------------------------------------------------ limites par appli

    fun addApp(pkg: String, minutes: Int = 30) {
        Store.updateConfig { it.copy(limits = it.limits + (pkg to minutes)) }
    }

    fun setLimit(pkg: String, min: Int) {
        val old = Store.config.value.limits[pkg]
        if (locked() && old != null && old > 0 && (min == 0 || min > old)) {
            deny()
            return
        }
        Store.updateConfig { it.copy(limits = it.limits + (pkg to min)) }
    }

    /** Options d'une appli limitée (week-end, + minutes, avertissement). */
    fun setAppPrefs(pkg: String, p: com.zenecran.data.AppPrefs) {
        val c = Store.config.value
        val old = c.prefs(pkg)
        val base = c.limits[pkg] ?: 0
        val oldWe = old.weekendMin ?: base
        val newWe = p.weekendMin ?: base
        val looser = (p.allowExtra && !old.allowExtra) || (base > 0 && (newWe == 0 || newWe > oldWe))
        if (locked() && looser) {
            deny()
            return
        }
        Store.updateConfig { it.copy(appPrefs = it.appPrefs + (pkg to p)) }
    }

    fun removeApp(pkg: String) {
        if (locked()) {
            deny()
            return
        }
        Store.updateConfig { it.copy(limits = it.limits - pkg) }
    }

    // ------------------------------------------------------------ fonctionnalités

    fun setRule(id: String, enabled: Boolean, budgetMin: Int) {
        val old = Store.config.value.rules[id] ?: RuleConfig()
        if (locked() && old.enabled && (!enabled || budgetMin > old.budgetMin)) {
            deny()
            return
        }
        Store.updateConfig { it.copy(rules = it.rules + (id to old.copy(enabled = enabled, budgetMin = budgetMin))) }
    }

    /** Options d'un blocage (heures actives, message). Limiter les heures = assouplir. */
    fun updateRule(id: String, f: (RuleConfig) -> RuleConfig) {
        val old = Store.config.value.rules[id] ?: RuleConfig()
        val new = f(old)
        if (locked() && old.enabled && ((new.windowOn && !old.windowOn) || (new.windowOn && new != old && old.windowOn))) {
            deny()
            return
        }
        Store.updateConfig { it.copy(rules = it.rules + (id to new)) }
    }

    /** Destination après un blocage (auto, back, leave). */
    fun setRuleAction(id: String, action: String) {
        val old = Store.config.value.rules[id] ?: RuleConfig()
        Store.updateConfig { it.copy(rules = it.rules + (id to old.copy(action = action))) }
    }

    /** Destination = un bouton touché sur une capture. */
    fun setRuleTarget(id: String, n: com.zenecran.data.CapNode) {
        val old = Store.config.value.rules[id] ?: RuleConfig()
        Store.updateConfig {
            it.copy(
                rules = it.rules + (
                    id to old.copy(
                        action = "click", targetId = n.usableId,
                        targetDesc = n.desc?.takeIf { d -> d.isNotBlank() } ?: n.text?.takeIf { t -> t.isNotBlank() },
                        targetName = n.label ?: n.usableId,
                    )
                    ),
            )
        }
        messages.tryEmit("Destination enregistrée : « ${n.label ?: n.usableId} ».")
    }

    /** Lance le choix d'un bouton : sur une capture existante, ou via la bulle si aucune capture de l'appli. */
    fun startPickTarget(featureId: String, captureId: String?) {
        Store.pickTarget.value = featureId
        if (captureId != null) {
            Store.openCapture.value = captureId
        } else {
            Store.updateConfig { it.copy(captureMode = true) }
            messages.tryEmit("Bulle activée : ouvre l'appli sur l'écran qui contient le bouton voulu, puis touche 📸.")
        }
    }

    // ------------------------------------------------------------ plages horaires

    fun newScheduleId(): String = UUID.randomUUID().toString()

    /** Plage verrouillée pendant qu'elle est en cours (option « verrouiller ») ou mode engagement. */
    private fun scheduleLocked(id: String): Boolean {
        val s = Store.config.value.schedules.firstOrNull { it.id == id } ?: return false
        if (!s.enabled || !s.lockWhileActive) return false
        val cal = java.util.Calendar.getInstance()
        val minute = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        return s.covers(LocalDate.now().dayOfWeek.value, minute)
    }

    private fun denyLocked() {
        messages.tryEmit("Cette plage est verrouillée tant qu'elle est en cours.")
    }

    fun saveSchedule(s: Schedule) {
        val exists = Store.config.value.schedules.any { it.id == s.id }
        if (exists && scheduleLocked(s.id)) {
            denyLocked()
            return
        }
        if (locked() && exists) {
            deny()
            return
        }
        Store.updateConfig { c ->
            val list = if (exists) c.schedules.map { if (it.id == s.id) s else it } else c.schedules + s
            c.copy(schedules = list)
        }
    }

    fun deleteSchedule(id: String) {
        if (scheduleLocked(id)) {
            denyLocked()
            return
        }
        if (locked()) {
            deny()
            return
        }
        Store.updateConfig { c -> c.copy(schedules = c.schedules.filterNot { it.id == id }) }
    }

    fun toggleSchedule(id: String, on: Boolean) {
        if (!on && scheduleLocked(id)) {
            denyLocked()
            return
        }
        if (locked() && !on) {
            deny()
            return
        }
        Store.updateConfig { c -> c.copy(schedules = c.schedules.map { if (it.id == id) it.copy(enabled = on) else it }) }
    }

    // ------------------------------------------------------------ concentration / engagement / réglages

    fun startFocus(minutes: Int) {
        val c = Store.config.value
        val empty = if (c.focusScope == "custom") c.focusPkgs.isEmpty() else c.limits.isEmpty() && c.schedules.none { it.enabled }
        if (empty) {
            messages.tryEmit(
                if (c.focusScope == "custom") "Choisis d'abord les applis à bloquer (Réglages → Concentration)."
                else "Ajoute d'abord des applis dans « Limites » ou « Horaires »."
            )
            return
        }
        Store.updateConfig { it.copy(focusUntil = System.currentTimeMillis() + minutes * 60_000L, focusDefaultMin = minutes) }
        messages.tryEmit("Concentration lancée pour ${com.zenecran.data.fmtMin(minutes)}.")
    }

    /** Réglage sans effet sur la sévérité (apparence, accueil, textes…). */
    fun set(f: (com.zenecran.data.Config) -> com.zenecran.data.Config) {
        Store.updateConfig(f)
    }

    /** Réglage qui peut assouplir le blocage : refusé pendant le mode engagement. */
    fun setLoosening(f: (com.zenecran.data.Config) -> com.zenecran.data.Config) {
        if (locked()) {
            deny()
            return
        }
        Store.updateConfig(f)
    }

    fun stopFocus() {
        if (locked()) {
            deny()
            return
        }
        Store.updateConfig { it.copy(focusUntil = 0L) }
    }

    fun setGoal(min: Int) {
        Store.updateConfig { it.copy(goalMin = min.coerceIn(30, 720)) }
    }

    /** hours = 0 -> jusqu'à minuit ce soir. */
    fun enableStrict(hours: Int) {
        val until = if (hours == 0) {
            UsageRepo.dayStart(LocalDate.now().plusDays(1))
        } else {
            System.currentTimeMillis() + hours * 3_600_000L
        }
        Store.updateConfig { it.copy(strictUntil = until) }
        messages.tryEmit("Mode engagement activé. Courage !")
    }

    fun setDiagnostic(on: Boolean) {
        Store.updateConfig { it.copy(diagnostic = on) }
        if (!on) Store.clearDumps()
    }

    // ------------------------------------------------------------ personnalisation

    fun setAccent(i: Int) {
        Store.updateConfig { it.copy(accent = i) }
    }

    fun setAmoled(on: Boolean) {
        Store.updateConfig { it.copy(amoled = on) }
    }

    fun setQuote(s: String) {
        Store.updateConfig { it.copy(quote = s.take(120)) }
    }

    /** Réglages du bouton « +minutes ». Verrouillés pendant le mode engagement. */
    fun setExt(waitSec: Int? = null, minutes: Int? = null, max: Int? = null) {
        if (locked()) {
            deny()
            return
        }
        Store.updateConfig {
            it.copy(
                extWaitSec = waitSec ?: it.extWaitSec,
                extMinutes = minutes ?: it.extMinutes,
                extMax = max ?: it.extMax,
            )
        }
    }

    fun setWarn(min: Int) {
        Store.updateConfig { it.copy(warnMin = min) }
    }


    // ------------------------------------------------------------ règles personnalisées

    fun addCustomRule(r: CustomRule) {
        Store.updateConfig { it.copy(customRules = it.customRules + r) }
    }

    fun deleteCustomRule(id: String) {
        val c = Store.config.value
        if (locked() && c.rules[id]?.enabled == true) {
            deny()
            return
        }
        Store.updateConfig { it.copy(customRules = it.customRules.filterNot { r -> r.id == id }, rules = it.rules - id) }
    }

    // ------------------------------------------------------------ captures

    fun setCaptureMode(on: Boolean) {
        Store.updateConfig { it.copy(captureMode = on) }
        if (on) messages.tryEmit("Bulle activée : va sur l'écran à bloquer et touche 📸. Le blocage de contenu est en pause.")
    }

    /** Crée la règle proposée, l'active et ferme la bulle pour pouvoir tester tout de suite. */
    fun createRuleFromCapture(r: CustomRule) {
        Store.updateConfig {
            it.copy(
                customRules = it.customRules + r,
                rules = it.rules + (r.id to RuleConfig(true, 0)),
                captureMode = false,
            )
        }
        messages.tryEmit("Règle « ${r.title} » créée et activée. Bulle fermée : retourne dans l'appli pour tester.")
    }

    // ------------------------------------------------------------ pause d'urgence

    fun pausesLeft(): Int {
        val c = Store.config.value
        return if (c.pauseMaxPerDay >= 99) 99 else (c.pauseMaxPerDay - Store.daily().pauses).coerceAtLeast(0)
    }

    /** Raison pour laquelle la pause est impossible, ou null si elle est permise. */
    fun pauseBlockedReason(): String? {
        val c = Store.config.value
        return when {
            c.pauseMaxPerDay == 0 -> "La pause d'urgence est désactivée (Réglages → Pause d'urgence)."
            pausesLeft() == 0 -> "Plus de pause disponible aujourd'hui (${c.pauseMaxPerDay} déjà utilisée${if (c.pauseMaxPerDay > 1) "s" else ""})."
            c.isStrict() && !c.pauseInStrict -> "Mode engagement actif : la pause d'urgence n'est pas permise."
            else -> null
        }
    }

    fun startPause(minutes: Int) {
        pauseBlockedReason()?.let {
            messages.tryEmit(it)
            return
        }
        val m = minutes.coerceIn(1, Store.config.value.pauseMaxMin)
        Store.updateConfig { it.copy(pauseUntil = System.currentTimeMillis() + m * 60_000L) }
        Store.updateDaily { it.copy(pauses = it.pauses + 1) }
        messages.tryEmit("Blocages en pause pendant ${com.zenecran.data.fmtMin(m)}.")
    }

    fun stopPause() {
        Store.updateConfig { it.copy(pauseUntil = 0L) }
        messages.tryEmit("Blocages réactivés.")
    }

    fun say(msg: String) {
        messages.tryEmit(msg)
    }
}
