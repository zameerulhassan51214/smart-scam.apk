package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

private const val DEVELOPER_EMAIL = "zameerulhassan1996@gmail.com"
private const val EFFECTIVE_DATE = "December 25, 2026"
private const val GOOGLE_PRIVACY_URL = "https://policies.google.com/privacy"

@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    val sharePolicyText: () -> Unit = {
        val summary = buildString {
            appendLine("Smart Scan — Privacy Policy (Effective $EFFECTIVE_DATE)")
            appendLine()
            appendLine("• 100% offline storage: All scans, originals, thumbnails, and metadata stay locally on your device.")
            appendLine("• Zero broad permissions: No CAMERA, READ_MEDIA_IMAGES, or storage permissions requested.")
            appendLine("• No ads, no analytics, no account, and no cloud uploads.")
            appendLine("• Google Play Services used only for ML Kit Document Scanner and optional one-time Google Play Billing (smart_scan_pro_lifetime).")
            appendLine("• Uninstalling removes all local app data (allowBackup is disabled).")
            appendLine()
            append("Contact: $DEVELOPER_EMAIL")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Smart Scan Privacy Policy")
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        context.startActivity(Intent.createChooser(intent, "Share Privacy Policy"))
    }

    val openEmail: () -> Unit = {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$DEVELOPER_EMAIL")
            putExtra(Intent.EXTRA_SUBJECT, "Smart Scan Privacy Inquiry")
        }
        runCatching { context.startActivity(intent) }
    }

    val openGooglePrivacy: () -> Unit = {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_PRIVACY_URL))
        runCatching { context.startActivity(intent) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("privacy_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.privacy_policy_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Effective $EFFECTIVE_DATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = sharePolicyText,
                        modifier = Modifier.testTag("privacy_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share privacy policy",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Summary Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Your documents stay yours",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Offline-first by design",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryPill(
                                    icon = Icons.Outlined.Lock,
                                    label = "Local only",
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryPill(
                                    icon = Icons.Outlined.Block,
                                    label = "No ads",
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryPill(
                                    icon = Icons.Outlined.Security,
                                    label = "Min perms",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    PolicySectionCard(
                        number = "01",
                        title = "Information Stored on Your Device",
                        body = "All scanned documents, imported photos, imported PDFs, processed images, thumbnails, and metadata (names, dates, page order, filters, rotation, and crop bounds) are stored strictly inside Smart Scan's private device storage and local Room database. Your preferences (quality, default filter, PDF size, sort order, Light/Dark/System theme, and cached Pro status) are stored locally via Jetpack DataStore.\n\nSmart Scan does not upload documents to any cloud server, requires no account, shows no ads, and includes no third-party analytics or crash-tracking SDKs."
                    )
                }

                item {
                    PolicySectionCard(
                        number = "02",
                        title = "Permissions",
                        body = "Smart Scan avoids broad permissions wherever possible:\n\n• Does NOT request CAMERA directly — scanning uses Google Play Services' ML Kit Document Scanner.\n• Does NOT request READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE, or READ_MEDIA_IMAGES — imports use the zero-permission Android Photo Picker and Storage Access Framework (SAF).\n• Sharing uses Android FileProvider with temporary read-only access.\n• Google Play Billing merges com.android.vending.BILLING solely to process the optional one-time Smart Scan Pro purchase."
                    )
                }

                item {
                    PolicySectionCard(
                        number = "03",
                        title = "Third-Party Google Services",
                        body = "Smart Scan uses only two official Google Play Services components:\n\n• Google ML Kit Document Scanner — performs document capture and edge cleanup via Play Services. Google may collect limited diagnostic telemetry under Google's Privacy Policy.\n• Google Play Billing — processes and restores the optional one-time Smart Scan Pro (smart_scan_pro_lifetime) purchase. Payment details are handled strictly by Google Play and are never seen or stored by Smart Scan.",
                        actionLabel = "View Google Privacy Policy",
                        actionIcon = Icons.Outlined.OpenInNew,
                        onActionClick = openGooglePrivacy
                    )
                }

                item {
                    PolicySectionCard(
                        number = "04",
                        title = "Exported & Shared Files",
                        body = "When you tap Share or Save to device, Smart Scan exports a PDF or JPEG copy only to the app or folder you choose. Any copies saved or sent outside Smart Scan are covered by the privacy policy of the destination app or storage provider."
                    )
                }

                item {
                    PolicySectionCard(
                        number = "05",
                        title = "Data Retention & Deletion",
                        body = "Documents remain on your device until you delete them:\n\n• Delete any page or document inside Smart Scan to permanently remove both database entries and image files.\n• Use Settings → Privacy & storage → Clear export cache to wipe temporary share files.\n• Uninstalling Smart Scan permanently removes all local documents and settings. Android automatic cloud backup is disabled (allowBackup=\"false\").",
                        leadingAccentIcon = Icons.Outlined.DeleteOutline
                    )
                }

                item {
                    PolicySectionCard(
                        number = "06",
                        title = "Children's Privacy & Updates",
                        body = "Smart Scan is a general utility app and does not knowingly collect personal information from children under 13. This policy may be updated when new features (such as optional OCR or encrypted backup) are added; any update will be reflected here with a new effective date."
                    )
                }

                // Contact Card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "07 · CONTACT US",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Questions about privacy?",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Reach out directly with any questions or requests regarding Smart Scan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = openEmail,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("privacy_email_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Email,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Email Developer")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = DEVELOPER_EMAIL,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PolicySectionCard(
    number: String,
    title: String,
    body: String,
    leadingAccentIcon: ImageVector? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onActionClick: (() -> Unit)? = null
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                HorizontalDivider(
                    modifier = Modifier.width(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                )
                if (leadingAccentIcon != null) {
                    Icon(
                        imageVector = leadingAccentIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onActionClick,
                    modifier = Modifier.height(48.dp)
                ) {
                    if (actionIcon != null) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(actionLabel)
                }
            }
        }
    }
}
