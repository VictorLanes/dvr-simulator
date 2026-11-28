package com.victorlanes.dvrsim.net

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.victorlanes.dvrsim.App
import com.victorlanes.dvrsim.MainActivity
import com.victorlanes.dvrsim.R
import com.victorlanes.dvrsim.data.db.Channel
import com.victorlanes.dvrsim.data.db.SourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

/** Um canal servido pelo "DVR" (endereço RTSP que o VMS deve usar). */
data class DvrEndpoint(
    val name: String,
    val url: String,
    val port: Int,
    val listening: Boolean,
    /** Endereço pelo Tailscale (funciona mesmo com o PC em outra rede). Null se a VPN estiver desligada. */
    val tailscaleUrl: String? = null
)

/**
 * Serviço em primeiro plano que transforma o aparelho num "DVR": transmite cada canal
 * cadastrado por RTSP (via libVLC), uma porta por canal a partir da porta RTSP configurada.
 * Assim o seu VMS se conecta ao IP do aparelho e enxerga as câmeras como um DVR real.
 */
class DvrService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Um canal sendo transmitido: o player do libVLC, a porta e o canal de origem. */
    private class Stream(val channel: Channel, val port: Int, var player: MediaPlayer?)
    private val streams = mutableListOf<Stream>()

    /** Mantêm a CPU e o Wi-Fi acordados com a tela apagada (senão o VMS perde o ao vivo). */
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    /** Último IP da rede local visto — se mudar, as fontes RTSP são reabertas na rede nova. */
    private var lastLanIp: String? = null

    companion object {
        const val ACTION_START = "com.victorlanes.dvrsim.START"
        const val ACTION_STOP = "com.victorlanes.dvrsim.STOP"
        const val EXTRA_PORT = "port"
        private const val CH_ID = "dvr_server"
        private const val NOTIF_ID = 42
        private const val MAX_CHANNELS = 6

        val running = MutableStateFlow(false)
        val status = MutableStateFlow("")
        val endpoints = MutableStateFlow<List<DvrEndpoint>>(emptyList())

        fun start(context: Context, rtspPort: Int) {
            val i = Intent(context, DvrService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, rtspPort)
            }
            ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, DvrService::class.java).apply { action = ACTION_STOP })
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(CH_ID, "Servidor DVR", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            stopSelf()
            return START_NOT_STICKY
        }
        val port = intent?.getIntExtra(EXTRA_PORT, 8554) ?: 8554
        startInForeground()
        acquireLocks()
        status.value = "Iniciando servidor…"
        scope.launch { buildStreams(port) }
        return START_STICKY
    }

    private fun startInForeground() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif: Notification = NotificationCompat.Builder(this, CH_ID)
            .setContentTitle("DVR ativo")
            .setContentText("Transmitindo câmeras por RTSP")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(this, NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private suspend fun buildStreams(basePort: Int) {
        val app = applicationContext as App
        val chans = app.repo.getChannels().take(MAX_CHANNELS)
        if (chans.isEmpty()) {
            status.value = "Nenhuma câmera cadastrada para transmitir."
            running.value = true
            endpoints.value = emptyList()
            return
        }
        val eps = mutableListOf<DvrEndpoint>()
        chans.forEachIndexed { idx, ch ->
            val stream = Stream(ch, basePort + idx, null)
            stream.player = openStream(stream)
            streams.add(stream)
        }

        delay(1800) // tempo para os servidores subirem
        streams.forEach { st ->
            eps.add(DvrEndpoint(st.channel.name, "", st.port, NetInfo.isListening(st.port)))
        }
        endpoints.value = eps
        running.value = true
        lastLanIp = NetInfo.primary()?.ip
        refreshAddresses()
        watchNetwork()
    }

    /**
     * Abre a fonte do canal e a reexpõe como servidor RTSP em 0.0.0.0:porta/live
     * (todas as interfaces: Wi-Fi, dados móveis e Tailscale).
     */
    private fun openStream(st: Stream): MediaPlayer? = try {
        val libVlc = (applicationContext as App).libVlc
        val mp = MediaPlayer(libVlc)
        val media = Media(libVlc, Uri.parse(st.channel.url))
        if (st.channel.sourceType == SourceType.MP4) media.addOption(":input-repeat=65535")
        media.addOption(":sout=#rtp{sdp=rtsp://0.0.0.0:${st.port}/live}")
        media.addOption(":sout-keep")
        media.addOption(":sout-rtp-caching=300")
        mp.media = media
        media.release()
        mp.play()
        mp
    } catch (e: Throwable) { null }

    private fun closePlayer(mp: MediaPlayer?) {
        mp ?: return
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.release() }
    }

    /**
     * Quando a rede local do aparelho muda (ex.: saiu do Wi-Fi para os dados), as fontes RTSP
     * que vinham pela rede antiga travam. Reabre só esses canais; os MP4 (arquivo local) seguem.
     */
    private suspend fun reopenNetworkSources() {
        streams.filter { it.channel.sourceType == SourceType.RTSP }.forEach { st ->
            closePlayer(st.player)
            delay(300) // libera a porta antes de reabrir
            st.player = openStream(st)
        }
        delay(1500)
        endpoints.value = endpoints.value.map { it.copy(listening = NetInfo.isListening(it.port)) }
    }

    /**
     * Recalcula os endereços com os IPs atuais. O servidor escuta em 0.0.0.0 (todas as
     * interfaces), então ele continua funcionando ao trocar de rede — só o endereço mostrado muda.
     */
    private fun refreshAddresses() {
        val lan = NetInfo.primary()?.ip ?: "SEU_IP"
        val ts = NetInfo.tailscale()?.ip
        val eps = endpoints.value.map { ep ->
            ep.copy(
                url = "rtsp://$lan:${ep.port}/live",
                tailscaleUrl = ts?.let { "rtsp://$it:${ep.port}/live" }
            )
        }
        endpoints.value = eps
        if (eps.isEmpty()) return
        val ok = eps.count { it.listening }
        status.value = when {
            ok == 0 -> "O servidor subiu, mas nenhuma porta respondeu. Seu aparelho pode não permitir transmitir RTSP (ou a porta está ocupada)."
            ts != null -> "Servidor ativo · $ok de ${eps.size} canal(is) · Tailscale ligado ($ts): acesso de qualquer rede."
            else -> "Servidor ativo · $ok de ${eps.size} canal(is) ouvindo na rede local. Ligue o Tailscale para acessar de outra rede."
        }
    }

    private var netCallback: ConnectivityManager.NetworkCallback? = null

    /** Atualiza os endereços sempre que o Wi-Fi, os dados móveis ou a VPN (Tailscale) mudarem. */
    private fun watchNetwork() {
        if (netCallback != null) return
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) // inclui a VPN do Tailscale
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { scheduleRefresh() }
            override fun onLost(network: Network) { scheduleRefresh() }
            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) { scheduleRefresh() }
        }
        runCatching { cm.registerNetworkCallback(request, cb); netCallback = cb }
    }

    private fun scheduleRefresh() {
        scope.launch {
            delay(1500) // espera o IP novo ser atribuído
            if (!running.value) return@launch
            val lan = NetInfo.primary()?.ip
            if (lan != null && lastLanIp != null && lan != lastLanIp) {
                status.value = "Rede mudou ($lastLanIp → $lan). Reabrindo as câmeras…"
                lastLanIp = lan
                reopenNetworkSources()
            } else if (lan != null) {
                lastLanIp = lan
            }
            refreshAddresses()
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dvrsim:server")
                ?.apply { setReferenceCounted(false); acquire() }
        }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
            wifiLock = wm?.createWifiLock(mode, "dvrsim:server")
                ?.apply { setReferenceCounted(false); acquire() }
        }
    }

    private fun releaseLocks() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
        wifiLock = null
    }

    private fun unwatchNetwork() {
        val cb = netCallback ?: return
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        netCallback = null
    }

    private fun stopEverything() {
        unwatchNetwork()
        streams.forEach { closePlayer(it.player) }
        streams.clear()
        releaseLocks()
        lastLanIp = null
        running.value = false
        status.value = "Servidor desligado."
        endpoints.value = emptyList()
    }

    override fun onDestroy() {
        stopEverything()
        scope.cancel()
        super.onDestroy()
    }
}
