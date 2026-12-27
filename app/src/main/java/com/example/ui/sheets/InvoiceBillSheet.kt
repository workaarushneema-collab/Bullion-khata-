package com.example.ui.sheets

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.billing.BillingHelper
import com.example.billing.formatPurity
import com.example.data.BullionFormat
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.PartyAccount
import com.example.data.PaymentStatus
import com.example.data.SettlementStatus
import com.example.data.TradeSide
import com.example.data.WeightUnit
import com.example.ui.theme.LocalBullionPalette
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceBillSheet(
    trade: BullionTrade,
    party: PartyAccount?,
    showHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalBullionPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isBuy = trade.sideEnum == TradeSide.BUY
    val isGold = trade.metalEnum == MetalType.GOLD
    val invNo = BillingHelper.effectiveInvoiceNo(trade)
    val unit = if (isGold) WeightUnit.GRAMS else WeightUnit.KG
    val rateUnit = if (isGold) "/ 10g" else "/ 1kg"

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val res = BillingHelper.saveInvoiceToUri(context, uri, trade, party)
            if (res.isSuccess) {
                Toast.makeText(
                    context,
                    if (showHindi) "PDF बिल सेव हो गया!" else "PDF Invoice saved!",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to save PDF",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showHindi) "बिल तैयार है (Invoice)" else "Bill / Invoice Ready",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = invNo,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = palette.goldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close invoice")
                }
            }

            // Formatted Paper Invoice Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.5.dp, palette.goldAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    // Dark Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.tickerBackground)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "BullionKhata",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.tickerTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBuy) "PURCHASE BILL" else "SALE INVOICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.goldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = BullionFormat.dateTime(trade.effectiveTradeMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.tickerTextSecondary
                        )
                    }

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = trade.partyName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (party != null) {
                            Text(
                                text = buildList {
                                    add(party.typeEnum.labelEn)
                                    if (party.phone.isNotBlank()) add(party.phone)
                                    if (party.address.isNotBlank()) add(party.address)
                                }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = palette.cardStroke, modifier = Modifier.padding(vertical = 4.dp))

                        InvoiceLine(
                            label = if (showHindi) "माल (Item)" else "Item",
                            value = if (isGold) "GOLD (सोना)" else "SILVER (चांदी)"
                        )
                        InvoiceLine(
                            label = if (showHindi) "कुल वजन (Gross Wt)" else "Gross Weight",
                            value = BullionFormat.weight(trade.quantityGrams, trade.metalEnum, unit)
                        )
                        InvoiceLine(
                            label = if (showHindi) "शुद्धता (Purity)" else "Purity",
                            value = "${formatPurity(trade.effectivePurityPct)}%"
                        )
                        InvoiceLine(
                            label = if (showHindi) "शुद्ध वजन (Fine Wt)" else "Fine Weight",
                            value = BullionFormat.weight(trade.fineWeightGrams, trade.metalEnum, unit)
                        )
                        InvoiceLine(
                            label = if (showHindi) "भाव (Rate)" else "Rate",
                            value = "${BullionFormat.inr(trade.ratePerUnit)} $rateUnit"
                        )

                        HorizontalDivider(color = palette.cardStroke, modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showHindi) "कुल बिल (Total)" else "TOTAL AMOUNT",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = BullionFormat.inr(trade.totalAmountInr),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (isBuy) palette.profit else palette.loss
                            )
                        }

                        val payText = if (trade.paymentStatusEnum == PaymentStatus.PAID) {
                            if (showHindi) "पेमेंट पूरा (PAID)" else "PAID"
                        } else {
                            val (due, _) = BullionFormat.paymentDueLabel(trade.paymentDueMillis, showHindi)
                            if (showHindi) "पेमेंट बाकी — $due" else "PENDING — $due"
                        }
                        val delText = if (trade.statusEnum == SettlementStatus.SETTLED) {
                            if (isBuy) "Received" else "Delivered"
                        } else {
                            "Pending"
                        }
                        Text(
                            text = "Delivery: $delText   ·   Payment: $payText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1-Tap Action Buttons
            Button(
                onClick = { BillingHelper.shareViaWhatsApp(context, trade, party) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1E8E4F),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("invoice_whatsapp_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showHindi) "WhatsApp पर भेजें" else "Send via WhatsApp",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { savePdfLauncher.launch(BillingHelper.suggestedPdfFileName(trade)) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("invoice_download_pdf_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showHindi) "PDF डाउनलोड करें" else "Download PDF",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun InvoiceLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.SemiBold
        )
    }
}
