package com.example.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.DrcGeofence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.NetworkInterface
import java.util.Collections
import java.util.Locale
import kotlin.coroutines.resume

private const val TAG = "DrcAccessGuard"

sealed interface DrcAccessState {
    data object Checking : DrcAccessState
    data object VpnBlocked : DrcAccessState
    data object LocationPermissionRequired : DrcAccessState
    data object LocationServicesDisabled : DrcAccessState
    data object WaitingForLocation : DrcAccessState
    data class OutsideDrc(
        val latitude: Double,
        val longitude: Double,
        val detectedCountry: String
    ) : DrcAccessState
    data class Allowed(
        val provinceName: String,
        val latitude: Double,
        val longitude: Double
    ) : DrcAccessState
}

/**
 * Contrôle strict d'accès territorial et réseau :
 * - Bloque toute connexion VPN active (NetworkCapabilities.TRANSPORT_VPN + interfaces tun/ppp/wg/tap/ipsec).
 * - Exige la localisation active et autorisée.
 * - Autorise uniquement les appareils situés en République Démocratique du Congo (26 provinces).
 */
class DrcAccessGuard(private val context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private var vpnCallback: ConnectivityManager.NetworkCallback? = null

    fun isVpnActive(): Boolean {
        // 1) Vérification officielle Android via ConnectivityManager (activeNetwork + allNetworks)
        try {
            val cm = connectivityManager
            if (cm != null) {
                val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                    return true
                }
                @Suppress("DEPRECATION")
                for (net in cm.allNetworks) {
                    val caps = cm.getNetworkCapabilities(net)
                    if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                        return true
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Erreur vérification VPN ConnectivityManager", e)
        }

        // 2) Vérification bas niveau des interfaces tunnel VPN actives
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            interfaces.any { nif ->
                if (!nif.isUp || nif.isLoopback) return@any false
                val name = nif.name.orEmpty().lowercase(Locale.US)
                name.startsWith("tun") ||
                    name.startsWith("ppp") ||
                    name.startsWith("pptp") ||
                    name.startsWith("tap") ||
                    name.startsWith("wg") ||
                    name.startsWith("ipsec") ||
                    name.startsWith("l2tp")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Erreur vérification interfaces réseau", e)
            false
        }
    }

    fun registerVpnMonitor(onVpnChanged: () -> Unit) {
        if (vpnCallback != null) return
        val cm = connectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onVpnChanged()
            }

            override fun onLost(network: Network) {
                onVpnChanged()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                onVpnChanged()
            }
        }
        try {
            val req = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            cm.registerNetworkCallback(req, callback)
            vpnCallback = callback
        } catch (e: Exception) {
            Log.w(TAG, "Impossible d'enregistrer le moniteur VPN", e)
        }
    }

    fun unregisterVpnMonitor() {
        val cb = vpnCallback ?: return
        try {
            connectivityManager?.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        } finally {
            vpnCallback = null
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
        }
    }

    suspend fun evaluateAccess(): DrcAccessState {
        // Priorité 1 : blocage VPN strict
        if (isVpnActive()) {
            return DrcAccessState.VpnBlocked
        }

        // Priorité 2 : autorisation de localisation obligatoire
        if (!hasLocationPermission()) {
            return DrcAccessState.LocationPermissionRequired
        }

        // Priorité 3 : services de localisation GPS/Réseau activés
        if (!isLocationEnabled()) {
            return DrcAccessState.LocationServicesDisabled
        }

        // Priorité 4 : acquisition position réelle
        val location = getBestCurrentLocation() ?: return DrcAccessState.WaitingForLocation

        // Revérification VPN après acquisition
        if (isVpnActive()) {
            return DrcAccessState.VpnBlocked
        }

        val lat = location.latitude
        val lon = location.longitude

        // Priorité 5 : vérification pays RDC via Geocoder (si disponible), sinon polygone officiel des 26 provinces
        val geoResult = reverseGeocodeCountry(lat, lon)
        val isInDrc = if (geoResult != null) {
            geoResult.first.equals("CD", ignoreCase = true)
        } else {
            DrcGeofence.isInsideBounds(lat, lon)
        }

        return if (isInDrc) {
            val province = DrcGeofence.findNearestProvince(lat, lon)
            DrcAccessState.Allowed(
                provinceName = province.provinceName,
                latitude = lat,
                longitude = lon
            )
        } else {
            val label = geoResult?.second?.takeIf { it.isNotBlank() }
                ?: "Hors frontières de la RDC"
            DrcAccessState.OutsideDrc(
                latitude = lat,
                longitude = lon,
                detectedCountry = label
            )
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestCurrentLocation(): Location? {
        val lm = locationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLast: Location? = null
        for (p in providers) {
            val loc = try {
                lm.getLastKnownLocation(p)
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }
            if (loc != null && (bestLast == null || loc.time > bestLast.time)) {
                bestLast = loc
            }
        }

        // Si la dernière position date de moins de 2 minutes, on la réutilise immédiatement
        val now = System.currentTimeMillis()
        if (bestLast != null && (now - bestLast.time) in 0..120_000L) {
            return bestLast
        }

        // Sinon demander une position fraîche (GPS 4 s puis repli Réseau 4 s en intérieur)
        val fresh = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            withTimeoutOrNull(4_000L) {
                requestFreshLocationFromProvider(lm, LocationManager.GPS_PROVIDER)
            }
        } else null
        val fallbackNetwork = if (fresh == null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            withTimeoutOrNull(4_000L) {
                requestFreshLocationFromProvider(lm, LocationManager.NETWORK_PROVIDER)
            }
        } else null
        return fresh ?: fallbackNetwork ?: bestLast
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshLocationFromProvider(lm: LocationManager, provider: String): Location? {
        return suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    lm.getCurrentLocation(provider, signal, appContext.mainExecutor) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        try {
                            lm.removeUpdates(this)
                        } catch (_: Exception) {
                        }
                        if (cont.isActive) cont.resume(location)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                cont.invokeOnCancellation {
                    try {
                        lm.removeUpdates(listener)
                    } catch (_: Exception) {
                    }
                }
                try {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private suspend fun reverseGeocodeCountry(lat: Double, lon: Double): Pair<String, String>? {
        if (!Geocoder.isPresent()) return null
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(appContext, Locale.FRENCH)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(4_000L) {
                        suspendCancellableCoroutine { cont ->
                            try {
                                geocoder.getFromLocation(lat, lon, 1) { addresses ->
                                    val addr = addresses.firstOrNull()
                                    val code = addr?.countryCode
                                    val name = addr?.countryName
                                    if (!code.isNullOrBlank() && cont.isActive) {
                                        cont.resume(code to (name ?: code))
                                    } else if (cont.isActive) {
                                        cont.resume(null)
                                    }
                                }
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                    val code = addr?.countryCode
                    val name = addr?.countryName
                    if (!code.isNullOrBlank()) code to (name ?: code) else null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
