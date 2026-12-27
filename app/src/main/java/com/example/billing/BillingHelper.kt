package com.example.billing

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.BullionFormat
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.PartyAccount
import com.example.data.PaymentStatus
import com.example.data.SettlementStatus
import com.example.data.TradeSide
import com.example.data.WeightUnit
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

object BillingHelper {

    private const val PAGE_WIDTH = 595  // A4 width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in PostScript points
    private const val MARGIN = 36f

    fun effectiveInvoiceNo(trade: BullionTrade): String {
        if (trade.invoiceNo.isNotBlank()) return trade.invoiceNo
        val day = java.text.SimpleDateFormat("yyMMdd", Locale.US).format(java.util.Date(trade.effectiveTradeMillis))
        val suffix = trade.id.takeLast(4).uppercase(Locale.US).ifBlank { "0001" }
        return "BK-$day-$suffix"
    }

    fun suggestedPdfFileName(trade: BullionTrade): String {
        val safeParty = trade.partyName
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "Party" }
        val inv = effectiveInvoiceNo(trade).replace(Regex("[^a-zA-Z0-9-]+"), "")
        return "${inv}_${safeParty}.pdf"
    }

    fun buildWhatsAppText(
        trade: BullionTrade,
        party: PartyAccount?
    ): String {
        val isBuy = trade.sideEnum == TradeSide.BUY
        val isGold = trade.metalEnum == MetalType.GOLD
        val invNo = effectiveInvoiceNo(trade)
        val grossWeightStr = if (isGold) {
            BullionFormat.weight(trade.quantityGrams, MetalType.GOLD, WeightUnit.GRAMS)
        } else {
            BullionFormat.weight(trade.quantityGrams, MetalType.SILVER, WeightUnit.KG) +
                " (${BullionFormat.weight(trade.quantityGrams, MetalType.SILVER, WeightUnit.GRAMS)})"
        }
        val fineWeightStr = BullionFormat.weight(
            trade.fineWeightGrams,
            trade.metalEnum,
            if (isGold) WeightUnit.GRAMS else WeightUnit.KG
        )
        val rateUnit = if (isGold) "/ 10g" else "/ 1kg"
        val partyTypeStr = party?.typeEnum?.labelEn?.let { " ($it)" } ?: ""
        val paymentLine = if (trade.paymentStatusEnum == PaymentStatus.PAID) {
            "PAID"
        } else {
            val (due, _) = BullionFormat.paymentDueLabel(trade.paymentDueMillis, showHindi = false)
            "PENDING — $due"
        }
        val metalDelivery = if (trade.statusEnum == SettlementStatus.SETTLED) {
            if (isBuy) "Received" else "Delivered"
        } else {
            "Pending"
        }

        return buildString {
            appendLine("*BullionKhata — ${if (isBuy) "PURCHASE BILL" else "SALE INVOICE"}*")
            appendLine("Invoice No: *$invNo*")
            appendLine("Date: ${BullionFormat.dateTime(trade.effectiveTradeMillis)}")
            appendLine("──────────────────")
            appendLine("Party: *${trade.partyName}*$partyTypeStr")
            if (!party?.phone.isNullOrBlank()) appendLine("Phone: ${party?.phone}")
            if (!party?.address.isNullOrBlank()) appendLine("Address: ${party?.address}")
            appendLine("──────────────────")
            appendLine("Item: *${if (isGold) "GOLD (सोना)" else "SILVER (चांदी)"}*")
            appendLine("Gross Weight: $grossWeightStr")
            appendLine("Purity: ${formatPurity(trade.effectivePurityPct)}%")
            appendLine("Fine Weight: $fineWeightStr")
            appendLine("Rate: ${BullionFormat.inr(trade.ratePerUnit)} $rateUnit")
            appendLine("*Total Amount: ${BullionFormat.inr(trade.totalAmountInr)}*")
            appendLine("──────────────────")
            appendLine("Metal Status: $metalDelivery")
            appendLine("Payment: $paymentLine")
            if (trade.note.isNotBlank()) appendLine("Note: ${trade.note}")
            appendLine()
            append("Thank you for your business!")
        }
    }

    fun writeInvoicePdf(
        trade: BullionTrade,
        party: PartyAccount?,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        drawInvoice(page.canvas, trade, party)
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun generateCachedInvoicePdf(
        context: Context,
        trade: BullionTrade,
        party: PartyAccount?
    ): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, suggestedPdfFileName(trade))
        FileOutputStream(file).use { fos ->
            writeInvoicePdf(trade, party, fos)
        }
        return file
    }

    fun saveInvoiceToUri(
        context: Context,
        uri: Uri,
        trade: BullionTrade,
        party: PartyAccount?
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            writeInvoicePdf(trade, party, out)
        } ?: error("Could not open destination file")
    }

    fun shareViaWhatsApp(
        context: Context,
        trade: BullionTrade,
        party: PartyAccount?
    ) {
        try {
            val pdfFile = generateCachedInvoicePdf(context, trade, party)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val summaryText = buildWhatsAppText(trade, party)

            val pm = context.packageManager
            val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, summaryText)
                putExtra(Intent.EXTRA_SUBJECT, "Invoice ${effectiveInvoiceNo(trade)}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (waPackage != null) {
                    setPackage(waPackage)
                }
            }

            val finalIntent = if (waPackage != null) {
                sendIntent
            } else {
                Intent.createChooser(sendIntent, "Send Invoice PDF")
            }
            context.startActivity(finalIntent)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                e.localizedMessage ?: "Could not share invoice",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openWhatsAppChat(
        context: Context,
        phone: String,
        message: String = ""
    ) {
        val digits = phone.filter { it.isDigit() }
        if (digits.length < 10) {
            Toast.makeText(context, "Valid phone number not saved", Toast.LENGTH_SHORT).show()
            return
        }
        val normalized = if (digits.length == 10) "91$digits" else digits
        val url = "https://wa.me/$normalized" +
            if (message.isNotBlank()) "?text=${Uri.encode(message)}" else ""
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "WhatsApp is not available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawInvoice(canvas: Canvas, trade: BullionTrade, party: PartyAccount?) {
        val isBuy = trade.sideEnum == TradeSide.BUY
        val isGold = trade.metalEnum == MetalType.GOLD
        val invNo = effectiveInvoiceNo(trade)

        // Colors
        val darkInk = Color.parseColor("#1B212C")
        val mutedInk = Color.parseColor("#5C6470")
        val goldPrimary = Color.parseColor("#9A7118")
        val goldTint = Color.parseColor("#FBF5E6")
        val borderColor = Color.parseColor("#DFD6C3")
        val profitGreen = Color.parseColor("#147D55")
        val pendingAmber = Color.parseColor("#B4690E")
        val lossRed = Color.parseColor("#B33A3A")

        // Background
        canvas.drawColor(Color.WHITE)

        // Outer Frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(RectF(20f, 20f, PAGE_WIDTH - 20f, PAGE_HEIGHT - 20f), 10f, 10f, framePaint)

        // Header Band
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk }
        canvas.drawRoundRect(RectF(20f, 20f, PAGE_WIDTH - 20f, 118f), 10f, 10f, headerBg)
        canvas.drawRect(20f, 90f, PAGE_WIDTH - 20f, 118f, headerBg)

        val goldStripe = Paint().apply { color = Color.parseColor("#D4A843") }
        canvas.drawRect(20f, 118f, PAGE_WIDTH - 20f, 122f, goldStripe)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6DCE6")
            textSize = 11f
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4A843")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val headerRightSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText("BullionKhata", MARGIN, 58f, titlePaint)
        canvas.drawText("Gold & Silver Bullion Trading Memo / Invoice", MARGIN, 78f, subtitlePaint)
        canvas.drawText(
            if (isBuy) "PURCHASE BILL" else "SALE INVOICE",
            PAGE_WIDTH - MARGIN,
            52f,
            badgePaint
        )
        canvas.drawText("No: $invNo", PAGE_WIDTH - MARGIN, 72f, headerRightSub)
        canvas.drawText(BullionFormat.dateTime(trade.effectiveTradeMillis), PAGE_WIDTH - MARGIN, 89f, headerRightSub)

        // Party Details Card
        var y = 148f
        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldTint }
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 96f), 8f, 8f, boxBg)
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 96f), 8f, 8f, framePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldPrimary
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyRegular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 11f
        }

        canvas.drawText(if (isBuy) "SUPPLIER / BOUGHT FROM" else "BUYER / SOLD TO", MARGIN + 14f, y + 22f, labelPaint)
        canvas.drawText(trade.partyName, MARGIN + 14f, y + 44f, bodyBold)
        val typeText = party?.typeEnum?.labelEn ?: "Party Account"
        canvas.drawText("Account Type: $typeText", MARGIN + 14f, y + 63f, bodyRegular)
        val contactLine = buildList {
            if (!party?.phone.isNullOrBlank()) add("Phone: ${party?.phone}")
            if (!party?.address.isNullOrBlank()) add("Address: ${party?.address}")
        }.joinToString("   |   ").ifBlank { "—" }
        canvas.drawText(contactLine.take(90), MARGIN + 14f, y + 81f, bodyRegular)

        // Item Details Table
        y += 124f
        val tableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFECE4") }
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 32f), 6f, 6f, tableHeaderBg)

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("ITEM", MARGIN + 12f, y + 20f, thPaint)
        canvas.drawText("GROSS WT", MARGIN + 150f, y + 20f, thPaint)
        canvas.drawText("PURITY", MARGIN + 240f, y + 20f, thPaint)
        canvas.drawText("FINE WT", MARGIN + 305f, y + 20f, thPaint)
        canvas.drawText("RATE", MARGIN + 390f, y + 20f, thPaint)
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 12f, y + 20f, thRight)

        y += 34f
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 11f
        }
        val tdBold = Paint(tdPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val tdRight = Paint(tdBold).apply { textAlign = Paint.Align.RIGHT }

        val metalUnit = if (isGold) WeightUnit.GRAMS else WeightUnit.KG
        val grossStr = BullionFormat.weight(trade.quantityGrams, trade.metalEnum, metalUnit)
        val fineStr = BullionFormat.weight(trade.fineWeightGrams, trade.metalEnum, metalUnit)
        val purityStr = "${formatPurity(trade.effectivePurityPct)}%"
        val rateStr = BullionFormat.inr(trade.ratePerUnit) + (if (isGold) "/10g" else "/kg")

        canvas.drawText(if (isGold) "Gold Bullion (24K)" else "Silver Bullion", MARGIN + 12f, y + 28f, tdBold)
        canvas.drawText(if (isBuy) "Purchase" else "Sale", MARGIN + 12f, y + 43f, bodyRegular)
        canvas.drawText(grossStr, MARGIN + 150f, y + 32f, tdPaint)
        canvas.drawText(purityStr, MARGIN + 240f, y + 32f, tdPaint)
        canvas.drawText(fineStr, MARGIN + 305f, y + 32f, tdPaint)
        canvas.drawText(rateStr, MARGIN + 390f, y + 32f, tdPaint)
        canvas.drawText(BullionFormat.inr(trade.totalAmountInr), PAGE_WIDTH - MARGIN - 12f, y + 32f, tdRight)

        val linePaint = Paint().apply {
            color = borderColor
            strokeWidth = 1f
        }
        y += 62f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)

        // Total Highlight Strip
        y += 18f
        val totalBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk }
        canvas.drawRoundRect(RectF(PAGE_WIDTH - MARGIN - 240f, y, PAGE_WIDTH - MARGIN, y + 48f), 8f, 8f, totalBg)
        val totalLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6DCE6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5D78E")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("TOTAL AMOUNT", PAGE_WIDTH - MARGIN - 226f, y + 29f, totalLabel)
        canvas.drawText(BullionFormat.inr(trade.totalAmountInr), PAGE_WIDTH - MARGIN - 14f, y + 30f, totalValue)

        // Status & Payment Summary
        y += 74f
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 76f), 8f, 8f, tableHeaderBg)

        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = if (trade.paymentStatusEnum == PaymentStatus.PAID) profitGreen else pendingAmber
        }
        val paymentText = if (trade.paymentStatusEnum == PaymentStatus.PAID) {
            "PAID"
        } else {
            val (due, overdue) = BullionFormat.paymentDueLabel(trade.paymentDueMillis, showHindi = false)
            if (overdue) statusPaint.color = lossRed
            "PENDING — $due"
        }
        val metalText = if (trade.statusEnum == SettlementStatus.SETTLED) {
            if (isBuy) "Metal Received" else "Metal Delivered"
        } else {
            "Metal Pending"
        }

        canvas.drawText("PAYMENT & DELIVERY STATUS", MARGIN + 14f, y + 22f, labelPaint)
        canvas.drawText("Payment: $paymentText", MARGIN + 14f, y + 43f, statusPaint)
        canvas.drawText("Delivery: $metalText", MARGIN + 14f, y + 62f, bodyRegular)

        // Optional Note
        if (trade.note.isNotBlank()) {
            y += 96f
            canvas.drawText("NOTE / REMARKS", MARGIN, y, labelPaint)
            canvas.drawText(trade.note.take(100), MARGIN, y + 18f, bodyRegular)
        }

        // Signatures at bottom
        val sigY = PAGE_HEIGHT - 110f
        canvas.drawLine(MARGIN, sigY, MARGIN + 170f, sigY, linePaint)
        canvas.drawLine(PAGE_WIDTH - MARGIN - 170f, sigY, PAGE_WIDTH - MARGIN, sigY, linePaint)
        canvas.drawText("Party Signature", MARGIN, sigY + 16f, bodyRegular)
        val rightSig = Paint(bodyRegular).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Authorized Signatory", PAGE_WIDTH - MARGIN, sigY + 16f, rightSig)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8B929E")
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Generated by BullionKhata · Keep this memo for your Bahi-Khata records",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 36f,
            footerPaint
        )
    }
}

fun formatPurity(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}
