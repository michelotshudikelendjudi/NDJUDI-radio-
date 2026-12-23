package com.example.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RfEmitter
import com.example.data.model.SentinelTab
import com.example.sensor.DrcAccessState
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DrcAccessGateScreen
import com.example.ui.screens.LongRangeScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SignalTrackerScreen
import com.example.ui.screens.SpectrumScreen
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.viewmodel.SentinelViewModel

private data class NavDestination(
    val tab: SentinelTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val Destinations = listOf(
    NavDestination(SentinelTab.RADAR, Icons.Rounded.Radar, Icons.Outlined.Radar),
    NavDestination(SentinelTab.LONG_RANGE, Icons.Rounded.Public, Icons.Outlined.Public),
    NavDestination(SentinelTab.SPECTRUM, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    NavDestination(SentinelTab.ALERTS, Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    NavDestination(SentinelTab.SENTINEL, Icons.Rounded.Tune, Icons.Outlined.Tune)
)

@Composable
fun SentinelApp(viewModel: SentinelViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(SentinelTab.RADAR) }
    var trackedEmitterId by rememberSaveable { mutableStateOf<String?>(null) }
    var trackedFallback by remember { mutableStateOf<RfEmitter?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsResult()
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndAudit()
                viewModel.verifyDrcAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.userMessage) {
        val msg = state.userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearUserMessage()
    }

    if (trackedEmitterId == null && currentTab != SentinelTab.RADAR) {
        BackHandler { currentTab = SentinelTab.RADAR }
    }

    val requestPerms = {
        permissionLauncher.launch(viewModel.requiredRuntimePermissions())
    }

    // Verrouillage strict : l'application ne fonctionne qu'en RDC (26 provinces) et sans VPN
    if (state.drcAccessState !is DrcAccessState.Allowed) {
        DrcAccessGateScreen(
            accessState = state.drcAccessState,
            onRequestLocationPermission = requestPerms,
            onOpenLocationSettings = {
                runCatching {
                    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            },
            onRetryCheck = viewModel::verifyDrcAccess
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            val badgeCount = if (dest.tab == SentinelTab.ALERTS) state.unresolvedAlertCount else 0
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    trackedEmitterId = null
                                    currentTab = dest.tab
                                },
                                icon = {
                                    NavTabIcon(
                                        icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        label = dest.tab.label,
                                        badgeCount = badgeCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            val badgeCount = if (dest.tab == SentinelTab.ALERTS) state.unresolvedAlertCount else 0
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    trackedEmitterId = null
                                    currentTab = dest.tab
                                },
                                icon = {
                                    NavTabIcon(
                                        icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        label = dest.tab.label,
                                        badgeCount = badgeCount
                                    )
                                },
                                label = {
                                    Text(text = dest.tab.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val trackedTarget = trackedEmitterId?.let { id ->
                        state.emitters.firstOrNull { it.id == id } ?: trackedFallback
                    }
                    if (trackedTarget != null) {
                        SignalTrackerScreen(
                            emitter = trackedTarget,
                            onManualSweep = viewModel::triggerManualSweep,
                            onHapticPulse = viewModel::triggerHapticPulse,
                            onBack = { trackedEmitterId = null }
                        )
                    } else when (currentTab) {
                        SentinelTab.RADAR -> RadarScreen(
                            state = state,
                            onRequestPermissions = requestPerms,
                            onToggleMonitoring = viewModel::toggleMonitoring,
                            onManualSweep = viewModel::triggerManualSweep,
                            onInspectEmitter = { em ->
                                viewModel.selectEmitter(em)
                                currentTab = SentinelTab.SPECTRUM
                            },
                            onTrackEmitter = { em ->
                                trackedFallback = em
                                trackedEmitterId = em.id
                            },
                            onLogEmitter = { em ->
                                val allowed = state.drcAccessState as? DrcAccessState.Allowed
                                val gps = allowed?.let {
                                    " | GPS capture (${it.provinceName}) : ${String.format(java.util.Locale.US, "%.4f, %.4f", it.latitude, it.longitude)}"
                                }.orEmpty()
                                viewModel.addFieldNote(
                                    "Signal · ${em.frequencyMhz} MHz (${em.displayName})",
                                    "${em.kind.shortLabel} | ${em.address} | ${em.rssiDbm} dBm | ${em.security.label}$gps"
                                )
                            },
                            onNavigateToLongRange = { currentTab = SentinelTab.LONG_RANGE },
                            onNavigateToSpectrum = { currentTab = SentinelTab.SPECTRUM },
                            onNavigateToAlerts = { currentTab = SentinelTab.ALERTS }
                        )

                        SentinelTab.LONG_RANGE -> LongRangeScreen(
                            state = state,
                            onSelectRadius = viewModel::setRangeRadiusKm,
                            onSelectZone = viewModel::selectZone,
                            onUseGpsZone = viewModel::useGpsAsMonitoredZone,
                            onScanZone = viewModel::scanLongRangeZone,
                            onAnalyzeWithAi = viewModel::analyzeZoneWithAi,
                            onShareAiBriefing = viewModel::shareAiBriefing,
                            onSaveFieldNote = viewModel::addFieldNote,
                            onTogglePlayStation = viewModel::togglePlayStation,
                            onStopRadio = viewModel::stopRadioPlayback
                        )

                        SentinelTab.SPECTRUM -> SpectrumScreen(
                            state = state,
                            onRequestPermissions = requestPerms,
                            onFilterChange = viewModel::setSpectrumFilter,
                            onSortChange = viewModel::setEmitterSort,
                            onSearchChange = viewModel::setSearchQuery,
                            onManualSweep = viewModel::triggerManualSweep,
                            onRefreshUsb = viewModel::refreshUsbDevices,
                            onInspectEmitter = viewModel::selectEmitter,
                            onToggleTrust = viewModel::toggleTrustEmitter,
                            onTrackEmitter = { em ->
                                trackedFallback = em
                                trackedEmitterId = em.id
                            },
                            onLogEmitter = { em ->
                                val allowed = state.drcAccessState as? DrcAccessState.Allowed
                                val gps = allowed?.let {
                                    " | GPS capture (${it.provinceName}) : ${String.format(java.util.Locale.US, "%.4f, %.4f", it.latitude, it.longitude)}"
                                }.orEmpty()
                                viewModel.addFieldNote(
                                    "Émetteur · ${em.displayName}",
                                    "${em.kind.shortLabel} | ${em.address} | ${em.rssiDbm} dBm | ${em.frequencyMhz} MHz | ${em.security.label}$gps"
                                )
                            }
                        )

                        SentinelTab.ALERTS -> AlertsScreen(
                            state = state,
                            onToggleAlertResolved = viewModel::toggleAlertResolved,
                            onDeleteAlert = viewModel::deleteAlert,
                            onClearResolved = viewModel::clearResolvedAlerts,
                            onShareAlert = viewModel::shareAlert,
                            onShareNote = viewModel::shareFieldNote,
                            onExportReport = viewModel::exportTelemetryReport,
                            onAddFieldNote = viewModel::addFieldNote,
                            onDeleteFieldNote = viewModel::deleteFieldNote,
                            onRemoveWatchlist = viewModel::removeWatchlistAddress
                        )

                        SentinelTab.SENTINEL -> DiagnosticsScreen(
                            state = state,
                            onRequestPermissions = requestPerms,
                            onUpdateConfig = viewModel::updateThresholdConfig,
                            onSelectRadiusKm = viewModel::setRangeRadiusKm,
                            onRefreshUsb = viewModel::refreshUsbDevices,
                            onResetEmfPeak = viewModel::resetEmfPeak,
                            onExportReport = viewModel::exportTelemetryReport
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = SignalCrimson) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
