package com.zenecran.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenecran.data.Store
import com.zenecran.data.fmtMin
import kotlinx.coroutines.delay

/**
 * Pause d'urgence : suspend tous les blocages pour quelques minutes.
 * Un peu de friction (raison à écrire, petite attente, nombre limité par jour) pour éviter de l'utiliser par réflexe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PauseSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val daily by Store.daily.collectAsState()
    val blocked = vm.pauseBlockedReason()
    val wait = if (cfg.isStrict()) cfg.pauseWaitSec * 2 else cfg.pauseWaitSec
    val options = listOf(5, 10, 15, 30, 60).filter { it <= cfg.pauseMaxMin }.ifEmpty { listOf(cfg.pauseMaxMin) }
    var minutes by remember { mutableIntStateOf(options.firstOrNull { it >= 10 } ?: options.last()) }
    var reason by remember { mutableStateOf("") }
    var left by remember { mutableIntStateOf(wait) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Z.card) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 32.dp)) {
            Text("⏸ Pause d'urgence", color = Z.textHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Suspend tous les blocages (limites, horaires, concentration, contenus) pour un moment, puis tout reprend tout seul.",
                color = Z.textLo, fontSize = 13.sp,
            )
            Spacer(Modifier.height(8.dp))
            Pill(
                if (cfg.pauseMaxPerDay >= 99) "Pauses illimitées" else "${vm.pausesLeft()} pause${if (vm.pausesLeft() > 1) "s" else ""} restante${if (vm.pausesLeft() > 1) "s" else ""} aujourd'hui sur ${cfg.pauseMaxPerDay}",
                Z.cardHi, Z.textLo,
            )
            if (blocked != null) {
                Spacer(Modifier.height(14.dp))
                Text(blocked, color = Z.amber, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "En dernier recours : Réglages Android → Accessibilité → Zen Écran → désactiver.",
                    color = Z.textLo, fontSize = 12.sp,
                )
                return@Column
            }
            FieldLabel("Durée")
            ChoiceChips(options.map { fmtMin(it) to it }, minutes) { minutes = it }
            FieldLabel("Pourquoi as-tu besoin d'une pause ?")
            OutlinedTextField(
                value = reason, onValueChange = { reason = it.take(120) }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ex. vérifier un message important") }, shape = RoundedCornerShape(16.dp), maxLines = 2,
            )
            Spacer(Modifier.height(14.dp))
            val ok = left == 0 && reason.trim().length >= 3
            Button(
                onClick = {
                    vm.startPause(minutes)
                    onDismiss()
                },
                enabled = ok,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Z.amber, contentColor = Z.onTeal),
            ) {
                Text(
                    when {
                        left > 0 -> "Prends une respiration… $left s"
                        reason.trim().length < 3 -> "Écris une raison"
                        else -> "Mettre en pause ${fmtMin(minutes)}"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (daily.pauses > 0) {
                Text("Déjà ${daily.pauses} pause${if (daily.pauses > 1) "s" else ""} aujourd'hui.", color = Z.textLo, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
