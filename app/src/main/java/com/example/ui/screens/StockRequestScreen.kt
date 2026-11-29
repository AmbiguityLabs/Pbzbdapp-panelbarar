package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StockRequestModel
import com.example.ui.components.LumenGlassCard
import com.example.ui.components.LumenStatusBadge
import com.example.ui.components.formatShortDate
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

@Composable
fun StockRequestScreen(
    requests: List<StockRequestModel>,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onSubmitRequest: suspend (String, String?) -> Result<Unit>,
    onRefresh: () -> Unit,
    onShowError: (String) -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current
    val scope = rememberCoroutineScope()

    var productName by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accentGlow, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(
                    text = strings.requestStockTitle,
                    fontFamily = FrauncesFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = c.text
                )
                Text(strings.requestStockSubtitle, fontSize = 12.sp, color = c.textMute)
            }
        }

        // Request Form
        LumenGlassCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.newRequest.uppercase(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = c.textMute
                )

                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it },
                    label = { Text(strings.productName) },
                    placeholder = { Text("e.g. HG CHEATS - 7 Days") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("stock_request_product_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.additionalNotes) },
                    placeholder = { Text("Quantity or special instructions...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("stock_request_note_input")
                )

                Button(
                    onClick = {
                        if (productName.isBlank()) {
                            onShowError("Please enter the product name")
                            return@Button
                        }
                        scope.launch {
                            submitting = true
                            onSubmitRequest(productName.trim(), note.trim().ifBlank { null }).onSuccess {
                                productName = ""
                                note = ""
                            }
                            submitting = false
                        }
                    },
                    enabled = !submitting,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_stock_request_button")
                ) {
                    if (submitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Submitting...")
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.submitRequest, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Request History
        LumenGlassCard {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = c.textMute, modifier = Modifier.size(18.dp))
                        Text(strings.requestHistory, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text)
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = c.textMute, modifier = Modifier.size(16.dp))
                    }
                }
                HorizontalDivider(color = c.line)

                if (requests.isEmpty()) {
                    Text(
                        text = strings.noRequests,
                        fontSize = 13.sp,
                        color = c.textMute,
                        modifier = Modifier.padding(24.dp).align(Alignment.CenterHorizontally)
                    )
                } else {
                    requests.forEachIndexed { idx, req ->
                        val isDone = req.stat == "done"
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(req.productName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text, modifier = Modifier.weight(1f))
                                Spacer(modifier = Modifier.width(8.dp))
                                LumenStatusBadge(
                                    label = if (isDone) "Done" else "Pending",
                                    color = if (isDone) c.accent else c.warning
                                )
                            }
                            if (!req.note.isNullOrBlank()) {
                                Text(req.note, fontSize = 12.sp, color = c.textMute)
                            }
                            Text(
                                text = formatShortDate(req.createdAt),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = c.textFaint
                            )
                        }
                        if (idx < requests.lastIndex) {
                            HorizontalDivider(color = c.line)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
