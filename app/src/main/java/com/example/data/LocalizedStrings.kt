package com.example.data

data class BiText(val en: String, val hi: String) {
    fun primary(mode: LanguageMode): String = when (mode) {
        LanguageMode.HINDI -> hi
        else -> en
    }

    fun subtitle(mode: LanguageMode): String? = when (mode) {
        LanguageMode.BILINGUAL -> hi
        else -> null
    }
}

object BullionCopy {
    val appTitle = BiText("BullionKhata", "सराफा एवं MCX खाता")
    val navDashboard = BiText("Dashboard", "डैशबोर्ड")
    val navVault = BiText("Vault Stock", "बचा हुआ माल")
    val navLedger = BiText("Khata", "लेनदेन")

    val liveRatesTitle = BiText("Live Reference Rates", "लाइव भाव")
    val goldTitle = BiText("Gold 24K", "सोना")
    val silverTitle = BiText("Silver 999", "चांदी")

    val inventorySnapshot = BiText("Inventory Snapshot", "स्टॉक सारांश")
    val liveStockValue = BiText("Live Stock Value", "मौजूदा माल की कीमत")
    val totalInvested = BiText("Invested Cost", "कुल लागत")
    val unrealizedPnl = BiText("Unrealized P&L", "चालू नफा / नुकसान")
    val realizedPnl = BiText("Realized P&L", "पक्का नफा / नुकसान")

    val partyObligations = BiText("Party Obligations", "पार्टी लेना / देना")
    val receivable = BiText("Receivable", "लेना है")
    val payable = BiText("Payable", "देना है")

    val vaultHeader = BiText("Vault Inventory", "अपने पास कितना माल बचा है")
    val openingStock = BiText("Opening Stock", "शुरुआती स्टॉक")
    val inwardPurchased = BiText("Inward / Purchased (+)", "खरीद / आवक (+)")
    val outwardSold = BiText("Outward / Sold (-)", "बिक्री / जावक (-)")
    val adjustments = BiText("Adjustments (±)", "सुधार / घटत (±)")
    val physicalInHand = BiText("Physical in Vault", "तिजोरी में मौजूद माल")
    val netEffectivePos = BiText("Net Effective Position", "कुल नेट पोजीशन")
    val avgHoldingCost = BiText("Avg Holding Cost", "औसत खरीद भाव")
    val lowStockAlert = BiText("Low Stock Alert", "कम स्टॉक चेतावनी")
    val adjustStock = BiText("Adjust Stock", "स्टॉक सुधारें")
    val editOpening = BiText("Opening & Alert", "शुरुआती व अलर्ट")

    val addTrade = BiText("Add Trade", "नया सौदा")
    val tradesTab = BiText("Trades", "सौदे")
    val partiesTab = BiText("Parties", "पार्टी खाता")
    val addObligation = BiText("Party Entry", "लेना/देना जोड़ें")

    val ratesAndSettings = BiText("Rates & Settings", "भाव व सेटिंग्स")
    val moneycontrolLinks = BiText("Moneycontrol Reference Links", "मनीकंट्रोल संदर्भ लिंक")
    val openLink = BiText("Open Reference Link", "लिंक खोलें")
}
