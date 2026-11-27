package com.victorlanes.dvrsim.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.victorlanes.dvrsim.data.db.Channel
import com.victorlanes.dvrsim.ui.cameras.CamerasViewModel
import com.victorlanes.dvrsim.ui.theme.Accent
import com.victorlanes.dvrsim.ui.theme.Line
import com.victorlanes.dvrsim.ui.theme.SurfaceHi
import com.victorlanes.dvrsim.ui.theme.TextMut
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveScreen(vm: CamerasViewModel, libVlc: LibVLC) {
    val channels by vm.channels.collectAsStateWithLifecycle()

    var grid by remember { mutableIntStateOf(4) }   // 1, 4 ou 9
    var page by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf<Long?>(null) }

    val fmt = remember { SimpleDateFormat("dd/MM/yyyy  HH:mm:ss", Locale.getDefault()) }
    val clock by produceState(initialValue = fmt.format(Date())) {
        while (true) { value = fmt.format(Date()); delay(1000) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

        // barra superior
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Videocam, null, tint = Accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Text("AO VIVO", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            GridButton("1", grid == 1) { grid = 1; page = 0; expanded = null }
            GridButton("4", grid == 4) { grid = 4; page = 0; expanded = null }
            GridButton("9", grid == 9) { grid = 9; page = 0; expanded = null }
        }

        if (channels.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(
                    "Nenhuma câmera cadastrada.\nAbra a aba Câmeras e toque em “Carregar preset de teste”.",
                    color = TextMut, fontSize = 14.sp
                )
            }
            return
        }

        // tela cheia (1x1 expandido)
        val exp = expanded
        if (exp != null) {
            val ch = channels.firstOrNull { it.id == exp }
            if (ch != null) {
                Box(
                    Modifier.fillMaxSize().pointerInput(exp) {
                        detectTapGestures(onDoubleTap = { expanded = null })
                    }
                ) {
                    CameraCell(libVlc, ch, clock, mainStream = true, modifier = Modifier.fillMaxSize())
                    Text(
                        "Toque duas vezes para voltar",
                        color = Color(0xCCFFFFFF), fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                            .background(Color(0x88000000), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                return
            } else expanded = null
        }

        val cols = when (grid) { 1 -> 1; 9 -> 3; else -> 2 }
        val perPage = cols * cols
        val pages = (channels.size + perPage - 1) / perPage
        if (page >= pages) page = 0
        val slice = channels.drop(page * perPage).take(perPage)

        // mosaico
        Column(Modifier.weight(1f).fillMaxWidth().padding(2.dp)) {
            for (r in 0 until cols) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val ch = slice.getOrNull(idx)
                        Box(Modifier.weight(1f).fillMaxSize().padding(1.dp)) {
                            if (ch != null) CellSlot(libVlc, ch, clock, grid) { expanded = ch.id }
                            else EmptySlot()
                        }
                    }
                }
            }
        }

        // paginação
        if (pages > 1) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) {
                    Icon(Icons.Filled.ChevronLeft, "Anterior", tint = if (page > 0) Accent else Line)
                }
                Text("${page + 1} / $pages", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                IconButton(onClick = { if (page < pages - 1) page++ }, enabled = page < pages - 1) {
                    Icon(Icons.Filled.ChevronRight, "Próxima", tint = if (page < pages - 1) Accent else Line)
                }
            }
        }
    }
}

@Composable
private fun CellSlot(libVlc: LibVLC, ch: Channel, clock: String, grid: Int, onExpand: () -> Unit) {
    Box(
        Modifier.fillMaxSize().pointerInput(ch.id, grid) {
            detectTapGestures(onDoubleTap = { if (grid != 1) onExpand() })
        }
    ) {
        CameraCell(libVlc, ch, clock, mainStream = grid == 1, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun EmptySlot() {
    Box(Modifier.fillMaxSize().background(SurfaceHi), Alignment.Center) {
        Icon(Icons.Filled.Videocam, null, tint = Line, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun GridButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 3.dp).size(32.dp)
            .background(if (active) Accent else SurfaceHi, RoundedCornerShape(6.dp))
            .pointerInput(active) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (active) Color(0xFF04121C) else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold, fontSize = 13.sp
        )
    }
}
