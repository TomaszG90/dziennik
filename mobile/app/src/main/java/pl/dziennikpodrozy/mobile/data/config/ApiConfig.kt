package pl.dziennikpodrozy.mobile.data.config

import android.os.Build
import pl.dziennikpodrozy.mobile.BuildConfig

data class ApiConfig(
    val baseUrl: String = adaptUrl(BuildConfig.API_BASE_URL)
) {
    companion object {
        fun adaptUrl(url: String): String {
            val isEmulator = try {
                val fingerprint = Build.FINGERPRINT.orEmpty()
                val model = Build.MODEL.orEmpty()
                val board = Build.BOARD.orEmpty()
                val device = Build.DEVICE.orEmpty()
                val hardware = Build.HARDWARE.orEmpty()
                val product = Build.PRODUCT.orEmpty()

                fingerprint.startsWith("generic")
                        || fingerprint.startsWith("unknown")
                        || model.contains("google_sdk")
                        || model.contains("Emulator")
                        || model.contains("Android SDK built for x86")
                        || board == "unknown"
                        || device.contains("generic")
                        || hardware.contains("goldfish")
                        || hardware.contains("ranchu")
                        || product.contains("sdk")
            } catch (_: Throwable) {
                false
            }

            return if (isEmulator && (url.contains("127.0.0.1") || url.contains("localhost"))) {
                url.replace("127.0.0.1", "10.0.2.2").replace("localhost", "10.0.2.2")
            } else {
                url
            }
        }
    }
}
