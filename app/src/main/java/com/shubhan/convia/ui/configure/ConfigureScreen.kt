package com.shubhan.convia.ui.configure

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhan.convia.R
import com.shubhan.convia.model.NetworkResult
import com.shubhan.convia.ui.components.*

@Composable
fun ConfigureScreen(
    netData       : NetworkResult,
    port          : Int,
    running       : Boolean,
    shareUrl      : String?,
    pin           : String?,
    selectedIp    : String?,
    pausedByLimit : Boolean,
    onResume      : () -> Unit,
    onSelectIp    : (String) -> Unit,
    onStartStop   : () -> Unit,
    onShowQr      : () -> Unit,
    onShowHelp    : () -> Unit
) {
    val context = LocalContext.current

    val paramsAlpha by animateFloatAsState(
        targetValue = if (running) 0.45f else 1.0f,
        animationSpec = tween(300),
        label = "alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        StatusBarProtection()

        // CONVIA Editorial Header
        ConviaTopBar(
            title = stringResource(R.string.configure_header_title),
            subtitle = stringResource(R.string.nav_tab_configure),
            onShowHelp = onShowHelp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Hero Card with Donut Chart / Status Overview
            EditorialHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (running) "BROADCASTING" else "READY TO SHARE",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (running) "Active Ledger" else "Staging Idle",
                            fontFamily = FontFamily.Serif,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (running) "High-speed local streaming online" else "Select files and start server",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    DonutChart(
                        progress = if (running) 1f else 0.15f,
                        centerLabel = if (running) "LIVE" else "IDLE",
                        modifier = Modifier.size(72.dp)
                    )
                }
            }

            // Running Banner
            if (running) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = stringResource(R.string.banner_server_running),
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Paused Banner (Android 15+ background limit)
            if (pausedByLimit && !running) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.banner_paused_by_limit),
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onResume) {
                            Text(
                                text = stringResource(R.string.action_resume),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Network Selection Card
            SectionHeader(title = stringResource(R.string.table_header_network))
            SurfaceCard(modifier = Modifier.alpha(paramsAlpha)) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.table_header_network), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f))
                        Text(stringResource(R.string.table_header_ip), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(2f))
                        Text(stringResource(R.string.table_header_use), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val rows = listOf(
                        stringResource(R.string.network_label_hotspot) to netData.hotspotIp,
                        stringResource(R.string.network_label_wifi)    to netData.wifiIp,
                        stringResource(R.string.network_label_other)   to netData.unknownIp,
                    )

                    val autoIp = netData.hotspotIp ?: netData.wifiIp ?: netData.unknownIp

                    rows.forEachIndexed { idx, (label, ip) ->
                        val available = ip != null
                        val chosen = when {
                            ip == null         -> false
                            selectedIp != null -> selectedIp == ip
                            else               -> ip == autoIp
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (available && !running)
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { onSelectIp(ip) }
                                    else Modifier
                                )
                                .background(if (chosen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                ip ?: stringResource(R.string.network_unreachable),
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (chosen) MaterialTheme.colorScheme.primary else if (available) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(2f)
                            )
                            Box(modifier = Modifier.width(44.dp).wrapContentWidth(Alignment.End)) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .border(
                                            width = if (chosen) 0.dp else 2.dp,
                                            color = if (available) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (chosen) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
                                    }
                                }
                            }
                        }
                        if (idx < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    }
                }
            }

            // Port Card
            SurfaceCard(modifier = Modifier.alpha(paramsAlpha)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Router, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.parameter_port), fontFamily = FontFamily.SansSerif, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (port > 0) port.toString() else "50505",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Active Share URL Card
            if (running && shareUrl != null) {
                SectionHeader(title = "ACTIVE BROADCAST")
                SharingUrlCard(
                    url = shareUrl,
                    pin = pin,
                    onCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("CONVIA URL", shareUrl))
                        Toast.makeText(context, R.string.toast_link_copied, Toast.LENGTH_SHORT).show()
                    },
                    onQr = onShowQr
                )
            }

            Spacer(Modifier.height(4.dp))

            // Start / Stop Master Button
            val effectiveIp = selectedIp ?: netData.hotspotIp ?: netData.wifiIp ?: netData.unknownIp
            PrimaryActionButton(
                text = if (running) stringResource(R.string.action_stop_server) else stringResource(R.string.action_start_server),
                icon = if (running) Icons.Default.Stop else Icons.Default.PlayArrow,
                isDestructive = running,
                onClick = onStartStop,
                modifier = Modifier.fillMaxWidth()
            )

            // Information explanation card
            SurfaceCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp).padding(top = 2.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Local Network Sharing",
                            fontFamily = FontFamily.Serif,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "CONVIA creates a secure local server on your device. Any connected device on the same Wi-Fi or Hotspot can browse and download shared files instantly in their browser.",
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}
