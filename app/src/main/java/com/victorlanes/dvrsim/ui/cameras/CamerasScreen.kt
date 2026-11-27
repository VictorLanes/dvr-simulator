package com.victorlanes.dvrsim.ui.cameras

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.victorlanes.dvrsim.data.db.Channel
import com.victorlanes.dvrsim.data.db.SourceType
import com.victorlanes.dvrsim.ui.theme.Accent
import com.victorlanes.dvrsim.ui.theme.Ok
import com.victorlanes.dvrsim.ui.theme.Rec
import com.victorlanes.dvrsim.ui.theme.TextMut

@Composable
fun CamerasScreen(vm: CamerasViewModel) {
    val channels by vm.channels.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Channel?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Channel(name = "CAM ${channels.size + 1}") },
                containerColor = Accent,
                contentColor = androidx.compose.ui.graphics.Color(0xFF04121C),
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Câmera") }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CÂMERAS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { vm.loadPreset() }) { Text("Carregar preset de teste") }
            }

            if (channels.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("Nenhuma câmera.\nToque em + para adicionar ou carregue o preset.",
                        color = TextMut, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(channels, key = { it.id }) { ch ->
                        ChannelRow(ch, onEdit = { editing = ch }, onDelete = { vm.delete(ch) })
                    }
                }
            }
        }
    }

    editing?.let { ch ->
        ChannelDialog(
            initial = ch,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null }
        )
    }
}

@Composable
private fun ChannelRow(ch: Channel, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ch.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.size(8.dp))
                    if (ch.recording) {
                        Icon(Icons.Filled.FiberManualRecord, null, tint = Rec, modifier = Modifier.size(10.dp))
                    }
                }
                Spacer(Modifier.size(2.dp))
                val tipo = if (ch.sourceType == SourceType.RTSP) "RTSP" else "MP4 local"
                Text(tipo, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(
                    ch.url.ifBlank { "(sem endereço)" },
                    color = TextMut, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Editar", tint = Accent) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Remover", tint = TextMut) }
        }
    }
}

@Composable
private fun ChannelDialog(initial: Channel, onDismiss: () -> Unit, onSave: (Channel) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var type by remember { mutableStateOf(initial.sourceType) }
    var url by remember { mutableStateOf(initial.url) }
    var rec by remember { mutableStateOf(initial.recording) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(initial.copy(name = name.trim(), sourceType = type, url = url.trim(), recording = rec))
                }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        title = { Text(if (initial.id == 0L) "Nova câmera" else "Editar câmera") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome do canal") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Text("Tipo de fonte", fontSize = 12.sp, color = TextMut)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == SourceType.RTSP,
                        onClick = { type = SourceType.RTSP },
                        label = { Text("Stream RTSP") }
                    )
                    FilterChip(
                        selected = type == SourceType.MP4,
                        onClick = { type = SourceType.MP4 },
                        label = { Text("Simulação MP4") }
                    )
                }
                Spacer(Modifier.size(10.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = { Text(if (type == SourceType.RTSP) "URL RTSP" else "Caminho/URL do MP4") },
                    placeholder = {
                        Text(
                            if (type == SourceType.RTSP) "rtsp://admin:senha@192.168.1.100:554/..."
                            else "file:///... ou http://.../video.mp4",
                            fontSize = 11.sp
                        )
                    },
                    singleLine = false, maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = rec, onCheckedChange = { rec = it })
                    Spacer(Modifier.size(8.dp))
                    Text("Gravar este canal", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    )
}
