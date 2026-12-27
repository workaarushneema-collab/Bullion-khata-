package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.data.AdjustmentType
import com.example.data.BullionCalculations
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.ObligationDirection
import com.example.data.ObligationStatus
import com.example.data.PartyObligation
import com.example.data.SettlementStatus
import com.example.data.StockAdjustment
import com.example.data.TradeSide
import com.example.data.VaultSettings
import com.example.ui.screens.KhataFilter
import com.example.ui.screens.SimpleKhataScreen
import com.example.ui.screens.SimpleKhataSignInCard
import com.example.ui.theme.BullionKhataTheme
import com.google.firebase.Timestamp

// Design-time Compose @Preview fixtures only (never used at runtime).
private fun previewState(): BullionUiState.Success {
    val settings = VaultSettings(
        goldOpeningGrams = 120.0,
        silverOpeningGrams = 8000.0,
        createdAt = Timestamp.now()
    )
    val trades = listOf(
        BullionTrade(
            id = "prev_t1",
            metal = MetalType.GOLD.name,
            side = TradeSide.BUY.name,
            quantityGrams = 10.0,
            ratePerUnit = 75200.0,
            totalAmountInr = 75200.0,
            partyName = "Shree Mahavir Bullion",
            settlementStatus = SettlementStatus.SETTLED.name,
            tradeDateMillis = System.currentTimeMillis() - 86_400_000L,
            note = "Hallmark bar"
        ),
        BullionTrade(
            id = "prev_t2",
            metal = MetalType.SILVER.name,
            side = TradeSide.SELL.name,
            quantityGrams = 2000.0,
            ratePerUnit = 92800.0,
            totalAmountInr = 185600.0,
            partyName = "Ratan Jewellers",
            settlementStatus = SettlementStatus.PENDING.name,
            tradeDateMillis = System.currentTimeMillis() - 3_600_000L,
            paymentStatus = "PENDING",
            paymentDueMillis = System.currentTimeMillis() + 2 * 86_400_000L,
            note = "Payment in 2 days"
        ),
        BullionTrade(
            id = "prev_t3",
            metal = MetalType.SILVER.name,
            side = TradeSide.BUY.name,
            quantityGrams = 1000.0,
            ratePerUnit = 91000.0,
            totalAmountInr = 91000.0,
            partyName = "Ratan Jewellers",
            settlementStatus = SettlementStatus.SETTLED.name,
            tradeDateMillis = System.currentTimeMillis() - 172_800_000L
        )
    )
    val adjustments = emptyList<StockAdjustment>()
    val obligations = listOf(
        PartyObligation(
            id = "prev_o1",
            partyName = "Ratan Jewellers",
            metal = MetalType.SILVER.name,
            direction = ObligationDirection.RECEIVABLE.name,
            quantityGrams = 3000.0,
            status = ObligationStatus.OPEN.name,
            note = "Balance settlement"
        )
    )
    val portfolio = BullionCalculations.computePortfolio(settings, trades, adjustments, obligations)
    return BullionUiState.Success(
        settings = settings,
        trades = trades,
        parties = emptyList(),
        adjustments = adjustments,
        obligations = obligations,
        portfolio = portfolio
    )
}

@Preview(name = "Khata - English", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewKhataEnglish() {
    BullionKhataTheme(darkTheme = false) {
        SimpleKhataScreen(
            state = previewState(),
            showHindi = false,
            onOpenBuyEntry = {},
            onOpenSellEntry = {},
            onOpenStartingStock = {},
            onOpenAddPartyDue = {},
            onSettleTrade = {},
            onMarkPaymentPaid = {},
            onDeleteTrade = {},
            onSettleObligation = {},
            onDeleteObligation = {}
        )
    }
}

@Preview(name = "Khata - Hindi", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewKhataHindi() {
    BullionKhataTheme(darkTheme = false) {
        SimpleKhataScreen(
            state = previewState(),
            showHindi = true,
            onOpenBuyEntry = {},
            onOpenSellEntry = {},
            onOpenStartingStock = {},
            onOpenAddPartyDue = {},
            onSettleTrade = {},
            onMarkPaymentPaid = {},
            onDeleteTrade = {},
            onSettleObligation = {},
            onDeleteObligation = {}
        )
    }
}

@Preview(name = "Khata - Parties", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewKhataParties() {
    BullionKhataTheme(darkTheme = false) {
        SimpleKhataScreen(
            state = previewState(),
            showHindi = true,
            initialFilter = KhataFilter.PARTIES,
            onOpenBuyEntry = {},
            onOpenSellEntry = {},
            onOpenStartingStock = {},
            onOpenAddPartyDue = {},
            onSettleTrade = {},
            onMarkPaymentPaid = {},
            onDeleteTrade = {},
            onSettleObligation = {},
            onDeleteObligation = {}
        )
    }
}

@Preview(name = "Khata - Sign In", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun PreviewKhataSignIn() {
    BullionKhataTheme(darkTheme = false) {
        SimpleKhataSignInCard(
            showHindi = false,
            onAuthSuccess = {}
        )
    }
}
