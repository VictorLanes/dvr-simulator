package com.victorlanes.dvrsim.net

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections

/** Informações reais de rede do aparelho (IP, interface, gateway) e checagem de porta. */
object NetInfo {

    data class Addr(val iface: String, val ip: String)

    /** Todos os IPv4 ativos (sem loopback). */
    fun ipv4List(): List<Addr> {
        val out = mutableListOf<Addr>()
        try {
            for (nif in Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in Collections.list(nif.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        out.add(Addr(nif.name ?: "net", addr.hostAddress ?: ""))
                    }
                }
            }
        } catch (e: Exception) { /* ignora */ }
        return out
    }

    /** IP principal (prioriza Wi-Fi). */
    fun primary(): Addr? {
        val list = ipv4List()
        return list.firstOrNull { it.iface.contains("wlan", true) }
            ?: list.firstOrNull { it.iface.contains("eth", true) || it.iface.contains("ap", true) }
            ?: list.firstOrNull()
    }

    /** Gateway (roteador) estimado a partir do Wi-Fi; cai para .1 da sub-rede. */
    @Suppress("DEPRECATION")
    fun gateway(context: Context): String? {
        try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val gw = wifi?.dhcpInfo?.gateway ?: 0
            if (gw != 0) {
                return "%d.%d.%d.%d".format(gw and 0xff, gw shr 8 and 0xff, gw shr 16 and 0xff, gw shr 24 and 0xff)
            }
        } catch (e: Exception) { /* ignora */ }
        // fallback: troca o último octeto do IP principal por 1
        primary()?.ip?.let { ip ->
            val p = ip.split(".")
            if (p.size == 4) return "${p[0]}.${p[1]}.${p[2]}.1"
        }
        return null
    }

    /** Testa se há algo ouvindo em 127.0.0.1:porta (confirma servidor ativo). */
    fun isListening(port: Int, timeoutMs: Int = 1500): Boolean {
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
                true
            }
        } catch (e: Exception) { false }
    }
}
