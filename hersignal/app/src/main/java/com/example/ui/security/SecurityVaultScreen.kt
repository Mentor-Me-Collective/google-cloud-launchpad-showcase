package com.example.ui.security

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.firebase.SyncState
import com.example.security.BiometricAvailability
import com.example.ui.HerSignalViewModel
import com.example.ui.theme.HerSignalThemeColors
import com.example.ui.theme.ThemeMode

@Composable
fun SecurityVaultScreen(
    viewModel: HerSignalViewModel,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val fragmentActivity = context as? FragmentActivity
    val anonymizeDemographics by viewModel.anonymizeDemographics.collectAsState()
    val trustedContacts by viewModel.trustedContacts.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isAuthenticating by viewModel.isAuthenticating.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val isBiometricLockEnabled by viewModel.isBiometricLockEnabled.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val biometricError by viewModel.biometricError.collectAsState()
    val isHardwareKeystoreActive by viewModel.isHardwareKeystoreActive.collectAsState()
    val isScreenCaptureBlocked by viewModel.isScreenCaptureBlocked.collectAsState()
    val isAutoLockOnBackground by viewModel.isAutoLockOnBackground.collectAsState()
    val demographics by viewModel.demographics.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val isDemoDataActive by viewModel.isDemoDataActive.collectAsState()
    val biometricAvailability = remember(context) { viewModel.getBiometricAvailability() }

    var showAddContactDialog by remember { mutableStateOf(false) }
    var showEditDemographicsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.shieldGreenBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = "Patient Privacy Vault",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                    Text(
                        text = "Hardware Key Enclave • Biometric Gate",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                }
            }

            if (isBiometricLockEnabled && isVaultUnlocked) {
                OutlinedButton(
                    onClick = { viewModel.lockVault() },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("lock_vault_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock Privacy Vault",
                        tint = colors.tealDark,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Lock",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.tealDark,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isBiometricLockEnabled && !isVaultUnlocked) {
            BiometricVaultGateCard(
                availability = biometricAvailability,
                errorMessage = biometricError,
                onUnlockWithBiometrics = {
                    fragmentActivity?.let { activity ->
                        viewModel.unlockVaultWithBiometrics(activity)
                    }
                },
                onOpenBiometricSettings = {
                    runCatching {
                        context.startActivity(viewModel.getEnrollBiometricIntent())
                    }
                },
                onFallbackUnlock = { viewModel.unlockVaultFallback() }
            )
            Spacer(modifier = Modifier.height(80.dp))
            return@Column
        }

        // Appearance & Theme Card (Light / Dark / System)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appearance_theme_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "Appearance & Display Theme",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose high-contrast Light Mode, low-glare Dark Mode, or follow system settings.",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val isSelected = themeMode == mode
                        val icon = when (mode) {
                            ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                            ThemeMode.LIGHT -> Icons.Default.LightMode
                            ThemeMode.DARK -> Icons.Default.DarkMode
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) colors.tealContainer else colors.surfaceVariant)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) colors.teal else colors.border,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.setThemeMode(mode) }
                                .testTag("theme_option_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = if (isSelected) colors.tealDark else colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.tealDark else colors.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Opt-In Sample Patient Demo Mode Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sample_demo_mode_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(
                width = if (isDemoDataActive) 1.5.dp else 1.dp,
                color = if (isDemoDataActive) colors.teal else colors.border
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sample Patient Demo Mode",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDemoDataActive) colors.tealContainer else colors.shieldGreenBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("security_demo_status_badge")
                    ) {
                        Text(
                            text = if (isDemoDataActive) "Demo Data Active" else "Clean Vault",
                            color = if (isDemoDataActive) colors.tealDark else colors.shieldGreen,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isDemoDataActive) {
                        "Sample demo entries (Elena dataset and/or PII Masking Demo logs) are loaded. Clearing demo data removes only demo fixtures and keeps your own entries intact."
                    } else {
                        "Load Elena's 4-entry autoimmune and post-op sample dataset to preview charts, Visit Brief citations, and AI Navigator workflows."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary,
                        lineHeight = 18.sp
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (isDemoDataActive) {
                    OutlinedButton(
                        onClick = { viewModel.clearElenaDemoData() },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.emergencyRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.emergencyRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_demo_data_button")
                    ) {
                        Text(
                            text = "Clear Demo Data & Start Fresh",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else {
                    Button(
                        onClick = { viewModel.loadElenaDemoData(enterVaultAfterLoad = false) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("load_demo_data_button")
                    ) {
                        Text(
                            text = "Load Sample Patient Demo (Elena)",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Firebase Auth & Cloud Sync Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_sync_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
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
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.tealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = colors.tealDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Firebase Cloud Synchronization",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                            Text(
                                text = syncMessage,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (syncState == SyncState.SYNCED) colors.shieldGreen else colors.textMuted
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (currentUser != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.shieldGreenBg)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName ?: "Authenticated Patient",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            )
                            Text(
                                text = currentUser?.email ?: currentUser?.uid.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.signOut() },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("sign_out_button")
                        ) {
                            Text(text = "Sign Out", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = colors.tealDark))
                        }
                    }
                } else {
                    Text(
                        text = "Sign in with your Google Account to automatically sync symptom logs with your private Firestore vault across devices.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, lineHeight = 18.sp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (context is Activity) {
                                viewModel.signInWithGoogle(context)
                            }
                        },
                        enabled = !isAuthenticating,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isAuthenticating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Connecting...")
                        } else {
                            Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with Google", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = Color.White))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main Feature Card: Anonymize Demographics for Clinical Export Toggle
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bias_control_toggle_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, if (anonymizeDemographics) colors.teal else colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.tealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = colors.tealDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Anonymize Demographics for Clinical Export",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                    }

                    Switch(
                        checked = anonymizeDemographics,
                        onCheckedChange = { viewModel.setAnonymizeDemographics(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.teal,
                            uncheckedThumbColor = colors.textLight,
                            uncheckedTrackColor = colors.border
                        ),
                        modifier = Modifier.testTag("anonymize_demographics_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Redacts age, race/ethnicity, and gender identity from generated Visit Briefs to prevent unconscious diagnostic bias.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary,
                        lineHeight = 21.sp
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (anonymizeDemographics) colors.shieldGreenBg else colors.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (anonymizeDemographics)
                            "STATUS: ACTIVE (Clinician briefs blinded to identity)"
                        else
                            "STATUS: DISABLED (Briefs include full name & demographics)",
                        color = if (anonymizeDemographics) colors.shieldGreen else colors.textMuted,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device-Local Optional Encrypted Demographics Vault (Strictly Isolated)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("isolated_demographics_vault_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Isolated Demographics Vault",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        Text(
                            text = "Device-local AES-256 only • Never synced or sent to AI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.shieldGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = { showEditDemographicsDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("edit_demographics_button")
                    ) {
                        Text(
                            text = if (demographics.hasEnteredProfile) "Edit" else "Add Info",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.tealDark,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    if (demographics.hasEnteredProfile) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = demographics.formattedIdentityLine(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Text(
                                text = "Attached to clinician PDF exports only when Anonymize toggle is OFF.",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "De-identified Token: ${demographics.medicalRecordToken} (No PII Stored)",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Text(
                                text = "Optional: add your name, age, or pronouns here if you want them printed on exported PDF visit briefs.",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Cryptographic Architecture & HIPAA Hardening Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("encryption_security_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "Cryptographic Architecture",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.shieldGreenBg)
                        .border(1.dp, colors.shieldGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = colors.shieldGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "SQLCipher AES-256 Active (At-Rest)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.shieldGreen
                            ),
                            modifier = Modifier.testTag("encryption_status_indicator")
                        )
                        Text(
                            text = "Key: ${if (isHardwareKeystoreActive) "AndroidKeyStore" else "Session-Wrapped"}/${viewModel.vaultKeyAlias} • Cloud Backup Disabled • Zero-PHI Logs",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Auto-Backup: OFF",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.tealDark,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "PHI Log Scrub: ON",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.tealDark,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Biometric Vault Lock Toggle
                VaultToggleRow(
                    icon = Icons.Default.Fingerprint,
                    title = "Biometric Vault Lock",
                    subtitle = "Require fingerprint, face recognition, or PIN to open Vault",
                    checked = isBiometricLockEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.setBiometricLockEnabled(enabled, fragmentActivity)
                    },
                    testTag = "biometric_lock_switch"
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Auto-Lock on Background Toggle
                VaultToggleRow(
                    icon = Icons.Default.Lock,
                    title = "Auto-Lock on Background",
                    subtitle = "Re-locks the Privacy Vault immediately when leaving the app",
                    checked = isAutoLockOnBackground,
                    onCheckedChange = { enabled ->
                        viewModel.setAutoLockOnBackground(enabled)
                    },
                    testTag = "auto_lock_background_switch"
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Screen Capture Protection (FLAG_SECURE) Toggle
                VaultToggleRow(
                    icon = Icons.Default.VisibilityOff,
                    title = "Block Screenshots & Recents",
                    subtitle = "Enables FLAG_SECURE to prevent screen capture & app switcher previews",
                    checked = isScreenCaptureBlocked,
                    onCheckedChange = { blocked ->
                        viewModel.setScreenCaptureBlocked(blocked)
                    },
                    testTag = "screen_capture_block_switch"
                )

                Spacer(modifier = Modifier.height(14.dp))

                // "Download My Raw Logs" button
                Button(
                    onClick = { viewModel.exportRawLogs(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .testTag("download_raw_logs_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Download My Raw Logs",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Trusted Contacts Section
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
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.tealContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        tint = colors.tealDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "Trusted Contacts",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
            }

            OutlinedButton(
                onClick = { showAddContactDialog = true },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("add_trusted_contact_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.teal)
                Spacer(modifier = Modifier.size(4.dp))
                Text(text = "Add Contact", style = MaterialTheme.typography.labelMedium.copy(color = colors.teal, fontWeight = FontWeight.Bold))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Emergency contacts notified during acute flare-ups or dispatch help requests.",
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (trustedContacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No emergency contacts registered yet.", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            trustedContacts.forEach { contact ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("trusted_contact_card_${contact.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                            Text(
                                text = "${contact.relationship} • ${contact.phoneNumber}",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                            )
                            if (contact.notifyOnSevereFlare) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.shieldGreen,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Auto-alert on severe flare (≥7/10)",
                                        color = colors.shieldGreen,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.deleteTrustedContact(contact.id) },
                            modifier = Modifier.testTag("delete_contact_${contact.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remove contact",
                                tint = colors.textLight
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    // Add Contact Dialog
    if (showAddContactDialog) {
        var name by remember { mutableStateOf("") }
        var relation by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var notifySevere by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddContactDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Add Trusted Contact",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = colors.textPrimary)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Contact Name") },
                        placeholder = { Text("e.g. Dr. Alex Mercer") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_name_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = relation,
                        onValueChange = { relation = it },
                        label = { Text("Relationship / Specialty") },
                        placeholder = { Text("e.g. Care Partner, Primary Care") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_relation_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        placeholder = { Text("+1 (555) 000-0000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_phone_input"),
                        singleLine = true
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Auto-alert on severe flare",
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary)
                        )
                        Switch(
                            checked = notifySevere,
                            onCheckedChange = { notifySevere = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.teal)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && phone.isNotBlank()) {
                            viewModel.addTrustedContact(name.trim(), relation.trim(), phone.trim(), notifySevere)
                            showAddContactDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                    enabled = name.isNotBlank() && phone.isNotBlank()
                ) {
                    Text("Save Contact", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddContactDialog = false }) {
                    Text("Cancel", color = colors.textMuted)
                }
            }
        )
    }

    if (showEditDemographicsDialog) {
        var fullName by remember(demographics) { mutableStateOf(demographics.fullName) }
        var age by remember(demographics) { mutableStateOf(demographics.age) }
        var biologicalSex by remember(demographics) { mutableStateOf(demographics.biologicalSex) }
        var pronouns by remember(demographics) { mutableStateOf(demographics.pronouns) }

        AlertDialog(
            onDismissRequest = { showEditDemographicsDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Local Encrypted Demographics",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Stored strictly on this device with AES-256 encryption. Never uploaded to Firestore symptom collections or included in Gemini AI prompts.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textMuted)
                    )
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name (Optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("demographics_name_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = age,
                        onValueChange = { age = it },
                        label = { Text("Age (Optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("demographics_age_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = biologicalSex,
                        onValueChange = { biologicalSex = it },
                        label = { Text("Biological Sex (Optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("demographics_sex_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pronouns,
                        onValueChange = { pronouns = it },
                        label = { Text("Pronouns (Optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("demographics_pronouns_input"),
                        singleLine = true
                    )
                    if (demographics.hasEnteredProfile) {
                        TextButton(
                            onClick = {
                                viewModel.clearDemographics()
                                showEditDemographicsDialog = false
                            },
                            modifier = Modifier.testTag("clear_demographics_button")
                        ) {
                            Text("Clear All Stored Identifiers", color = colors.emergencyRed)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveDemographics(
                            fullName = fullName,
                            age = age,
                            biologicalSex = biologicalSex,
                            pronouns = pronouns
                        )
                        showEditDemographicsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                    modifier = Modifier.testTag("save_demographics_button")
                ) {
                    Text("Save Locally", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDemographicsDialog = false }) {
                    Text("Cancel", color = colors.textMuted)
                }
            }
        )
    }
}

@Composable
private fun VaultToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = HerSignalThemeColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.tealDark,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textMuted,
                        fontSize = 11.sp
                    )
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.teal,
                uncheckedThumbColor = colors.textLight,
                uncheckedTrackColor = colors.border
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun BiometricVaultGateCard(
    availability: BiometricAvailability,
    errorMessage: String?,
    onUnlockWithBiometrics: () -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onFallbackUnlock: () -> Unit
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("biometric_vault_gate_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.teal.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(colors.tealContainer)
                    .border(2.dp, colors.teal.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "Biometric verification required",
                    tint = colors.tealDark,
                    modifier = Modifier.size(42.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Privacy Vault Protected",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Verify your identity with fingerprint, facial recognition, or your device PIN to access demographic bias controls, raw symptom exports, and emergency contacts.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textSecondary,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            val (statusLabel, statusBg, statusText) = when (availability) {
                BiometricAvailability.AVAILABLE -> Triple(
                    "BiometricPrompt Active • Hardware/PIN Ready",
                    colors.shieldGreenBg,
                    colors.shieldGreen
                )
                BiometricAvailability.NONE_ENROLLED -> Triple(
                    "No Fingerprint, Face, or PIN Enrolled",
                    colors.warningAmberBg,
                    colors.warningAmber
                )
                BiometricAvailability.UNAVAILABLE -> Triple(
                    "Biometric Hardware Unavailable on Device",
                    colors.surfaceVariant,
                    colors.textMuted
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = statusLabel,
                    color = statusText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.emergencyRedBg)
                        .border(1.dp, colors.errorBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = colors.emergencyRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = errorMessage,
                        color = colors.errorText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (availability == BiometricAvailability.AVAILABLE) {
                Button(
                    onClick = onUnlockWithBiometrics,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("unlock_vault_biometric_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unlock with Fingerprint / Face",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            } else {
                if (availability == BiometricAvailability.NONE_ENROLLED) {
                    Button(
                        onClick = onOpenBiometricSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.teal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("enroll_biometrics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Set Up Fingerprint / Face in Settings",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                OutlinedButton(
                    onClick = onFallbackUnlock,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("unlock_vault_fallback_button")
                ) {
                    Text(
                        text = "Unlock Vault for Session (No Device Lock)",
                        color = colors.tealDark,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
