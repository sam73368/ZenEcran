package com.zenecran.ui

import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import com.zenecran.data.fmtClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// =====================================================================================  conteneurs

@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlight: Color? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    var m = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Z.card)
    m = if (highlight != null) {
        m.border(1.dp, Brush.linearGradient(listOf(highlight.copy(alpha = 0.7f), highlight.copy(alpha = 0.05f))), shape)
    } else {
        m.border(1.dp, Z.line.copy(alpha = 0.6f), shape)
    }
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(modifier = m.padding(padding), content = content)
}

/** Grand titre de page avec sous-titre et action à droite. */
@Composable
fun PageHeader(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Z.textHi, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = Z.textLo, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp),
        color = Z.textLo,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
}

@Composable
fun Pill(text: String, color: Color = Z.cardHi, textColor: Color = Z.textHi, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

/** Icône dans une pastille colorée (lignes de réglages). */
@Composable
fun IconBubble(icon: ImageVector, color: Color, size: Dp = 38.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            try {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Z.cardHi),
        contentAlignment = Alignment.Center,
    ) {
        bmp?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

// =====================================================================================  lignes de réglages

/** Ligne de réglage : icône, titre, sous-titre, valeur et flèche. */
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = Z.teal,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBubble(icon, iconColor)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Z.textHi, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Z.textLo, fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(value, color = Z.teal, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (onClick != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Z.textLo)
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    iconColor: Color = Z.teal,
    onChange: (Boolean) -> Unit,
) {
    SettingRow(title, subtitle, icon, iconColor, onClick = if (enabled) ({ onChange(!checked) }) else null) {
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled, colors = zenSwitchColors())
    }
}

@Composable
fun zenSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Z.teal,
    checkedThumbColor = Z.onTeal,
    uncheckedTrackColor = Z.cardHi,
    uncheckedThumbColor = Z.textLo,
    uncheckedBorderColor = Z.textLo.copy(alpha = 0.6f),
)

/** Petit libellé au-dessus d'un groupe de choix. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Z.textLo, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = modifier.padding(top = 10.dp, bottom = 6.dp))
}

/** Choix sous forme de puces qui passent à la ligne (rien n'est coupé). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceChips(
    options: List<Pair<String, T>>,
    selected: T?,
    enabled: Boolean = true,
    isEnabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (label, v) ->
            val sel = v == selected
            val on = enabled && isEnabled(v)
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (sel) Z.teal else Z.cardHi)
                    .border(1.dp, if (sel) Z.teal else Z.line, RoundedCornerShape(14.dp))
                    .clickable(enabled = on) { onSelect(v) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    label,
                    color = when {
                        sel -> Z.onTeal
                        on -> Z.textHi
                        else -> Z.textLo.copy(alpha = 0.5f)
                    },
                    fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

/** Curseur avec valeur affichée ; la valeur est enregistrée quand on relâche. */
@Composable
fun ValueSlider(
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    format: (Int) -> String,
    enabled: Boolean = true,
    label: String? = null,
    onCommit: (Int) -> Unit,
) {
    var tmp by remember(value) { mutableFloatStateOf(value.coerceIn(min, max).toFloat()) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (label != null) Text(label, color = Z.textLo, fontSize = 13.sp, modifier = Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
            Text(format(tmp.toInt()), color = if (enabled) Z.teal else Z.textLo, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = tmp,
            onValueChange = { tmp = ((Math.round(it / step) * step).coerceIn(min, max)).toFloat() },
            onValueChangeFinished = { onCommit(tmp.toInt()) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (((max - min) / step) - 1).coerceAtLeast(0),
            enabled = enabled && max > min,
            colors = SliderDefaults.colors(
                thumbColor = Z.teal, activeTrackColor = Z.teal, inactiveTrackColor = Z.cardHi,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Z.cardHi),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMinus) { Icon(Icons.Rounded.Remove, "Moins", tint = Z.textHi) }
        Text(value, color = Z.teal, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
        IconButton(onClick = onPlus) { Icon(Icons.Rounded.Add, "Plus", tint = Z.textHi) }
    }
}

/** En-tête repliable (flèche qui tourne). */
@Composable
fun Expandable(
    expanded: Boolean,
    onToggle: () -> Unit,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(220), label = "arrow")
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { header() }
            Icon(Icons.Rounded.ExpandMore, if (expanded) "Replier" else "Déplier", tint = Z.textLo, modifier = Modifier.rotate(rot))
        }
        AnimatedVisibility(expanded) { Column(content = content) }
    }
}

@Composable
fun EmptyState(emoji: String, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 40.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, color = Z.textHi, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Z.textLo, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

// =====================================================================================  graphiques

@Composable
fun UsageRing(progress: Float, center: String, caption: String, modifier: Modifier = Modifier, size: Dp = 210.dp) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    val color = when {
        progress < 0.7f -> Z.teal
        progress < 1f -> Z.amber
        else -> Z.red
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(Z.cardHi, 135f, 270f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            if (anim > 0.005f) {
                drawArc(
                    Brush.sweepGradient(listOf(color.copy(alpha = 0.55f), color, color.copy(alpha = 0.55f))),
                    135f, 270f * anim, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(center, color = Z.textHi, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text(caption, color = Z.textLo, fontSize = 13.sp)
        }
    }
}

@Composable
fun WeekChart(values: List<Long>, labels: List<String>, goalMs: Long, modifier: Modifier = Modifier) {
    val maxV = maxOf(values.maxOrNull() ?: 0L, goalMs, 1L).toFloat()
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            values.forEachIndexed { i, v ->
                val h = v / 3_600_000f
                Text(
                    if (v < 60_000L) "–" else if (h < 1f) "${(v / 60_000L)}m" else "%.1fh".format(h).replace('.', ','),
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = if (i == values.lastIndex) Z.teal else Z.textLo, fontSize = 10.sp,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = values.size
            val gap = 10.dp.toPx()
            val barW = (size.width - gap * (n - 1)) / n
            val goalY = size.height - size.height * (goalMs / maxV)
            values.forEachIndexed { i, v ->
                val h = maxOf(size.height * (v / maxV), 6.dp.toPx())
                val today = i == n - 1
                val over = v > goalMs
                val c = when {
                    today -> Z.teal
                    over -> Z.red.copy(alpha = 0.55f)
                    else -> Z.violet.copy(alpha = 0.55f)
                }
                drawRoundRect(
                    Brush.verticalGradient(listOf(c, c.copy(alpha = c.alpha * 0.55f)), startY = size.height - h, endY = size.height),
                    topLeft = Offset(i * (barW + gap), size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(9.dp.toPx()),
                )
            }
            drawLine(
                Z.textHi.copy(alpha = 0.45f), Offset(0f, goalY), Offset(size.width, goalY), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEachIndexed { i, l ->
                Text(
                    l, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = if (i == labels.lastIndex) Z.teal else Z.textLo, fontSize = 12.sp,
                    fontWeight = if (i == labels.lastIndex) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** Barre de 24 h montrant la plage bloquée et l'heure actuelle. */
@Composable
fun TimelineBar(startMin: Int, endMin: Int, color: Color, nowMin: Int?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val w = size.width
            val r = CornerRadius(5.dp.toPx())
            drawRoundRect(Z.cardHi, size = size, cornerRadius = r)
            fun seg(a: Int, b: Int) {
                drawRoundRect(color, topLeft = Offset(w * a / 1440f, 0f), size = Size(w * (b - a) / 1440f, size.height), cornerRadius = r)
            }
            when {
                startMin == endMin -> seg(0, 1440)
                startMin < endMin -> seg(startMin, endMin)
                else -> {
                    seg(startMin, 1440)
                    seg(0, endMin)
                }
            }
            if (nowMin != null) {
                val x = w * nowMin / 1440f
                drawLine(Z.textHi, Offset(x, -2.dp.toPx()), Offset(x, size.height + 2.dp.toPx()), 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0h", "6h", "12h", "18h", "24h").forEach { Text(it, color = Z.textLo, fontSize = 10.sp) }
        }
    }
}

// =====================================================================================  heures

@Composable
fun TimeBox(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Z.cardHi)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Z.textHi else Z.textLo, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val st = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Z.card) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = st)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Annuler") }
                    TextButton(onClick = { onConfirm(st.hour * 60 + st.minute) }) { Text("OK") }
                }
            }
        }
    }
}

/** Sélecteur « de … à … » avec deux boîtes d'heure. */
@Composable
fun TimeRange(start: Int, end: Int, enabled: Boolean = true, onChange: (Int, Int) -> Unit) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TimeBox(fmtClock(start), enabled, Modifier.weight(1f)) { pickStart = true }
        Text("→", color = Z.textLo, fontSize = 20.sp)
        TimeBox(fmtClock(end), enabled, Modifier.weight(1f)) { pickEnd = true }
    }
    if (pickStart) TimeDialog(start, { pickStart = false }) { onChange(it, end); pickStart = false }
    if (pickEnd) TimeDialog(end, { pickEnd = false }) { onChange(start, it); pickEnd = false }
}

private val dayLetters = listOf("L", "M", "M", "J", "V", "S", "D")

/** Sept pastilles de jours, plus raccourcis Tous / Semaine / Week-end. */
@Composable
fun DayPicker(days: Set<Int>, enabled: Boolean = true, onChange: (Set<Int>) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in 1..7) {
                val on = d in days
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) Z.teal else Z.cardHi)
                        .clickable(enabled = enabled) { onChange(if (on) days - d else days + d) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(dayLetters[d - 1], color = if (on) Z.onTeal else Z.textHi, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row {
            TextButton(onClick = { onChange((1..7).toSet()) }, enabled = enabled) { Text("Tous", fontSize = 12.sp) }
            TextButton(onClick = { onChange(setOf(1, 2, 3, 4, 5)) }, enabled = enabled) { Text("Semaine", fontSize = 12.sp) }
            TextButton(onClick = { onChange(setOf(6, 7)) }, enabled = enabled) { Text("Week-end", fontSize = 12.sp) }
        }
    }
}

// =====================================================================================  état de l'appli

fun openUsageAccess(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openAccessibility(ctx: Context) {
    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun openAppInfo(ctx: Context) {
    ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

fun openBatterySettings(ctx: Context) {
    try {
        @android.annotation.SuppressLint("BatteryLife")
        val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (ok) Z.green.copy(alpha = 0.18f) else Z.red.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh, null,
                tint = if (ok) Z.green else Z.red, modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = Z.textHi, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!ok) TextButton(onClick = onClick) { Text(action, color = Z.teal) }
    }
}

/** Le service « bat » chaque seconde : vrai s'il tourne réellement. */
@Composable
fun rememberServiceAlive(): Boolean {
    val beat by com.zenecran.data.Store.beat.collectAsState()
    val now by produceState(android.os.SystemClock.elapsedRealtime()) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            value = android.os.SystemClock.elapsedRealtime()
        }
    }
    return beat > 0 && now - beat < 5000
}

/**
 * État réel de l'appli : autorisations et service qui tourne vraiment.
 * alwaysShow = false : n'apparaît que s'il manque quelque chose.
 */
@Composable
fun StatusCard(ui: UiState, alwaysShow: Boolean) {
    val ctx = LocalContext.current
    val alive = rememberServiceAlive()
    val allOk = ui.hasUsage && ui.hasAccessibility && alive && ui.batteryOk
    if (!alwaysShow && allOk) return
    var open by remember { mutableStateOf(!allOk) }
    ZenCard(highlight = if (allOk) Z.green else Z.amber) {
        Expandable(open, { open = !open }, header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (allOk) Z.green else Z.amber))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        if (allOk) "Protection active" else "À configurer",
                        color = Z.textHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (allOk) "Service, statistiques et batterie : tout est bon" else "Il manque une autorisation pour bloquer",
                        color = Z.textLo, fontSize = 12.sp,
                    )
                }
            }
        }) {
            Spacer(Modifier.height(6.dp))
            StatusRow("Accès aux statistiques d'utilisation", ui.hasUsage, "Autoriser") { openUsageAccess(ctx) }
            StatusRow(
                when {
                    !ui.hasAccessibility -> "Service de blocage désactivé"
                    !alive -> "Service activé mais ne répond pas"
                    else -> "Service de blocage actif"
                },
                ui.hasAccessibility && alive, "Activer",
            ) { openAccessibility(ctx) }
            StatusRow("Batterie sans restriction", ui.batteryOk, "Autoriser") { openBatterySettings(ctx) }
            if (!ui.hasAccessibility) {
                Text(
                    "Réglages → Accessibilité → Applis installées → Zen Écran → activer. Si c'est grisé (Android 13+) : " +
                        "« Infos de l'appli » → menu ⋮ → « Autoriser les paramètres restreints », puis réessaie.",
                    color = Z.textLo, fontSize = 12.sp,
                )
                TextButton(onClick = { openAppInfo(ctx) }) { Text("Ouvrir les infos de l'appli", color = Z.teal) }
            } else if (!alive) {
                Text(
                    "Android a arrêté le service. Désactive puis réactive Zen Écran dans Accessibilité.",
                    color = Z.textLo, fontSize = 12.sp,
                )
            }
        }
    }
}

// =====================================================================================  choix d'une durée

/** Bouton rond ; maintenir le doigt répète l'action de plus en plus vite. */
@Composable
fun RepeatButton(icon: ImageVector, desc: String, enabled: Boolean = true, onStep: () -> Unit) {
    val step by androidx.compose.runtime.rememberUpdatedState(onStep)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (enabled) Z.cardHi else Z.cardHi.copy(alpha = 0.4f))
            .then(
                if (enabled) Modifier.pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        step()
                        val job = scope.launch {
                            delay(420)
                            var d = 120L
                            while (true) {
                                step()
                                delay(d)
                                d = maxOf(45L, d - 10L)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    })
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = if (enabled) Z.textHi else Z.textLo, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun DurationWheel(value: Int, unit: String, pad: Boolean, enabled: Boolean, onUp: () -> Unit, onDown: () -> Unit, onTap: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RepeatButton(Icons.Rounded.KeyboardArrowUp, "Plus de $unit", enabled, onUp)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .size(width = 96.dp, height = 76.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Z.cardHi)
                .border(1.dp, Z.teal.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .clickable(enabled = enabled, onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (pad) "%02d".format(value) else "$value", color = Z.teal, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        }
        Text(unit, color = Z.textLo, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(4.dp))
        RepeatButton(Icons.Rounded.KeyboardArrowDown, "Moins de $unit", enabled, onDown)
    }
}

/**
 * Choix d'une durée : molettes heures / minutes (▲▼, maintenir pour accélérer),
 * saisie au clavier en touchant un chiffre, et choix rapides.
 * Chaque changement est enregistré tout de suite.
 */
@Composable
fun DurationPicker(
    minutes: Int,
    onChange: (Int) -> Unit,
    min: Int = 0,
    max: Int = 720,
    step: Int = 5,
    zeroLabel: String = "Aucune limite",
    presets: List<Int> = listOf(15, 30, 45, 60, 90, 120),
    enabled: Boolean = true,
) {
    val current by androidx.compose.runtime.rememberUpdatedState(minutes)
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    fun set(v: Int) {
        val c = v.coerceIn(min, max)
        if (c != current) change(c)
    }
    var typing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            DurationWheel(minutes / 60, "heures", false, enabled, { set(current + 60) }, { set(current - 60) }) { typing = true }
            Text(":", color = Z.textLo, fontSize = 36.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
            DurationWheel(minutes % 60, "minutes", true, enabled, { set(current + step) }, { set(current - step) }) { typing = true }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (minutes == 0) zeroLabel else fmtDuration(minutes),
            color = if (minutes == 0) Z.amber else Z.textHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = { typing = true }, enabled = enabled) { Text("Saisir au clavier", fontSize = 13.sp) }
        ChoiceChips(
            presets.map { fmtDuration(it) to it } + if (min == 0) listOf(zeroLabel to 0) else emptyList(),
            minutes, enabled,
        ) { set(it) }
    }
    if (typing) {
        var h by remember { mutableStateOf((minutes / 60).toString()) }
        var m by remember { mutableStateOf((minutes % 60).toString()) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { typing = false },
            containerColor = Z.card,
            title = { Text("Durée") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.OutlinedTextField(
                        value = h, onValueChange = { h = it.filter(Char::isDigit).take(2) },
                        label = { Text("heures") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                    Text(" : ", color = Z.textLo, fontSize = 22.sp)
                    androidx.compose.material3.OutlinedTextField(
                        value = m, onValueChange = { m = it.filter(Char::isDigit).take(3) },
                        label = { Text("minutes") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    set((h.toIntOrNull() ?: 0) * 60 + (m.toIntOrNull() ?: 0))
                    typing = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { typing = false }) { Text("Annuler") } },
        )
    }
}

/** « 1 h 30 », « 45 min », « 2 h ». */
fun fmtDuration(m: Int): String = com.zenecran.data.fmtMin(m)
