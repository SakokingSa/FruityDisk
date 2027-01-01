package com.example.mangodisk.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

enum class DnsBadge(val label: String) {
    RECOMMENDED("Recommended"),
    BEST_CUSTOM("Best Custom"),
    FASTEST("Fastest"),
    SECURITY("Security"),
    PRIVACY("Privacy"),
    FAMILY("Family")
}

data class DnsPreset(
    val id: String,
    val name: String,
    val hostname: String,
    val blocksAds: Boolean,
    val blocksTrackers: Boolean,
    val blocksMalware: Boolean,
    val blocksAdult: Boolean = false,
    val badge: DnsBadge? = null,
    val summary: String,
    val bestFor: String
)

data class CurrentDnsState(
    val mode: String,
    val specifier: String?
) {
    val isPrivateDnsSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    val displayLabel: String
        get() = when {
            !isPrivateDnsSupported -> "Requires Android 9+"
            mode == "hostname" && !specifier.isNullOrBlank() -> specifier
            mode == "off" -> "Off"
            else -> "Automatic"
        }

    val isCustomHostnameActive: Boolean
        get() = isPrivateDnsSupported && mode == "hostname" && !specifier.isNullOrBlank()
}

object DnsRepository {

    const val DEFAULT_ADGUARD_HOSTNAME = "dns.adguard-dns.com"

    val presets: List<DnsPreset> = listOf(
        DnsPreset(
            id = "adguard",
            name = "AdGuard DNS",
            hostname = "dns.adguard-dns.com",
            blocksAds = true,
            blocksTrackers = true,
            blocksMalware = true,
            badge = DnsBadge.RECOMMENDED,
            summary = "Zero-setup ad, tracker, and phishing blocker with reliable global servers.",
            bestFor = "Best overall pick for most users — works immediately with no account."
        ),
        DnsPreset(
            id = "controld",
            name = "Control D (Ads & Tracking)",
            hostname = "p2.freedns.controld.com",
            blocksAds = true,
            blocksTrackers = true,
            blocksMalware = true,
            summary = "Free zero-config tier blocking ads, trackers, and malicious domains.",
            bestFor = "Great AdGuard alternative if you want fast routing or slightly different blocklists."
        ),
        DnsPreset(
            id = "mullvad",
            name = "Mullvad DNS (Adblock)",
            hostname = "adblock.dns.mullvad.net",
            blocksAds = true,
            blocksTrackers = true,
            blocksMalware = false,
            badge = DnsBadge.PRIVACY,
            summary = "No-logs, encrypted DNS operated by Mullvad with built-in ad & tracker filtering.",
            bestFor = "Privacy-first users who don't need an account or query logs."
        ),
        DnsPreset(
            id = "adguard_family",
            name = "AdGuard Family",
            hostname = "family.adguard-dns.com",
            blocksAds = true,
            blocksTrackers = true,
            blocksMalware = true,
            blocksAdult = true,
            badge = DnsBadge.FAMILY,
            summary = "Same ad, tracker, and phishing protection as AdGuard plus adult-site filtering.",
            bestFor = "Shared or family phones that also want Safe Search & adult content blocking."
        ),
        DnsPreset(
            id = "quad9",
            name = "Quad9",
            hostname = "dns.quad9.net",
            blocksAds = false,
            blocksTrackers = false,
            blocksMalware = true,
            badge = DnsBadge.SECURITY,
            summary = "Non-profit Swiss security DNS blocking malware and phishing domains (does not block ads).",
            bestFor = "Users who want maximum malware protection without breaking any ad/shopping links."
        ),
        DnsPreset(
            id = "cloudflare_sec",
            name = "Cloudflare Malware Block",
            hostname = "security.cloudflare-dns.com",
            blocksAds = false,
            blocksTrackers = false,
            blocksMalware = true,
            badge = DnsBadge.FASTEST,
            summary = "Ultra-low-latency DNS blocking malware (does not block ads).",
            bestFor = "Gamers and users prioritizing lowest ping over ad blocking."
        )
    )

    private val hostnameRegex = Regex("^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$")

    fun isValidHostname(raw: String): Boolean {
        val host = raw.trim().lowercase()
        // Strict allowlist regex ensures only letters, digits, hyphens, and dots are accepted
        return host.length in 4..253 && !host.contains("..") && hostnameRegex.matches(host)
    }

    fun readCurrentDns(context: Context): CurrentDnsState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return CurrentDnsState(mode = "unsupported", specifier = null)
        }
        return try {
            val resolver = context.contentResolver
            val mode = Settings.Global.getString(resolver, "private_dns_mode") ?: "opportunistic"
            val spec = Settings.Global.getString(resolver, "private_dns_specifier")
            CurrentDnsState(mode = mode, specifier = spec)
        } catch (_: Exception) {
            CurrentDnsState(mode = "opportunistic", specifier = null)
        }
    }

    fun openNetworkSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val started = runCatching { context.startActivity(intent) }.isSuccess
            if (started) return
        }
    }

    fun presetByHostname(hostname: String?): DnsPreset? {
        if (hostname.isNullOrBlank()) return null
        val clean = hostname.trim().lowercase()
        return presets.firstOrNull { it.hostname.equals(clean, ignoreCase = true) }
    }
}
