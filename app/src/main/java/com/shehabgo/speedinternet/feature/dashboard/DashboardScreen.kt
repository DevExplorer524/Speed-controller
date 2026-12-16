package com.shehabgo.speedinternet.feature.dashboard

import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shehabgo.speedinternet.SpeedInternetApplication
import com.shehabgo.speedinternet.core.network.DailyDataUsagePolicy
import com.shehabgo.speedinternet.core.network.DailyDataUsageRepository
import com.shehabgo.speedinternet.core.network.VpnStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shehabgo.speedinternet.R
import com.shehabgo.speedinternet.core.model.LastSessionSummary
import com.shehabgo.speedinternet.core.model.NetworkTransport
import com.shehabgo.speedinternet.core.model.SpeedFormatter
import com.shehabgo.speedinternet.core.model.SpeedLimitConfig
import com.shehabgo.speedinternet.core.model.SpeedPreset
import com.shehabgo.speedinternet.core.model.SpeedUnit
import com.shehabgo.speedinternet.core.model.TrafficSnapshot
import com.shehabgo.speedinternet.core.model.VpnConnectionState
import com.shehabgo.speedinternet.core.model.VpnErrorType
import com.shehabgo.speedinternet.ui.components.DsButton
import com.shehabgo.speedinternet.ui.components.DsButtonSize
import com.shehabgo.speedinternet.ui.components.DsButtonVariant
import com.shehabgo.speedinternet.ui.components.DsChip
import com.shehabgo.speedinternet.ui.components.DsChipVariant
import com.shehabgo.speedinternet.ui.components.ErrorActionBanner
import com.shehabgo.speedinternet.ui.components.FloatingSelectorPill
import com.shehabgo.speedinternet.ui.components.NonLinearSpeedometerGauge
import com.shehabgo.speedinternet.ui.components.PocketHairlineDivider
import com.shehabgo.speedinternet.ui.components.ShimmerListPlaceholder
import com.shehabgo.speedinternet.ui.components.SpeedGaugeSquircleButton
import com.shehabgo.speedinternet.ui.components.SpeedSparklineCard
import com.shehabgo.speedinternet.ui.components.SpeedometerVisualMode
import com.shehabgo.speedinternet.ui.components.SplitSpeedMetricCard
import com.shehabgo.speedinternet.ui.components.TactileSpeedStepper
import com.shehabgo.speedinternet.ui.components.VpnDisclosureDialog
import com.shehabgo.speedinternet.ui.theme.Radius400
import com.shehabgo.speedinternet.ui.theme.Radius500
import com.shehabgo.speedinternet.ui.theme.SpacingTokens
import com.shehabgo.speedinternet.ui.theme.SpeedInternetTheme
import java.util.Locale

@Composable
fun DashboardRoute(
    viewModel: DashboardViewModel,
    onToggleVpn: () -> Unit,
    onNavigateToProfiles: () -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                DashboardEffect.ToggleVpn -> onToggleVpn()
                is DashboardEffect.ShowLimitFeedback -> {
                    val unit = (viewModel.uiState.value as? DashboardUiState.Content)?.preferredUnit
                        ?: SpeedUnit.MBPS
                    val unlimited = resources.getString(R.string.label_unlimited)
                    val formatted = SpeedFormatter.formatRate(effect.downloadBytesPerSec, unit, unlimited)
                    val msg = resources.getString(
                        if (effect.isVpnActive) R.string.snackbar_limit_applied_live else R.string.snackbar_limit_saved_idle,
                        formatted,
                    )
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = msg,
                        actionLabel = if (!effect.isVpnActive) resources.getString(R.string.action_start_now) else null,
                        duration = if (effect.isVpnActive) SnackbarDuration.Short else SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed && !effect.isVpnActive) {
                        onToggleVpn()
                    }
                }
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateToProfiles = onNavigateToProfiles,
        contentPadding = contentPadding,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
// OptIn(ExperimentalMaterial3Api::class) is required for Material 3 ModalBottomSheet.
// Stable alternative: replace ModalBottomSheet with a standard AlertDialog / Dialog surface.
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onEvent: (DashboardEvent) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNavigateToProfiles: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme

    when (uiState) {
        DashboardUiState.Loading -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .padding(contentPadding)
                    .padding(SpacingTokens.Spacing500),
            ) {
                ShimmerListPlaceholder(itemCount = 4)
            }
        }

        is DashboardUiState.Content -> {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            var hasUsageAccess by remember { mutableStateOf(DailyDataUsageRepository.hasUsageAccess(context)) }
            var dailyWifiUsedBytes by remember { mutableLongStateOf(0L) }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        hasUsageAccess = DailyDataUsageRepository.hasUsageAccess(context)
                        if (hasUsageAccess) {
                            dailyWifiUsedBytes = DailyDataUsageRepository.getTodayWifiUsedBytes(context)
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(Unit) {
                while (true) {
                    val granted = DailyDataUsageRepository.hasUsageAccess(context)
                    val used = if (granted) {
                        withContext(Dispatchers.IO) {
                            DailyDataUsageRepository.getTodayWifiUsedBytes(context)
                        }
                    } else {
                        0L
                    }
                    hasUsageAccess = granted
                    dailyWifiUsedBytes = used
                    delay(5_000L)
                }
            }

            val unlimitedLabel = stringResource(R.string.label_unlimited)
            val dlLimitLabel by remember(uiState.activeLimit.downloadBytesPerSec, uiState.preferredUnit, unlimitedLabel) {
                derivedStateOf {
                    SpeedFormatter.formatRate(
                        uiState.activeLimit.downloadBytesPerSec,
                        uiState.preferredUnit,
                        unlimitedLabel,
                    )
                }
            }
            val ulLimitLabel by remember(uiState.activeLimit.uploadBytesPerSec, uiState.preferredUnit, unlimitedLabel) {
                derivedStateOf {
                    SpeedFormatter.formatRate(
                        uiState.activeLimit.uploadBytesPerSec,
                        uiState.preferredUnit,
                        unlimitedLabel,
                    )
                }
            }

            val isActive = uiState.connectionState.isActive
            val isTransitioning = uiState.connectionState.isTransitioning
            val liveDlBps = uiState.trafficSnapshot.downloadSpeedBytesPerSec
            val liveUlBps = uiState.trafficSnapshot.uploadSpeedBytesPerSec
            val liveDlMbps = remember(liveDlBps) { (liveDlBps * 8.0 / 1_000_000.0).toFloat() }
            val liveUlMbps = remember(liveUlBps) { (liveUlBps * 8.0 / 1_000_000.0).toFloat() }

            val dlDisplayValue = remember(liveDlMbps, isActive) {
                if (isActive) String.format(Locale.US, "%.2f", liveDlMbps) else "0.00"
            }
            val ulDisplayValue = remember(liveUlMbps, isActive) {
                if (isActive) String.format(Locale.US, "%.2f", liveUlMbps) else "0.00"
            }

            val totalDlFormatted = remember(uiState.trafficSnapshot.totalDownloadedBytes) {
                SpeedFormatter.formatBytes(uiState.trafficSnapshot.totalDownloadedBytes)
            }
            val totalUlFormatted = remember(uiState.trafficSnapshot.totalUploadedBytes) {
                SpeedFormatter.formatBytes(uiState.trafficSnapshot.totalUploadedBytes)
            }

            val networkTitle = when (uiState.physicalTransport) {
                NetworkTransport.WIFI -> stringResource(
                    if (isActive) R.string.network_status_connected_wifi else R.string.network_status_wifi,
                )
                NetworkTransport.CELLULAR -> stringResource(
                    if (isActive) R.string.network_status_connected_cellular else R.string.network_status_cellular,
                )
                NetworkTransport.OTHER -> stringResource(
                    if (isActive) R.string.network_status_connected_other else R.string.network_status_other,
                )
                NetworkTransport.NONE -> stringResource(R.string.network_status_offline)
            }
            val networkIconRes = when (uiState.physicalTransport) {
                NetworkTransport.WIFI -> R.drawable.ic_wifi
                NetworkTransport.CELLULAR -> R.drawable.ic_cellular
                else -> R.drawable.ic_shield
            }

            val gaugeMode = when {
                isTransitioning -> SpeedometerVisualMode.CONNECTING
                isActive -> SpeedometerVisualMode.MEASURING
                else -> SpeedometerVisualMode.IDLE
            }

            val gaugeStatusLabel = when (uiState.connectionState) {
                VpnConnectionState.Connecting -> stringResource(R.string.status_connecting)
                VpnConnectionState.Disconnecting -> stringResource(R.string.status_disconnecting)
                is VpnConnectionState.Connected -> stringResource(
                    R.string.network_subtitle_active,
                    SpeedFormatter.formatDuration(uiState.elapsedMs),
                )
                is VpnConnectionState.Error -> stringResource(R.string.status_error)
                VpnConnectionState.Disconnected -> stringResource(R.string.status_disconnected)
            }

            var showPrivacyInfo by remember { mutableStateOf(false) }

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SpacingTokens.Spacing500, vertical = SpacingTokens.Spacing200),
                verticalArrangement = Arrangement.spacedBy(SpacingTokens.Spacing300),
            ) {
                // 1. Clean Top Utility Bar (Privacy shield + centered title + symmetrical balance spacer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SpeedGaugeSquircleButton(
                        iconRes = R.drawable.ic_shield,
                        contentDescription = stringResource(R.string.disclosure_title),
                        onClick = { showPrivacyInfo = true },
                        iconTint = if (isActive) scheme.primary else scheme.onSurfaceVariant,
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_header_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isActive) {
                            Text(
                                text = SpeedFormatter.formatDuration(uiState.elapsedMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.primary,
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(SpacingTokens.SquircleIconSize))
                }

                val app = context.applicationContext as? SpeedInternetApplication
                val prefs by (app?.preferencesRepository?.preferencesFlow
                    ?: kotlinx.coroutines.flow.flowOf(com.shehabgo.speedinternet.core.model.AppPreferences()))
                    .collectAsStateWithLifecycle(initialValue = com.shehabgo.speedinternet.core.model.AppPreferences())
                val isThrottled by VpnStateHolder.isDailyLimitThrottled.collectAsStateWithLifecycle()
                val isBlocked by VpnStateHolder.isDailyLimitBlocked.collectAsStateWithLifecycle()
                val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

                val adjustedUsedBytes = DailyDataUsageRepository.adjustedTodayWifiUsedBytes(
                    systemWifiBytesToday = dailyWifiUsedBytes,
                    baselineBytes = prefs.dailyBaselineBytes,
                    baselineDate = prefs.dailyBaselineDate,
                    todayDate = DailyDataUsageRepository.localDateString(),
                )

                DailyWifiUsageCard(
                    hasUsageAccess = hasUsageAccess,
                    usedBytes = adjustedUsedBytes,
                    limitMb = prefs.dailyWifiLimitMb,
                    dailyLimitAction = prefs.dailyLimitAction,
                    isThrottled = isThrottled,
                    isBlocked = isBlocked,
                    onSaveLimitMb = { newLimitMb ->
                        coroutineScope.launch {
                            app?.preferencesRepository?.setDailyWifiLimitMb(newLimitMb)
                        }
                    },
                    onSelectLimitAction = { newAction ->
                        coroutineScope.launch {
                            app?.preferencesRepository?.setDailyLimitAction(newAction)
                        }
                    },
                    onRequestUsageAccess = {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    },
                )

                // Error Action Banner
                val connError = (uiState.connectionState as? VpnConnectionState.Error)?.errorType
                AnimatedVisibility(visible = connError != null || uiState.persistenceError) {
                    val errorMsg = when (connError) {
                        VpnErrorType.PERMISSION_DENIED -> stringResource(R.string.error_permission_denied)
                        VpnErrorType.REVOKED_BY_SYSTEM_OR_OTHER_VPN -> stringResource(R.string.error_revoked)
                        VpnErrorType.TUN_ESTABLISH_FAILED -> stringResource(R.string.error_tun_failed)
                        VpnErrorType.NATIVE_ENGINE_FAILED -> stringResource(R.string.error_native_failed)
                        VpnErrorType.FOREGROUND_START_NOT_ALLOWED -> stringResource(R.string.error_foreground_not_allowed)
                        null -> stringResource(R.string.error_native_failed)
                    }
                    ErrorActionBanner(
                        message = errorMsg,
                        actionLabel = stringResource(R.string.action_retry),
                        onActionClick = {
                            onEvent(DashboardEvent.OnDismissError)
                            onEvent(DashboardEvent.OnToggleVpnClick)
                        },
                        onDismiss = { onEvent(DashboardEvent.OnDismissError) },
                    )
                }

                // 2. Top Split Download / Upload Metric Card
                SplitSpeedMetricCard(
                    downloadLabel = stringResource(R.string.label_download),
                    downloadValue = dlDisplayValue,
                    downloadUnit = "Mbps",
                    downloadSubtext = stringResource(R.string.label_speed_limit_fmt, dlLimitLabel),
                    uploadLabel = stringResource(R.string.label_upload),
                    uploadValue = ulDisplayValue,
                    uploadUnit = "Mbps",
                    uploadSubtext = stringResource(R.string.label_speed_limit_fmt, ulLimitLabel),
                    isPopulated = isActive || uiState.trafficSnapshot.totalDownloadedBytes > 0L,
                )

                // 3. Centerpiece Non-Linear 0–100 Radial Speedometer Gauge (Tappable to Start/Stop)
                NonLinearSpeedometerGauge(
                    liveSpeedMbps = liveDlMbps,
                    displayValueText = dlDisplayValue,
                    displayUnitText = "Mbps",
                    statusLabel = gaugeStatusLabel,
                    mode = gaugeMode,
                    onClick = { onEvent(DashboardEvent.OnToggleVpnClick) },
                    idleActionHint = stringResource(R.string.gauge_tap_to_start),
                )

                // 4. Tactile Instant Speed Stepper (Single Preset Selector + 1-Tap Quick Modes + Custom)
                val managedBadge = if (uiState.usePerNetworkProfiles) {
                    when (uiState.physicalTransport) {
                        NetworkTransport.WIFI -> stringResource(R.string.dashboard_managed_by_wifi)
                        NetworkTransport.CELLULAR -> stringResource(R.string.dashboard_managed_by_cellular)
                        else -> null
                    }
                } else {
                    null
                }

                TactileSpeedStepper(
                    currentDlMbps = if (uiState.activeLimit.downloadBytesPerSec <= 0L) {
                        0f
                    } else {
                        uiState.activeLimit.downloadBytesPerSec / 125_000f
                    },
                    preferredUnit = uiState.preferredUnit,
                    onSpeedChange = { dlMbps, ulMbps ->
                        onEvent(DashboardEvent.OnApplySpeedMbps(dlMbps, ulMbps))
                    },
                    onCustomClick = { onEvent(DashboardEvent.OnOpenCustomSheet) },
                    managedProfileBadge = managedBadge,
                )

                // 5. Active Network & Profile Shortcut Pill
                val activeProfileBadgeRes = if (uiState.usePerNetworkProfiles && isActive) {
                    when (uiState.physicalTransport) {
                        NetworkTransport.WIFI -> R.string.badge_profile_wifi
                        NetworkTransport.CELLULAR -> R.string.badge_profile_cellular
                        else -> null
                    }
                } else {
                    null
                }

                val selectorEyebrow = activeProfileBadgeRes?.let { stringResource(it) }
                    ?: stringResource(R.string.dashboard_active_network_eyebrow)

                val networkSupportingText = if (uiState.usePerNetworkProfiles) {
                    stringResource(R.string.dashboard_auto_profiles_hint)
                } else {
                    stringResource(R.string.dashboard_manage_profiles_hint)
                }

                FloatingSelectorPill(
                    eyebrow = selectorEyebrow,
                    label = networkTitle,
                    supportingValue = networkSupportingText,
                    leadingIconRes = networkIconRes,
                    isHighlighted = isActive,
                    onClick = onNavigateToProfiles,
                )

                // Optional Last Session Summary (when idle after stopping a session)
                val summary = uiState.lastSessionSummary
                AnimatedVisibility(visible = !isActive && summary != null) {
                    if (summary != null) {
                        LastSessionSummaryCard(
                            summary = summary,
                            onDismiss = { onEvent(DashboardEvent.OnDismissLastSessionSummary) },
                        )
                    }
                }

                // 6. Unified Live Traffic & Session Totals Card (while active or after traffic)
                val hasTraffic = isActive ||
                    uiState.trafficSnapshot.totalDownloadedBytes > 0L ||
                    uiState.trafficSnapshot.totalUploadedBytes > 0L

                if (hasTraffic) {
                    SpeedSparklineCard(
                        history = uiState.trafficSnapshot.history,
                        totalDownloadedFormatted = totalDlFormatted,
                        totalUploadedFormatted = totalUlFormatted,
                        activeSessions = uiState.trafficSnapshot.activeTcpSessions +
                            uiState.trafficSnapshot.activeUdpSessions,
                    )
                }

                Spacer(modifier = Modifier.height(SpacingTokens.Spacing400))
            }

            if (showPrivacyInfo) {
                VpnDisclosureDialog(
                    onAccept = { showPrivacyInfo = false },
                    onDismiss = { showPrivacyInfo = false },
                    readOnlyMode = true,
                )
            }

            if (uiState.isCustomSheetOpen) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { onEvent(DashboardEvent.OnDismissCustomSheet) },
                    sheetState = sheetState,
                    containerColor = scheme.background,
                    contentColor = scheme.onSurface,
                ) {
                    CustomSpeedSheetContent(
                        unit = uiState.preferredUnit,
                        dlInput = uiState.customDlInput,
                        ulInput = uiState.customUlInput,
                        hasError = uiState.customInputError,
                        onDlChanged = { onEvent(DashboardEvent.OnCustomDlChanged(it)) },
                        onUlChanged = { onEvent(DashboardEvent.OnCustomUlChanged(it)) },
                        onApplyUploadRatio = { onEvent(DashboardEvent.OnApplyUploadRatio(it)) },
                        onApply = { onEvent(DashboardEvent.OnApplyCustomSpeed) },
                        onCancel = { onEvent(DashboardEvent.OnDismissCustomSheet) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LastSessionSummaryCard(
    summary: LastSessionSummary,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shadowTint = scheme.onSurface.copy(alpha = 0.07f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = SpacingTokens.CardElevation,
                shape = Radius500,
                ambientColor = shadowTint,
                spotColor = shadowTint,
            ),
        shape = Radius500,
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.last_session_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.last_session_duration_fmt,
                            SpeedFormatter.formatDuration(summary.durationMs),
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_dismiss),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            PocketHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(R.string.label_download)}: ${SpeedFormatter.formatBytes(summary.totalDownloadedBytes)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                )
                Text(
                    text = "${stringResource(R.string.label_upload)}: ${SpeedFormatter.formatBytes(summary.totalUploadedBytes)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomSpeedSheetContent(
    unit: SpeedUnit,
    dlInput: String,
    ulInput: String,
    hasError: Boolean,
    onDlChanged: (String) -> Unit,
    onUlChanged: (String) -> Unit,
    onApplyUploadRatio: (Float?) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
) {
    val unitSuffix = when (unit) {
        SpeedUnit.KB_PER_SEC -> "KB/s"
        SpeedUnit.MB_PER_SEC -> "MB/s"
        SpeedUnit.MBPS -> "Mbps"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.custom_speed_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.custom_speed_zero_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = dlInput,
            onValueChange = onDlChanged,
            label = { Text(stringResource(R.string.custom_speed_dl_label)) },
            suffix = { Text(unitSuffix) },
            singleLine = true,
            isError = hasError,
            shape = Radius400,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = ulInput,
            onValueChange = onUlChanged,
            label = { Text(stringResource(R.string.custom_speed_ul_label)) },
            suffix = { Text(unitSuffix) },
            singleLine = true,
            isError = hasError,
            shape = Radius400,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.custom_upload_ratio_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DsChip(
                label = stringResource(R.string.custom_upload_half),
                onClick = { onApplyUploadRatio(0.5f) },
                variant = DsChipVariant.Default,
            )
            DsChip(
                label = stringResource(R.string.custom_upload_equal),
                onClick = { onApplyUploadRatio(1.0f) },
                variant = DsChipVariant.Default,
            )
            DsChip(
                label = stringResource(R.string.custom_upload_unlimited),
                onClick = { onApplyUploadRatio(null) },
                variant = DsChipVariant.Default,
            )
        }
        if (hasError) {
            Text(
                text = stringResource(R.string.custom_speed_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DsButton(
                text = stringResource(R.string.action_cancel),
                onClick = onCancel,
                size = DsButtonSize.Medium,
                variant = DsButtonVariant.Ghost,
            )
            Spacer(modifier = Modifier.size(8.dp))
            DsButton(
                text = stringResource(R.string.action_apply),
                onClick = onApply,
                size = DsButtonSize.Medium,
                variant = DsButtonVariant.Filled,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardIdlePreview() {
    SpeedInternetTheme {
        DashboardScreen(
            uiState = DashboardUiState.Content(
                connectionState = VpnConnectionState.Disconnected,
                trafficSnapshot = TrafficSnapshot(),
                lastSessionSummary = null,
                physicalTransport = NetworkTransport.WIFI,
                activeLimit = SpeedLimitConfig(500_000L, 250_000L, "data_saver"),
                preferredUnit = SpeedUnit.MBPS,
                hasAcceptedDisclosure = true,
                presets = SpeedPreset.defaults,
                elapsedMs = 0L,
                usePerNetworkProfiles = false,
                blockQuicUdp443 = false,
                isVideoSaverDismissed = false,
                isCustomSheetOpen = false,
                isDisclosureDialogOpen = false,
                customDlInput = "",
                customUlInput = "",
                customInputError = false,
                persistenceError = false,
            ),
            onEvent = {},
            contentPadding = PaddingValues(0.dp),
        )
    }
}

@Preview(showBackground = true, locale = "ar", fontScale = 2.0f)
@Composable
private fun DashboardRtlLargeFontPreview() {
    SpeedInternetTheme(darkTheme = true) {
        DashboardScreen(
            uiState = DashboardUiState.Content(
                connectionState = VpnConnectionState.Connected(
                    connectedSinceEpochMs = 1_000L,
                    networkTransport = NetworkTransport.CELLULAR,
                    activeDownloadLimitBytesPerSec = 2_556_250L,
                    activeUploadLimitBytesPerSec = 1_250_000L,
                ),
                trafficSnapshot = TrafficSnapshot(
                    downloadSpeedBytesPerSec = 2_556_250L,
                    uploadSpeedBytesPerSec = 1_200_000L,
                    totalDownloadedBytes = 42_500_000L,
                    totalUploadedBytes = 6_400_000L,
                    activeTcpSessions = 5,
                    activeUdpSessions = 2,
                ),
                lastSessionSummary = null,
                physicalTransport = NetworkTransport.CELLULAR,
                activeLimit = SpeedLimitConfig(2_556_250L, 1_250_000L, "data_saver"),
                preferredUnit = SpeedUnit.MBPS,
                hasAcceptedDisclosure = true,
                presets = SpeedPreset.defaults,
                elapsedMs = 125_000L,
                usePerNetworkProfiles = false,
                blockQuicUdp443 = true,
                isVideoSaverDismissed = false,
                isCustomSheetOpen = false,
                isDisclosureDialogOpen = false,
                customDlInput = "",
                customUlInput = "",
                customInputError = false,
                persistenceError = false,
            ),
            onEvent = {},
            contentPadding = PaddingValues(0.dp),
        )
    }
}

@Composable
private fun DailyWifiUsageCard(
    hasUsageAccess: Boolean,
    usedBytes: Long,
    limitMb: Long,
    dailyLimitAction: com.shehabgo.speedinternet.core.model.DailyLimitAction,
    isThrottled: Boolean,
    isBlocked: Boolean,
    onSaveLimitMb: (Long) -> Unit,
    onSelectLimitAction: (com.shehabgo.speedinternet.core.model.DailyLimitAction) -> Unit,
    onRequestUsageAccess: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var showEditDialog by remember { mutableStateOf(false) }
    var limitInput by remember(limitMb) { mutableStateOf(limitMb.toString()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpacingTokens.Spacing400),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.Spacing200),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.daily_usage_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = {
                        val next = if (dailyLimitAction == com.shehabgo.speedinternet.core.model.DailyLimitAction.SLOW_DOWN) {
                            com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI
                        } else {
                            com.shehabgo.speedinternet.core.model.DailyLimitAction.SLOW_DOWN
                        }
                        onSelectLimitAction(next)
                    }) {
                        Text(
                            text = if (dailyLimitAction == com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI) {
                                stringResource(R.string.daily_usage_action_block)
                            } else {
                                stringResource(R.string.daily_usage_action_slow_down)
                            },
                        )
                    }
                    TextButton(onClick = {
                        limitInput = limitMb.toString()
                        showEditDialog = true
                    }) {
                        Text(text = stringResource(R.string.daily_usage_edit_limit))
                    }
                }
            }

            if (isBlocked) {
                Text(
                    text = stringResource(R.string.daily_usage_blocked_status),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.error,
                )
            } else if (isThrottled) {
                Text(
                    text = stringResource(R.string.daily_usage_throttled_status),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.error,
                )
            }

            if (!hasUsageAccess) {
                Text(
                    text = stringResource(R.string.daily_usage_permission_rationale),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Button(
                    onClick = onRequestUsageAccess,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.daily_usage_grant_permission))
                }
            } else {
                val usedMb = usedBytes / (1024L * 1024L)
                val limitBytes = (limitMb.coerceAtLeast(1L)) * 1024L * 1024L
                val progress = (usedBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
                Text(
                    text = stringResource(R.string.daily_usage_used_of_limit_mb, usedMb, limitMb),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                )
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(text = stringResource(R.string.daily_usage_edit_limit_title)) },
            text = {
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { value -> limitInput = value.filter { it.isDigit() } },
                    label = { Text(text = stringResource(R.string.daily_usage_limit_mb_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = limitInput.toLongOrNull()
                    if (parsed != null && parsed >= 1L) {
                        onSaveLimitMb(parsed)
                    }
                    showEditDialog = false
                }) {
                    Text(text = stringResource(R.string.daily_usage_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(text = stringResource(R.string.daily_usage_cancel))
                }
            },
        )
    }
}
