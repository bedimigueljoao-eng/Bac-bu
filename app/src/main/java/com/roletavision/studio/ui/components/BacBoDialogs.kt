package com.roletavision.studio.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.roletavision.studio.engine.BacBoBankrollConfig
import com.roletavision.studio.engine.BacBoOutcome
import com.roletavision.studio.engine.BacBoRoundRecord
import com.roletavision.studio.engine.formatOutcomeShort
import com.roletavision.studio.ocr.BacBoBatchItem
import com.roletavision.studio.ocr.BacBoOcrScanner
import com.roletavision.studio.ui.theme.BankerRed
import com.roletavision.studio.ui.theme.BorderSlate
import com.roletavision.studio.ui.theme.EmeraldWin
import com.roletavision.studio.ui.theme.ObsidianBg
import com.roletavision.studio.ui.theme.ObsidianCard
import com.roletavision.studio.ui.theme.PlayerBlue
import com.roletavision.studio.ui.theme.RoseLoss
import com.roletavision.studio.ui.theme.SlateMuted
import com.roletavision.studio.ui.theme.SlateText
import com.roletavision.studio.ui.theme.TieGold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreloadImportDialog(
    stagedItems: List<BacBoBatchItem>,
    stagedNote: String?,
    isScanningScreenshot: Boolean,
    onPickPhoto: (cropIsPlateOnly: Boolean) -> Unit,
    onUpdateStagedItem: (Int, BacBoOutcome, Int?) -> Unit,
    onRemoveStagedItem: (Int) -> Unit,
    onClearStaged: () -> Unit,
    onCommitItems: (List<BacBoBatchItem>, replace: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTabIsImage by remember { mutableStateOf(true) }
    var cropIsPlateOnly by remember { mutableStateOf(true) }
    var batchText by remember { mutableStateOf("") }
    var selectedStageIdx by remember { mutableStateOf<Int?>(null) }

    val parsedBatch = remember(batchText) {
        BacBoOcrScanner.parseBacBoBatchSequence(batchText)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Carregar Print / Lote", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar diálogo")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTabIsImage,
                        onClick = { activeTabIsImage = true },
                        leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Print / Foto") },
                        modifier = Modifier.testTag("preload_tab_image")
                    )
                    FilterChip(
                        selected = !activeTabIsImage,
                        onClick = { activeTabIsImage = false },
                        leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Lote Texto") },
                        modifier = Modifier.testTag("preload_tab_text")
                    )
                }

                if (activeTabIsImage) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Print é recorte direto da grelha",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = cropIsPlateOnly,
                            onCheckedChange = { cropIsPlateOnly = it },
                            modifier = Modifier.testTag("switch_crop_plate_only")
                        )
                    }

                    Button(
                        onClick = { onPickPhoto(cropIsPlateOnly) },
                        enabled = !isScanningScreenshot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_screenshot_button")
                    ) {
                        if (isScanningScreenshot) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("A analisar print HSV 2D...")
                        } else {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Escolher Print da Galeria")
                        }
                    }

                    if (!stagedNote.isNullOrBlank()) {
                        Text(
                            text = stagedNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }

                    if (stagedItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Células detetadas (${stagedItems.size}): toque para ajustar",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            TextButton(onClick = {
                                selectedStageIdx = null
                                onClearStaged()
                            }) {
                                Text("Limpar")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stagedItems.forEachIndexed { idx, item ->
                                val bg = when (item.outcome) {
                                    BacBoOutcome.P -> PlayerBlue
                                    BacBoOutcome.B -> BankerRed
                                    BacBoOutcome.T -> TieGold
                                }
                                val isSelected = selectedStageIdx == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) Color.White else BorderSlate,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedStageIdx = if (isSelected) null else idx
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${item.outcome.name}${item.total ?: ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        val editIdx = selectedStageIdx
                        if (editIdx != null && editIdx in stagedItems.indices) {
                            val current = stagedItems[editIdx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianBg)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(BacBoOutcome.P, BacBoOutcome.B, BacBoOutcome.T).forEach { out ->
                                    FilterChip(
                                        selected = current.outcome == out,
                                        onClick = { onUpdateStagedItem(editIdx, out, current.total) },
                                        label = { Text(out.name) }
                                    )
                                }
                                TextButton(onClick = {
                                    onRemoveStagedItem(editIdx)
                                    selectedStageIdx = null
                                }) {
                                    Text("Remover", color = RoseLoss)
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Aceita formato compacto (P8 B10 T7) ou português (8 AZUL, 10 VERMELHO, 7 EMPATE).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    OutlinedTextField(
                        value = batchText,
                        onValueChange = { batchText = it },
                        label = { Text("Sequência cronológica") },
                        placeholder = { Text("Ex: P8 P9 B10 T7 B8 P11") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_sequence_input")
                    )
                    Text(
                        text = "Reconhecidos: ${parsedBatch.items.size} · Inválidos: ${parsedBatch.invalidTokens.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (parsedBatch.invalidTokens.isNotEmpty()) TieGold else EmeraldWin
                    )
                }
            }
        },
        confirmButton = {
            val activeItems = if (activeTabIsImage) stagedItems else parsedBatch.items
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (activeItems.isNotEmpty()) {
                            onCommitItems(activeItems, false)
                            onDismiss()
                        }
                    },
                    enabled = activeItems.isNotEmpty(),
                    modifier = Modifier.testTag("import_append_button")
                ) {
                    Text("Anexar")
                }
                Button(
                    onClick = {
                        if (activeItems.isNotEmpty()) {
                            onCommitItems(activeItems, true)
                            onDismiss()
                        }
                    },
                    enabled = activeItems.isNotEmpty(),
                    modifier = Modifier.testTag("import_replace_button")
                ) {
                    Text("Substituir Mesa")
                }
            }
        }
    )
}

@Composable
fun CorrectLastRoundDialog(
    lastRound: BacBoRoundRecord,
    onConfirm: (outcome: BacBoOutcome?, playerTotal: Int?, bankerTotal: Int?, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var outcome by remember { mutableStateOf(lastRound.outcome) }
    var pTotalText by remember { mutableStateOf(lastRound.playerTotal?.toString() ?: "") }
    var bTotalText by remember { mutableStateOf(lastRound.bankerTotal?.toString() ?: "") }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text(
                text = "Corrigir Jogada #${lastRound.roundNumber}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Atual: ${formatOutcomeShort(lastRound.outcome)}" +
                        if (lastRound.winningTotal != null) " (${lastRound.winningTotal})" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        BacBoOutcome.P to "Azul (P)",
                        BacBoOutcome.B to "Verm. (B)",
                        BacBoOutcome.T to "Emp. (T)"
                    ).forEach { (opt, lbl) ->
                        FilterChip(
                            selected = outcome == opt,
                            onClick = { outcome = opt },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pTotalText,
                        onValueChange = { pTotalText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Jogador (2..12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bTotalText,
                        onValueChange = { bTotalText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Banca (2..12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Motivo (opcional)") },
                    placeholder = { Text("Ex: Leitura OCR incorreta") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pt = pTotalText.toIntOrNull()
                    val bt = bTotalText.toIntOrNull()
                    onConfirm(outcome, pt, bt, noteText.ifBlank { null })
                },
                modifier = Modifier.testTag("confirm_correction_button")
            ) {
                Text("Guardar Correção")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun BankrollConfigDialog(
    current: BacBoBankrollConfig,
    onSave: (BacBoBankrollConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var bancaInicial by remember { mutableStateOf(current.bancaInicial.toInt().toString()) }
    var bancaAtual by remember { mutableStateOf(current.bancaAtual.toInt().toString()) }
    var stakePct by remember { mutableStateOf(current.stakePct.toString()) }
    var tiePct by remember { mutableStateOf(current.tieProtectionPct.toString()) }
    var cortePct by remember { mutableStateOf(current.corteMinimoPct.toString()) }
    var stopGreen by remember { mutableStateOf(current.stopGreenPct.toString()) }
    var stopLoss by remember { mutableStateOf(current.stopLossPct.toString()) }
    var maxGale by remember { mutableStateOf(current.maxGale) }
    var autoGordura by remember { mutableStateOf(current.autoGordura) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Configurar Banca & Gestão", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bancaInicial,
                        onValueChange = { bancaInicial = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Banca Inicial (Kz)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bancaAtual,
                        onValueChange = { bancaAtual = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Banca Atual (Kz)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stakePct,
                        onValueChange = { stakePct = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Stake Base (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tiePct,
                        onValueChange = { tiePct = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Proteção Empate (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cortePct,
                        onValueChange = { cortePct = it.filter { c -> c.isDigit() } },
                        label = { Text("Corte Mín. (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stopGreen,
                        onValueChange = { stopGreen = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Stop Green (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stopLoss,
                        onValueChange = { stopLoss = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Stop Loss (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Gale Máximo", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Sem Gale", 1 to "G1 (1x)", 2 to "G2 (2x)").forEach { (g, lbl) ->
                        FilterChip(
                            selected = maxGale == g,
                            onClick = { maxGale = g },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ativar Modo Gordura automático ao bater Stop Green", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = autoGordura, onCheckedChange = { autoGordura = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bi = (bancaInicial.toDoubleOrNull() ?: current.bancaInicial).coerceAtLeast(10.0)
                    val ba = (bancaAtual.toDoubleOrNull() ?: current.bancaAtual).coerceAtLeast(0.0)
                    val sp = (stakePct.toDoubleOrNull() ?: current.stakePct).coerceIn(0.5, 25.0)
                    val tp = (tiePct.toDoubleOrNull() ?: current.tieProtectionPct).coerceIn(0.0, 50.0)
                    val cp = (cortePct.toIntOrNull() ?: current.corteMinimoPct).coerceIn(45, 90)
                    val sg = (stopGreen.toDoubleOrNull() ?: current.stopGreenPct).coerceIn(1.0, 100.0)
                    val sl = (stopLoss.toDoubleOrNull() ?: current.stopLossPct).coerceIn(1.0, 100.0)
                    onSave(
                        current.copy(
                            bancaInicial = bi,
                            bancaAtual = ba,
                            stakePct = sp,
                            tieProtectionPct = tp,
                            corteMinimoPct = cp,
                            stopGreenPct = sg,
                            stopLossPct = sl,
                            maxGale = maxGale,
                            autoGordura = autoGordura
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PlayerBlue),
                modifier = Modifier.testTag("save_bankroll_config_button")
            ) {
                Text("Guardar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
