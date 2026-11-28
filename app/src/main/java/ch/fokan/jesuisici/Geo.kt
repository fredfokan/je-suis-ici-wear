package ch.fokan.jesuisici

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/** Position relevée, avec ce qu'il faut pour le message et la capture. */
data class Spot(val lat: Double, val lon: Double, val accuracy: Float?, val time: Long, val address: String?) {
    val latText get() = "%.6f".format(Locale.ROOT, lat)
    val lonText get() = "%.6f".format(Locale.ROOT, lon)
    val mapsUrl get() = "https://maps.google.com/?q=$latText,$lonText"
    val accuracyText get() = accuracy?.let { "±${it.toInt()} m" } ?: "±? m"
    val timeText: String get() = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT).format(Date(time))

    fun message() = buildString {
        appendLine("📍 Je suis ici !")
        appendLine("Lat : $latText")
        appendLine("Lon : $lonText")
        appendLine("($accuracyText · $timeText)")
        address?.let { appendLine("≈ $it") }
        append(mapsUrl)
    }
}

object Geo {
    fun enabled(ctx: Context) = LocationManagerCompat.isLocationEnabled(ctx.getSystemService(LocationManager::class.java))

    /** Position actuelle (fix frais, 30 s max), sinon la dernière connue la plus récente. */
    @SuppressLint("MissingPermission")
    suspend fun locate(ctx: Context): Location? {
        val lm = ctx.getSystemService(LocationManager::class.java)
        val provider = when {
            Build.VERSION.SDK_INT >= 31 && lm.hasProvider(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> LocationManager.NETWORK_PROVIDER
        }
        suspend fun current(p: String, timeout: Long) = withTimeoutOrNull(timeout) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(lm, p, signal, ContextCompat.getMainExecutor(ctx)) { cont.resume(it) }
            }
        }
        var fresh = current(provider, 30_000)
        // Fix imprécis (Wi-Fi / antennes) : on tente un vrai fix GPS et on garde le meilleur.
        if ((fresh == null || fresh.accuracy > 50f) && provider != LocationManager.GPS_PROVIDER && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            current(LocationManager.GPS_PROVIDER, 20_000)?.let { gps -> if (fresh == null || gps.accuracy < fresh!!.accuracy) fresh = gps }
        }
        return fresh ?: lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    }

    /** Adresse approximative (bloquant : à appeler hors du thread principal). */
    @Suppress("DEPRECATION")
    fun address(ctx: Context, lat: Double, lon: Double): String? = runCatching {
        if (!Geocoder.isPresent()) return null
        Geocoder(ctx, Locale.getDefault()).getFromLocation(lat, lon, 1)?.firstOrNull()?.getAddressLine(0)
    }.getOrNull()
}
