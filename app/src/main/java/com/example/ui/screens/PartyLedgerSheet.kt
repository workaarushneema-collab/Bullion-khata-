package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.billing.BillingHelper
import com.example.billing.formatPurity
import com.example.data.BullionFormat
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.ObligationDirection
import com.example.data.ObligationStatus
import com.example.data.PartyAccount
import com.example.data.PartyMetalLedger
import com.example.data.PartyObligation
import com.example.data.PartySummary
import com.example.data.PaymentStatus
import com.example.data.SettlementStatus
import com.example.data.TradeSide
import com.example.data.WeightUnit
import com.example.ui.theme.HindiFontFamily
import com.example.ui.theme.LocalBullionPalette
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyLedgerSheet(
    party: PartySummary,
    partyAccount: PartyAccount?,
    allTrades: List<BullionTrade>,
    allObligations: List<PartyObligation>,
    showHindi: Boolean,
    onDismiss: () -> Unit,
    onAddCredit: () -> Unit,
    onAddDebit: () -> Unit,
    onEditParty: () -> Unit,
    onOpenInvoice: (BullionTrade) -> Unit,
    onMarkMetalDone: (String) -> Unit,
    onMarkPaymentPaid: (String) -> Unit,
    onMarkObligationDone: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalBullionPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedMetal by remember(party.partyName) {
        val startMetal = if (!party.silverLedger.hasActivity && party.goldLedger.hasActivity) {
            MetalType.GOLD
        } else if (party.goldLedger.hasActivity && !party.silverLedger.hasActivity) {
            MetalType.GOLD
        } else {
            MetalType.SILVER
        }
        mutableStateOf(startMetal)
    }

    val partyTrades = remember(allTrades, party.partyName, selectedMetal) {
        allTrades
            .filter {
                it.partyName.trim().equals(party.partyName.trim(), ignoreCase = true) &&
                    it.metalEnum == selectedMetal
            }
            .sortedByDescending { it.effectiveTradeMillis }
    }

    val partyObligations = remember(allObligations, party.partyName, selectedMetal) {
        allObligations.filter {
            it.partyName.trim().equals(party.partyName.trim(), ignoreCase = true) &&
                it.metalEnum == selectedMetal &&
                it.statusEnum == ObligationStatus.OPEN
        }
    }

    val activeLedger = if (selectedMetal == MetalType.GOLD) party.goldLedger else party.silverLedger

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = party.partyName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        add(partyAccount?.typeEnum?.let { if (showHindi) it.labelHi else it.labelEn }
                            ?: if (showHindi) "सोना-चांदी खाता" else "Gold & Silver Ledger")
                        if (!partyAccount?.phone.isNullOrBlank()) add(partyAccount?.phone ?: "")
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindiFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!partyAccount?.phone.isNullOrBlank()) {
                    IconButton(onClick = { BillingHelper.openWhatsAppChat(context, partyAccount?.phone ?: "") }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Open WhatsApp", tint = Color(0xFF1E8E4F))
                    }
                }
                IconButton(onClick = onEditParty) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit party")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close party ledger")
                }
            }

            HorizontalDivider(color = palette.cardStroke)

            // Credit / Debit Entry Buttons right inside the Party Account
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddCredit,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.profit, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("party_add_credit_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showHindi) "लिया (Credit)" else "Credit (Buy)", maxLines = 1)
                }
                Button(
                    onClick = onAddDebit,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.loss, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("party_add_debit_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showHindi) "दिया (Debit)" else "Debit (Sell)", maxLines = 1)
                }
            }

            // Segregated Gold vs Silver Switch
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedMetal == MetalType.GOLD,
                        onClick = { selectedMetal = MetalType.GOLD },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("party_ledger_tab_gold")
                    ) {
                        Text(if (showHindi) "सोना खाता (Gold)" else "Gold Ledger")
                    }
                    SegmentedButton(
                        selected = selectedMetal == MetalType.SILVER,
                        onClick = { selectedMetal = MetalType.SILVER },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("party_ledger_tab_silver")
                    ) {
                        Text(if (showHindi) "चांदी खाता (Silver)" else "Silver Ledger")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Big Set-Off Settlement Card
                item {
                    MetalSetOffCard(
                        ledger = activeLedger,
                        showHindi = showHindi
                    )
                }

                // Entries Header
                item {
                    Text(
                        text = if (showHindi) {
                            "${if (selectedMetal == MetalType.GOLD) "सोना" else "चांदी"} के सौदे (${partyTrades.size + partyObligations.size})"
                        } else {
                            "${if (selectedMetal == MetalType.GOLD) "Gold" else "Silver"} Entries (${partyTrades.size + partyObligations.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (partyTrades.isEmpty() && partyObligations.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, palette.cardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (showHindi) {
                                    "इस पार्टी के साथ ${if (selectedMetal == MetalType.GOLD) "सोना" else "चांदी"} की कोई एंट्री नहीं है।"
                                } else {
                                    "No ${if (selectedMetal == MetalType.GOLD) "Gold" else "Silver"} entries with this party yet."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(partyTrades, key = { "t_${it.id}" }) { trade ->
                        PartyLedgerTradeRow(
                            trade = trade,
                            showHindi = showHindi,
                            onMarkMetalDone = { onMarkMetalDone(trade.id) },
                            onMarkPaymentPaid = { onMarkPaymentPaid(trade.id) },
                            onOpenInvoice = { onOpenInvoice(trade) }
                        )
                    }

                    items(partyObligations, key = { "o_${it.id}" }) { ob ->
                        PartyLedgerObligationRow(
                            obligation = ob,
                            showHindi = showHindi,
                            onMarkDone = { onMarkObligationDone(ob.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetalSetOffCard(
    ledger: PartyMetalLedger,
    showHindi: Boolean
) {
    val palette = LocalBullionPalette.current
    val isGold = ledger.metal == MetalType.GOLD
    val fmt: (Double) -> String = { g ->
        if (isGold) BullionFormat.weight(g, MetalType.GOLD, WeightUnit.GRAMS)
        else formatFriendlySilver(g)
    }

    val container = if (isGold) palette.goldContainer else palette.silverContainer
    val onContainer = if (isGold) palette.goldOnContainer else palette.silverOnContainer
    val accent = if (isGold) palette.goldAccent else palette.silverAccent

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_setoff_card_${ledger.metal.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = container, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = if (isGold) {
                        if (showHindi) "सोना हिसाब (Gold Account)" else "GOLD ACCOUNT · सोना हिसाब"
                    } else {
                        if (showHindi) "चांदी हिसाब (Silver Account)" else "SILVER ACCOUNT · चांदी हिसाब"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = onContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            // Given vs Taken side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LedgerStatTile(
                    label = if (showHindi) "दिया / बेचा (Given)" else "Given / Sold",
                    value = fmt(ledger.givenGrams),
                    valueColor = palette.loss,
                    modifier = Modifier.weight(1f)
                )
                LedgerStatTile(
                    label = if (showHindi) "लिया / खरीदा (Taken)" else "Taken / Bought",
                    value = fmt(ledger.takenGrams),
                    valueColor = palette.profit,
                    modifier = Modifier.weight(1f)
                )
            }

            // Settled Off Line
            if (ledger.settledOffGrams > 0.001) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showHindi) "आपस में हिसाब कटा (Settled Off)" else "Settled off (Given ↔ Taken)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = fmt(ledger.settledOffGrams),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = palette.cardStroke)

            // NET RESULT
            val netPositive = ledger.netGivenMinusTakenGrams > 0.001
            val netNegative = ledger.netGivenMinusTakenGrams < -0.001
            val netColor = when {
                netPositive -> palette.profit
                netNegative -> palette.warning
                else -> palette.profit
            }
            val netBg = when {
                netPositive -> palette.profitContainer
                netNegative -> palette.warningContainer
                else -> palette.profitContainer
            }

            Surface(
                color = netBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showHindi) "शुद्ध बाकी (Net Balance)" else "NET BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = netColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                netPositive && showHindi -> "दिया ज्यादा — वापस लेना है"
                                netNegative && showHindi -> "लिया ज्यादा — वापस देना है"
                                netPositive -> "Net Given — Party owes you"
                                netNegative -> "Net Taken — You owe party"
                                showHindi -> "पूरा हिसाब बराबर (Clear)"
                                else -> "Settled Off — Clear"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = netColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (ledger.hasNetMetal) fmt(ledger.absNetGrams) else "0",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 22.sp
                        ),
                        color = netColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Cash / Payment Pending summary for this metal
            if (ledger.pendingPaymentInr > 0.5) {
                val dueInfo = ledger.earliestPaymentDueMillis?.let {
                    BullionFormat.paymentDueLabel(it, showHindi)
                }
                val isOverdue = dueInfo?.second == true
                Surface(
                    color = if (isOverdue) palette.lossContainer else palette.warningContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showHindi) "बाकी पेमेंट (${ledger.pendingPaymentCount})" else "Payment Pending (${ledger.pendingPaymentCount})",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isOverdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = BullionFormat.inr(ledger.pendingPaymentInr),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = if (isOverdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (dueInfo != null) {
                            Text(
                                text = dueInfo.first,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOverdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerStatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PartyLedgerTradeRow(
    trade: BullionTrade,
    showHindi: Boolean,
    onMarkMetalDone: () -> Unit,
    onMarkPaymentPaid: () -> Unit,
    onOpenInvoice: () -> Unit
) {
    val palette = LocalBullionPalette.current
    val isBuy = trade.sideEnum == TradeSide.BUY
    val isGold = trade.metalEnum == MetalType.GOLD
    val isPaymentPending = trade.paymentStatusEnum == PaymentStatus.PENDING
    val isMetalPending = trade.statusEnum == SettlementStatus.PENDING
    val qtyText = if (isGold) {
        BullionFormat.weight(trade.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
    } else {
        formatFriendlySilver(trade.quantityGrams)
    }
    val rateUnit = if (isGold) "/ 10g" else "/ 1kg"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isBuy) palette.profitContainer else palette.lossContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isBuy) {
                            if (showHindi) "लिया (BUY)" else "TAKEN · BUY"
                        } else {
                            if (showHindi) "दिया (SELL)" else "GIVEN · SELL"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBuy) palette.profit else palette.loss,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = BullionFormat.dateTime(trade.effectiveTradeMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = qtyText,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Purity ${formatPurity(trade.effectivePurityPct)}% · Fine ${
                            if (isGold) BullionFormat.weight(trade.fineWeightGrams, MetalType.GOLD, WeightUnit.GRAMS)
                            else formatFriendlySilver(trade.fineWeightGrams)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = BullionFormat.inr(trade.totalAmountInr),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@ ${BullionFormat.inr(trade.ratePerUnit)} $rateUnit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (trade.note.isNotBlank()) {
                Text(
                    text = trade.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = palette.cardStroke.copy(alpha = 0.6f))

            // Payment row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPaymentPending) {
                    val (dueText, overdue) = BullionFormat.paymentDueLabel(trade.paymentDueMillis, showHindi)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (overdue) palette.loss else palette.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = dueText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (overdue) palette.loss else palette.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onMarkPaymentPaid,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.profit,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (showHindi) "पेमेंट हो गया" else "Mark Paid")
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.profit,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (showHindi) "पेमेंट पूरा (Paid)" else "Payment Paid",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.profit,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isMetalPending) {
                        OutlinedButton(
                            onClick = onMarkMetalDone,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (showHindi) "माल पूरा" else "Metal Done")
                        }
                    }
                    IconButton(onClick = onOpenInvoice) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = "Generate Invoice PDF",
                            tint = palette.goldAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyLedgerObligationRow(
    obligation: PartyObligation,
    showHindi: Boolean,
    onMarkDone: () -> Unit
) {
    val palette = LocalBullionPalette.current
    val isRec = obligation.directionEnum == ObligationDirection.RECEIVABLE
    val isGold = obligation.metalEnum == MetalType.GOLD
    val qtyText = if (isGold) {
        BullionFormat.weight(obligation.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
    } else {
        formatFriendlySilver(obligation.quantityGrams)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isRec) {
                        if (showHindi) "दिया / लेना बाकी · $qtyText" else "GIVEN (Due) · $qtyText"
                    } else {
                        if (showHindi) "लिया / देना बाकी · $qtyText" else "TAKEN (Owe) · $qtyText"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isRec) palette.profit else palette.warning,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = BullionFormat.shortDate(obligation.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (obligation.note.isNotBlank()) {
                    Text(
                        text = obligation.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = onMarkDone,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (showHindi) "पूरा" else "Done")
            }
        }
    }
}
