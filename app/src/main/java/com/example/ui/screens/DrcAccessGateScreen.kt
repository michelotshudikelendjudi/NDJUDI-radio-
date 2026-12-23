package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.sensor.DrcAccessState
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import java.util.Locale

@Composable
fun DrcAccessGateScreen(
    accessState: DrcAccessState,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRetryCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                when (accessState) {
                    is DrcAccessState.VpnBlocked, is DrcAccessState.OutsideDrc -> SignalCrimson.copy(alpha = 0.55f)
                    is DrcAccessState.LocationPermissionRequired, is DrcAccessState.LocationServicesDisabled -> SignalAmber.copy(alpha = 0.55f)
                    else -> SignalCyan.copy(alpha = 0.45f)
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SignalCyan.copy(alpha = 0.12f),
                    border = BorderStroke(0.5.dp, SignalCyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "RDC · 26 PROVINCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                when (accessState) {
                    DrcAccessState.VpnBlocked -> {
                        GateIconCircle(Icons.Rounded.VpnLock, SignalCrimson, "Connexion VPN bloquée")
                        Text(
                            text = "Connexion VPN interdite",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SignalCrimson,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Ndjudi Radio Sentinel ne fonctionne pas via un VPN ou un tunnel réseau. Veuillez désactiver votre VPN pour vérifier votre présence réelle en République Démocratique du Congo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetryCheck,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("retry_vpn_check_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Vérifier à nouveau")
                        }
                    }

                    DrcAccessState.LocationPermissionRequired -> {
                        GateIconCircle(Icons.Rounded.MyLocation, SignalAmber, "Autorisation localisation requise")
                        Text(
                            text = "Localisation obligatoire",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SignalAmber,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Cette application est réservée exclusivement aux 26 provinces de la République Démocratique du Congo. Autorisez l'accès à la localisation pour continuer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRequestLocationPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color(0xFF1F1600)),
                            modifier = Modifier.fillMaxWidth().testTag("gate_grant_location_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Autoriser la localisation")
                        }
                    }

                    DrcAccessState.LocationServicesDisabled -> {
                        GateIconCircle(Icons.Rounded.LocationOff, SignalAmber, "GPS désactivé")
                        Text(
                            text = "Activez la localisation",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SignalAmber,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Le GPS / service de localisation de votre téléphone est désactivé. Activez-le pour confirmer que vous êtes en République Démocratique du Congo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onOpenLocationSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color(0xFF1F1600)),
                            modifier = Modifier.fillMaxWidth().testTag("gate_open_location_settings_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Activer la localisation")
                        }
                        OutlinedButton(
                            onClick = onRetryCheck,
                            modifier = Modifier.fillMaxWidth().testTag("gate_retry_gps_button")
                        ) {
                            Text("Vérifier à nouveau")
                        }
                    }

                    is DrcAccessState.OutsideDrc -> {
                        GateIconCircle(Icons.Rounded.Block, SignalCrimson, "Accès refusé hors RDC")
                        Text(
                            text = "Accès refusé hors RDC",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SignalCrimson,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Votre position a été détectée en dehors de la République Démocratique du Congo (${accessState.detectedCountry}). Cette application fonctionne uniquement dans les 26 provinces de la RDC.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SignalCrimson.copy(alpha = 0.1f),
                            border = BorderStroke(0.5.dp, SignalCrimson.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Position détectée : %.4f, %.4f",
                                    accessState.latitude,
                                    accessState.longitude
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCrimson,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Button(
                            onClick = onRetryCheck,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color(0xFF001C22)),
                            modifier = Modifier.fillMaxWidth().testTag("gate_retry_outside_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Vérifier à nouveau")
                        }
                    }

                    DrcAccessState.Checking, DrcAccessState.WaitingForLocation -> {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(SignalCyan.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = SignalCyan,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = if (accessState is DrcAccessState.WaitingForLocation) {
                                "Acquisition GPS en cours…"
                            } else {
                                "Vérification territoriale…"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Contrôle anti-VPN et vérification de votre présence dans les 26 provinces de la République Démocratique du Congo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = onRetryCheck,
                            modifier = Modifier.fillMaxWidth().testTag("gate_retry_waiting_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Relancer la vérification")
                        }
                    }

                    is DrcAccessState.Allowed -> {
                        GateIconCircle(Icons.Rounded.MyLocation, SignalEmerald, "Accès RDC autorisé")
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Ndjudi Radio Sentinel · République Démocratique du Congo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun GateIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    contentDescription: String
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(36.dp)
        )
    }
}
