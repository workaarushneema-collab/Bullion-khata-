package com.example.data

import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class MetalPosition(
    val metal: MetalType,
    val openingGrams: Double,
    val purchasedInwardGrams: Double,
    val soldOutwardGrams: Double,
    val adjustmentsGrams: Double,
    val physicalStockGrams: Double,
    val receivableGrams: Double,
    val payableGrams: Double,
    val netEffectiveGrams: Double,
    val avgHoldingCostPerUnit: Double,
    val liveRatePerUnit: Double,
    val investedCostInr: Double,
    val liveStockValueInr: Double,
    val unrealizedPnlInr: Double,
    val unrealizedPnlPercent: Double,
    val realizedPnlInr: Double,
    val lowStockThresholdGrams: Double,
    val lowStockTriggered: Boolean
)

data class PortfolioSummary(
    val gold: MetalPosition,
    val silver: MetalPosition,
    val totalLiveValueInr: Double,
    val totalInvestedInr: Double,
    val totalUnrealizedPnlInr: Double,
    val totalUnrealizedPnlPercent: Double,
    val totalRealizedPnlInr: Double,
    val partySummaries: List<PartySummary>
)

data class PartyMetalLedger(
    val metal: MetalType,
    val givenGrams: Double,
    val takenGrams: Double,
    val pendingPaymentInr: Double,
    val pendingPaymentCount: Int,
    val earliestPaymentDueMillis: Long?
) {
    /** Amount cancelled out / settled off between given and taken. */
    val settledOffGrams: Double get() = minOf(givenGrams, takenGrams)

    /** Signed net: positive = Net Given (to receive back), negative = Net Taken (to give back). */
    val netGivenMinusTakenGrams: Double get() = givenGrams - takenGrams
    val absNetGrams: Double get() = abs(netGivenMinusTakenGrams)
    val hasNetMetal: Boolean get() = absNetGrams > 0.001
    val hasActivity: Boolean get() = givenGrams > 0.001 || takenGrams > 0.001 || pendingPaymentInr > 0.5

    companion object {
        fun empty(metal: MetalType) = PartyMetalLedger(
            metal = metal,
            givenGrams = 0.0,
            takenGrams = 0.0,
            pendingPaymentInr = 0.0,
            pendingPaymentCount = 0,
            earliestPaymentDueMillis = null
        )
    }
}

data class PartySummary(
    val partyName: String,
    val goldReceivableGrams: Double,
    val goldPayableGrams: Double,
    val silverReceivableGrams: Double,
    val silverPayableGrams: Double,
    val goldLedger: PartyMetalLedger,
    val silverLedger: PartyMetalLedger,
    val tradeCount: Int
) {
    val goldNetGrams: Double get() = goldReceivableGrams - goldPayableGrams
    val silverNetGrams: Double get() = silverReceivableGrams - silverPayableGrams
    val totalPendingPaymentInr: Double get() = goldLedger.pendingPaymentInr + silverLedger.pendingPaymentInr
    val earliestPaymentDueMillis: Long?
        get() = listOfNotNull(goldLedger.earliestPaymentDueMillis, silverLedger.earliestPaymentDueMillis).minOrNull()
    val hasOpenExposure: Boolean
        get() = goldLedger.hasNetMetal || silverLedger.hasNetMetal || totalPendingPaymentInr > 0.5 ||
            abs(goldNetGrams) > 0.001 || abs(silverNetGrams) > 0.001

    companion object {
        fun empty(partyName: String) = PartySummary(
            partyName = partyName,
            goldReceivableGrams = 0.0,
            goldPayableGrams = 0.0,
            silverReceivableGrams = 0.0,
            silverPayableGrams = 0.0,
            goldLedger = PartyMetalLedger.empty(MetalType.GOLD),
            silverLedger = PartyMetalLedger.empty(MetalType.SILVER),
            tradeCount = 0
        )
    }
}

object BullionCalculations {

    fun computeTradeValue(metal: MetalType, quantityGrams: Double, ratePerUnit: Double): Double =
        (quantityGrams / metal.unitGrams) * ratePerUnit

    fun toGrams(metal: MetalType, value: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.GRAMS -> value
        WeightUnit.KG -> value * 1000.0
        WeightUnit.LOT -> value * metal.mcxLotGrams
    }

    fun fromGrams(metal: MetalType, grams: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.GRAMS -> grams
        WeightUnit.KG -> grams / 1000.0
        WeightUnit.LOT -> grams / metal.mcxLotGrams
    }

    fun computePortfolio(
        settings: VaultSettings,
        trades: List<BullionTrade>,
        adjustments: List<StockAdjustment>,
        obligations: List<PartyObligation>
    ): PortfolioSummary {
        val goldPos = computeMetalPosition(
            metal = MetalType.GOLD,
            openingGrams = settings.goldOpeningGrams,
            openingAvgPerUnit = settings.goldOpeningAvgPer10g,
            liveRatePerUnit = settings.goldLiveRatePer10g,
            lowStockThresholdGrams = settings.goldLowStockGrams,
            trades = trades,
            adjustments = adjustments,
            obligations = obligations
        )
        val silverPos = computeMetalPosition(
            metal = MetalType.SILVER,
            openingGrams = settings.silverOpeningGrams,
            openingAvgPerUnit = settings.silverOpeningAvgPer1kg,
            liveRatePerUnit = settings.silverLiveRatePer1kg,
            lowStockThresholdGrams = settings.silverLowStockGrams,
            trades = trades,
            adjustments = adjustments,
            obligations = obligations
        )

        val totalLive = goldPos.liveStockValueInr + silverPos.liveStockValueInr
        val totalInvested = goldPos.investedCostInr + silverPos.investedCostInr
        val totalUnrealized = totalLive - totalInvested
        val totalUnrealizedPct = if (totalInvested > 0.01) (totalUnrealized / totalInvested) * 100.0 else 0.0
        val totalRealized = goldPos.realizedPnlInr + silverPos.realizedPnlInr

        val partySummaries = computePartySummaries(trades, obligations)

        return PortfolioSummary(
            gold = goldPos,
            silver = silverPos,
            totalLiveValueInr = totalLive,
            totalInvestedInr = totalInvested,
            totalUnrealizedPnlInr = totalUnrealized,
            totalUnrealizedPnlPercent = totalUnrealizedPct,
            totalRealizedPnlInr = totalRealized,
            partySummaries = partySummaries
        )
    }

    private fun computeMetalPosition(
        metal: MetalType,
        openingGrams: Double,
        openingAvgPerUnit: Double,
        liveRatePerUnit: Double,
        lowStockThresholdGrams: Double,
        trades: List<BullionTrade>,
        adjustments: List<StockAdjustment>,
        obligations: List<PartyObligation>
    ): MetalPosition {
        val metalTrades = trades.filter { it.metalEnum == metal }
            .sortedBy { it.createdAt?.seconds ?: 0L }

        val settledBuys = metalTrades.filter { it.sideEnum == TradeSide.BUY && it.statusEnum == SettlementStatus.SETTLED }
        val settledSells = metalTrades.filter { it.sideEnum == TradeSide.SELL && it.statusEnum == SettlementStatus.SETTLED }
        val pendingBuys = metalTrades.filter { it.sideEnum == TradeSide.BUY && it.statusEnum == SettlementStatus.PENDING }
        val pendingSells = metalTrades.filter { it.sideEnum == TradeSide.SELL && it.statusEnum == SettlementStatus.PENDING }

        val purchasedInward = settledBuys.sumOf { it.quantityGrams }
        val soldOutward = settledSells.sumOf { it.quantityGrams }
        val adjustmentsSum = adjustments
            .filter { it.metalEnum == metal && it.typeEnum != AdjustmentType.OPENING_UPDATE }
            .sumOf { it.deltaGrams }

        // Weighted average cost simulation in chronological order
        var runningGrams = openingGrams.coerceAtLeast(0.0)
        var runningCostInr = computeTradeValue(metal, runningGrams, openingAvgPerUnit.coerceAtLeast(0.0))
        var realizedPnl = 0.0

        for (trade in metalTrades) {
            if (trade.statusEnum != SettlementStatus.SETTLED) continue
            if (trade.sideEnum == TradeSide.BUY) {
                runningGrams += trade.quantityGrams
                runningCostInr += computeTradeValue(metal, trade.quantityGrams, trade.ratePerUnit)
            } else {
                val avgCostPerGram = if (runningGrams > 0.0001) runningCostInr / runningGrams else 0.0
                val saleValue = computeTradeValue(metal, trade.quantityGrams, trade.ratePerUnit)
                val costRemoved = avgCostPerGram * trade.quantityGrams.coerceAtMost(runningGrams)
                realizedPnl += (saleValue - costRemoved)
                runningGrams = (runningGrams - trade.quantityGrams).coerceAtLeast(0.0)
                runningCostInr = (runningCostInr - costRemoved).coerceAtLeast(0.0)
            }
        }

        val physicalStock = (openingGrams + purchasedInward - soldOutward + adjustmentsSum)
        val effectiveCostGrams = physicalStock.coerceAtLeast(0.0)
        val avgCostPerUnit = if (runningGrams > 0.0001) {
            (runningCostInr / runningGrams) * metal.unitGrams
        } else {
            openingAvgPerUnit
        }

        val investedCost = computeTradeValue(metal, effectiveCostGrams, avgCostPerUnit)
        val liveValue = computeTradeValue(metal, effectiveCostGrams, liveRatePerUnit)
        val unrealizedPnl = if (liveRatePerUnit > 0.0) liveValue - investedCost else 0.0
        val unrealizedPct = if (liveRatePerUnit > 0.0 && investedCost > 0.01) {
            (unrealizedPnl / investedCost) * 100.0
        } else {
            0.0
        }

        val openObs = obligations.filter { it.metalEnum == metal && it.statusEnum == ObligationStatus.OPEN }
        val receivable = pendingBuys.sumOf { it.quantityGrams } +
            openObs.filter { it.directionEnum == ObligationDirection.RECEIVABLE }.sumOf { it.quantityGrams }
        val payable = pendingSells.sumOf { it.quantityGrams } +
            openObs.filter { it.directionEnum == ObligationDirection.PAYABLE }.sumOf { it.quantityGrams }
        val netEffective = physicalStock + receivable - payable

        val lowStockTriggered = lowStockThresholdGrams > 0.0 && physicalStock < lowStockThresholdGrams

        return MetalPosition(
            metal = metal,
            openingGrams = openingGrams,
            purchasedInwardGrams = purchasedInward,
            soldOutwardGrams = soldOutward,
            adjustmentsGrams = adjustmentsSum,
            physicalStockGrams = physicalStock,
            receivableGrams = receivable,
            payableGrams = payable,
            netEffectiveGrams = netEffective,
            avgHoldingCostPerUnit = avgCostPerUnit,
            liveRatePerUnit = liveRatePerUnit,
            investedCostInr = investedCost,
            liveStockValueInr = liveValue,
            unrealizedPnlInr = unrealizedPnl,
            unrealizedPnlPercent = unrealizedPct,
            realizedPnlInr = realizedPnl,
            lowStockThresholdGrams = lowStockThresholdGrams,
            lowStockTriggered = lowStockTriggered
        )
    }

    private fun computePartySummaries(
        trades: List<BullionTrade>,
        obligations: List<PartyObligation>
    ): List<PartySummary> {
        data class MutableParty(
            val name: String,
            var goldRec: Double = 0.0,
            var goldPay: Double = 0.0,
            var silverRec: Double = 0.0,
            var silverPay: Double = 0.0,
            var goldGiven: Double = 0.0,
            var goldTaken: Double = 0.0,
            var goldPendingInr: Double = 0.0,
            var goldPendingCount: Int = 0,
            var goldEarliestDue: Long? = null,
            var silverGiven: Double = 0.0,
            var silverTaken: Double = 0.0,
            var silverPendingInr: Double = 0.0,
            var silverPendingCount: Int = 0,
            var silverEarliestDue: Long? = null,
            var trades: Int = 0
        )

        val map = linkedMapOf<String, MutableParty>()
        fun getOrPut(rawName: String): MutableParty {
            val clean = rawName.trim().ifBlank { "Unnamed Party" }
            val key = clean.lowercase(Locale.ROOT)
            return map.getOrPut(key) { MutableParty(name = clean) }
        }

        for (trade in trades) {
            val entry = getOrPut(trade.partyName)
            entry.trades += 1
            val isBuy = trade.sideEnum == TradeSide.BUY
            val isGold = trade.metalEnum == MetalType.GOLD

            // Segregated Gold & Silver metal ledger: SELL = Given to party, BUY = Taken from party
            if (isGold) {
                if (isBuy) entry.goldTaken += trade.quantityGrams else entry.goldGiven += trade.quantityGrams
                if (trade.paymentStatusEnum == PaymentStatus.PENDING) {
                    entry.goldPendingInr += trade.totalAmountInr
                    entry.goldPendingCount += 1
                    if (trade.paymentDueMillis > 0L) {
                        entry.goldEarliestDue = minOf(entry.goldEarliestDue ?: Long.MAX_VALUE, trade.paymentDueMillis)
                    }
                }
            } else {
                if (isBuy) entry.silverTaken += trade.quantityGrams else entry.silverGiven += trade.quantityGrams
                if (trade.paymentStatusEnum == PaymentStatus.PENDING) {
                    entry.silverPendingInr += trade.totalAmountInr
                    entry.silverPendingCount += 1
                    if (trade.paymentDueMillis > 0L) {
                        entry.silverEarliestDue = minOf(entry.silverEarliestDue ?: Long.MAX_VALUE, trade.paymentDueMillis)
                    }
                }
            }

            if (trade.statusEnum == SettlementStatus.PENDING) {
                if (isGold) {
                    if (isBuy) entry.goldRec += trade.quantityGrams
                    else entry.goldPay += trade.quantityGrams
                } else {
                    if (isBuy) entry.silverRec += trade.quantityGrams
                    else entry.silverPay += trade.quantityGrams
                }
            }
        }

        for (ob in obligations) {
            if (ob.statusEnum != ObligationStatus.OPEN) continue
            val entry = getOrPut(ob.partyName)
            val isRec = ob.directionEnum == ObligationDirection.RECEIVABLE
            if (ob.metalEnum == MetalType.GOLD) {
                if (isRec) {
                    entry.goldRec += ob.quantityGrams
                    entry.goldGiven += ob.quantityGrams // Party owes us gold => counted as given
                } else {
                    entry.goldPay += ob.quantityGrams
                    entry.goldTaken += ob.quantityGrams // We owe party gold => counted as taken
                }
            } else {
                if (isRec) {
                    entry.silverRec += ob.quantityGrams
                    entry.silverGiven += ob.quantityGrams
                } else {
                    entry.silverPay += ob.quantityGrams
                    entry.silverTaken += ob.quantityGrams
                }
            }
        }

        return map.values
            .map {
                PartySummary(
                    partyName = it.name,
                    goldReceivableGrams = it.goldRec,
                    goldPayableGrams = it.goldPay,
                    silverReceivableGrams = it.silverRec,
                    silverPayableGrams = it.silverPay,
                    goldLedger = PartyMetalLedger(
                        metal = MetalType.GOLD,
                        givenGrams = it.goldGiven,
                        takenGrams = it.goldTaken,
                        pendingPaymentInr = it.goldPendingInr,
                        pendingPaymentCount = it.goldPendingCount,
                        earliestPaymentDueMillis = it.goldEarliestDue
                    ),
                    silverLedger = PartyMetalLedger(
                        metal = MetalType.SILVER,
                        givenGrams = it.silverGiven,
                        takenGrams = it.silverTaken,
                        pendingPaymentInr = it.silverPendingInr,
                        pendingPaymentCount = it.silverPendingCount,
                        earliestPaymentDueMillis = it.silverEarliestDue
                    ),
                    tradeCount = it.trades
                )
            }
            .sortedWith(compareByDescending<PartySummary> { it.hasOpenExposure }.thenBy { it.partyName.lowercase(Locale.ROOT) })
    }
}

object BullionFormat {
    private val inrLocale = Locale("en", "IN")

    fun inr(amount: Double, showSign: Boolean = false): String {
        val absVal = abs(amount)
        val formatted = formatIndianNumber(absVal)
        val prefix = when {
            amount < -0.005 -> "-₹"
            showSign && amount > 0.005 -> "+₹"
            else -> "₹"
        }
        return "$prefix$formatted"
    }

    fun inrCompact(amount: Double): String {
        val sign = if (amount < -0.005) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 10_000_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", absVal / 10_000_000.0)} Cr"
            absVal >= 100_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", absVal / 100_000.0)} L"
            absVal >= 1000.0 -> "${sign}₹${formatIndianNumber(absVal)}"
            else -> "${sign}₹${String.format(Locale.US, "%.0f", absVal)}"
        }
    }

    private fun formatIndianNumber(value: Double): String {
        val rounded = Math.round(value)
        val str = rounded.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }

    fun weight(grams: Double, metal: MetalType, unit: WeightUnit, showSign: Boolean = false): String {
        val converted = BullionCalculations.fromGrams(metal, abs(grams), unit)
        val df = DecimalFormat(
            when (unit) {
                WeightUnit.GRAMS -> "#,##0.##"
                WeightUnit.KG -> "#,##0.###"
                WeightUnit.LOT -> "#,##0.###"
            },
            DecimalFormatSymbols(inrLocale)
        )
        val sign = when {
            grams < -0.0001 -> "-"
            showSign && grams > 0.0001 -> "+"
            else -> ""
        }
        val suffix = when (unit) {
            WeightUnit.GRAMS -> "g"
            WeightUnit.KG -> "kg"
            WeightUnit.LOT -> if (abs(converted - 1.0) < 0.001) "lot" else "lots"
        }
        return "$sign${df.format(converted)} $suffix"
    }

    fun percent(value: Double): String {
        val sign = if (value > 0.005) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", value)}%"
    }

    fun timestamp(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "Not updated"
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        return fmt.format(date)
    }

    fun shortDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        val fmt = SimpleDateFormat("dd MMM · hh:mm a", Locale.US)
        return fmt.format(date)
    }

    fun dateTime(millis: Long): String {
        if (millis <= 0L) return "Not set"
        return SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.US).format(Date(millis))
    }

    fun shortDateTime(millis: Long): String {
        if (millis <= 0L) return "Not set"
        return SimpleDateFormat("dd MMM · hh:mm a", Locale.US).format(Date(millis))
    }

    fun dateOnly(millis: Long): String {
        if (millis <= 0L) return "Not set"
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }

    fun paymentDueLabel(dueMillis: Long, showHindi: Boolean, nowMillis: Long = System.currentTimeMillis()): Pair<String, Boolean> {
        if (dueMillis <= 0L) {
            return (if (showHindi) "भुगतान बाकी (तारीख नहीं)" else "Payment Pending") to false
        }
        val diffMs = dueMillis - nowMillis
        val formattedDate = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(dueMillis))
        val dayMs = 86_400_000L
        val hourMs = 3_600_000L
        return if (diffMs < 0L) {
            val absMs = -diffMs
            val overdueStr = when {
                absMs >= dayMs -> {
                    val d = (absMs / dayMs).coerceAtLeast(1L)
                    if (showHindi) "$d दिन लेट ($formattedDate)" else "Overdue ${d}d ($formattedDate)"
                }
                absMs >= hourMs -> {
                    val h = (absMs / hourMs).coerceAtLeast(1L)
                    if (showHindi) "$h घंटे लेट" else "Overdue ${h}h"
                }
                else -> if (showHindi) "समय निकल गया" else "Overdue now"
            }
            overdueStr to true
        } else {
            val leftStr = when {
                diffMs >= dayMs -> {
                    val d = diffMs / dayMs
                    if (showHindi) "$d दिन बाकी ($formattedDate)" else "Due in ${d}d ($formattedDate)"
                }
                diffMs >= hourMs -> {
                    val h = (diffMs / hourMs).coerceAtLeast(1L)
                    if (showHindi) "$h घंटे बाकी ($formattedDate)" else "Due in ${h}h ($formattedDate)"
                }
                else -> if (showHindi) "आज ही देना ($formattedDate)" else "Due soon ($formattedDate)"
            }
            leftStr to false
        }
    }
}
