package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AdminPortalScreen(
    admin: AdminUser?,
    subscribers: List<UserProfile>,
    packages: List<PackagePlan>,
    providers: List<Provider>,
    auditLogs: List<AuditLogEntry>,
    onCreateSubscriberClick: () -> Unit,
    onToggleSubscriberStatus: (String) -> Unit,
    onExtendSubscriber: (String, Int) -> Unit,
    onAssignPackage: (String, String) -> Unit,
    onSendPasswordReset: (String) -> Unit,
    onBackToHome: () -> Unit,
    onLogoutAdmin: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("Subscribers") }
    var selectedSubscriberForPackage by remember { mutableStateOf<UserProfile?>(null) }
    var showAssignPackageDialog by remember { mutableStateOf(false) }

    val tabs = listOf("Subscribers", "Packages", "Gateways", "Audit Logs")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .testTag("admin_portal_screen")
    ) {
        // Executive Admin Banner
        Surface(
            color = AtlasSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 0.8.dp, color = AtlasVioletDark)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(AtlasVioletDark)
                            .border(1.dp, AtlasGold, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = AtlasGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "ATLAS LION — CONTROL CONSOLE",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = AtlasGold
                        )
                        Text(
                            text = "Role: ${admin?.role?.name ?: "ADMIN"} • ${admin?.email ?: "admin@atlaslion.tv"}",
                            fontSize = 10.sp,
                            color = AtlasTextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onLogoutAdmin,
                        colors = ButtonDefaults.textButtonColors(contentColor = AtlasVioletLight),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign Out", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onBackToHome, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = AtlasTextSecondary)
                    }
                }
            }
        }

        // Sub Navigation Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) AtlasViolet else AtlasCardSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        if (isSelected) AtlasVioletLight else AtlasSurfaceBorder
                    ),
                    modifier = Modifier
                        .clickable { selectedTab = tab }
                        .height(34.dp)
                        .testTag("admin_tab_$tab")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = tab,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                            color = if (isSelected) Color.White else AtlasTextSecondary
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // ==========================================
            // TAB 1: SUBSCRIBERS MANAGEMENT
            // ==========================================
            if (selectedTab == "Subscribers") {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            title = "Subscribers Directory",
                            subtitle = "${subscribers.size} registered subscriber accounts"
                        )
                        GoldenButton(
                            text = "+ New Subscriber",
                            icon = Icons.Default.PersonAdd,
                            onClick = onCreateSubscriberClick
                        )
                    }
                }

                items(subscribers) { sub ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = sub.displayName.ifBlank { sub.username },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = AtlasTextPrimary
                                    )
                                    Text(text = sub.email, fontSize = 11.sp, color = AtlasTextMuted)
                                }

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when (sub.status) {
                                        AccountStatus.ACTIVE -> AtlasSuccessGreen.copy(alpha = 0.15f)
                                        AccountStatus.SUSPENDED -> AtlasWarningAmber.copy(alpha = 0.15f)
                                        AccountStatus.EXPIRED -> AtlasLiveRed.copy(alpha = 0.15f)
                                    },
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        when (sub.status) {
                                            AccountStatus.ACTIVE -> AtlasSuccessGreen
                                            AccountStatus.SUSPENDED -> AtlasWarningAmber
                                            AccountStatus.EXPIRED -> AtlasLiveRed
                                        }
                                    )
                                ) {
                                    Text(
                                        text = sub.status.name,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = when (sub.status) {
                                            AccountStatus.ACTIVE -> AtlasSuccessGreen
                                            AccountStatus.SUSPENDED -> AtlasWarningAmber
                                            AccountStatus.EXPIRED -> AtlasLiveRed
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Plan: ${sub.subscriptionTier}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AtlasGold
                                )
                                Text(
                                    text = "Expires: ${sub.expiryDate}",
                                    fontSize = 11.5.sp,
                                    color = AtlasTextSecondary
                                )
                                Text(
                                    text = "Screens: ${sub.activeDevices}/${sub.maxDevices}",
                                    fontSize = 11.5.sp,
                                    color = AtlasVioletLight
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Subscriber Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleSubscriberStatus(sub.id) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (sub.status == AccountStatus.ACTIVE) "Suspend" else "Activate",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sub.status == AccountStatus.ACTIVE) AtlasWarningAmber else AtlasSuccessGreen
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onExtendSubscriber(sub.id, 30) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text("+30 Days", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        selectedSubscriberForPackage = sub
                                        showAssignPackageDialog = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text("Change Plan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AtlasVioletLight)
                                }

                                OutlinedButton(
                                    onClick = { onSendPasswordReset(sub.email) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset PW", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AtlasTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 2: SUBSCRIPTION PACKAGES
            // ==========================================
            if (selectedTab == "Packages") {
                item {
                    SectionHeader(
                        title = "Subscription Packages",
                        subtitle = "Commercial plans with strict duration and concurrent stream limits"
                    )
                }

                items(packages) { pkg ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(
                            if (pkg.isFeatured) 1.2.dp else 0.8.dp,
                            if (pkg.isFeatured) AtlasGold else AtlasSurfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(text = pkg.name, fontWeight = FontWeight.Black, fontSize = 15.sp, color = AtlasTextPrimary)
                                    if (pkg.isFeatured) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = AtlasGold.copy(alpha = 0.2f)) {
                                            Text("MOST POPULAR", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = AtlasGold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Text(text = "$${pkg.priceUsd}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = AtlasGold)
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Duration: ${pkg.durationDays} Days (${pkg.durationMonths} Mos) • Authorized Screens: ${pkg.maxDevices}",
                                fontSize = 11.5.sp,
                                color = AtlasTextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            pkg.features.forEach { feature ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(13.dp))
                                    Text(text = feature, fontSize = 11.5.sp, color = AtlasTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 3: GATEWAYS & SECURITY
            // ==========================================
            if (selectedTab == "Gateways") {
                item {
                    SectionHeader(
                        title = "Upstream Provider Architecture",
                        subtitle = "Hardware gateways & load-balanced ingest nodes"
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AtlasVioletDark.copy(alpha = 0.4f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AtlasViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(16.dp))
                                Text("CREDENTIAL SEGREGATION ENFORCED", fontSize = 11.sp, fontWeight = FontWeight.Black, color = AtlasGold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Provider API tokens, passwords, and private Xtream Code endpoints are stored in encrypted server-side vaults (/providers/{id}/secure) and are never sent to client devices.",
                                fontSize = 11.sp,
                                color = AtlasTextSecondary
                            )
                        }
                    }
                }

                items(providers) { provider ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (provider.status == ProviderStatusType.ONLINE) AtlasSuccessGreen else AtlasWarningAmber)
                                    )
                                    Text(
                                        text = provider.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = AtlasTextPrimary
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AtlasSuccessGreen.copy(alpha = 0.15f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasSuccessGreen)
                                ) {
                                    Text(
                                        text = provider.status.name,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AtlasSuccessGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Protocol: ${provider.serverType.name}", fontSize = 11.5.sp, color = AtlasTextSecondary)
                                Text(text = "Latency: ${provider.latencyMs} ms", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                                Text(text = "Uptime: ${provider.uptimePercent}%", fontSize = 11.5.sp, color = AtlasVioletLight)
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 4: AUDIT LOGS
            // ==========================================
            if (selectedTab == "Audit Logs") {
                item {
                    SectionHeader(
                        title = "Security & Operational Audit Log",
                        subtitle = "Immutable ledger of all administrative events"
                    )
                }

                items(auditLogs) { log ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AtlasCardSurface,
                        border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = log.action, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AtlasTextPrimary)
                                Text(text = "${log.user} • ${log.timestamp} • [${log.resourceType}]", fontSize = 10.5.sp, color = AtlasTextMuted)
                            }
                            Text(
                                text = log.status,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AtlasSuccessGreen
                            )
                        }
                    }
                }
            }
        }
    }

    // Assign Package Dialog
    if (showAssignPackageDialog && selectedSubscriberForPackage != null) {
        val targetSub = selectedSubscriberForPackage!!
        AlertDialog(
            onDismissRequest = { showAssignPackageDialog = false },
            containerColor = AtlasSurface,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text("Assign Package to ${targetSub.displayName}", color = AtlasTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select new commercial tier:", fontSize = 12.sp, color = AtlasTextSecondary)
                    packages.forEach { pkg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AtlasCardSurface,
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignPackage(targetSub.id, pkg.id)
                                    showAssignPackageDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(text = pkg.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AtlasGold)
                                    Text(text = "${pkg.durationDays} days • Max ${pkg.maxDevices} devices", fontSize = 10.5.sp, color = AtlasTextMuted)
                                }
                                Text(text = "$${pkg.priceUsd}", fontWeight = FontWeight.Black, fontSize = 14.sp, color = AtlasTextPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAssignPackageDialog = false }) {
                    Text("Cancel", color = AtlasTextMuted)
                }
            }
        )
    }
}
