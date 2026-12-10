package com.zenecran.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Persistance locale (SharedPreferences + JSON). Partagée entre l'interface et le service. */
object Store {
    private var prefs: SharedPreferences? = null

    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config.asStateFlow()

    private val _daily = MutableStateFlow(Daily(day = today()))
    val daily: StateFlow<Daily> = _daily.asStateFlow()

    /** Dernière capture du Mode diagnostic, par appli. */
    private val _dumps = MutableStateFlow<Map<String, String>>(emptyMap())
    val dumps: StateFlow<Map<String, String>> = _dumps.asStateFlow()

    /** Dernier « battement » du service (SystemClock.elapsedRealtime), pour savoir s'il tourne vraiment. */
    private val _beat = MutableStateFlow(0L)
    val beat: StateFlow<Long> = _beat.asStateFlow()

    /** Capture à ouvrir dans l'inspecteur (demandée par le service quand on touche la bulle). */
    val openCapture = MutableStateFlow<String?>(null)

    /** Ouvrir la fenêtre de pause d'urgence (demandé depuis l'écran de blocage). */
    val openPause = MutableStateFlow(false)

    /** Règle dont on choisit la destination sur une capture (mode « choisir un bouton »). */
    val pickTarget = MutableStateFlow<String?>(null)

    fun beat() {
        _beat.value = android.os.SystemClock.elapsedRealtime()
    }

    fun today(): String = LocalDate.now().toString()

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("zen", Context.MODE_PRIVATE)
        prefs = p
        _config.value = decodeConfig(p.getString("config", null))
        _daily.value = decodeDaily(p.getString("daily", null))
        rollover()
    }

    fun updateConfig(f: (Config) -> Config) {
        _config.value = f(_config.value)
        prefs?.edit()?.putString("config", encodeConfig(_config.value))?.apply()
    }

    fun daily(): Daily {
        rollover()
        return _daily.value
    }

    fun updateDaily(persist: Boolean = true, f: (Daily) -> Daily) {
        rollover()
        _daily.value = f(_daily.value)
        if (persist) flushDaily()
    }

    fun flushDaily() {
        prefs?.edit()?.putString("daily", encodeDaily(_daily.value))?.apply()
    }

    fun setDump(pkg: String, s: String) {
        _dumps.value = _dumps.value + (pkg to s)
    }

    fun clearDumps() {
        _dumps.value = emptyMap()
    }

    private fun rollover() {
        if (_daily.value.day != today()) _daily.value = Daily(day = today())
    }

    // ---------- JSON ----------

    private fun ints(a: JSONArray?): Set<Int> {
        val out = mutableSetOf<Int>()
        if (a != null) for (j in 0 until a.length()) out += a.getInt(j)
        return out
    }

    private fun strs(a: JSONArray?): List<String> {
        val out = mutableListOf<String>()
        if (a != null) for (j in 0 until a.length()) out += a.getString(j)
        return out
    }

    private fun intMap(o: JSONObject?): Map<String, Int> {
        val out = mutableMapOf<String, Int>()
        o?.keys()?.forEach { k -> out[k] = o.optInt(k) }
        return out
    }

    private fun mapObj(m: Map<String, Int>): JSONObject {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, v) }
        return o
    }

    private fun encodeConfig(c: Config): String {
        val o = JSONObject()
        o.put("limits", mapObj(c.limits))
        val prefs = JSONObject()
        c.appPrefs.forEach { (k, v) ->
            prefs.put(k, JSONObject().put("we", v.weekendMin ?: -1).put("ext", v.allowExtra).put("warn", v.warnMin ?: -1))
        }
        o.put("appPrefs", prefs)
        val rules = JSONObject()
        c.rules.forEach { (k, v) ->
            rules.put(
                k,
                JSONObject().put("e", v.enabled).put("b", v.budgetMin).put("a", v.action)
                    .put("ti", v.targetId ?: "").put("td", v.targetDesc ?: "").put("tn", v.targetName ?: "")
                    .put("toast", v.toast).put("w", v.windowOn).put("ws", v.winStart).put("we", v.winEnd)
                    .put("wd", JSONArray(v.winDays.toList())),
            )
        }
        o.put("rules", rules)
        val schedules = JSONArray()
        c.schedules.forEach { s ->
            schedules.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("pkgs", JSONArray(s.pkgs.toList()))
                    .put("days", JSONArray(s.days.toList()))
                    .put("start", s.startMin)
                    .put("end", s.endMin)
                    .put("on", s.enabled)
                    .put("emoji", s.emoji)
                    .put("color", s.color)
                    .put("lock", s.lockWhileActive)
            )
        }
        o.put("schedules", schedules)
        val custom = JSONArray()
        c.customRules.forEach { r ->
            custom.put(
                JSONObject()
                    .put("id", r.id)
                    .put("pkg", r.pkg)
                    .put("title", r.title)
                    .put("labels", JSONArray(r.selectedLabels))
                    .put("ids", JSONArray(r.ids))
                    .put("acts", JSONArray(r.activities))
                    .put("descs", JSONArray(r.descs))
                    .put("titles", JSONArray(r.titles))
                    .put("selIds", JSONArray(r.selectedIds))
                    .put("sum", r.summary)
            )
        }
        o.put("custom", custom)
        o.put("goal", c.goalMin)
        o.put("focus", c.focusUntil)
        o.put("strict", c.strictUntil)
        o.put("diag", c.diagnostic)
        o.put("cap", c.captureMode)
        o.put("focusDef", c.focusDefaultMin)
        o.put("focusScope", c.focusScope)
        o.put("focusPkgs", JSONArray(c.focusPkgs.toList()))
        o.put("accent", c.accent)
        o.put("amoled", c.amoled)
        o.put("textSize", c.textSize)
        o.put("homeCards", JSONArray(c.homeCards.toList()))
        o.put("topCount", c.topCount)
        o.put("quote", c.quote)
        o.put("quotes", c.quotes)
        o.put("ovStyle", c.overlayStyle)
        o.put("ovClose", c.overlayCloseSec)
        o.put("extMin", c.extMinutes)
        o.put("extMax", c.extMax)
        o.put("extWait", c.extWaitSec)
        o.put("warn", c.warnMin)
        o.put("fBack", c.featureBack)
        o.put("pause", c.pauseUntil)
        o.put("pauseMax", c.pauseMaxPerDay)
        o.put("pauseWait", c.pauseWaitSec)
        o.put("pauseMin", c.pauseMaxMin)
        o.put("pauseStrict", c.pauseInStrict)
        return o.toString()
    }

    private fun decodeConfig(s: String?): Config {
        if (s == null) return Config()
        return try {
            val o = JSONObject(s)
            val prefs = mutableMapOf<String, AppPrefs>()
            o.optJSONObject("appPrefs")?.let { p ->
                p.keys().forEach { k ->
                    val x = p.getJSONObject(k)
                    prefs[k] = AppPrefs(
                        weekendMin = x.optInt("we", -1).takeIf { it >= 0 },
                        allowExtra = x.optBoolean("ext", true),
                        warnMin = x.optInt("warn", -1).takeIf { it >= 0 },
                    )
                }
            }
            val rules = mutableMapOf<String, RuleConfig>()
            o.optJSONObject("rules")?.let { r ->
                r.keys().forEach { k ->
                    val x = r.getJSONObject(k)
                    rules[k] = RuleConfig(
                        enabled = x.optBoolean("e"),
                        budgetMin = x.optInt("b"),
                        action = x.optString("a", "auto"),
                        targetId = x.optString("ti").ifEmpty { null },
                        targetDesc = x.optString("td").ifEmpty { null },
                        targetName = x.optString("tn").ifEmpty { null },
                        toast = x.optBoolean("toast", true),
                        windowOn = x.optBoolean("w", false),
                        winStart = x.optInt("ws", 8 * 60),
                        winEnd = x.optInt("we", 17 * 60),
                        winDays = ints(x.optJSONArray("wd")).ifEmpty { ALL_DAYS },
                    )
                }
            }
            val schedules = mutableListOf<Schedule>()
            o.optJSONArray("schedules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val x = arr.getJSONObject(i)
                    schedules += Schedule(
                        id = x.getString("id"),
                        name = x.optString("name", "Plage"),
                        pkgs = strs(x.optJSONArray("pkgs")).toSet(),
                        days = ints(x.optJSONArray("days")),
                        startMin = x.optInt("start", 22 * 60),
                        endMin = x.optInt("end", 7 * 60),
                        enabled = x.optBoolean("on", true),
                        emoji = x.optString("emoji", "🌙").ifEmpty { "🌙" },
                        color = x.optInt("color", 0),
                        lockWhileActive = x.optBoolean("lock", false),
                    )
                }
            }
            val custom = mutableListOf<CustomRule>()
            o.optJSONArray("custom")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val x = arr.getJSONObject(i)
                    custom += CustomRule(
                        x.getString("id"), x.getString("pkg"), x.optString("title", "Règle"),
                        strs(x.optJSONArray("labels")), strs(x.optJSONArray("ids")), strs(x.optJSONArray("acts")),
                        strs(x.optJSONArray("descs")), strs(x.optJSONArray("titles")), strs(x.optJSONArray("selIds")),
                        x.optString("sum", "Règle personnalisée"),
                    )
                }
            }
            Config(
                limits = intMap(o.optJSONObject("limits")),
                appPrefs = prefs,
                rules = rules,
                customRules = custom,
                schedules = schedules,
                goalMin = o.optInt("goal", 180),
                focusUntil = o.optLong("focus", 0L),
                strictUntil = o.optLong("strict", 0L),
                diagnostic = o.optBoolean("diag", false),
                captureMode = o.optBoolean("cap", false),
                focusDefaultMin = o.optInt("focusDef", 60),
                focusScope = o.optString("focusScope", "monitored"),
                focusPkgs = strs(o.optJSONArray("focusPkgs")).toSet(),
                accent = o.optInt("accent", 0),
                amoled = o.optBoolean("amoled", false),
                textSize = o.optInt("textSize", 1),
                homeCards = o.optJSONArray("homeCards")?.let { strs(it).toSet() } ?: HOME_CARDS.toSet(),
                topCount = o.optInt("topCount", 5),
                quote = o.optString("quote", ""),
                quotes = o.optBoolean("quotes", true),
                overlayStyle = o.optString("ovStyle", "full"),
                overlayCloseSec = o.optInt("ovClose", 45),
                extMinutes = o.optInt("extMin", 5),
                extMax = o.optInt("extMax", 2),
                extWaitSec = o.optInt("extWait", 15),
                warnMin = o.optInt("warn", 5),
                featureBack = o.optBoolean("fBack", true),
                pauseUntil = o.optLong("pause", 0L),
                pauseMaxPerDay = o.optInt("pauseMax", 3),
                pauseWaitSec = o.optInt("pauseWait", 20),
                pauseMaxMin = o.optInt("pauseMin", 30),
                pauseInStrict = o.optBoolean("pauseStrict", true),
            )
        } catch (e: Exception) {
            Config()
        }
    }

    private fun encodeDaily(d: Daily): String =
        JSONObject().put("day", d.day)
            .put("f", mapObj(d.featureSec)).put("e", mapObj(d.extras))
            .put("a", mapObj(d.appMs)).put("k", mapObj(d.blocks)).put("p", d.pauses)
            .toString()

    private fun decodeDaily(s: String?): Daily {
        if (s == null) return Daily(day = today())
        return try {
            val o = JSONObject(s)
            Daily(
                o.optString("day", today()),
                intMap(o.optJSONObject("f")), intMap(o.optJSONObject("e")),
                intMap(o.optJSONObject("a")), intMap(o.optJSONObject("k")),
                o.optInt("p", 0),
            )
        } catch (ex: Exception) {
            Daily(day = today())
        }
    }

    /** Compte un blocage déclenché aujourd'hui pour cette appli. */
    fun countBlock(pkg: String) {
        updateDaily { d -> d.copy(blocks = d.blocks + (pkg to ((d.blocks[pkg] ?: 0) + 1))) }
    }
}
