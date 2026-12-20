import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

fun detectHostLanIpv4(): String {
    val ignoredKeywords = listOf(
        "loopback", "docker", "vethernet", "wsl", "hyper-v",
        "virtual", "vmware", "vbox", "virtualbox", "hamachi",
        "zerotier", "tailscale", "bluetooth", "npcap", "tunnel"
    )
    val candidates = mutableListOf<Pair<Int, String>>()
    runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
            val name = "${nif.name} ${nif.displayName}".lowercase()
            if (ignoredKeywords.any { name.contains(it) }) continue
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val ip = addr.hostAddress ?: continue
                    val priority = when {
                        ip.startsWith("192.168.") -> 1
                        ip.startsWith("10.") -> 2
                        ip.startsWith("172.") -> 3
                        else -> 4
                    }
                    candidates.add(priority to ip)
                }
            }
        }
    }
    return candidates.minByOrNull { it.first }?.second.orEmpty()
}

fun resolveConfiguredApiBaseUrl(): String {
    val propOverride = (project.findProperty("API_BASE_URL") as? String)?.trim()
    if (!propOverride.isNullOrEmpty()) {
        return if (propOverride.endsWith("/")) propOverride else "$propOverride/"
    }
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        val props = Properties()
        localPropsFile.inputStream().use { props.load(it) }
        val localOverride = props.getProperty("api.base.url")?.trim()
        if (!localOverride.isNullOrEmpty()) {
            return if (localOverride.endsWith("/")) localOverride else "$localOverride/"
        }
    }
    return "http://10.0.2.2:8080/"
}

val configuredApiBaseUrl = resolveConfiguredApiBaseUrl()
val detectedLanIp = detectHostLanIpv4()
val lanApiBaseUrl = if (detectedLanIp.isNotBlank()) "http://$detectedLanIp:8080/" else ""

android {
    namespace = "com.group29.eventapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.group29.eventapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"$configuredApiBaseUrl\"")
        buildConfigField("String", "USB_API_BASE_URL", "\"http://127.0.0.1:8080/\"")
        buildConfigField("String", "LAN_API_BASE_URL", "\"$lanApiBaseUrl\"")
        buildConfigField("boolean", "USE_REMOTE_BACKEND", "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.code.scanner)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.androidx.security.crypto)
    implementation(libs.coil)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
