package com.shubhan.convia.ui.quickshare

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhan.convia.network.TextItemDto
import com.shubhan.convia.network.TransferService
import com.shubhan.convia.ui.components.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickShareScreen(
    serverRunning: Boolean,
    shareUrl: String?,
    pin: String?,
    onShowQr: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var inputText by remember { mutableStateOf("") }
    var textItems by remember { mutableStateOf(TransferService.sharedTextList.toList()) }

    LaunchedEffect(true) {
        while (true) {
            textItems = TransferService.sharedTextList.toList()
            delay(1500)
        }
    }

    fun handlePaste() {
        val clipData = clipboardManager.getText()?.text
        if (!clipData.isNullOrBlank()) {
            inputText = clipData
            Toast.makeText(context, "Pasted from clipboard", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleShare() {
        if (inputText.isBlank()) return
        TransferService.addTextItem(inputText.trim(), "android")
        textItems = TransferService.sharedTextList.toList()
        inputText = ""
        Toast.makeText(context, "Text shared", Toast.LENGTH_SHORT).show()
    }

    fun handleCopyItem(textToCopy: String) {
        clipboardManager.setText(AnnotatedString(textToCopy))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        StatusBarProtection()

        // Header
        ConviaTopBar(
            title = "Quick Share",
            subtitle = "Share text & clipboard between devices",
            actions = {
                if (serverRunning && shareUrl != null) {
                    IconButton(onClick = onShowQr) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = "Show QR", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Server status card
            item {
                ConnectionStatusCard(
                    running = serverRunning,
                    port = TransferService.activePort,
                    netStatusText = if (serverRunning) "Ready for clipboard & text exchange" else "Start sharing on Dashboard to sync with browser"
                )
            }

            // Input Area
            item {
                SurfaceCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ENTER OR PASTE TEXT",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${inputText.length} chars",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Type notes, URLs, code snippets, or paste text...", fontSize = 13.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { handlePaste() },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            if (inputText.isNotEmpty()) {
                                TextButton(
                                    onClick = { inputText = "" },
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.Clear, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear", fontSize = 12.sp)
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            Button(
                                onClick = { handleShare() },
                                enabled = inputText.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Shared Text Ledger Section
            item {
                SectionHeader(title = "SHARED MESSAGES & CLIPBOARD")
            }

            if (textItems.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.ContentPaste,
                        title = "No shared text yet",
                        description = "Paste or type text above and tap Share to exchange snippets instantly with connected browsers."
                    )
                }
            } else {
                items(textItems, key = { it.id }) { item ->
                    TextItemCard(
                        item = item,
                        onCopy = { handleCopyItem(item.text) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TextItemCard(
    item: TextItemDto,
    onCopy: () -> Unit
) {
    val isAndroid = item.sender == "android"
    val dateStr = remember(item.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(item.timestamp))
    }

    SurfaceCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isAndroid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = if (isAndroid) "From Android" else "From Browser",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAndroid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = dateStr,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy text",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = item.text,
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp
            )
        }
    }
}
