package com.example.ui.auth

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.HerSignalViewModel
import com.example.ui.theme.HerSignalThemeColors
import com.example.ui.theme.TealDark
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.ThemeMode

@Composable
fun WelcomeLoginScreen(
    viewModel: HerSignalViewModel,
    onEnterLocalVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HerSignalThemeColors.current
    val context = LocalContext.current
    val activity = context as? Activity
    val isAuthenticating by viewModel.isAuthenticating.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val demographics by viewModel.demographics.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isElenaDemoDataActive by viewModel.isElenaDemoDataActive.collectAsState()
    val isDemoDataActive by viewModel.isDemoDataActive.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top-right Theme Mode Toggle Chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                    .clickable { viewModel.cycleThemeMode() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("welcome_theme_toggle_button")
            ) {
                Icon(
                    imageVector = when (themeMode) {
                        ThemeMode.DARK -> Icons.Default.DarkMode
                        ThemeMode.LIGHT -> Icons.Default.LightMode
                        ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                    },
                    contentDescription = "Switch theme mode",
                    tint = colors.tealDark,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = themeMode.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hero Brand Badge
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(TealPrimary, TealDark),
                        center = Offset.Zero
                    )
                )
                .border(3.dp, colors.tealContainer, CircleShape)
                .testTag("app_hero_logo"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.EnhancedEncryption,
                contentDescription = "HerSignal Secure Vault",
                tint = Color.White,
                modifier = Modifier.size(46.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // App Title
        Text(
            text = "HerSignal",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                letterSpacing = (-0.5).sp
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Clinical-Grade Patient Symptom Vault & Ambient AI Care",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = colors.textMuted,
                fontWeight = FontWeight.Medium
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Dynamic Vault Identity / Demo Status Badge
        val identityBadgeText = when {
            demographics.hasEnteredProfile ->
                "Vault Profile: ${demographics.fullName.ifBlank { demographics.medicalRecordToken }} • ${demographics.medicalRecordToken}"
            currentUser != null ->
                "Signed in: ${currentUser?.displayName ?: currentUser?.email}"
            isElenaDemoDataActive ->
                "Demo Data Active: Elena Rostova • #HS-DEMO-772"
            isDemoDataActive ->
                "Demo Data Active: Sample PII Entry • ${demographics.medicalRecordToken}"
            else ->
                "Private Local Vault • ${demographics.medicalRecordToken}"
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isDemoDataActive) colors.tealContainer else colors.tealSubtle)
                .border(1.dp, if (isDemoDataActive) colors.teal else colors.tealContainer, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("welcome_identity_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isDemoDataActive) colors.tealDark else colors.shieldGreen)
                )
                Text(
                    text = identityBadgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.tealDark,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Three Clinical Privacy & Security Pillar Cards
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillarCard(
                icon = Icons.Default.Lock,
                iconTint = colors.shieldGreen,
                title = "On-Device SQLCipher AES-256 Vault",
                description = "Zero-friction ambient voice capture stays protected in an encrypted local SQLite vault wrapped by AndroidKeyStore."
            )

            PillarCard(
                icon = Icons.Default.VisibilityOff,
                iconTint = colors.teal,
                title = "Clinical Bias Mitigation",
                description = "Automatic demographic anonymization on clinical visit briefs combats diagnostic dismissal and unconscious bias."
            )

            PillarCard(
                icon = Icons.Default.CloudDone,
                iconTint = colors.citationBlue,
                title = "Encrypted Cloud Sync & Calendar",
                description = "Seamless Firebase Firestore cloud synchronization with automated 48-hour Google Calendar recovery check-ins."
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Authentication Card Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("welcome_auth_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Secure Patient Authentication",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Sign in to activate encrypted Firestore cloud synchronization and Google Calendar follow-ups.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Error Notice if any
                AnimatedVisibility(
                    visible = authError != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.emergencyRedBg)
                            .border(1.dp, colors.errorBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Row(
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
                                text = authError ?: "",
                                color = colors.errorText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Interactive One-Tap Google Sign-In Button
                Button(
                    onClick = {
                        activity?.let { act ->
                            viewModel.signInWithGoogle(act)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealDark,
                        contentColor = Color.White
                    ),
                    enabled = !isAuthenticating
                ) {
                    if (isAuthenticating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Connecting via Credential Manager...",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    } else {
                        GoogleIcon()
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Secondary Action: Start Clean Private Vault (Zero Pre-Filled Data)
                OutlinedButton(
                    onClick = { viewModel.startCleanPrivateVault() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("access_local_vault_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.teal.copy(alpha = 0.5f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Start Clean Private Vault",
                            color = colors.tealDark,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = colors.tealDark,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tertiary Opt-In Action: Load Sample Patient Demo (Elena)
                OutlinedButton(
                    onClick = { viewModel.loadElenaDemoData(enterVaultAfterLoad = true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("load_sample_demo_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
                ) {
                    Text(
                        text = if (isDemoDataActive) "Open Sample Patient Demo (Elena)" else "Load Sample Patient Demo (Elena)",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                if (isDemoDataActive) {
                    Spacer(modifier = Modifier.height(6.dp))
                    androidx.compose.material3.TextButton(
                        onClick = { viewModel.clearElenaDemoData() },
                        modifier = Modifier.testTag("welcome_clear_demo_button")
                    ) {
                        Text(
                            text = "Clear Demo Data & Start Fresh",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Security & Compliance Disclaimer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = colors.textLight,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Hardware Keystore Encrypted • Google Identity Services",
                color = colors.textMuted,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun PillarCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String
) {
    val colors = HerSignalThemeColors.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary,
                        lineHeight = 16.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun GoogleIcon() {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "G",
            color = Color(0xFF4285F4),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Black,
                fontSize = 14.sp
            )
        )
    }
}
