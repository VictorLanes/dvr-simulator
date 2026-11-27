package com.victorlanes.dvrsim.ui.live

import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.victorlanes.dvrsim.data.db.Channel
import com.victorlanes.dvrsim.data.db.SourceType
import com.victorlanes.dvrsim.ui.theme.Ok
import com.victorlanes.dvrsim.ui.theme.Rec
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CellStatus { CONNECTING, LIVE, OFFLINE }

/**
 * Um quadro de câmera do mosaico, com vídeo (LibVLC), overlay de nome, relógio, REC/OFFLINE,
 * e botões de áudio e snapshot. [mainStream] indica canal expandido (1x1) — caching maior.
 */
@Composable
fun CameraCell(
    libVlc: LibVLC,
    channel: Channel,
    clock: String,
    mainStream: Boolean,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var status by remember { mutableStateOf(CellStatus.CONNECTING) }
    var muted by remember { mutableStateOf(true) }

    val videoLayout = remember { VLCVideoLayout(context) }
    val player = remember { MediaPlayer(libVlc) }

    DisposableEffect(channel.url, channel.sourceType, mainStream) {
        status = CellStatus.CONNECTING
        player.attachViews(videoLayout, null, false, true)
        player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
        val media = Media(libVlc, Uri.parse(channel.url))
        if (channel.sourceType == SourceType.MP4) media.addOption(":input-repeat=65535")
        media.addOption(":network-caching=${if (mainStream) 1200 else 600}")
        media.addOption(":rtsp-tcp")
        player.media = media
        media.release()
        player.volume = if (muted) 0 else 100
        player.setEventListener { ev ->
            when (ev.type) {
                MediaPlayer.Event.Playing -> status = CellStatus.LIVE
                MediaPlayer.Event.EncounteredError -> status = CellStatus.OFFLINE
                MediaPlayer.Event.EndReached -> status = CellStatus.OFFLINE
            }
        }
        player.play()
        onDispose {
            player.setEventListener(null)
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.detachViews() }
        }
    }

    DisposableEffect(Unit) { onDispose { runCatching { player.release() } } }

    LaunchedEffect(muted) { runCatching { player.volume = if (muted) 0 else 100 } }

    Box(modifier.background(Color.Black)) {
        AndroidView(factory = { videoLayout }, modifier = Modifier.fillMaxSize())

        when (status) {
            CellStatus.CONNECTING -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            }
            CellStatus.OFFLINE -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("OFFLINE", color = Rec, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            else -> {}
        }

        // nome do canal (topo-esquerda)
        Chip(text = channel.name, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))

        // relógio (topo-direita)
        Chip(
            text = clock, mono = true,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        )

        // REC piscando / status (baixo-esquerda)
        if (channel.recording && status == CellStatus.LIVE) RecBadge(
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
        )

        // áudio + snapshot (baixo-direita)
        Row(
            Modifier.align(Alignment.BottomEnd).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RoundIcon(
                icon = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                desc = "Áudio"
            ) { muted = !muted }
            RoundIcon(icon = Icons.Filled.CameraAlt, desc = "Foto") {
                val ok = saveSnapshot(videoLayout, channel.name)
                Toast.makeText(
                    context,
                    if (ok != null) "Foto salva em ${ok.parentFile?.name}/${ok.name}" else "Sem imagem para capturar agora",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier, mono: Boolean = false) {
    Text(
        text = text,
        color = Color(0xFFEAF2FA),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        maxLines = 1,
        modifier = modifier
            .background(Color(0xAA000000), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun RecBadge(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "rec")
    val alpha by t.animateFloat(
        initialValue = 1f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "blink"
    )
    Row(
        modifier.background(Color(0xAA000000), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(8.dp).background(Rec.copy(alpha = alpha), CircleShape))
        Text("REC", color = Color(0xFFEAF2FA), fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RoundIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(30.dp).background(Color(0xAA000000), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(30.dp)) {
            Icon(icon, contentDescription = desc, tint = Ok, modifier = Modifier.size(16.dp))
        }
    }
}

// ----- snapshot: pega o bitmap do TextureView interno do VLCVideoLayout -----
private fun findTexture(v: View): TextureView? {
    if (v is TextureView) return v
    if (v is ViewGroup) for (i in 0 until v.childCount) findTexture(v.getChildAt(i))?.let { return it }
    return null
}

private fun saveSnapshot(layout: VLCVideoLayout, name: String): File? {
    val tv = findTexture(layout) ?: return null
    val bmp: Bitmap = tv.bitmap ?: return null
    return try {
        val dir = File(
            layout.context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
            "Snapshots"
        ).apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(dir, "${safe}_$stamp.jpg")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        file
    } catch (e: Exception) { null }
}
