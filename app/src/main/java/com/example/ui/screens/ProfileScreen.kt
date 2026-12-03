package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.*
import com.example.ui.components.GoldenButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.VioletButton
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    user: UserProfile?,
    admin: AdminUser?,
    isFirebaseConfigured: Boolean,
    xtreamCredentials: XtreamCredentials? = null,
    xtreamAccountInfo: XtreamAccountInfo? = null,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onAdminLoginClick: () -> Unit,
    onFirebaseSetupClick: () -> Unit,
    onNavigateToDistribution: () -> Unit,
    onXtreamConfigureClick: () -> Unit = {},
    onXtreamLogoutClick: () -> Unit = {}
) {
    var hwAcceleration by remember { mutableStateOf(true) }
    var autoPlayNext by remember { mutableStateOf(true) }
    var preferredAudioLanguage by remember { mutableStateOf("English (Original)") }
    var preferredSubtitleLanguage by remember { mutableStateOf("Arabic (العربية)") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .padding(16.dp)
            .testTag("profile_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // VIP Subscriber Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, AtlasGold.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AtlasBlack)
                                .border(1.2.dp, AtlasGold, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_atlas_lion_logo),
                                contentDescription = "Subscriber Avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.displayName?.ifBlank { user.username } ?: "Guest Subscriber",
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = AtlasTextPrimary
                            )
                            Text(
                                text = user?.email ?: "Not signed in",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (admin != null) AtlasVioletDark else AtlasCardSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    0.6.dp,
                                    if (admin != null) AtlasVioletLight else AtlasSurfaceBorder
                                )
                            ) {
                                Text(
                                    text = if (admin != null) "ADMINISTRATIVE CONSOLE ACTIVE (${admin.role.name})" else "SUBSCRIBER SESSION",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (admin != null) AtlasGold else AtlasTextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AtlasSurfaceBorder)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (user != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "MEMBERSHIP PLAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AtlasTextMuted)
                                Text(text = user.subscriptionTier, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when (user.status) {
                                    AccountStatus.ACTIVE -> AtlasSuccessGreen.copy(alpha = 0.15f)
                                    AccountStatus.SUSPENDED -> AtlasWarningAmber.copy(alpha = 0.15f)
                                    AccountStatus.EXPIRED -> AtlasLiveRed.copy(alpha = 0.15f)
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    when (user.status) {
                                        AccountStatus.ACTIVE -> AtlasSuccessGreen
                                        AccountStatus.SUSPENDED -> AtlasWarningAmber
                                        AccountStatus.EXPIRED -> AtlasLiveRed
                                    }
                                )
                            ) {
                                Text(
                                    text = user.status.name,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when (user.status) {
                                        AccountStatus.ACTIVE -> AtlasSuccessGreen
                                        AccountStatus.SUSPENDED -> AtlasWarningAmber
                                        AccountStatus.EXPIRED -> AtlasLiveRed
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Valid Until: ${user.expiryDate} • Multi-Screen: ${user.activeDevices}/${user.maxDevices} Active",
                            fontSize = 11.5.sp,
                            color = AtlasTextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onSignOutClick,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sign Out", color = AtlasTextSecondary, fontSize = 12.sp)
                            }
                        }
                    } else {
                        GoldenButton(
                            text = "Sign In as Subscriber",
                            icon = Icons.Default.Login,
                            onClick = onSignInClick,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Real Xtream Codes IPTV Provider Status Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (xtreamCredentials != null) AtlasGold else AtlasSurfaceBorder
                ),
                modifier = Modifier.fillMaxWidth().testTag("xtream_status_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            title = "Connexion IPTV Xtream Codes",
                            subtitle = if (xtreamCredentials != null) "Serveur actif : ${xtreamCredentials.serverUrl}" else "Aucun compte Xtream Codes connecté"
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (xtreamCredentials != null) AtlasSuccessGreen.copy(alpha = 0.15f) else AtlasVioletDark,
                            border = androidx.compose.foundation.BorderStroke(
                                0.8.dp,
                                if (xtreamCredentials != null) AtlasSuccessGreen else AtlasViolet
                            )
                        ) {
                            Text(
                                text = if (xtreamCredentials != null) "CONNECTÉ" else "NON CONNECTÉ",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = if (xtreamCredentials != null) AtlasSuccessGreen else AtlasVioletLight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (xtreamCredentials != null) {
                        Text(
                            text = "Utilisateur : ${xtreamCredentials.username}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AtlasTextPrimary
                        )
                        if (xtreamAccountInfo != null) {
                            Text(
                                text = "Expiration : ${xtreamAccountInfo.expDateFormatted} • Écrans max : ${xtreamAccountInfo.maxConnections}",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onXtreamConfigureClick,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasGold),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Changer de compte", color = AtlasGold, fontSize = 11.5.sp)
                            }
                            OutlinedButton(
                                onClick = onXtreamLogoutClick,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AtlasLiveRed),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Logout, contentDescription = null, tint = AtlasLiveRed, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Déconnexion", color = AtlasLiveRed, fontSize = 11.5.sp)
                            }
                        }
                    } else {
                        Text(
                            text = "Connectez-vous directement avec vos identifiants Xtream Codes fournis par votre revendeur (URL DNS, Nom d'utilisateur, Mot de passe).",
                            fontSize = 12.sp,
                            color = AtlasTextSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GoldenButton(
                            text = "Connexion Xtream Codes (IPTV)",
                            icon = Icons.Default.Dns,
                            onClick = onXtreamConfigureClick,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Safe Backend & Cloud Status Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Backend & Cloud Services",
                        subtitle = if (isFirebaseConfigured) "Firebase Cloud Firestore & Auth Connected" else "Safe Development Mode Active"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (isFirebaseConfigured)
                            "ATLAS LION is connected to live Cloud Firestore. Zero-trust security rules are enforced."
                        else
                            "No Firebase project credentials provided. Operating in safe offline development mode with real schema validation and no mock backend spoofing.",
                        fontSize = 12.sp,
                        color = AtlasTextSecondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onFirebaseSetupClick,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AtlasGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = AtlasGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Backend & Firebase Setup Guide", color = AtlasGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Active Registered Devices
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Registered Streaming Devices",
                        subtitle = "${user?.activeDevices ?: 1} of ${user?.maxDevices ?: 4} active hardware endpoints"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    DeviceRow(
                        name = "This Android Device",
                        deviceType = "Mobile / Tablet • Active Now",
                        isCurrent = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    DeviceRow(
                        name = "Living Room Android TV",
                        deviceType = "Smart TV (HEVC 4K) • Last stream: Today",
                        isCurrent = false
                    )
                }
            }
        }

        // Audio & Subtitle Preferences
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Language & Audio Track",
                        subtitle = "Audio dubbing and subtitle preferences"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Default Audio Stream", fontSize = 13.sp, color = AtlasTextPrimary)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AtlasCardSurface,
                            border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasSurfaceBorder)
                        ) {
                            Text(
                                text = preferredAudioLanguage,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AtlasGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Subtitles (RTL Ready)", fontSize = 13.sp, color = AtlasTextPrimary)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AtlasCardSurface,
                            border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasSurfaceBorder)
                        ) {
                            Text(
                                text = preferredSubtitleLanguage,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AtlasVioletLight,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Distribution Link
        item {
            GoldenButton(
                text = "View Distribution, APK & PWA Center",
                icon = Icons.Default.Download,
                onClick = onNavigateToDistribution,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Admin Access Gate Button
        item {
            VioletButton(
                text = if (admin != null) "Open Admin Control Console" else "Administrator Portal Login",
                icon = Icons.Default.Shield,
                onClick = onAdminLoginClick,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun DeviceRow(
    name: String,
    deviceType: String,
    isCurrent: Boolean
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isCurrent) Icons.Default.Smartphone else Icons.Default.Tv,
                    contentDescription = null,
                    tint = if (isCurrent) AtlasGold else AtlasVioletLight,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(text = name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AtlasTextPrimary)
                    Text(text = deviceType, fontSize = 11.sp, color = AtlasTextMuted)
                }
            }

            if (isCurrent) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AtlasGold.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "THIS DEVICE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = AtlasGold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = "Active",
                    fontSize = 11.sp,
                    color = AtlasTextSecondary
                )
            }
        }
    }
}
