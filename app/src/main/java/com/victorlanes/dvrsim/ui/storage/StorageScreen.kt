package com.victorlanes.dvrsim.ui.storage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.victorlanes.dvrsim.data.db.Recording
import com.victorlanes.dvrsim.ui.theme.Accent
import com.victorlanes.dvrsim.ui.theme.Line
import com.victorlanes.dvrsim.ui.theme.Ok
import com.victorlanes.dvrsim.ui.theme.Rec
import com.victorlanes.dvrsim.ui.theme.TextMut
import com.victorlanes.dvrsim.ui.theme.Warn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val GB = 1_000_000_000L

@Composable
fun StorageScreen(vm: StorageViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    var playing by remember { mutableStateOf<Recording?>(null) }

    LazyColumn(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("ARMAZENAMENTO", fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 2.dp))
        }

        // ---- gauge + números ----
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UsageRing(fraction = s.usedFraction, modifier = Modifier.size(104.dp))
                    Spacer(Modifier.size(16.dp))
                    Column {
                        StatLine("Capacidade", fmt(s.total), MaterialTheme.colorScheme.onSurface)
                        StatLine("Usado", fmt(s.used), Warn)
                        StatLine("Livre", fmt(s.free), Ok)
                        Spacer(Modifier.size(4.dp))
                        Text(
                            if (s.usingVirtual) "HD virtual (simulação)" else "Armazenamento real do aparelho",
                            color = TextMut, fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // ---- HD virtual ----
        item {
            SectionCard {
                Text("Simular HD virtual", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Para demonstrar capacidades maiores que a do celular.", color = TextMut, fontSize = 11.sp)
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Real", !s.usingVirtual) { vm.setVirtualHd(0) }
                    Chip("500 GB", s.virtualHdBytes == 500 * GB) { vm.setVirtualHd(500 * GB) }
                    Chip("1 TB", s.virtualHdBytes == 1000 * GB) { vm.setVirtualHd(1000 * GB) }
                    Chip("2 TB", s.virtualHdBytes == 2000 * GB) { vm.setVirtualHd(2000 * GB) }
                }
            }
        }

        // ---- gravação ----
        item {
            SectionCard {
                Text("Gravação", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Sobrescrever (cíclica)", s.cyclic) { vm.setCyclic(true) }
                    Chip("Parar quando cheio", !s.cyclic) { vm.setCyclic(false) }
                }
                Spacer(Modifier.size(10.dp))
                Text("Bitrate por canal", color = TextMut, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("2 Mbps", s.bitrateMbps == 2f) { vm.setBitrate(2f) }
                    Chip("4 Mbps", s.bitrateMbps == 4f) { vm.setBitrate(4f) }
                    Chip("8 Mbps", s.bitrateMbps == 8f) { vm.setBitrate(8f) }
                }
                Spacer(Modifier.size(10.dp))
                val dias = s.estimatedDays
                val txt = when {
                    s.recordingChannels == 0 -> "Nenhum canal com gravação ligada."
                    dias >= 1 -> "~ ${"%.1f".format(dias)} dias de gravação com ${s.recordingChannels} canal(is) no espaço livre."
                    else -> "~ ${"%.1f".format(dias * 24)} horas de gravação no espaço livre."
                }
                Box(Modifier.fillMaxWidth().background(Color(0xFF10212F), RoundedCornerShape(8.dp)).padding(10.dp)) {
                    Text(txt, color = Accent, fontSize = 12.sp)
                }
            }
        }

        // ---- ações ----
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { vm.generateSimulated() }) { Text("Gerar gravações simuladas") }
                TextButton(onClick = { vm.clearRecordings() }) { Text("Limpar tudo", color = Rec) }
            }
        }

        item {
            Text("Gravações (${s.recordings.size})", fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
        }

        if (s.recordings.isEmpty()) {
            item {
                Text("Nenhuma gravação. Toque em “Gerar gravações simuladas”.",
                    color = TextMut, fontSize = 13.sp)
            }
        } else {
            items(s.recordings, key = { it.id }) { r ->
                RecordingRow(r, onPlay = { playing = r }, onDelete = { vm.deleteRecording(r) })
            }
        }
    }

    playing?.let { r ->
        AlertDialog(
            onDismissRequest = { playing = null },
            confirmButton = { TextButton(onClick = { playing = null }) { Text("Fechar") } },
            title = { Text(r.channelName) },
            text = {
                Column {
                    val d = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(r.startedAt))
                    Text("Início: $d", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    Text("Duração: ${r.durationSec / 60} min", color = TextMut, fontSize = 13.sp)
                    Text("Tamanho: ${fmt(r.sizeBytes)}", color = TextMut, fontSize = 13.sp)
                    Spacer(Modifier.size(8.dp))
                    if (r.simulated || r.filePath == null) {
                        Text("Gravação simulada — sem arquivo de vídeo real nesta demonstração.",
                            color = Warn, fontSize = 12.sp)
                    } else {
                        Text("Arquivo: ${r.filePath}", color = TextMut, fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace)
                    }
                }
            }
        )
    }
}

@Composable
private fun RecordingRow(r: Recording, onPlay: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.channelName, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                val d = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(r.startedAt))
                Text("$d · ${r.durationSec / 60} min · ${fmt(r.sizeBytes)}",
                    color = TextMut, fontSize = 11.sp)
            }
            IconButton(onClick = onPlay) { Icon(Icons.Filled.PlayArrow, "Reproduzir", tint = Accent) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Apagar", tint = TextMut) }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun StatLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextMut, fontSize = 13.sp)
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp) })
}

@Composable
private fun UsageRing(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier) {
            val stroke = 14.dp.toPx()
            val d = Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2)
            drawArc(Line, -90f, 360f, false, topLeft, d, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                if (fraction > 0.9f) Rec else Accent,
                -90f, 360f * fraction, false, topLeft, d,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Text("${(fraction * 100).toInt()}%", fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp)
    }
}

private fun fmt(bytes: Long): String = when {
    bytes >= GB -> "%.1f GB".format(bytes / GB.toDouble())
    bytes >= 1_000_000L -> "%.0f MB".format(bytes / 1_000_000.0)
    bytes >= 1000L -> "%.0f KB".format(bytes / 1000.0)
    else -> "$bytes B"
}
