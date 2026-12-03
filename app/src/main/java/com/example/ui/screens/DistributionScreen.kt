package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GoldenButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.VioletButton
import com.example.ui.theme.*

enum class DistributionTab(val title: String) {
    OVERVIEW("Overview"),
    ANDROID_APK("Android Mobile"),
    ANDROID_TV("TV & Box TV"),
    WEB_PWA("Web & PWA"),
    PIPELINE("CI/CD Pipeline")
}

@Composable
fun DistributionScreen(
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(DistributionTab.OVERVIEW) }
    var showCopiedNotice by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasBlack)
            .padding(16.dp)
            .testTag("distribution_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Hero Ecosystem Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(AtlasCardSurface, AtlasSurface)
                        )
                    )
                    .border(1.2.dp, AtlasGold.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ATLAS LION MULTI-PLATFORM DISTRIBUTION",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = AtlasGold,
                            letterSpacing = 1.1.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AtlasVioletDark,
                            border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasViolet)
                        ) {
                            Text(
                                text = "v1.0.0 (Code 1)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = AtlasGoldLight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Unified Client Distribution Hub",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        color = AtlasTextPrimary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Direct subscriber distribution for Android smartphones, tablets, Android TV, TV boxes, and progressive web apps with zero store dependency.",
                        fontSize = 12.sp,
                        color = AtlasTextSecondary,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        // Navigation Tabs for Remote / Touch Control
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DistributionTab.values().forEach { tab ->
                    val isSelected = (selectedTab == tab)
                    val interactionSource = remember { MutableInteractionSource() }
                    val isFocused by interactionSource.collectIsFocusedAsState()
                    val scale by animateFloatAsState(if (isFocused) 1.05f else 1.0f, label = "tabScale")

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) AtlasGold else if (isFocused) AtlasCardSurface else AtlasSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isFocused || isSelected) 1.2.dp else 0.8.dp,
                            color = if (isSelected) AtlasGoldLight else if (isFocused) AtlasViolet else AtlasSurfaceBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .focusable(interactionSource = interactionSource)
                            .clickable(interactionSource = interactionSource, indication = null) {
                                selectedTab = tab
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                color = if (isSelected) AtlasBlack else AtlasTextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            DistributionTab.OVERVIEW -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "Platform Support Matrix",
                                subtitle = "Target environments & compatibility guarantees"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            SpecificationRow("Target Package ID", "com.aistudio.atlaslion.app")
                            SpecificationRow("Min Android SDK", "Android 7.0+ (API 24 Nougat)")
                            SpecificationRow("Target Android SDK", "Android 15 (API 36)")
                            SpecificationRow("Leanback TV Feature", "Declared (android:required=false)")
                            SpecificationRow("Touchscreen Feature", "Declared (android:required=false)")
                            SpecificationRow("PWA Display Mode", "Standalone (No URL bar)")
                            SpecificationRow("Streaming Engine", "H.264 / H.265 / HEVC Hardware Acceleration")
                            SpecificationRow("Broad Storage Perms", "Zero (Google Play compliant)")
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "Deployment Architecture Summary",
                                subtitle = "Distribution without proprietary app store lock-in"
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "• Universal APK Architecture: A single Android package runs natively on both mobile phones and television sets.\n" +
                                        "• TV Leanback Banner: 16:9 banner (@drawable/tv_banner) and LEANBACK_LAUNCHER intent configured.\n" +
                                        "• D-Pad Navigation: Complete focus states and remote directional control across all stream views.\n" +
                                        "• Progressive Web App: Installable via Chrome, Edge, and iOS Safari with cached app shell.",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            DistributionTab.ANDROID_APK -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "Direct Android Smartphone & Tablet APK",
                                subtitle = "Sideloading & Installation Instructions"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            StepItem(
                                stepNumber = 1,
                                title = "Download the ATLAS LION APK",
                                description = "Download atlas-lion-v1.0.0.apk directly to your Android device from the customer portal."
                            )

                            StepItem(
                                stepNumber = 2,
                                title = "Enable Unknown Sources / Install Unknown Apps",
                                description = "When prompted by Chrome or your file manager, navigate to Settings > Security > 'Allow from this source'."
                            )

                            StepItem(
                                stepNumber = 3,
                                title = "Confirm Installation & Open",
                                description = "Tap 'Install'. ATLAS LION will install natively. Launch the app and enter your subscriber credentials."
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AtlasCardSurface,
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasGold.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Production Signed Release APK", fontSize = 11.sp, color = AtlasTextMuted)
                                        Text("Awaiting GitHub Secrets Keystore", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AtlasGold)
                                        Text("Local Debug APK: app-debug.apk (23 MB, Verified)", fontSize = 10.5.sp, color = AtlasTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DistributionTab.ANDROID_TV -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "Android TV & Android Box Installation",
                                subtitle = "Three methods for remote-controlled setup"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Method A: Downloader App by AFTVnews (Recommended)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = AtlasGold
                            )
                            Text(
                                text = "1. Install 'Downloader' from Google Play or your TV Box store.\n" +
                                        "2. Enter the download URL in the Downloader browser tab.\n" +
                                        "3. Tap 'Go'. Once downloaded, click 'Install' and launch from the TV Home screen.",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Method B: USB Flash Drive Sideload",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = AtlasGold
                            )
                            Text(
                                text = "1. Download the APK onto a computer and copy it to a FAT32/exFAT USB stick.\n" +
                                        "2. Insert the USB drive into your Android TV Box.\n" +
                                        "3. Open File Manager or ApkInstaller on your TV Box and click the APK to install.",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Method C: ADB Wi-Fi / Network Install",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = AtlasGold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AtlasBlack,
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, AtlasSurfaceBorder),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "adb connect 192.168.1.100:5555\nadb install -r atlas-lion-v1.0.0.apk",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = AtlasGoldLight,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "TV Box Hardware Specs & Recommendations",
                                subtitle = "Chipsets, memory, and remote control compatibility"
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            SpecificationRow("Recommended RAM", "2 GB RAM minimum (4 GB for flawless 4K UHD)")
                            SpecificationRow("Minimum TV Box OS", "Android 7.0 (Nougat) or newer")
                            SpecificationRow("Supported Chipsets", "Amlogic S905W/X/X3/X4, Rockchip RK3318/RK3328, Allwinner H6/H616")
                            SpecificationRow("Decoders Supported", "HEVC Main10, AVC/H.264, VP9, AV1 (on newer SoC)")
                            SpecificationRow("Remote Controller", "D-Pad directional arrows, Center OK, Back button")
                            SpecificationRow("D-Pad Indicators", "Active element scales by 1.05x with bright Gold (#D4AF37) border")
                        }
                    }
                }
            }

            DistributionTab.WEB_PWA -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "Progressive Web App (PWA) Distribution",
                                subtitle = "Zero-download streaming on Mac, PC, iPhone, and iPad"
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            StepItem(
                                stepNumber = 1,
                                title = "Google Chrome & Microsoft Edge (PC / Mac)",
                                description = "Open the web app URL. Look for the 'Install ATLAS LION' icon in the URL bar, or click Menu > 'Install ATLAS LION' to launch as a standalone desktop streaming app."
                            )

                            StepItem(
                                stepNumber = 2,
                                title = "Apple iOS (iPhone & iPad Safari)",
                                description = "Open Safari and visit the ATLAS LION stream portal. Tap the Share button at the bottom of the screen, scroll down and tap 'Add to Home Screen'."
                            )

                            StepItem(
                                stepNumber = 3,
                                title = "Offline Shell & Secure Cache",
                                description = "Service Worker caches UI layout, styling, and navigation for instantaneous startup. Video segments and subscriber credentials are never permanently stored in client browser cache."
                            )
                        }
                    }
                }
            }

            DistributionTab.PIPELINE -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasSurface),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, AtlasSurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(
                                title = "GitHub Actions CI/CD Automated Workflow",
                                subtitle = "Configured at .github/workflows/build-deploy.yml"
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "1. Code Quality & Linting: Automated validation of TypeScript, Cloud Functions, and Android Gradle code.\n" +
                                        "2. Unit Testing: Runs SecurityAndSubscriptionTest (10 tests) and Robolectric tests prior to artifact packaging.\n" +
                                        "3. Android Build: Builds Android APK via 'gradle assembleRelease' or debug verification.\n" +
                                        "4. Web PWA Build: Builds Vite production distribution with optimized assets in web/dist.\n" +
                                        "5. Release Signing: Reads KEYSTORE_BASE64, STORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD securely from GitHub Secrets.\n" +
                                        "6. Release Assets: Automatically attaches signed APK and web bundle to GitHub Releases on tag pushes.",
                                fontSize = 12.sp,
                                color = AtlasTextSecondary,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }

        if (showCopiedNotice) {
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AtlasVioletDark,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AtlasViolet)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AtlasGold)
                            Text("Direct download URL copied to clipboard", fontSize = 12.sp, color = Color.White)
                        }
                        IconButton(onClick = { showCopiedNotice = false }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = AtlasTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        item {
            GoldenButton(
                text = "Back to Stream Catalog",
                icon = Icons.Default.ArrowBack,
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SpecificationRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = AtlasTextMuted)
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AtlasGoldLight
        )
    }
}

@Composable
private fun StepItem(stepNumber: Int, title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(AtlasVioletDark)
                .border(1.dp, AtlasViolet, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$stepNumber",
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = AtlasGold
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AtlasTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = description, fontSize = 11.5.sp, color = AtlasTextSecondary, lineHeight = 16.sp)
        }
    }
}
