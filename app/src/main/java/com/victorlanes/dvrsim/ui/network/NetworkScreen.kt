package com.victorlanes.dvrsim.ui.network

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.victorlanes.dvrsim.net.DvrEndpoint
import com.victorlanes.dvrsim.ui.theme.Accent
import com.victorlanes.dvrsim.ui.theme.Ok
import com.victorlanes.dvrsim.ui.theme.Rec
import com.victorlanes.dvrsim.ui.theme.TextMut
import com.victorlanes.dvrsim.ui.theme.Warn

@Composable
fun NetworkScreen(vm: NetworkViewModel) {
    val cfg by vm.cfg.collectAsStateWithLifecycle()
    val net by vm.net.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LazyColumn(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("REDE DO DVR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }

        // ---- status da rede ----
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Status da rede", fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.refreshNet() }) {
                        Icon(Icons.Filled.Refresh, "Atualizar", tint = Accent)
                    }
                }
                KV("IP do aparelho", net.primaryIp.ifBlank { "—" }, big = true)
                KV("IP Tailscale (VPN)", net.tailscaleIp ?: "desligado")
                if (net.ips.size > 1) {
                    Spacer(Modifier.size(4.dp))
                    net.ips.forEach { KV(it.iface, it.ip) }
                }
                KV("Gateway (roteador)", net.gateway ?: "—")
            }
        }

        // ---- servidor RTSP ----
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Servidor RTSP (DVR)", fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface)
                        Text("Transmite as câmeras cadastradas pelo IP do aparelho.",
                            color = TextMut, fontSize = 11.sp)
                    }
                    Switch(
                        checked = cfg.running,
                        onCheckedChange = { on ->
                            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            vm.toggleServer(ctx, on)
                        }
                    )
                }
                if (cfg.statusMsg.isNotBlank()) {
                    Spacer(Modifier.size(8.dp))
                    val c = if (cfg.running && cfg.endpoints.any { it.listening }) Ok
                            else if (cfg.running) Warn else TextMut
                    Text(cfg.statusMsg, color = c, fontSize = 12.sp)
                }
                if (cfg.running && cfg.endpoints.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Text("Use estes endereços no seu VMS:", color = TextMut, fontSize = 12.sp)
                    cfg.endpoints.forEach { ep -> EndpointRow(ep) { copy(ctx, it) } }
                }
                Spacer(Modifier.size(8.dp))
                val batteryOk = remember(cfg.running, net) { ignoresBattery(ctx) }
                if (!batteryOk) {
                    OutlinedButton(onClick = { askIgnoreBattery(ctx) }) {
                        Text("Não deixar o Android pausar o DVR (bateria)")
                    }
                    Text("Sem isso, com a tela apagada o Android pode cortar a transmissão e o VMS perde o ao vivo.",
                        color = Warn, fontSize = 11.sp)
                    Spacer(Modifier.size(8.dp))
                }
                Text("Dica: o endereço \"Rede local\" só funciona com o VMS na mesma rede Wi-Fi. " +
                    "Para o PC continuar vendo ao vivo mesmo trocando de rede, ligue o Tailscale neste " +
                    "aparelho e no PC e cadastre no VMS o endereço \"Tailscale\" (100.x) — ele não muda. " +
                    "No VMS, prefira RTSP por TCP. A porta 554 é bloqueada pelo Android sem root — por isso o padrão é 8554.",
                    color = TextMut, fontSize = 11.sp)
            }
        }

        // ---- portas ----
        item {
            SectionCard {
                Text("Portas do DVR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.size(8.dp))
                PortField("Porta RTSP (vídeo)", cfg.rtspPort) { vm.setRtspPort(it) }
                PortField("Porta TCP / cliente", cfg.tcpPort) { vm.setTcpPort(it) }
                PortField("Porta HTTP / web", cfg.httpPort) { vm.setHttpPort(it) }
                Text("Só a porta RTSP transmite vídeo neste simulador. TCP/HTTP são " +
                    "informativas (como no menu de um DVR). Troque a RTSP e religue o servidor para aplicar.",
                    color = TextMut, fontSize = 11.sp)
            }
        }

        // ---- IP estático ----
        item {
            SectionCard {
                Text("IP estático", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                var ipText by remember(cfg.staticIp) { mutableStateOf(cfg.staticIp) }
                OutlinedTextField(
                    value = ipText,
                    onValueChange = { ipText = it; vm.setStaticIp(it) },
                    label = { Text("IP desejado (ex.: 192.168.1.50)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { openWifi(ctx) }) { Text("Abrir configurações de Wi-Fi") }
                Text("O Android não deixa o app fixar o IP sozinho. Defina este IP no Wi-Fi " +
                    "(IP estático) ou reserve-o no roteador por DHCP, para o DVR manter sempre o mesmo endereço.",
                    color = TextMut, fontSize = 11.sp)
            }
        }

        // ---- roteador / acesso externo ----
        item {
            SectionCard {
                Text("Acesso externo (liberar porta)", fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface)
                Text("Para acessar de fora da rede, encaminhe no roteador a porta externa para " +
                    "${net.primaryIp.ifBlank { "IP_DO_APARELHO" }}:${cfg.rtspPort} (TCP).",
                    color = TextMut, fontSize = 12.sp)
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { openRouter(ctx, net.gateway) }, enabled = net.gateway != null) {
                    Text("Abrir roteador (${net.gateway ?: "—"})")
                }
                Text("Port forwarding é configurado no roteador — nenhum app faz isso sozinho. " +
                    "Em redes externas, lembre que operadoras com CGNAT podem bloquear o acesso.",
                    color = TextMut, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun EndpointRow(ep: DvrEndpoint, onCopy: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp)
            .background(Color(0xFF10212F), RoundedCornerShape(8.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp)
            .background(if (ep.listening) Ok else Rec, RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(ep.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            UrlLine("Rede local", ep.url, onCopy)
            ep.tailscaleUrl?.let { UrlLine("Tailscale", it, onCopy) }
        }
    }
}

@Composable
private fun UrlLine(label: String, url: String, onCopy: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = TextMut, fontSize = 10.sp)
            Text(url, color = Accent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        IconButton(onClick = { onCopy(url) }) {
            Icon(Icons.Filled.ContentCopy, "Copiar", tint = Accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PortField(label: String, value: Int, onCommit: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.filter { c -> c.isDigit() }.take(5)
            text.toIntOrNull()?.let { n -> if (n in 1..65535) onCommit(n) }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    )
}

@Composable
private fun KV(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextMut, fontSize = if (big) 13.sp else 12.sp)
        Text(value, color = if (big) Accent else MaterialTheme.colorScheme.onSurface,
            fontSize = if (big) 16.sp else 12.sp, fontWeight = if (big) FontWeight.Bold else FontWeight.Normal,
            fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}

private fun copy(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("NeuraVision", text))
    Toast.makeText(ctx, "Endereço copiado", Toast.LENGTH_SHORT).show()
}

private fun ignoresBattery(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    val pm = ctx.getSystemService(PowerManager::class.java) ?: return true
    return pm.isIgnoringBatteryOptimizations(ctx.packageName)
}

@android.annotation.SuppressLint("BatteryLife")
private fun askIgnoreBattery(ctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openWifi(ctx: Context) {
    runCatching { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun openRouter(ctx: Context, gateway: String?) {
    if (gateway == null) return
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$gateway"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
