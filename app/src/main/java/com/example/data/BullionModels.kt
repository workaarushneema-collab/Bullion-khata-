package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MetalType(val unitGrams: Double, val rateLabelEn: String, val rateLabelHi: String, val mcxLotGrams: Double) {
    GOLD(unitGrams = 10.0, rateLabelEn = "₹ / 10g", rateLabelHi = "₹ / 10 ग्राम", mcxLotGrams = 1000.0),
    SILVER(unitGrams = 1000.0, rateLabelEn = "₹ / 1kg", rateLabelHi = "₹ / 1 किग्रा", mcxLotGrams = 30000.0);

    companion object {
        fun fromRaw(raw: String): MetalType = entries.firstOrNull { it.name == raw } ?: GOLD
    }
}

enum class TradeSide {
    BUY, SELL;

    companion object {
        fun fromRaw(raw: String): TradeSide = entries.firstOrNull { it.name == raw } ?: BUY
    }
}

enum class WeightUnit(val shortLabel: String) {
    GRAMS("g"),
    KG("kg"),
    LOT("MCX Lot");

    companion object {
        fun fromRaw(raw: String): WeightUnit = entries.firstOrNull { it.name == raw } ?: GRAMS
    }
}

enum class SettlementStatus {
    SETTLED, PENDING;

    companion object {
        fun fromRaw(raw: String): SettlementStatus = entries.firstOrNull { it.name == raw } ?: SETTLED
    }
}

enum class AdjustmentType {
    RECONCILIATION, WASTAGE, OPENING_UPDATE;

    companion object {
        fun fromRaw(raw: String): AdjustmentType = entries.firstOrNull { it.name == raw } ?: RECONCILIATION
    }
}

enum class ObligationDirection {
    RECEIVABLE, PAYABLE;

    companion object {
        fun fromRaw(raw: String): ObligationDirection = entries.firstOrNull { it.name == raw } ?: RECEIVABLE
    }
}

enum class ObligationStatus {
    OPEN, SETTLED;

    companion object {
        fun fromRaw(raw: String): ObligationStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class LanguageMode(val chipLabel: String) {
    BILINGUAL("EN + हि"),
    ENGLISH("English"),
    HINDI("हिन्दी");

    companion object {
        fun fromRaw(raw: String): LanguageMode = entries.firstOrNull { it.name == raw } ?: BILINGUAL
    }
}

@Keep
@IgnoreExtraProperties
data class VaultSettings(
    val goldLiveRatePer10g: Double = 0.0,
    val silverLiveRatePer1kg: Double = 0.0,
    val goldOpeningGrams: Double = 0.0,
    val goldOpeningAvgPer10g: Double = 0.0,
    val silverOpeningGrams: Double = 0.0,
    val silverOpeningAvgPer1kg: Double = 0.0,
    val goldLowStockGrams: Double = 0.0,
    val silverLowStockGrams: Double = 0.0,
    val goldUnit: String = WeightUnit.GRAMS.name,
    val silverUnit: String = WeightUnit.KG.name,
    val moneycontrolGoldUrl: String = DEFAULT_MC_GOLD_URL,
    val moneycontrolSilverUrl: String = DEFAULT_MC_SILVER_URL,
    val languageMode: String = LanguageMode.BILINGUAL.name,
    @ServerTimestamp val rateUpdatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val goldUnitEnum: WeightUnit get() = WeightUnit.fromRaw(goldUnit)
    val silverUnitEnum: WeightUnit get() = WeightUnit.fromRaw(silverUnit)
    val languageModeEnum: LanguageMode get() = LanguageMode.fromRaw(languageMode)

    fun liveRateFor(metal: MetalType): Double =
        if (metal == MetalType.GOLD) goldLiveRatePer10g else silverLiveRatePer1kg

    fun displayUnitFor(metal: MetalType): WeightUnit =
        if (metal == MetalType.GOLD) goldUnitEnum else silverUnitEnum

    fun lowStockThresholdFor(metal: MetalType): Double =
        if (metal == MetalType.GOLD) goldLowStockGrams else silverLowStockGrams

    companion object {
        const val DEFAULT_MC_GOLD_URL = "https://www.moneycontrol.com/commodity/gold-price.html"
        const val DEFAULT_MC_SILVER_URL = "https://www.moneycontrol.com/commodity/silver-price.html"
    }
}

enum class PaymentStatus {
    PAID, PENDING;

    companion object {
        fun fromRaw(raw: String): PaymentStatus = entries.firstOrNull { it.name == raw } ?: PAID
    }
}

enum class PartyType(val labelEn: String, val labelHi: String) {
    WHOLESALER("Wholesaler", "थोक व्यापारी"),
    RETAILER("Retailer", "फुटकर व्यापारी"),
    JEWELER("Jeweler", "ज्वेलर / सर्राफा");

    companion object {
        fun fromRaw(raw: String): PartyType = entries.firstOrNull { it.name == raw } ?: JEWELER
    }
}

@Keep
@IgnoreExtraProperties
data class PartyAccount(
    @DocumentId val id: String = "",
    val name: String = "",
    val partyType: String = PartyType.JEWELER.name,
    val phone: String = "",
    val address: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: PartyType get() = PartyType.fromRaw(partyType)
}

@Keep
@IgnoreExtraProperties
data class BullionTrade(
    @DocumentId val id: String = "",
    val metal: String = MetalType.GOLD.name,
    val side: String = TradeSide.BUY.name,
    val quantityGrams: Double = 0.0,
    val ratePerUnit: Double = 0.0,
    val totalAmountInr: Double = 0.0,
    val partyName: String = "",
    val settlementStatus: String = SettlementStatus.SETTLED.name,
    val tradeDateMillis: Long = 0L,
    val paymentStatus: String = PaymentStatus.PAID.name,
    val paymentDueMillis: Long = 0L,
    val purityPct: Double = 99.9,
    val invoiceNo: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val metalEnum: MetalType get() = MetalType.fromRaw(metal)
    val sideEnum: TradeSide get() = TradeSide.fromRaw(side)
    val statusEnum: SettlementStatus get() = SettlementStatus.fromRaw(settlementStatus)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val effectivePurityPct: Double get() = if (purityPct in 0.1..100.0) purityPct else 99.9
    val fineWeightGrams: Double get() = quantityGrams * (effectivePurityPct / 100.0)
    val effectiveTradeMillis: Long
        get() = if (tradeDateMillis > 0L) tradeDateMillis else (createdAt?.toDate()?.time ?: System.currentTimeMillis())
}

@Keep
@IgnoreExtraProperties
data class StockAdjustment(
    @DocumentId val id: String = "",
    val metal: String = MetalType.GOLD.name,
    val adjustmentType: String = AdjustmentType.RECONCILIATION.name,
    val deltaGrams: Double = 0.0,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val metalEnum: MetalType get() = MetalType.fromRaw(metal)
    val typeEnum: AdjustmentType get() = AdjustmentType.fromRaw(adjustmentType)
}

@Keep
@IgnoreExtraProperties
data class PartyObligation(
    @DocumentId val id: String = "",
    val partyName: String = "",
    val metal: String = MetalType.SILVER.name,
    val direction: String = ObligationDirection.RECEIVABLE.name,
    val quantityGrams: Double = 0.0,
    val ratePerUnit: Double = 0.0,
    val status: String = ObligationStatus.OPEN.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val metalEnum: MetalType get() = MetalType.fromRaw(metal)
    val directionEnum: ObligationDirection get() = ObligationDirection.fromRaw(direction)
    val statusEnum: ObligationStatus get() = ObligationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RateHistoryEntry(
    @DocumentId val id: String = "",
    val goldRatePer10g: Double = 0.0,
    val silverRatePer1kg: Double = 0.0,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
