package com.zenecran.data

/** Vrai si (jour, minute) tombe dans la fenêtre [start, end) des jours donnés (gère le passage de minuit). */
fun windowCovers(days: Set<Int>, startMin: Int, endMin: Int, dayOfWeek: Int, minute: Int): Boolean {
    val yesterday = if (dayOfWeek == 1) 7 else dayOfWeek - 1
    return when {
        startMin == endMin -> dayOfWeek in days
        startMin < endMin -> dayOfWeek in days && minute in startMin until endMin
        else -> (dayOfWeek in days && minute >= startMin) || (yesterday in days && minute < endMin)
    }
}

val ALL_DAYS = setOf(1, 2, 3, 4, 5, 6, 7)

/** Réglage d'une fonctionnalité bloquée (ex. Reels). budgetMin = 0 -> bloquée totalement. */
data class RuleConfig(
    val enabled: Boolean = false,
    val budgetMin: Int = 0,
    /** Où aller quand c'est bloqué : auto (accueil de l'appli), back, leave (quitter l'appli), click (bouton choisi). */
    val action: String = "auto",
    val targetId: String? = null,
    val targetDesc: String? = null,
    val targetName: String? = null,
    /** Petit message à l'écran quand le blocage se déclenche. */
    val toast: Boolean = true,
    /** Blocage actif seulement pendant une plage horaire. */
    val windowOn: Boolean = false,
    val winStart: Int = 8 * 60,
    val winEnd: Int = 17 * 60,
    val winDays: Set<Int> = ALL_DAYS,
) {
    fun activeAt(dayOfWeek: Int, minute: Int): Boolean =
        !windowOn || windowCovers(winDays, winStart, winEnd, dayOfWeek, minute)
}

/** Options propres à une appli limitée. */
data class AppPrefs(
    /** Limite différente samedi et dimanche (null = même limite tous les jours). */
    val weekendMin: Int? = null,
    /** Le bouton « + minutes » est permis pour cette appli. */
    val allowExtra: Boolean = true,
    /** Avertissement avant la limite (null = réglage général). */
    val warnMin: Int? = null,
)

/**
 * Plage horaire pendant laquelle des applis cochées sont interdites.
 * days : 1 = lundi ... 7 = dimanche (java.time.DayOfWeek.value).
 * Si start > end, la plage passe minuit (ex. 22:00 -> 07:00). Si start == end, toute la journée.
 */
data class Schedule(
    val id: String,
    val name: String,
    val pkgs: Set<String> = emptySet(),
    val days: Set<Int> = ALL_DAYS,
    val startMin: Int = 22 * 60,
    val endMin: Int = 7 * 60,
    val enabled: Boolean = true,
    val emoji: String = "🌙",
    val color: Int = 0,
    /** Impossible de la modifier ou de la couper pendant qu'elle est en cours. */
    val lockWhileActive: Boolean = false,
) {
    fun covers(dayOfWeek: Int, minute: Int): Boolean = windowCovers(days, startMin, endMin, dayOfWeek, minute)
}

/** Règle de blocage créée par l'utilisateur pour n'importe quelle appli. */
data class CustomRule(
    val id: String,
    val pkg: String,
    val title: String,
    val selectedLabels: List<String> = emptyList(),
    val ids: List<String> = emptyList(),
    val activities: List<String> = emptyList(),
    val descs: List<String> = emptyList(),
    val titles: List<String> = emptyList(),
    val selectedIds: List<String> = emptyList(),
    /** Ce que la règle surveille, en mots simples (affiché dans la liste). */
    val summary: String = "Règle personnalisée",
)

val HOME_CARDS = listOf("stats", "focus", "week", "top")

data class Config(
    /** App surveillée -> limite quotidienne en minutes (0 = aucune limite, juste surveillée). */
    val limits: Map<String, Int> = emptyMap(),
    val appPrefs: Map<String, AppPrefs> = emptyMap(),
    val rules: Map<String, RuleConfig> = emptyMap(),
    val customRules: List<CustomRule> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
    val goalMin: Int = 180,
    val focusUntil: Long = 0L,
    val strictUntil: Long = 0L,
    val diagnostic: Boolean = false,
    /** Bulle de capture affichée par-dessus les applis (le blocage de contenu est mis en pause). */
    val captureMode: Boolean = false,
    // Concentration
    val focusDefaultMin: Int = 60,
    /** monitored = applis limitées et des horaires ; custom = applis choisies. */
    val focusScope: String = "monitored",
    val focusPkgs: Set<String> = emptySet(),
    // Apparence
    val accent: Int = 0,
    val amoled: Boolean = false,
    /** 0 compact, 1 normal, 2 grand. */
    val textSize: Int = 1,
    // Accueil
    val homeCards: Set<String> = HOME_CARDS.toSet(),
    val topCount: Int = 5,
    // Écran de blocage
    val quote: String = "",
    val quotes: Boolean = true,
    /** full = écran complet ; minimal = sobre, sans animation ni citation. */
    val overlayStyle: String = "full",
    val overlayCloseSec: Int = 45,
    val extMinutes: Int = 5,
    val extMax: Int = 2,
    val extWaitSec: Int = 15,
    val warnMin: Int = 5,
    /** Ancien réglage global (remplacé par la destination de chaque blocage), gardé pour la compatibilité. */
    val featureBack: Boolean = true,
    // Pause d'urgence
    val pauseUntil: Long = 0L,
    val pauseMaxPerDay: Int = 3,
    val pauseWaitSec: Int = 20,
    val pauseMaxMin: Int = 30,
    /** La pause reste possible pendant le mode engagement (avec plus d'attente). */
    val pauseInStrict: Boolean = true,
) {
    fun isPaused(now: Long = System.currentTimeMillis()) = pauseUntil > now

    /** Fonctionnalités prédéfinies + règles personnalisées. */
    fun allFeatures(): List<FeatureDef> = Presets.features + customRules.map {
        FeatureDef(
            id = it.id, pkg = it.pkg, title = it.title, subtitle = it.summary,
            ids = it.ids, selectedLabels = it.selectedLabels, activities = it.activities,
            descs = it.descs, titles = it.titles, selectedIds = it.selectedIds,
            homeDescs = listOf("Accueil", "Home"),
        )
    }

    fun isStrict(now: Long = System.currentTimeMillis()) = strictUntil > now
    fun isFocus(now: Long = System.currentTimeMillis()) = focusUntil > now

    fun prefs(pkg: String): AppPrefs = appPrefs[pkg] ?: AppPrefs()

    /** Limite du jour pour cette appli (0 = pas de limite). */
    fun limitFor(pkg: String, dayOfWeek: Int): Int {
        val base = limits[pkg] ?: return 0
        val we = prefs(pkg).weekendMin
        return if (dayOfWeek >= 6 && we != null) we else base
    }

    fun warnFor(pkg: String): Int = prefs(pkg).warnMin ?: warnMin

    /** Plage horaire active qui interdit cette appli en ce moment, s'il y en a une. */
    fun activeSchedule(pkg: String, dayOfWeek: Int, minute: Int): Schedule? =
        schedules.firstOrNull { it.enabled && pkg in it.pkgs && it.covers(dayOfWeek, minute) }

    /** Appli bloquée par le mode concentration. */
    fun focusTargets(pkg: String): Boolean =
        if (focusScope == "custom") pkg in focusPkgs else pkg in limits || schedules.any { it.enabled && pkg in it.pkgs }

    /** Toutes les applis concernées par une limite, une plage horaire ou la concentration. */
    fun isMonitored(pkg: String): Boolean =
        pkg in limits || schedules.any { it.enabled && pkg in it.pkgs } || (focusScope == "custom" && pkg in focusPkgs)
}

/** Compteurs remis à zéro chaque jour. */
data class Daily(
    val day: String = "",
    val featureSec: Map<String, Int> = emptyMap(),
    /** Nombre de « + minutes » accordés aujourd'hui, par appli. */
    val extras: Map<String, Int> = emptyMap(),
    /** Temps au premier plan compté par le service lui-même (ms), par appli. */
    val appMs: Map<String, Int> = emptyMap(),
    /** Nombre de blocages déclenchés aujourd'hui, par appli. */
    val blocks: Map<String, Int> = emptyMap(),
    /** Pauses d'urgence utilisées aujourd'hui. */
    val pauses: Int = 0,
)

data class InstalledApp(val pkg: String, val label: String)

fun fmtMin(m: Int): String = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> "${m / 60} h"
    else -> "${m / 60} h ${"%02d".format(m % 60)}"
}

fun fmtMs(ms: Long): String {
    val m = (ms / 60_000L).toInt()
    return if (m <= 0) "0 min" else fmtMin(m)
}

fun fmtClock(minuteOfDay: Int): String = "%02d:%02d".format((minuteOfDay / 60) % 24, minuteOfDay % 60)

private val dayShort = listOf("lun", "mar", "mer", "jeu", "ven", "sam", "dim")

fun daysSummary(days: Set<Int>): String = when {
    days.size == 7 -> "Tous les jours"
    days == setOf(1, 2, 3, 4, 5) -> "Lun – ven"
    days == setOf(6, 7) -> "Week-end"
    days.isEmpty() -> "Aucun jour"
    else -> days.sorted().joinToString(" ") { dayShort[it - 1] }
}
