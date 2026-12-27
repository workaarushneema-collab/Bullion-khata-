package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.billing.formatPurity
import com.example.data.BullionFormat
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.ObligationDirection
import com.example.data.ObligationStatus
import com.example.data.PartyAccount
import com.example.data.PartyObligation
import com.example.data.PartySummary
import com.example.data.PaymentStatus
import com.example.data.SettlementStatus
import com.example.data.TradeSide
import com.example.data.WeightUnit
import com.example.ui.BullionUiState
import com.example.ui.theme.HindiFontFamily
import com.example.ui.theme.LocalBullionPalette
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class KhataFilter {
    ALL, GOLD, SILVER, PARTIES
}

@Composable
fun SimpleKhataSignInCard(
    showHindi: Boolean,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val palette = LocalBullionPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, palette.cardStroke),
            tonalElevation = 1.dp,
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(palette.goldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = palette.goldOnContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = if (showHindi) "सोना-चांदी खाता" else "Gold & Silver Khata",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = if (showHindi) HindiFontFamily else MaterialTheme.typography.headlineMedium.fontFamily
                    ),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (showHindi) {
                        "कितना सोना और चांदी खरीदा, कितना बेचा, और किस पार्टी से लेना-देना बाकी है — सब आसान हिंदी और अंग्रेज़ी में एक जगह।"
                    } else {
                        "A simple Bahi-Khata to record how much Gold & Silver you bought, sold, have in hand, and who needs to give or take."
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = if (showHindi) HindiFontFamily else MaterialTheme.typography.bodyLarge.fontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (errorMsg != null) {
                    Surface(
                        color = palette.lossContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.loss,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        errorMsg = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMsg = msg
                            },
                            scope = scope,
                            onAuthCancelled = { isLoading = false }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("khata_google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (showHindi) "साइन इन हो रहा है..." else "Opening your Khata...",
                            style = MaterialTheme.typography.titleMedium
                        )
                    } else {
                        Text(
                            text = if (showHindi) "Google से खाता खोलें" else "Sign in with Google",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = if (showHindi) {
                        "आपका पूरा हिसाब सुरक्षित सेव रहता है।"
                    } else {
                        "Your entries stay safely backed up to your account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun SimpleKhataScreen(
    state: BullionUiState.Success,
    showHindi: Boolean,
    initialFilter: KhataFilter = KhataFilter.ALL,
    onOpenBuyEntry: () -> Unit,
    onOpenSellEntry: () -> Unit,
    onOpenStartingStock: () -> Unit,
    onOpenAddParty: () -> Unit = {},
    onOpenAddPartyDue: () -> Unit,
    onOpenInvoice: (BullionTrade) -> Unit = {},
    onSettleTrade: (String) -> Unit,
    onMarkPaymentPaid: (String) -> Unit,
    onDeleteTrade: (String) -> Unit,
    onSettleObligation: (String) -> Unit,
    onDeleteObligation: (String) -> Unit,
    onOpenPartyLedger: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalBullionPalette.current
    val portfolio = state.portfolio

    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var pendingDeleteTrade by remember { mutableStateOf<BullionTrade?>(null) }
    var pendingDeleteObligation by remember { mutableStateOf<PartyObligation?>(null) }

    val filteredTrades = remember(state.trades, selectedFilter) {
        when (selectedFilter) {
            KhataFilter.ALL -> state.trades
            KhataFilter.GOLD -> state.trades.filter { it.metalEnum == MetalType.GOLD }
            KhataFilter.SILVER -> state.trades.filter { it.metalEnum == MetalType.SILVER }
            KhataFilter.PARTIES -> emptyList()
        }
    }

    val openObligations = remember(state.obligations) {
        state.obligations.filter { it.statusEnum == ObligationStatus.OPEN }
    }

    val partyAccountsByKey = remember(state.parties) {
        state.parties.associateBy { it.name.trim().lowercase(Locale.ROOT) }
    }

    val mergedPartySummaries = remember(portfolio.partySummaries, state.parties) {
        val summaryMap = portfolio.partySummaries.associateBy {
            it.partyName.trim().lowercase(Locale.ROOT)
        }.toMutableMap()
        state.parties.forEach { acc ->
            val key = acc.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && !summaryMap.containsKey(key)) {
                summaryMap[key] = PartySummary.empty(acc.name)
            }
        }
        summaryMap.values.sortedWith(
            compareByDescending<PartySummary> { it.totalPendingPaymentInr > 0.5 }
                .thenByDescending { it.goldLedger.absNetGrams + it.silverLedger.absNetGrams }
                .thenBy { it.partyName.lowercase(Locale.ROOT) }
        )
    }

    val hasPendingBalance = portfolio.gold.receivableGrams > 0.001 ||
        portfolio.gold.payableGrams > 0.001 ||
        portfolio.silver.receivableGrams > 0.001 ||
        portfolio.silver.payableGrams > 0.001

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section Heading: Stock in Hand
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showHindi) "अभी हाथ में माल (Stock)" else "In Hand Right Now",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (showHindi) HindiFontFamily else MaterialTheme.typography.titleMedium.fontFamily
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onOpenStartingStock,
                        modifier = Modifier.testTag("edit_starting_stock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (showHindi) "शुरुआती स्टॉक" else "Starting Stock",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Two Big Stock Cards: Gold & Silver
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BigStockCard(
                        title = if (showHindi) "सोना (Gold)" else "GOLD · सोना",
                        weightText = BullionFormat.weight(
                            portfolio.gold.physicalStockGrams,
                            MetalType.GOLD,
                            WeightUnit.GRAMS
                        ),
                        boughtText = BullionFormat.weight(
                            portfolio.gold.purchasedInwardGrams,
                            MetalType.GOLD,
                            WeightUnit.GRAMS
                        ),
                        soldText = BullionFormat.weight(
                            portfolio.gold.soldOutwardGrams,
                            MetalType.GOLD,
                            WeightUnit.GRAMS
                        ),
                        showHindi = showHindi,
                        accent = palette.goldAccent,
                        container = palette.goldContainer,
                        onContainer = palette.goldOnContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_card_gold")
                    )
                    BigStockCard(
                        title = if (showHindi) "चांदी (Silver)" else "SILVER · चांदी",
                        weightText = formatFriendlySilver(portfolio.silver.physicalStockGrams),
                        boughtText = formatFriendlySilver(portfolio.silver.purchasedInwardGrams),
                        soldText = formatFriendlySilver(portfolio.silver.soldOutwardGrams),
                        showHindi = showHindi,
                        accent = palette.silverAccent,
                        container = palette.silverContainer,
                        onContainer = palette.silverOnContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_card_silver")
                    )
                }
            }

            // Two HUGE Primary Action Buttons: Bought / Sold
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onOpenBuyEntry,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.profit,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("khata_add_buy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showHindi) "खरीदा (Buy)" else "Bought",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onOpenSellEntry,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.loss,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("khata_add_sell_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showHindi) "बेचा (Sell)" else "Sold",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Friendly Pending Lena/Dena strip (only when something is pending)
            if (hasPendingBalance) {
                item {
                    Surface(
                        onClick = { selectedFilter = KhataFilter.PARTIES },
                        shape = RoundedCornerShape(16.dp),
                        color = palette.warningContainer,
                        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pending_summary_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showHindi) "बाकी लेना-देना (Pending)" else "Pending to Give / Take",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.warning,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (showHindi) "देखें →" else "View →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.warning,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            val lines = buildList {
                                if (portfolio.gold.receivableGrams > 0.001) {
                                    add(
                                        if (showHindi) "सोना लेना है: ${BullionFormat.weight(portfolio.gold.receivableGrams, MetalType.GOLD, WeightUnit.GRAMS)}"
                                        else "Receive Gold: ${BullionFormat.weight(portfolio.gold.receivableGrams, MetalType.GOLD, WeightUnit.GRAMS)}"
                                    )
                                }
                                if (portfolio.gold.payableGrams > 0.001) {
                                    add(
                                        if (showHindi) "सोना देना है: ${BullionFormat.weight(portfolio.gold.payableGrams, MetalType.GOLD, WeightUnit.GRAMS)}"
                                        else "Give Gold: ${BullionFormat.weight(portfolio.gold.payableGrams, MetalType.GOLD, WeightUnit.GRAMS)}"
                                    )
                                }
                                if (portfolio.silver.receivableGrams > 0.001) {
                                    add(
                                        if (showHindi) "चांदी लेनी है: ${formatFriendlySilver(portfolio.silver.receivableGrams)}"
                                        else "Receive Silver: ${formatFriendlySilver(portfolio.silver.receivableGrams)}"
                                    )
                                }
                                if (portfolio.silver.payableGrams > 0.001) {
                                    add(
                                        if (showHindi) "चांदी देनी है: ${formatFriendlySilver(portfolio.silver.payableGrams)}"
                                        else "Give Silver: ${formatFriendlySilver(portfolio.silver.payableGrams)}"
                                    )
                                }
                            }
                            Text(
                                text = lines.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Simple Register Filter Chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        KhataFilterChip(
                            label = if (showHindi) "सब (${state.trades.size})" else "All (${state.trades.size})",
                            selected = selectedFilter == KhataFilter.ALL,
                            onClick = { selectedFilter = KhataFilter.ALL },
                            testTag = "filter_all"
                        )
                    }
                    item {
                        KhataFilterChip(
                            label = if (showHindi) "सोना" else "Gold",
                            selected = selectedFilter == KhataFilter.GOLD,
                            onClick = { selectedFilter = KhataFilter.GOLD },
                            testTag = "filter_gold"
                        )
                    }
                    item {
                        KhataFilterChip(
                            label = if (showHindi) "चांदी" else "Silver",
                            selected = selectedFilter == KhataFilter.SILVER,
                            onClick = { selectedFilter = KhataFilter.SILVER },
                            testTag = "filter_silver"
                        )
                    }
                    item {
                        KhataFilterChip(
                            label = if (showHindi) "पार्टी (${mergedPartySummaries.size})" else "Parties (${mergedPartySummaries.size})",
                            selected = selectedFilter == KhataFilter.PARTIES,
                            onClick = { selectedFilter = KhataFilter.PARTIES },
                            testTag = "filter_parties"
                        )
                    }
                }
            }

            // Content Area
            if (selectedFilter == KhataFilter.PARTIES) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenAddParty,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("add_new_party_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showHindi) "नई पार्टी" else "New Party",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenAddPartyDue,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("add_party_due_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showHindi) "लेना / देना" else "Lena / Dena",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (mergedPartySummaries.isEmpty()) {
                    item {
                        SimpleEmptyState(
                            title = if (showHindi) "अभी कोई पार्टी नहीं है" else "No party accounts yet",
                            subtitle = if (showHindi) {
                                "ऊपर 'नई पार्टी' से व्यापारी जोड़ें, या कोई खरीद/बिक्री लिखें।"
                            } else {
                                "Tap New Party to register a wholesaler, retailer, or jeweler, or add a Bought/Sold entry."
                            }
                        )
                    }
                } else {
                    items(mergedPartySummaries, key = { it.partyName.trim().lowercase(Locale.ROOT) }) { party ->
                        PartyHisabCard(
                            party = party,
                            partyAccount = partyAccountsByKey[party.partyName.trim().lowercase(Locale.ROOT)],
                            showHindi = showHindi,
                            onClick = { onOpenPartyLedger(party.partyName) }
                        )
                    }
                }

                if (openObligations.isNotEmpty()) {
                    item {
                        Text(
                            text = if (showHindi) "खुले उधार (${openObligations.size})" else "Open Direct Entries (${openObligations.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(openObligations, key = { it.id }) { ob ->
                        OpenObligationRow(
                            obligation = ob,
                            showHindi = showHindi,
                            onMarkDone = { onSettleObligation(ob.id) },
                            onDelete = { pendingDeleteObligation = ob }
                        )
                    }
                }
            } else {
                if (filteredTrades.isEmpty()) {
                    item {
                        SimpleEmptyState(
                            title = if (showHindi) "खाता अभी खाली है" else "No entries yet",
                            subtitle = if (showHindi) {
                                "ऊपर हरा 'खरीदा' या लाल 'बेचा' बटन दबाकर पहली एंट्री जोड़ें।"
                            } else {
                                "Tap the green Bought or red Sold button above to write your first entry."
                            }
                        )
                    }
                } else {
                    items(filteredTrades, key = { it.id }) { trade ->
                        PaperTradeCard(
                            trade = trade,
                            showHindi = showHindi,
                            onMarkDone = { onSettleTrade(trade.id) },
                            onMarkPaymentPaid = { onMarkPaymentPaid(trade.id) },
                            onOpenInvoice = { onOpenInvoice(trade) },
                            onDeleteClick = { pendingDeleteTrade = trade },
                            onOpenParty = { onOpenPartyLedger(trade.partyName) }
                        )
                    }
                }
            }
        }
    }

    // Safe delete confirmation for Trade
    pendingDeleteTrade?.let { trade ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTrade = null },
            title = {
                Text(
                    text = if (showHindi) "यह एंट्री हटाएं?" else "Delete this entry?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val qtyStr = if (trade.metalEnum == MetalType.GOLD) {
                    BullionFormat.weight(trade.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
                } else {
                    formatFriendlySilver(trade.quantityGrams)
                }
                Text(
                    text = if (showHindi) {
                        "${trade.partyName} — $qtyStr ${if (trade.metalEnum == MetalType.GOLD) "सोना" else "चांदी"} की यह एंट्री हमेशा के लिए हट जाएगी।"
                    } else {
                        "Remove ${trade.partyName} ($qtyStr ${if (trade.metalEnum == MetalType.GOLD) "Gold" else "Silver"}) from your Khata?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTrade(trade.id)
                        pendingDeleteTrade = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.loss, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(if (showHindi) "हाँ, हटाएं" else "Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrade = null }) {
                    Text(if (showHindi) "नहीं" else "Cancel")
                }
            }
        )
    }

    // Safe delete confirmation for Obligation
    pendingDeleteObligation?.let { ob ->
        AlertDialog(
            onDismissRequest = { pendingDeleteObligation = null },
            title = {
                Text(
                    text = if (showHindi) "यह उधार हटाएं?" else "Delete this entry?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val qtyStr = if (ob.metalEnum == MetalType.GOLD) {
                    BullionFormat.weight(ob.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
                } else {
                    formatFriendlySilver(ob.quantityGrams)
                }
                Text(text = "${ob.partyName} — $qtyStr")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteObligation(ob.id)
                        pendingDeleteObligation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.loss, contentColor = Color.White)
                ) {
                    Text(if (showHindi) "हाँ, हटाएं" else "Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteObligation = null }) {
                    Text(if (showHindi) "नहीं" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun BigStockCard(
    title: String,
    weightText: String,
    boughtText: String,
    soldText: String,
    showHindi: Boolean,
    accent: Color,
    container: Color,
    onContainer: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (showHindi) HindiFontFamily else MaterialTheme.typography.labelLarge.fontFamily
                ),
                color = onContainer,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = weightText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 26.sp
                ),
                color = onContainer,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider(color = onContainer.copy(alpha = 0.14f))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (showHindi) "खरीदा: $boughtText" else "Bought: $boughtText",
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (showHindi) "बेचा: $soldText" else "Sold: $soldText",
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun KhataFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    )
}

@Composable
private fun PaperTradeCard(
    trade: BullionTrade,
    showHindi: Boolean,
    onMarkDone: () -> Unit,
    onMarkPaymentPaid: () -> Unit,
    onOpenInvoice: () -> Unit,
    onDeleteClick: () -> Unit,
    onOpenParty: () -> Unit
) {
    val palette = LocalBullionPalette.current
    val isBuy = trade.sideEnum == TradeSide.BUY
    val isPending = trade.statusEnum == SettlementStatus.PENDING
    val isPaymentPending = trade.paymentStatusEnum == PaymentStatus.PENDING
    val isGold = trade.metalEnum == MetalType.GOLD

    val sideColor = if (isBuy) palette.profit else palette.loss
    val sideBg = if (isBuy) palette.profitContainer else palette.lossContainer
    val sideLabel = when {
        isBuy && showHindi -> "खरीदा · BUY"
        !isBuy && showHindi -> "बेचा · SELL"
        isBuy -> "BOUGHT"
        else -> "SOLD"
    }
    val metalBg = if (isGold) palette.goldContainer else palette.silverContainer
    val metalFg = if (isGold) palette.goldOnContainer else palette.silverOnContainer
    val metalLabel = when {
        isGold && showHindi -> "सोना"
        !isGold && showHindi -> "चांदी"
        isGold -> "GOLD"
        else -> "SILVER"
    }

    val qtyDisplay = if (isGold) {
        BullionFormat.weight(trade.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
    } else {
        formatFriendlySilver(trade.quantityGrams)
    }
    val rateUnit = if (isGold) "/ 10g" else "/ 1kg"
    val dateTimeLabel = remember(trade.tradeDateMillis, trade.createdAt) {
        BullionFormat.dateTime(trade.effectiveTradeMillis)
    }

    Surface(
        onClick = onOpenParty,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges + trade date & time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = sideBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = sideLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = sideColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(color = metalBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = metalLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = metalFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = dateTimeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Party Name + Big Weight
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trade.partyName.ifBlank { if (showHindi) "पार्टी" else "Party" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = qtyDisplay,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Plain Rate & Total Bill line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (trade.ratePerUnit > 0) {
                            "${if (showHindi) "भाव" else "Rate"} ${BullionFormat.inr(trade.ratePerUnit)} $rateUnit"
                        } else {
                            if (showHindi) "भाव दर्ज नहीं" else "Rate not entered"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (trade.effectivePurityPct < 99.89) {
                        val fineStr = if (isGold) {
                            BullionFormat.weight(trade.fineWeightGrams, MetalType.GOLD, WeightUnit.GRAMS)
                        } else {
                            formatFriendlySilver(trade.fineWeightGrams)
                        }
                        Text(
                            text = if (showHindi) {
                                "टंच ${formatPurity(trade.effectivePurityPct)} · शुद्ध $fineStr"
                            } else {
                                "Purity ${formatPurity(trade.effectivePurityPct)} · Fine $fineStr"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.goldAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = "${if (showHindi) "कुल" else "Total"} ${BullionFormat.inr(trade.totalAmountInr)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold
                )
            }

            // Pending Payment Due Banner (if payment pending)
            if (isPaymentPending) {
                val (dueText, overdue) = BullionFormat.paymentDueLabel(trade.paymentDueMillis, showHindi)
                Surface(
                    color = if (overdue) palette.lossContainer else palette.warningContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isBuy && showHindi -> "पैसे देना बाकी"
                                    !isBuy && showHindi -> "पैसे मिलना बाकी"
                                    isBuy -> "Payment to Give"
                                    else -> "Payment to Receive"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = dueText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = onMarkPaymentPaid,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.profit,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (showHindi) "जमा" else "Mark Paid",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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

            // Metal Status & Delete Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isPending) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                isBuy && showHindi -> "माल मिलना बाकी"
                                !isBuy && showHindi -> "माल देना बाकी"
                                isBuy -> "Metal Pending"
                                else -> "Delivery Pending"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.warning,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.profit,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                isBuy && showHindi -> "माल मिल गया"
                                !isBuy && showHindi -> "माल दे दिया"
                                isBuy -> "Received"
                                else -> "Given"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.profit,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!isPaymentPending) {
                            Text(
                                text = if (showHindi) "· पेमेंट पूरा" else "· Paid",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.profit
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPending) {
                        OutlinedButton(
                            onClick = onMarkDone,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (showHindi) "पूरा हुआ" else "Mark Done",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenInvoice,
                        modifier = Modifier.testTag("trade_invoice_button_${trade.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = if (showHindi) "बिल / रसीद देखें" else "Invoice / Bill",
                            tint = palette.goldAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete entry",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyHisabCard(
    party: PartySummary,
    partyAccount: PartyAccount?,
    showHindi: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalBullionPalette.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_card_${party.partyName.lowercase(Locale.ROOT).replace(' ', '_')}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = party.partyName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (partyAccount != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (showHindi) partyAccount.typeEnum.labelHi else partyAccount.typeEnum.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (partyAccount.phone.isNotBlank()) {
                                Text(
                                    text = partyAccount.phone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (showHindi) "खाता देखें →" else "Ledger →",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.goldAccent,
                    fontWeight = FontWeight.Bold
                )
            }

            // Segregated Gold Ledger Summary Line
            if (party.goldLedger.hasActivity) {
                val g = party.goldLedger
                val netStr = BullionFormat.weight(g.absNetGrams, MetalType.GOLD, WeightUnit.GRAMS)
                val givenStr = BullionFormat.weight(g.givenGrams, MetalType.GOLD, WeightUnit.GRAMS)
                val takenStr = BullionFormat.weight(g.takenGrams, MetalType.GOLD, WeightUnit.GRAMS)
                val netLabel = when {
                    g.netGivenMinusTakenGrams > 0.001 -> if (showHindi) "लेना है: $netStr" else "Net Receive: $netStr"
                    g.netGivenMinusTakenGrams < -0.001 -> if (showHindi) "देना है: $netStr" else "Net Give: $netStr"
                    else -> if (showHindi) "बराबर (Clear)" else "Settled / Clear"
                }
                SegregatedPreviewBox(
                    metalTitle = if (showHindi) "सोना (Gold)" else "GOLD",
                    breakdown = if (showHindi) "दिया $givenStr · लिया $takenStr" else "Given $givenStr · Taken $takenStr",
                    netText = netLabel,
                    container = palette.goldContainer,
                    onContainer = palette.goldOnContainer
                )
            }

            // Segregated Silver Ledger Summary Line
            if (party.silverLedger.hasActivity) {
                val s = party.silverLedger
                val netStr = formatFriendlySilver(s.absNetGrams)
                val givenStr = formatFriendlySilver(s.givenGrams)
                val takenStr = formatFriendlySilver(s.takenGrams)
                val netLabel = when {
                    s.netGivenMinusTakenGrams > 0.001 -> if (showHindi) "लेना है: $netStr" else "Net Receive: $netStr"
                    s.netGivenMinusTakenGrams < -0.001 -> if (showHindi) "देना है: $netStr" else "Net Give: $netStr"
                    else -> if (showHindi) "बराबर (Clear)" else "Settled / Clear"
                }
                SegregatedPreviewBox(
                    metalTitle = if (showHindi) "चांदी (Silver)" else "SILVER",
                    breakdown = if (showHindi) "दिया $givenStr · लिया $takenStr" else "Given $givenStr · Taken $takenStr",
                    netText = netLabel,
                    container = palette.silverContainer,
                    onContainer = palette.silverOnContainer
                )
            }

            if (!party.goldLedger.hasActivity && !party.silverLedger.hasActivity) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.profit,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (showHindi) "हिसाब बराबर (Clear)" else "All settled — Clear",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.profit,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Pending Payment Alert Summary
            if (party.totalPendingPaymentInr > 0.5) {
                val dueInfo = party.earliestPaymentDueMillis?.let {
                    BullionFormat.paymentDueLabel(it, showHindi)
                }
                val isOverdue = dueInfo?.second == true
                Surface(
                    color = if (isOverdue) palette.lossContainer else palette.warningContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (showHindi) "पेमेंट बाकी" else "Payment Pending",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) palette.loss else palette.warning,
                                fontWeight = FontWeight.Bold
                            )
                            if (dueInfo != null) {
                                Text(
                                    text = dueInfo.first,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOverdue) palette.loss else palette.warning
                                )
                            }
                        }
                        Text(
                            text = BullionFormat.inr(party.totalPendingPaymentInr),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (isOverdue) palette.loss else palette.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegregatedPreviewBox(
    metalTitle: String,
    breakdown: String,
    netText: String,
    container: Color,
    onContainer: Color
) {
    Surface(
        color = container.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metalTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = onContainer,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = breakdown,
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.85f)
                )
            }
            Text(
                text = netText,
                style = MaterialTheme.typography.labelLarge,
                color = onContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BalanceLine(
    text: String,
    isReceive: Boolean
) {
    val palette = LocalBullionPalette.current
    Surface(
        color = if (isReceive) palette.profitContainer else palette.warningContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (isReceive) palette.profit else palette.warning,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun OpenObligationRow(
    obligation: PartyObligation,
    showHindi: Boolean,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalBullionPalette.current
    val isReceive = obligation.directionEnum == ObligationDirection.RECEIVABLE
    val isGold = obligation.metalEnum == MetalType.GOLD
    val qtyStr = if (isGold) {
        BullionFormat.weight(obligation.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
    } else {
        formatFriendlySilver(obligation.quantityGrams)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = obligation.partyName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        isReceive && showHindi -> "लेना है · $qtyStr ${if (isGold) "सोना" else "चांदी"}"
                        !isReceive && showHindi -> "देना है · $qtyStr ${if (isGold) "सोना" else "चांदी"}"
                        isReceive -> "To receive · $qtyStr ${if (isGold) "Gold" else "Silver"}"
                        else -> "To give · $qtyStr ${if (isGold) "Gold" else "Silver"}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isReceive) palette.profit else palette.warning,
                    fontWeight = FontWeight.SemiBold
                )
                if (obligation.note.isNotBlank()) {
                    Text(
                        text = obligation.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onMarkDone,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (showHindi) "पूरा" else "Done")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete party entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleEmptyState(
    title: String,
    subtitle: String
) {
    val palette = LocalBullionPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = palette.goldAccent,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun formatFriendlySilver(grams: Double): String {
    return if (abs(grams) >= 1000.0) {
        BullionFormat.weight(grams, MetalType.SILVER, WeightUnit.KG)
    } else {
        BullionFormat.weight(grams, MetalType.SILVER, WeightUnit.GRAMS)
    }
}
