package com.shubhan.convia.ui.help

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhan.convia.ui.components.SurfaceCard

@Composable
fun HelpScreen(
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Help & How to Use",
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HelpCard(
                    icon = Icons.Outlined.FolderOpen,
                    title = "1. Share Your Files",
                    description = "Open the Files tab, tap Add Files to select documents, images, or videos from your device. Files are safely staged locally."
                )
                HelpCard(
                    icon = Icons.Outlined.QrCode2,
                    title = "2. Connect Another Device",
                    description = "Ensure both devices are on the same Wi-Fi or hotspot. Scan the QR code or open the generated URL in any browser."
                )
                HelpCard(
                    icon = Icons.Outlined.Lock,
                    title = "3. Enter Your PIN",
                    description = "For security, when opening the link in a browser, enter the 4-digit transfer PIN displayed on your CONVIA screen."
                )
                HelpCard(
                    icon = Icons.Outlined.PlayCircle,
                    title = "4. Preview and Download",
                    description = "Browser users can tap Preview to instantly stream images, audio, video (with HTTP Range seeking), and PDFs, or download files."
                )
                HelpCard(
                    icon = Icons.Outlined.ContentPaste,
                    title = "5. Quick Share",
                    description = "Use the Quick Share tab in the app and browser to exchange text snippets, URLs, and notes instantly in both directions."
                )
                HelpCard(
                    icon = Icons.Outlined.Timer,
                    title = "6. Manage Your Session",
                    description = "Tap Stop Sharing anytime to terminate the server. Sessions also auto-expire based on your duration settings in Settings."
                )
            }
        }
    }
}

@Composable
fun HelpCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    SurfaceCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
