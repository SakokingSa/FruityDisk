package com.example.mangodisk.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.mangodisk.storage.model.BloatCategory
import com.example.mangodisk.storage.model.BloatwareEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DebloaterRepository(private val context: Context) {

    private data class KnownBloat(
        val pkg: String,
        val name: String,
        val vendor: String,
        val category: BloatCategory,
        val ramImpact: String,
        val description: String
    )

    private val catalog = listOf(
        // Meta / Facebook telemetry & preloads
        KnownBloat("com.facebook.services", "Meta Services", "Meta", BloatCategory.TELEMETRY, "High", "Background Meta update/tracking daemon"),
        KnownBloat("com.facebook.system", "Meta App Installer", "Meta", BloatCategory.TELEMETRY, "Medium", "Silent preload installer for Meta apps"),
        KnownBloat("com.facebook.appmanager", "Meta App Manager", "Meta", BloatCategory.TELEMETRY, "High", "Background Meta manager running constantly"),
        KnownBloat("com.facebook.katana", "Facebook", "Meta", BloatCategory.SOCIAL, "Very High", "Heavy background RAM & telemetry usage"),
        KnownBloat("com.instagram.android", "Instagram", "Meta", BloatCategory.SOCIAL, "High", "Background prefetch & tracking"),
        KnownBloat("com.facebook.orca", "Messenger", "Meta", BloatCategory.SOCIAL, "High", "Persistent chat & sync services"),

        // Xiaomi / Redmi / POCO bloat & telemetry
        KnownBloat("com.miui.analytics", "MIUI Analytics", "Xiaomi", BloatCategory.TELEMETRY, "High", "System-level usage & ad telemetry"),
        KnownBloat("com.miui.msa.global", "MIUI System Ads (MSA)", "Xiaomi", BloatCategory.TELEMETRY, "High", "Serves ads & collects telemetry"),
        KnownBloat("com.miui.daemon", "MIUI Daemon", "Xiaomi", BloatCategory.TELEMETRY, "Medium", "Diagnostic telemetry uploader"),
        KnownBloat("com.xiaomi.mipicks", "GetApps Store", "Xiaomi", BloatCategory.OEM, "Medium", "Duplicate app store with push promos"),
        KnownBloat("com.miui.hybrid", "Quick Apps", "Xiaomi", BloatCategory.OEM, "Medium", "Background instant-app runtime"),
        KnownBloat("com.miui.player", "Mi Music", "Xiaomi", BloatCategory.OEM, "Low", "Preinstalled music player with ads"),
        KnownBloat("com.miui.videoplayer", "Mi Video", "Xiaomi", BloatCategory.OEM, "Medium", "Preinstalled video player with promos"),
        KnownBloat("com.xiaomi.glgm", "Xiaomi Games", "Xiaomi", BloatCategory.PRELOAD, "Low", "Game center & promo notifications"),
        KnownBloat("com.miui.yellowpage", "Yellow Pages", "Xiaomi", BloatCategory.OEM, "Low", "Caller directory lookup"),
        KnownBloat("com.android.browser", "Mi / Stock Browser", "OEM", BloatCategory.OEM, "Medium", "Legacy browser with feed ads"),

        // Samsung telemetry & bloat
        KnownBloat("com.samsung.android.bixby.agent", "Bixby Voice", "Samsung", BloatCategory.OEM, "High", "Always-ready voice assistant consuming RAM"),
        KnownBloat("com.samsung.android.bixby.wakeup", "Bixby Wakeup", "Samsung", BloatCategory.OEM, "Medium", "Microphone wake-word listener"),
        KnownBloat("com.samsung.android.app.spage", "Samsung Free / Daily", "Samsung", BloatCategory.OEM, "High", "Heavy news/content home feed"),
        KnownBloat("com.samsung.android.rubin.app", "Customization Service", "Samsung", BloatCategory.TELEMETRY, "High", "Profiling & personalized data collection"),
        KnownBloat("com.samsung.android.dqagent", "Device Quality Agent", "Samsung", BloatCategory.TELEMETRY, "Low", "Uploads device diagnostic logs"),
        KnownBloat("com.samsung.android.game.gamehome", "Gaming Hub", "Samsung", BloatCategory.OEM, "Medium", "Game launcher & promo service"),
        KnownBloat("com.samsung.android.arzone", "AR Zone", "Samsung", BloatCategory.PRELOAD, "Medium", "AR camera suite & extras"),
        KnownBloat("com.samsung.android.scloud", "Samsung Cloud", "Samsung", BloatCategory.OEM, "Medium", "Cloud sync if unused"),
        KnownBloat("com.sec.android.app.sbrowser", "Samsung Internet", "Samsung", BloatCategory.OEM, "Medium", "Optional duplicate browser"),
        KnownBloat("com.samsung.android.app.tips", "Samsung Tips", "Samsung", BloatCategory.PRELOAD, "Low", "Onboarding tips & banners"),
        KnownBloat("com.samsung.android.aremoji", "AR Emoji", "Samsung", BloatCategory.PRELOAD, "Medium", "Unused avatar generator"),

        // Oppo / OnePlus / Realme telemetry & bloat
        KnownBloat("com.heytap.mcs", "HeyTap Push / Cloud", "Oppo/Realme", BloatCategory.TELEMETRY, "Medium", "Vendor push & telemetry service"),
        KnownBloat("com.heytap.market", "App Market", "Oppo/Realme", BloatCategory.OEM, "Medium", "Duplicate OEM app store"),
        KnownBloat("com.heytap.browser", "HeyTap Browser", "Oppo/Realme", BloatCategory.OEM, "Medium", "OEM browser with news feed"),
        KnownBloat("com.coloros.phonemanager", "Phone Manager", "Oppo/Realme", BloatCategory.OEM, "Medium", "OEM cleaner with telemetry"),
        KnownBloat("com.oplus.crashbox", "CrashBox Telemetry", "OnePlus/Oppo", BloatCategory.TELEMETRY, "Low", "Crash & diagnostic log uploader"),
        KnownBloat("com.nearme.statistics.rom", "ROM Statistics", "Oppo/Realme", BloatCategory.TELEMETRY, "Medium", "Usage telemetry reporter"),
        KnownBloat("net.oneplus.odm", "OnePlus Device Manager", "OnePlus", BloatCategory.TELEMETRY, "Medium", "Background device analytics"),

        // Huawei / Honor
        KnownBloat("com.huawei.hiview", "HiView Telemetry", "Huawei", BloatCategory.TELEMETRY, "Medium", "Device diagnostics & reporting"),
        KnownBloat("com.huawei.hitouch", "HiTouch", "Huawei", BloatCategory.OEM, "Medium", "Screen shopping/touch overlay"),
        KnownBloat("com.huawei.hifolder", "AppAdvisor", "Huawei", BloatCategory.PRELOAD, "Low", "Promoted app folder"),
        KnownBloat("com.huawei.android.totemweather", "Huawei Weather", "Huawei", BloatCategory.OEM, "Low", "OEM weather service"),

        // Vivo
        KnownBloat("com.vivo.appstore", "V-Appstore", "Vivo", BloatCategory.OEM, "Medium", "Duplicate OEM store"),
        KnownBloat("com.bbk.iqoo.logsystem", "BBK Log System", "Vivo", BloatCategory.TELEMETRY, "Medium", "Background diagnostic collector"),

        // Common carrier & third-party preloads / heavy RAM eaters
        KnownBloat("com.aura.oobe.carrier", "Aura App Installer", "Carrier", BloatCategory.CARRIER, "Medium", "Recommends/installs sponsored apps"),
        KnownBloat("com.dti.folderlauncher", "AppCloud / DT Ignite", "Carrier", BloatCategory.CARRIER, "High", "Silent carrier ad & app installer"),
        KnownBloat("com.ironsource.appcloud.oobe", "IronSource AppCloud", "Carrier", BloatCategory.CARRIER, "High", "Sponsored app installer & tracker"),
        KnownBloat("com.zhiliaoapp.musically", "TikTok", "ByteDance", BloatCategory.SOCIAL, "Very High", "Heavy RAM, cache & telemetry usage"),
        KnownBloat("com.ss.android.ugc.trill", "TikTok (Global)", "ByteDance", BloatCategory.SOCIAL, "Very High", "Heavy RAM, cache & telemetry usage"),
        KnownBloat("com.linkedin.android", "LinkedIn", "Microsoft", BloatCategory.PRELOAD, "Medium", "Preinstalled social preload"),
        KnownBloat("com.microsoft.skydrive", "OneDrive", "Microsoft", BloatCategory.PRELOAD, "Medium", "Cloud sync if unused"),
        KnownBloat("com.netflix.mediaclient", "Netflix", "Netflix", BloatCategory.PRELOAD, "Medium", "Preloaded streaming client"),
        KnownBloat("com.spotify.music", "Spotify", "Spotify", BloatCategory.PRELOAD, "High", "Background media & cache usage"),
        KnownBloat("com.google.android.feedback", "Google Feedback", "Google", BloatCategory.TELEMETRY, "Low", "Sends crash/feedback reports"),
        KnownBloat("com.google.android.apps.wellbeing", "Digital Wellbeing", "Google", BloatCategory.TELEMETRY, "Medium", "Continuous screen-time tracking"),
        KnownBloat("com.google.android.projection.gearhead", "Android Auto", "Google", BloatCategory.OEM, "Medium", "Unused if you don't use car display")
    )

    suspend fun detectInstalledBloatware(): List<BloatwareEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        catalog.mapNotNull { entry ->
            try {
                val flags = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_UNINSTALLED_PACKAGES
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(entry.pkg, PackageManager.ApplicationInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(entry.pkg, flags)
                }
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isInstalled = (info.flags and ApplicationInfo.FLAG_INSTALLED) != 0
                if (!isInstalled && !isSystem) return@mapNotNull null
                BloatwareEntry(
                    packageName = entry.pkg,
                    displayName = entry.name,
                    vendor = entry.vendor,
                    category = entry.category,
                    ramImpact = entry.ramImpact,
                    description = entry.description,
                    isSystemApp = isSystem,
                    isEnabled = info.enabled && isInstalled
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun buildAdbDisableScript(packages: Collection<String>): String {
        return buildString {
            appendLine("# FruityDisk safe debloat commands (run via ADB or Shizuku — no root needed)")
            packages.forEach { pkg ->
                appendLine("adb shell pm disable-user --user 0 $pkg")
            }
            appendLine("# To restore any app later: adb shell pm enable <package>")
        }
    }
}
