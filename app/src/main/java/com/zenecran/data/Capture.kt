package com.zenecran.data

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Un élément de l'écran capturé (position en pixels de l'écran). */
data class CapNode(
    val depth: Int,
    val cls: String,
    val id: String?,
    val desc: String?,
    val text: String?,
    val l: Int,
    val t: Int,
    val r: Int,
    val b: Int,
    val sel: Boolean,
    val click: Boolean,
    val longClick: Boolean,
    val scroll: Boolean,
    val visible: Boolean,
) {
    val area: Long get() = (r - l).toLong().coerceAtLeast(0) * (b - t).toLong().coerceAtLeast(0)
    fun contains(x: Float, y: Float) = x >= l && x <= r && y >= t && y <= b

    /** Identifiant exploitable (les applis en masquent beaucoup : « obfuscated », chiffres, noms d'amis…). */
    val usableId: String?
        get() = id?.takeIf {
            it.isNotBlank() && !it.contains("obfuscated") && !it.first().isDigit() && !it.contains(' ') && it.length <= 60
        }

    val label: String? get() = desc?.takeIf { it.isNotBlank() } ?: text?.takeIf { it.isNotBlank() }

    /** Élément qu'on peut montrer et utiliser dans une règle. */
    val interesting: Boolean
        get() = visible && area > 0 && (usableId != null || label != null || sel || click || scroll)

    fun describe(): String = buildString {
        append(cls)
        usableId?.let { append(" id=").append(it) }
        desc?.takeIf { it.isNotBlank() }?.let { append(" desc=\"").append(it.take(80)).append('"') }
        text?.takeIf { it.isNotBlank() }?.let { append(" text=\"").append(it.take(80)).append('"') }
        if (sel) append(" [SÉLECTIONNÉ]")
        if (click) append(" [appuyable]")
        if (longClick) append(" [appui-long]")
        if (scroll) append(" [défile]")
        if (!visible) append(" [caché]")
    }
}

data class Capture(
    val id: String,
    val pkg: String,
    val label: String,
    val activity: String?,
    val time: Long,
    val screenW: Int,
    val screenH: Int,
    val nodes: List<CapNode>,
) {
    val activityShort: String get() = activity?.substringAfterLast('.') ?: "écran inconnu"
}

/** Captures enregistrées dans le stockage privé de l'appli (les 15 dernières). */
object CaptureRepo {
    private const val KEEP = 15

    private fun dir(ctx: Context) = File(ctx.filesDir, "captures").apply { mkdirs() }
    fun imageFile(ctx: Context, id: String) = File(dir(ctx), "$id.jpg")

    fun save(ctx: Context, c: Capture, bmp: Bitmap?) {
        val o = JSONObject()
            .put("id", c.id).put("pkg", c.pkg).put("label", c.label)
            .put("act", c.activity ?: "").put("time", c.time)
            .put("w", c.screenW).put("h", c.screenH)
        val arr = JSONArray()
        for (n in c.nodes) {
            arr.put(
                JSONArray()
                    .put(n.depth).put(n.cls).put(n.id ?: "").put(n.desc ?: "").put(n.text ?: "")
                    .put(n.l).put(n.t).put(n.r).put(n.b)
                    .put(
                        (if (n.sel) 1 else 0) or (if (n.click) 2 else 0) or (if (n.longClick) 4 else 0) or
                            (if (n.scroll) 8 else 0) or (if (n.visible) 16 else 0)
                    )
            )
        }
        o.put("nodes", arr)
        File(dir(ctx), "${c.id}.json").writeText(o.toString())
        bmp?.let { b -> imageFile(ctx, c.id).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 85, it) } }
        list(ctx).drop(KEEP).forEach { delete(ctx, it.id) }
    }

    fun load(ctx: Context, id: String): Capture? = try {
        val o = JSONObject(File(dir(ctx), "$id.json").readText())
        val arr = o.getJSONArray("nodes")
        val nodes = ArrayList<CapNode>(arr.length())
        for (i in 0 until arr.length()) {
            val a = arr.getJSONArray(i)
            val f = a.getInt(9)
            nodes += CapNode(
                a.getInt(0), a.getString(1), a.getString(2).ifEmpty { null }, a.getString(3).ifEmpty { null },
                a.getString(4).ifEmpty { null }, a.getInt(5), a.getInt(6), a.getInt(7), a.getInt(8),
                f and 1 != 0, f and 2 != 0, f and 4 != 0, f and 8 != 0, f and 16 != 0,
            )
        }
        Capture(
            o.getString("id"), o.getString("pkg"), o.getString("label"), o.getString("act").ifEmpty { null },
            o.getLong("time"), o.getInt("w"), o.getInt("h"), nodes,
        )
    } catch (e: Exception) {
        null
    }

    /** Liste des captures, la plus récente d'abord. */
    fun list(ctx: Context): List<Capture> =
        (dir(ctx).listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .sortedByDescending { it.lastModified() }
            .mapNotNull { load(ctx, it.nameWithoutExtension) }

    fun delete(ctx: Context, id: String) {
        File(dir(ctx), "$id.json").delete()
        imageFile(ctx, id).delete()
    }

    fun when_(c: Capture): String = SimpleDateFormat("d MMM 'à' HH:mm", Locale.getDefault()).format(Date(c.time))

    /** Rapport texte envoyé à Claude : la demande d'abord, puis l'élément choisi, puis tout l'écran. */
    fun toText(c: Capture, note: String, selected: CapNode?): String = buildString {
        append("Zen Écran — capture d'écran\n")
        append("Appli : ").append(c.label).append(" (").append(c.pkg).append(")\n")
        append("Écran (activité) : ").append(c.activity ?: "?").append('\n')
        append("Date : ").append(when_(c)).append('\n')
        append("Taille de l'écran : ").append(c.screenW).append('x').append(c.screenH).append("\n\n")
        append("CE QUE JE VEUX : ").append(note.ifBlank { "(pas de précision)" }).append("\n\n")
        if (selected != null) {
            append("ÉLÉMENT TOUCHÉ : ").append(selected.describe())
            append(" position=").append(pct(c, selected)).append("\n\n")
        }
        append("--- Éléments à l'écran (position en % : x,y largeur×hauteur) ---\n")
        for (n in c.nodes) {
            if (!n.interesting && !(n.area > c.screenW.toLong() * c.screenH / 2)) continue
            append("  ".repeat(minOf(n.depth, 14))).append(n.describe()).append(' ').append(pct(c, n)).append('\n')
        }
    }

    private fun pct(c: Capture, n: CapNode): String {
        val w = c.screenW.coerceAtLeast(1)
        val h = c.screenH.coerceAtLeast(1)
        return "${n.l * 100 / w},${n.t * 100 / h} ${(n.r - n.l) * 100 / w}×${(n.b - n.t) * 100 / h}"
    }
}
