package com.zenecran.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.zenecran.data.CapNode
import com.zenecran.data.Capture
import com.zenecran.data.CaptureRepo
import com.zenecran.data.CustomRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Une règle proposée à partir de l'élément touché. */
data class RuleIdea(val title: String, val explain: String, val rule: CustomRule, val reliable: Boolean)

private val genericActivities = listOf("MainActivity", "HomeActivity", "LauncherActivity", "MainTabActivity")

/** Propose des règles à partir de l'élément touché (et de l'écran entier). */
fun ruleIdeas(c: Capture, n: CapNode?, newId: () -> String): List<RuleIdea> {
    val out = ArrayList<RuleIdea>()
    val name = n?.label?.take(30)
    if (n != null) {
        val id = n.usableId
        val inBar = n.t > c.screenH * 0.75f || n.b < c.screenH * 0.25f
        if (id != null && (n.sel || ((n.click || n.longClick) && inBar))) {
            out += RuleIdea(
                "Bloquer quand l'onglet « ${name ?: id} » est ouvert",
                "Dès que cet onglet devient actif, Zen Écran te renvoie à l'accueil de l'appli.",
                CustomRule(newId(), c.pkg, name ?: "Onglet", selectedIds = listOf(id), summary = "Onglet « ${name ?: id} » actif"),
                reliable = true,
            )
        } else if (n.sel && name != null) {
            out += RuleIdea(
                "Bloquer quand l'onglet « $name » est sélectionné",
                "Repère l'onglet actif par son nom.",
                CustomRule(newId(), c.pkg, name, selectedLabels = listOf(name.lowercase()), summary = "Onglet « $name » sélectionné"),
                reliable = true,
            )
        }
        if (id != null) {
            out += RuleIdea(
                "Bloquer quand cet élément est affiché",
                "Identifiant interne « $id ». Fiable, mais vérifie qu'il n'apparaît pas aussi sur les écrans que tu veux garder.",
                CustomRule(newId(), c.pkg, name ?: id, ids = listOf(id), summary = "Élément « $id » affiché"),
                reliable = true,
            )
        } else if (n.desc != null && n.desc.length in 2..60) {
            out += RuleIdea(
                "Bloquer quand « ${n.desc.take(40)} » est affiché",
                "Repère cet élément par sa description exacte.",
                CustomRule(newId(), c.pkg, n.desc.take(30), descs = listOf(n.desc), summary = "« ${n.desc.take(40)} » affiché"),
                reliable = false,
            )
        }
        val txt = n.text?.trim()
        if (txt != null && txt.length in 2..40 && n.t < c.screenH * 0.22f) {
            out += RuleIdea(
                "Bloquer les écrans titrés « $txt »",
                "Le titre en haut de l'écran sert de repère.",
                CustomRule(newId(), c.pkg, txt, titles = listOf(txt), summary = "Titre « $txt » en haut de l'écran"),
                reliable = true,
            )
        }
    }
    val act = c.activity?.substringAfterLast('.')
    if (act != null && genericActivities.none { act.equals(it, true) } && !act.contains("Main")) {
        out += RuleIdea(
            "Bloquer tout cet écran ($act)",
            "Cet écran a un nom unique dans l'appli : c'est le repère le plus solide.",
            CustomRule(newId(), c.pkg, act.removeSuffix("Activity"), activities = listOf(act), summary = "Écran $act"),
            reliable = true,
        )
    }
    return out
}

@Composable
fun CaptureScreen(vm: MainViewModel, captureId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = { com.zenecran.data.Store.pickTarget.value = null; onClose() })
    val cap by produceState<Capture?>(null, captureId) {
        value = withContext(Dispatchers.IO) { CaptureRepo.load(ctx, captureId) }
    }
    val img by produceState<ImageBitmap?>(null, captureId) {
        value = withContext(Dispatchers.IO) {
            val f = CaptureRepo.imageFile(ctx, captureId)
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        }
    }
    var selected by remember(captureId) { mutableStateOf<CapNode?>(null) }
    val pickFor by com.zenecran.data.Store.pickTarget.collectAsState()
    val cfgNow by com.zenecran.data.Store.config.collectAsState()
    val pickTitle = pickFor?.let { id -> cfgNow.allFeatures().firstOrNull { it.id == id }?.title }
    val close = {
        com.zenecran.data.Store.pickTarget.value = null
        onClose()
    }
    var note by remember(captureId) { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(Z.bg)
            .statusBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { close() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", tint = Z.textHi) }
            Column(Modifier.weight(1f)) {
                Text(cap?.label ?: "Capture", color = Z.textHi, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    cap?.let { "${it.activityShort} · ${CaptureRepo.when_(it)}" } ?: "",
                    color = Z.textLo, fontSize = 12.sp, maxLines = 1,
                )
            }
            IconButton(onClick = {
                CaptureRepo.delete(ctx, captureId)
                onClose()
            }) { Icon(Icons.Rounded.Delete, "Supprimer", tint = Z.textLo) }
        }
        val c = cap
        if (c == null) {
            Text("Chargement…", color = Z.textLo, modifier = Modifier.padding(20.dp))
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    when {
                        pickFor != null && selected == null -> "Touche le bouton où aller quand « ${pickTitle ?: "le contenu"} » est bloqué."
                        pickFor != null -> "Bouton choisi en couleur. Touche ailleurs pour en choisir un autre."
                        selected == null -> "Touche sur la capture l'élément ou la zone que tu veux bloquer."
                        else -> "Élément choisi en couleur. Touche ailleurs pour en choisir un autre."
                    },
                    color = if (pickFor != null) Z.teal else Z.textLo, fontSize = 13.sp,
                )
            }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CaptureImage(c, img, selected, Modifier.fillMaxWidth(0.82f)) { selected = it }
                }
            }
            selected?.let { n ->
                item {
                    ZenCard {
                        Text("Élément touché", color = Z.textHi, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(n.describe(), color = Z.textLo, fontSize = 12.sp)
                    }
                }
            }
            val target = selected
            if (pickFor != null) {
                if (target != null) {
                    item {
                        Button(
                            onClick = {
                                vm.setRuleTarget(pickFor!!, target)
                                close()
                            },
                            enabled = target.usableId != null || target.label != null,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                        ) { Text("Aller ici : « ${(target.label ?: target.usableId ?: "sans nom").take(30)} »") }
                    }
                    if (target.usableId == null && target.label == null) {
                        item { Text("Ce bouton n'a ni nom ni identifiant : choisis l'élément juste autour.", color = Z.amber, fontSize = 13.sp) }
                    }
                }
            }
            val ideas = if (pickFor != null) emptyList() else ruleIdeas(c, selected) { vm.newScheduleId() }
            if (ideas.isNotEmpty()) {
                item { SectionTitle("RÈGLES PROPOSÉES") }
                items(ideas, key = { it.title }) { idea ->
                    ZenCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(idea.title, color = Z.textHi, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (!idea.reliable) Pill("à tester", Z.cardHi, Z.amber)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(idea.explain, color = Z.textLo, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                vm.createRuleFromCapture(idea.rule)
                                onClose()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Z.teal, contentColor = Z.onTeal),
                        ) { Text("Créer et activer") }
                    }
                }
            } else if (selected != null && pickFor == null) {
                item {
                    Text(
                        "Aucun repère fiable sur cet élément. Essaie un élément voisin (l'onglet, le titre…) ou envoie-moi la capture.",
                        color = Z.amber, fontSize = 13.sp,
                    )
                }
            }
            item { SectionTitle("BESOIN D'AIDE ?") }
            item {
                ZenCard {
                    Text("Décris ce que tu veux en une phrase", color = Z.textHi, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("ex. Bloquer l'onglet Stories mais garder le Chat") },
                        shape = RoundedCornerShape(16.dp),
                        minLines = 2,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { shareCapture(ctx, c, note, selected) },
                        colors = ButtonDefaults.buttonColors(containerColor = Z.violet, contentColor = Z.textHi),
                    ) { Text("Envoyer à Claude (image + texte)") }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Le texte contient ce qui est affiché à l'écran (noms, messages). Ne l'envoie qu'à moi.",
                        color = Z.textLo, fontSize = 11.sp,
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** La capture avec les éléments repérables encadrés ; un toucher choisit le plus petit élément sous le doigt. */
@Composable
private fun CaptureImage(c: Capture, img: ImageBitmap?, selected: CapNode?, modifier: Modifier, onPick: (CapNode?) -> Unit) {
    val boxes = remember(c) { c.nodes.filter { it.interesting } }
    val w = c.screenW.coerceAtLeast(1)
    val h = c.screenH.coerceAtLeast(1)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, Z.cardHi, RoundedCornerShape(16.dp))) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val scale = widthPx / w
        val heightDp = with(density) { (h * scale).toDp() }
        Box(
            Modifier
                .fillMaxWidth()
                .height(heightDp)
                .background(Z.card)
                .pointerInput(c) {
                    detectTapGestures { o ->
                        val x = o.x / scale
                        val y = o.y / scale
                        onPick(boxes.filter { it.contains(x, y) }.minByOrNull { it.area })
                    }
                }
        ) {
            if (img != null) {
                Image(img, contentDescription = "Capture", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            }
            Canvas(Modifier.fillMaxSize()) {
                for (n in boxes) {
                    val isSel = n == selected
                    if (selected != null && !isSel) continue
                    val tl = Offset(n.l * scale, n.t * scale)
                    val sz = Size((n.r - n.l) * scale, (n.b - n.t) * scale)
                    if (isSel) drawRect(Z.teal.copy(alpha = 0.28f), tl, sz)
                    drawRect(
                        if (isSel) Z.teal else Z.violet.copy(alpha = 0.55f), tl, sz,
                        style = Stroke(width = if (isSel) 3.dp.toPx() else 1.dp.toPx()),
                    )
                }
            }
        }
    }
}

/** Partage l'image + un fichier texte (demande, élément touché, éléments de l'écran). */
fun shareCapture(ctx: Context, c: Capture, note: String, selected: CapNode?) {
    try {
        val dir = File(ctx.cacheDir, "diagnostic").apply { mkdirs() }
        val base = "zen-capture-" + c.label.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "appli" } + "-" + c.id
        val txt = File(dir, "$base.txt").apply { writeText(CaptureRepo.toText(c, note, selected)) }
        val uris = arrayListOf(FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", txt))
        val src = CaptureRepo.imageFile(ctx, c.id)
        if (src.exists()) {
            val img = File(dir, "$base.jpg")
            src.copyTo(img, overwrite = true)
            uris += FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", img)
        }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("*/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            .putExtra(Intent.EXTRA_TEXT, note)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val clip = ClipData.newRawUri(base, uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        send.clipData = clip
        ctx.startActivity(Intent.createChooser(send, "Envoyer la capture"))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Partage impossible : ${e.message}", Toast.LENGTH_LONG).show()
    }
}
