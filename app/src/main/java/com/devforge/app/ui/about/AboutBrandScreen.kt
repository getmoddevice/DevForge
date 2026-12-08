package com.devforge.app.ui.about

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import com.example.BuildConfig
import com.example.R

private const val BRAND_OWNER = "GETMODDEVICE"
private const val LEAD_DEVELOPER = "Md Jubair"
private const val OFFICIAL_EMAIL = "getmoddeviceofficial@gmail.com"
private const val OFFICIAL_GITHUB_URL = "https://github.com/getmoddevice/DevForge"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutBrandScreen(
    appName: String = "DevForge",
    onOpenDiagnostics: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = AmoledBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "About & Legal",
                        fontFamily = FontFamily.Monospace,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("about_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AmoledBlack)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(AmoledBlack),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF161E24), Color(0xFF050709))
                            ),
                            shape = RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "GETMOD DEVICE Logo",
                        modifier = Modifier.size(110.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "GETMOD",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    color = Color(0xFFCFD8DC)
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = CutCornerShape(8.dp),
                    color = Color(0xFF0D1117),
                    border = BorderStroke(
                        1.5.dp,
                        Brush.horizontalGradient(
                            listOf(CyanElectric, EmeraldTerminal, CyanElectric)
                        )
                    )
                ) {
                    Text(
                        text = "DEVICE",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp,
                        color = EmeraldTerminal,
                        modifier = Modifier
                            .background(Color(0xFF090D10))
                            .padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$appName v${BuildConfig.VERSION_NAME} • Offline Developer Workbench",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary
                )

                Spacer(Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0D1117),
                    border = BorderStroke(1.dp, Color(0xFF30363D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Verified Brand Owner",
                                tint = EmeraldTerminal,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "OFFICIAL PUBLISHER & COPYRIGHT",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = EmeraldTerminal
                            )
                        }

                        HorizontalDivider(color = BorderHairline)

                        BrandMetadataRow(label = "Application", value = "$appName (27 Local Engines)")
                        BrandMetadataRow(label = "Brand Owner", value = BRAND_OWNER)
                        BrandMetadataRow(label = "Lead Developer", value = LEAD_DEVELOPER)
                        BrandMetadataRow(label = "Copyright", value = "© 2026 $BRAND_OWNER • All Rights Reserved")

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = "mailto:$OFFICIAL_EMAIL".toUri()
                                        putExtra(Intent.EXTRA_SUBJECT, "$appName Support / Legal Inquiry")
                                    }
                                    runCatching { context.startActivity(intent) }
                                }
                                .testTag("about_contact_email_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Email,
                                        contentDescription = "Email Official Support",
                                        tint = CyanElectric,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Official Contact",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                        Text(
                                            text = OFFICIAL_EMAIL,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = CyanElectric
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(OFFICIAL_EMAIL))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    modifier = Modifier.testTag("about_copy_email_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy official email address",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, OFFICIAL_GITHUB_URL.toUri())
                                    runCatching { context.startActivity(intent) }
                                }
                                .testTag("about_github_repo_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = "Open GitHub Repository",
                                        tint = EmeraldTerminal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Official Repository",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                        Text(
                                            text = "github.com/getmoddevice/DevForge",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = EmeraldTerminal
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(OFFICIAL_GITHUB_URL))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    modifier = Modifier.testTag("about_copy_github_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy official repository URL",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenDiagnostics()
                        }
                        .testTag("about_open_diagnostics_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FactCheck,
                                contentDescription = "System Diagnostics & 29-Check Self-Test",
                                tint = EmeraldTerminal,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "System Diagnostics & Self-Test",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Verify all 27 developer tools, MCP Bridge, Script Sandbox, Protobuf & Keystore (32 checks)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = EmeraldTerminal
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegalTabChip(
                        title = "Privacy",
                        icon = Icons.Filled.PrivacyTip,
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legal_tab_privacy")
                    )
                    LegalTabChip(
                        title = "Terms",
                        icon = Icons.Filled.Gavel,
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legal_tab_terms")
                    )
                    LegalTabChip(
                        title = "Security",
                        icon = Icons.Filled.VerifiedUser,
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legal_tab_security")
                    )
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (selectedTab) {
                            0 -> LegalDocumentBody(
                                heading = "Privacy Policy ($BRAND_OWNER)",
                                effectiveDate = "Effective Date: December 2026",
                                sections = listOf(
                                    "1. Zero Telemetry & Zero Cloud Tracking" to
                                        "$appName operates 100% offline-first. $BRAND_OWNER and $LEAD_DEVELOPER do not collect, transmit, sell, or store personal analytics, crash telemetry, advertising IDs, or usage logs on external servers.",
                                    "2. On-Device Data Storage" to
                                        "Saved HTTP requests, non-sensitive snippets, and ToolPipe macro chains are persisted locally inside an isolated Room SQLite database on your device. Android cloud backups are explicitly disabled (allowBackup=false).",
                                    "3. Credentials, 2FA & Biometric Vault" to
                                        "TOTP authenticator secrets, SSH/RSA keys, and optional GitHub Personal Access Tokens are encrypted on-device using Android Keystore AES-256-GCM (hardware StrongBox/TEE when available) and protected by BiometricPrompt.",
                                    "4. Network & Local Web-Bridge Controls" to
                                        "Network traffic occurs only when you explicitly invoke the REST/WebSocket Client, DNS/SSL Inspector, Port Scanner, Ping Monitor, Gist Sync, or toggle the local Wi-Fi Web-Bridge on port 9090. Encrypted secrets are never exposed over Web-Bridge.",
                                    "5. Local AI Model Files" to
                                        "Any .task or .bin LLM weights selected via the system file picker are copied solely into app-private storage for local MediaPipe execution and never leave your device."
                                )
                            )

                            1 -> LegalDocumentBody(
                                heading = "Terms of Use & EULA ($BRAND_OWNER)",
                                effectiveDate = "Last Updated: December 2026",
                                sections = listOf(
                                    "1. Authorized Developer Use" to
                                        "$appName is created and maintained by $BRAND_OWNER — $LEAD_DEVELOPER ($OFFICIAL_GITHUB_URL). Diagnostic tools including the Network Port Scanner, DNS/SSL Inspector, Mock HTTP Server, and Secret Leak Scanner must only be used on networks, hosts, and repositories you own or are explicitly authorized to inspect.",
                                    "2. Mandatory Attribution & Brand Protection" to
                                        "Any fork, redistribution, derivative compilation, or repackaging of $appName must retain prominent credit to $BRAND_OWNER — $LEAD_DEVELOPER and link to $OFFICIAL_GITHUB_URL. The $BRAND_OWNER name, GETMOD DEVICE emblem, custom vector launcher artwork, and official release identity may not be used to endorse modified forks without prior written consent.",
                                    "3. Local AI & Generated Outputs" to
                                        "Outputs generated by on-device LLM weights, JSON-to-Code generators, or security scanners should be reviewed before production deployment.",
                                    "4. Disclaimer of Warranty" to
                                        "$appName is provided \"AS IS\" without warranty of any kind. $BRAND_OWNER and $LEAD_DEVELOPER are not liable for data loss, unauthorized network scans, or misconfigured local servers.",
                                    "5. Support & Legal Inquiries" to
                                        "For licensing, attribution, privacy questions, or security disclosures, contact $OFFICIAL_EMAIL."
                                )
                            )

                            else -> LegalDocumentBody(
                                heading = "Security & Open-Source Notice",
                                effectiveDate = "Architecture Compliance Summary",
                                sections = listOf(
                                    "1. Cryptographic Guarantees" to
                                        "Local secrets use AES-256-GCM via Android Keystore, SHA-256/SHA-512/HMAC digests via JCA, and RFC 6238 TOTP generation. Hardware-backed BiometricPrompt gates sensitive vault screens.",
                                    "2. Least-Privilege Permissions" to
                                        "$appName requests only INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, and USE_BIOMETRIC. Media and AI model imports use zero-permission Android Storage Access Framework pickers.",
                                    "3. Open-Source Libraries" to
                                        "Built with Kotlin, Jetpack Compose, Material 3, AndroidX Room, Hilt, Biometric, OkHttp, Kotlinx Serialization, and Google MediaPipe Tasks GenAI under their respective open-source licenses."
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Engineered by $BRAND_OWNER — $LEAD_DEVELOPER • github.com/getmoddevice/DevForge",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun BrandMetadataRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
    }
}

@Composable
private fun LegalTabChip(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDim.copy(alpha = 0.7f) else SurfaceObsidian,
        border = BorderStroke(1.dp, if (selected) EmeraldTerminal else BorderHairline),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) EmeraldTerminal else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = if (selected) EmeraldTerminal else TextSecondary
            )
        }
    }
}

@Composable
private fun LegalDocumentBody(
    heading: String,
    effectiveDate: String,
    sections: List<Pair<String, String>>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            color = CyanElectric
        )
        Text(
            text = effectiveDate,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = TextMuted
        )
        HorizontalDivider(color = BorderHairline)
        sections.forEach { (title, body) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    lineHeight = 19.sp
                )
            }
        }
    }
}
