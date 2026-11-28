package com.victorlanes.dvrsim.ui.network

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.victorlanes.dvrsim.App
import com.victorlanes.dvrsim.net.DvrEndpoint
import com.victorlanes.dvrsim.net.DvrService
import com.victorlanes.dvrsim.net.NetInfo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class NetCfgState(
    val rtspPort: Int = 8554,
    val tcpPort: Int = 37777,
    val httpPort: Int = 8080,
    val staticIp: String = "",
    val running: Boolean = false,
    val statusMsg: String = "",
    val endpoints: List<DvrEndpoint> = emptyList(),
    val channelCount: Int = 0
)

data class NetState(
    val primaryIp: String = "",
    val tailscaleIp: String? = null,
    val ips: List<NetInfo.Addr> = emptyList(),
    val gateway: String? = null
)

class NetworkViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as App).repo

    val cfg: StateFlow<NetCfgState> =
        combine(
            repo.settings.networkFlow,
            DvrService.running,
            DvrService.status,
            DvrService.endpoints,
            repo.channelsFlow
        ) { net, running, status, endpoints, channels ->
            NetCfgState(
                rtspPort = net.rtspPort,
                tcpPort = net.tcpPort,
                httpPort = net.httpPort,
                staticIp = net.staticIp,
                running = running,
                statusMsg = status,
                endpoints = endpoints,
                channelCount = channels.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NetCfgState())

    private val _net = MutableStateFlow(NetState())
    val net: StateFlow<NetState> = _net

    private val cm = app.getSystemService(ConnectivityManager::class.java)
    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { refreshLater() }
        override fun onLost(network: Network) { refreshLater() }
        override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) { refreshLater() }
    }

    init {
        refreshNet()
        // atualiza a tela sozinha quando o Wi-Fi, os dados ou o Tailscale mudarem
        runCatching {
            cm?.registerNetworkCallback(
                NetworkRequest.Builder()
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build(),
                netCallback
            )
        }
    }

    private fun refreshLater() {
        viewModelScope.launch { delay(1500); refreshNet() }
    }

    override fun onCleared() {
        runCatching { cm?.unregisterNetworkCallback(netCallback) }
        super.onCleared()
    }

    fun refreshNet() {
        _net.value = NetState(
            primaryIp = NetInfo.primary()?.ip ?: "",
            tailscaleIp = NetInfo.tailscale()?.ip,
            ips = NetInfo.ipv4List(),
            gateway = NetInfo.gateway(getApplication())
        )
    }

    fun setRtspPort(v: Int) = viewModelScope.launch { repo.settings.setRtspPort(v) }
    fun setTcpPort(v: Int) = viewModelScope.launch { repo.settings.setTcpPort(v) }
    fun setHttpPort(v: Int) = viewModelScope.launch { repo.settings.setHttpPort(v) }
    fun setStaticIp(v: String) = viewModelScope.launch { repo.settings.setStaticIp(v) }

    fun toggleServer(context: Context, enable: Boolean) {
        viewModelScope.launch { repo.settings.setServerEnabled(enable) }
        if (enable) DvrService.start(context, cfg.value.rtspPort)
        else DvrService.stop(context)
    }
}
