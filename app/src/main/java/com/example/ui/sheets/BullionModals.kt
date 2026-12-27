package com.example.ui.sheets

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BullionCalculations
import com.example.data.BullionFormat
import com.example.data.MetalType
import com.example.data.ObligationDirection
import com.example.data.PaymentStatus
import com.example.data.SettlementStatus
import com.example.data.TradeSide
import com.example.data.VaultSettings
import com.example.data.WeightUnit
import com.example.ui.theme.LocalBullionPalette
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTradeSheet(
    initialSide: TradeSide,
    initialPartyName: String = "",
    showHindi: Boolean,
    knownParties: List<String>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        metal: MetalType,
        side: TradeSide,
        quantityGrams: Double,
        ratePerUnit: Double,
        partyName: String,
        status: SettlementStatus,
        note: String,
        tradeDateMillis: Long,
        paymentStatus: PaymentStatus,
        paymentDueMillis: Long,
        purityPct: Double
    ) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalBullionPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var side by remember(initialSide) { mutableStateOf(initialSide) }
    var metal by remember { mutableStateOf(MetalType.GOLD) }
    var useKg by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("10") }
    var purityText by remember { mutableStateOf("99.9") }
    var enterTotalBill by remember { mutableStateOf(false) }
    var rateOrTotalText by remember { mutableStateOf("") }
    var partyName by remember(initialPartyName) { mutableStateOf(initialPartyName) }
    var status by remember { mutableStateOf(SettlementStatus.SETTLED) }
    var paymentStatus by remember { mutableStateOf(PaymentStatus.PAID) }
    var tradeDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var paymentDueMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 3L * 86_400_000L) }
    var note by remember { mutableStateOf("") }

    val selectedUnit = if (useKg) WeightUnit.KG else WeightUnit.GRAMS
    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val qtyGrams = BullionCalculations.toGrams(metal, qtyVal, selectedUnit)
    val purityPct = (purityText.toDoubleOrNull() ?: 99.9).coerceIn(0.1, 100.0)
    val fineGrams = qtyGrams * (purityPct / 100.0)
    val enteredMoney = rateOrTotalText.toDoubleOrNull() ?: 0.0

    val ratePerUnit = if (enterTotalBill) {
        if (qtyGrams > 0.0) (enteredMoney / qtyGrams) * metal.unitGrams else 0.0
    } else {
        enteredMoney
    }
    val totalInr = if (enterTotalBill) {
        enteredMoney
    } else {
        BullionCalculations.computeTradeValue(metal, qtyGrams, ratePerUnit)
    }

    val isBuy = side == TradeSide.BUY
    val unitRateLabel = if (metal == MetalType.GOLD) "₹ / 10g" else "₹ / 1kg"
    val canSave = qtyGrams > 0.0 && ratePerUnit > 0.0 && partyName.trim().isNotEmpty() && !isSaving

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
            SheetTitleBar(
                title = when {
                    isBuy && showHindi -> "खरीद लिखें (Bought)"
                    !isBuy && showHindi -> "बिक्री लिखें (Sold)"
                    isBuy -> "Add Purchase (Bought)"
                    else -> "Add Sale (Sold)"
                },
                onDismiss = onDismiss
            )

            // Buy / Sell Switch
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isBuy,
                    onClick = { side = TradeSide.BUY },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(if (showHindi) "खरीदा (Buy)" else "Bought") }
                SegmentedButton(
                    selected = !isBuy,
                    onClick = { side = TradeSide.SELL },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(if (showHindi) "बेचा (Sell)" else "Sold") }
            }

            // Gold / Silver Switch
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = metal == MetalType.GOLD,
                    onClick = {
                        metal = MetalType.GOLD
                        useKg = false
                        if (qtyText.isBlank() || qtyText == "1") qtyText = "10"
                    },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(if (showHindi) "सोना (Gold)" else "Gold") }
                SegmentedButton(
                    selected = metal == MetalType.SILVER,
                    onClick = {
                        metal = MetalType.SILVER
                        useKg = true
                        if (qtyText.isBlank() || qtyText == "10") qtyText = "1"
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(if (showHindi) "चांदी (Silver)" else "Silver") }
            }

            // Party Name
            OutlinedTextField(
                value = partyName,
                onValueChange = { partyName = it.take(80) },
                label = {
                    Text(
                        if (isBuy) {
                            if (showHindi) "किससे खरीदा? (Party Name)" else "Bought from (Name)"
                        } else {
                            if (showHindi) "किसको बेचा? (Party Name)" else "Sold to (Name)"
                        }
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trade_party_input")
            )
            if (knownParties.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(knownParties.take(8)) { existing ->
                        FilterChip(
                            selected = partyName.equals(existing, ignoreCase = true),
                            onClick = { partyName = existing },
                            label = { Text(existing) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Trade Date & Time
            DateTimePickerRow(
                label = if (showHindi) "सौदे की तारीख व समय" else "Trade Date & Time",
                millis = tradeDateMillis,
                onPickDate = {
                    pickDate(context, tradeDateMillis) { updated -> tradeDateMillis = updated }
                },
                onPickTime = {
                    pickTime(context, tradeDateMillis) { updated -> tradeDateMillis = updated }
                },
                testTagPrefix = "trade_dt"
            )

            // Weight with simple Gram / Kg switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = {
                        Text(
                            if (showHindi) "वजन (${if (useKg) "किग्रा" else "ग्राम"})"
                            else "Weight (${if (useKg) "kg" else "g"})"
                        )
                    },
                    placeholder = { Text(if (useKg) "e.g. 1" else "e.g. 10") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("trade_qty_input")
                )
                FilterChip(
                    selected = !useKg,
                    onClick = { useKg = false },
                    label = { Text(if (showHindi) "ग्राम" else "g") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = useKg,
                    onClick = { useKg = true },
                    label = { Text(if (showHindi) "किलो" else "kg") },
                    modifier = Modifier.height(48.dp)
                )
            }

            // Purity / Touch (%) with quick chips & Fine Weight preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (showHindi) "टंच / शुद्धता (Purity %)" else "Purity / Touch (%)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                val presets = if (metal == MetalType.GOLD) {
                    listOf("99.9", "99.5", "91.6", "87.5")
                } else {
                    listOf("99.9", "92.5", "90.0", "80.0")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = purityText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { ch -> ch.isDigit() || ch == '.' }
                            if (filtered.count { it == '.' } <= 1) purityText = filtered
                        },
                        label = { Text(if (showHindi) "टंच %" else "Purity %") },
                        placeholder = { Text("99.9") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .width(116.dp)
                            .testTag("trade_purity_input")
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(presets) { preset ->
                            FilterChip(
                                selected = purityText == preset,
                                onClick = { purityText = preset },
                                label = { Text("$preset%") },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("purity_chip_${preset.replace('.', '_')}")
                            )
                        }
                    }
                }
                if (qtyGrams > 0.0 && purityPct < 99.89) {
                    val fineText = if (metal == MetalType.GOLD) {
                        BullionFormat.weight(fineGrams, MetalType.GOLD, WeightUnit.GRAMS)
                    } else if (fineGrams >= 1000.0) {
                        BullionFormat.weight(fineGrams, MetalType.SILVER, WeightUnit.KG)
                    } else {
                        BullionFormat.weight(fineGrams, MetalType.SILVER, WeightUnit.GRAMS)
                    }
                    Text(
                        text = if (showHindi) {
                            "शुद्ध वजन (Fine Weight): $fineText"
                        } else {
                            "Fine Weight: $fineText (${String.format(Locale.US, "%.1f", purityPct)}%)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.goldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Rate or Total Bill
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !enterTotalBill,
                    onClick = { enterTotalBill = false },
                    label = { Text(if (showHindi) "भाव ($unitRateLabel)" else "Rate ($unitRateLabel)") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = enterTotalBill,
                    onClick = { enterTotalBill = true },
                    label = { Text(if (showHindi) "कुल बिल (₹)" else "Total Bill (₹)") },
                    modifier = Modifier.height(48.dp)
                )
            }

            OutlinedTextField(
                value = rateOrTotalText,
                onValueChange = { rateOrTotalText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = {
                    Text(
                        if (enterTotalBill) {
                            if (showHindi) "कुल कितने रुपये?" else "Total Bill Amount (₹)"
                        } else {
                            if (isBuy) {
                                if (showHindi) "किस भाव खरीदा ($unitRateLabel)?" else "Purchase Rate ($unitRateLabel)"
                            } else {
                                if (showHindi) "किस भाव बेचा ($unitRateLabel)?" else "Selling Rate ($unitRateLabel)"
                            }
                        }
                    )
                },
                placeholder = {
                    Text(
                        when {
                            enterTotalBill -> "e.g. 380000"
                            metal == MetalType.GOLD -> "e.g. 76500"
                            else -> "e.g. 92000"
                        }
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trade_rate_input")
            )

            // Big Clear Total Preview
            if (totalInr > 0.0 || qtyGrams > 0.0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isBuy) palette.profitContainer else palette.lossContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (showHindi) "कुल हिसाब" else "Total Bill",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBuy) palette.profit else palette.loss,
                                fontWeight = FontWeight.Bold
                            )
                            if (enterTotalBill && ratePerUnit > 0.0) {
                                Text(
                                    text = "${BullionFormat.inr(ratePerUnit)} $unitRateLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = BullionFormat.inr(totalInr),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                            color = if (isBuy) palette.profit else palette.loss,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Metal Delivery Status
            Text(
                text = if (showHindi) "माल का स्टेटस" else "Metal Delivery",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = status == SettlementStatus.SETTLED,
                    onClick = { status = SettlementStatus.SETTLED },
                    label = {
                        Text(
                            when {
                                isBuy && showHindi -> "माल मिल गया"
                                !isBuy && showHindi -> "माल दे दिया"
                                isBuy -> "Received"
                                else -> "Given"
                            }
                        )
                    },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = status == SettlementStatus.PENDING,
                    onClick = { status = SettlementStatus.PENDING },
                    label = {
                        Text(if (showHindi) "माल बाकी है" else "Pending")
                    },
                    modifier = Modifier.height(48.dp)
                )
            }

            // Payment Status & Due Time
            Text(
                text = if (showHindi) "पैसे / पेमेंट का स्टेटस" else "Payment Status",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = paymentStatus == PaymentStatus.PAID,
                    onClick = { paymentStatus = PaymentStatus.PAID },
                    label = {
                        Text(
                            when {
                                isBuy && showHindi -> "पैसे दे दिए (Paid)"
                                !isBuy && showHindi -> "पैसे मिल गए (Paid)"
                                else -> "Paid"
                            }
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("payment_status_paid_chip")
                )
                FilterChip(
                    selected = paymentStatus == PaymentStatus.PENDING,
                    onClick = { paymentStatus = PaymentStatus.PENDING },
                    label = {
                        Text(
                            when {
                                isBuy && showHindi -> "पैसे देना बाकी"
                                !isBuy && showHindi -> "पैसे मिलना बाकी"
                                else -> "Payment Pending"
                            }
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("payment_status_pending_chip")
                )
            }

            if (paymentStatus == PaymentStatus.PENDING) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.warningContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (showHindi) "पेमेंट कब देना/मिलना है?" else "When is payment due?",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.warning,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val quickOptions = listOf(
                                (if (showHindi) "आज" else "Today") to 0L,
                                "+2d" to 2L,
                                "+7d" to 7L,
                                "+15d" to 15L,
                                "+30d" to 30L
                            )
                            items(quickOptions) { (label, days) ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val cal = Calendar.getInstance()
                                        cal.timeInMillis = tradeDateMillis
                                        cal.add(Calendar.DAY_OF_YEAR, days.toInt())
                                        if (days > 0L) {
                                            cal.set(Calendar.HOUR_OF_DAY, 18)
                                            cal.set(Calendar.MINUTE, 0)
                                        }
                                        paymentDueMillis = cal.timeInMillis
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        DateTimePickerRow(
                            label = if (showHindi) "अंतिम तारीख व समय" else "Due Date & Time",
                            millis = paymentDueMillis,
                            onPickDate = {
                                pickDate(context, paymentDueMillis) { updated -> paymentDueMillis = updated }
                            },
                            onPickTime = {
                                pickTime(context, paymentDueMillis) { updated -> paymentDueMillis = updated }
                            },
                            testTagPrefix = "payment_due"
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(240) },
                label = { Text(if (showHindi) "नोट (जरूरी नहीं)" else "Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSubmit(
                        metal,
                        side,
                        qtyGrams,
                        ratePerUnit,
                        partyName.trim(),
                        status,
                        note.trim(),
                        tradeDateMillis,
                        paymentStatus,
                        if (paymentStatus == PaymentStatus.PENDING) paymentDueMillis else 0L,
                        purityPct
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuy) palette.profit else palette.loss,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_trade_button")
            ) {
                Text(
                    text = if (isSaving) {
                        if (showHindi) "सेव हो रहा है..." else "Saving..."
                    } else {
                        if (showHindi) "हिसाब सेव करें" else "Save Entry"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DateTimePickerRow(
    label: String,
    millis: Long,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    testTagPrefix: String
) {
    val dateStr = remember(millis) {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }
    val timeStr = remember(millis) {
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(millis))
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPickDate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.2f)
                    .height(48.dp)
                    .testTag("${testTagPrefix}_date_button")
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(dateStr, maxLines = 1)
            }
            OutlinedButton(
                onClick = onPickTime,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("${testTagPrefix}_time_button")
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(timeStr, maxLines = 1)
            }
        }
    }
}

private fun pickDate(
    context: android.content.Context,
    currentMillis: Long,
    onPicked: (Long) -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, day)
            onPicked(cal.timeInMillis)
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun pickTime(
    context: android.content.Context,
    currentMillis: Long,
    onPicked: (Long) -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
    TimePickerDialog(
        context,
        { _, hour, minute ->
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            onPicked(cal.timeInMillis)
        },
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE),
        false
    ).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartingStockSheet(
    settings: VaultSettings,
    showHindi: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (goldOpeningGrams: Double, silverOpeningGrams: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var goldGramsText by remember(settings.goldOpeningGrams) {
        mutableStateOf(formatCleanNum(settings.goldOpeningGrams))
    }
    var silverKgText by remember(settings.silverOpeningGrams) {
        mutableStateOf(formatCleanNum(settings.silverOpeningGrams / 1000.0))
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
            SheetTitleBar(
                title = if (showHindi) "शुरुआती स्टॉक (पहले से रखा माल)" else "Starting Stock",
                onDismiss = onDismiss
            )

            Text(
                text = if (showHindi) {
                    "यह खाता शुरू करने से पहले आपके पास कितना सोना और चांदी रखा था?"
                } else {
                    "How much Gold and Silver did you already have before starting this Khata?"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = goldGramsText,
                onValueChange = { goldGramsText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(if (showHindi) "सोना (ग्राम में)" else "Gold in grams (g)") },
                placeholder = { Text("e.g. 120") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("opening_gold_input")
            )

            OutlinedTextField(
                value = silverKgText,
                onValueChange = { silverKgText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(if (showHindi) "चांदी (किलो में)" else "Silver in kg") },
                placeholder = { Text("e.g. 5.5") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("opening_silver_input")
            )

            Button(
                onClick = {
                    val g = goldGramsText.toDoubleOrNull() ?: 0.0
                    val sGrams = (silverKgText.toDoubleOrNull() ?: 0.0) * 1000.0
                    onSave(g, sGrams)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_opening_button")
            ) {
                Text(
                    text = if (isSaving) {
                        if (showHindi) "सेव हो रहा है..." else "Saving..."
                    } else {
                        if (showHindi) "सेव करें" else "Save Starting Stock"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddObligationSheet(
    showHindi: Boolean,
    knownParties: List<String>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        partyName: String,
        metal: MetalType,
        direction: ObligationDirection,
        quantityGrams: Double,
        note: String
    ) -> Unit
) {
    val palette = LocalBullionPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var partyName by remember { mutableStateOf("") }
    var metal by remember { mutableStateOf(MetalType.SILVER) }
    var direction by remember { mutableStateOf(ObligationDirection.RECEIVABLE) }
    var useKg by remember { mutableStateOf(true) }
    var qtyText by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }

    val unit = if (useKg) WeightUnit.KG else WeightUnit.GRAMS
    val qtyGrams = BullionCalculations.toGrams(metal, qtyText.toDoubleOrNull() ?: 0.0, unit)
    val canSave = !isSaving && partyName.trim().isNotEmpty() && qtyGrams > 0.0
    val isReceive = direction == ObligationDirection.RECEIVABLE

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
            SheetTitleBar(
                title = if (showHindi) "पार्टी का लेना-देना जोड़ें" else "Add Party Lena / Dena",
                onDismiss = onDismiss
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isReceive,
                    onClick = { direction = ObligationDirection.RECEIVABLE },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(if (showHindi) "लेना है (Receive)" else "To Receive") }
                SegmentedButton(
                    selected = !isReceive,
                    onClick = { direction = ObligationDirection.PAYABLE },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(if (showHindi) "देना है (Give)" else "To Give") }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = metal == MetalType.GOLD,
                    onClick = {
                        metal = MetalType.GOLD
                        useKg = false
                        if (qtyText.isBlank() || qtyText == "1") qtyText = "10"
                    },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text(if (showHindi) "सोना (Gold)" else "Gold") }
                SegmentedButton(
                    selected = metal == MetalType.SILVER,
                    onClick = {
                        metal = MetalType.SILVER
                        useKg = true
                        if (qtyText.isBlank() || qtyText == "10") qtyText = "1"
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text(if (showHindi) "चांदी (Silver)" else "Silver") }
            }

            OutlinedTextField(
                value = partyName,
                onValueChange = { partyName = it.take(80) },
                label = { Text(if (showHindi) "पार्टी का नाम" else "Party / Person Name") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth()
            )
            if (knownParties.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(knownParties.take(8)) { p ->
                        FilterChip(
                            selected = partyName.equals(p, ignoreCase = true),
                            onClick = { partyName = p },
                            label = { Text(p) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = {
                        Text(
                            if (showHindi) "वजन (${if (useKg) "किग्रा" else "ग्राम"})"
                            else "Weight (${if (useKg) "kg" else "g"})"
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !useKg,
                    onClick = { useKg = false },
                    label = { Text(if (showHindi) "ग्राम" else "g") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = useKg,
                    onClick = { useKg = true },
                    label = { Text(if (showHindi) "किलो" else "kg") },
                    modifier = Modifier.height(48.dp)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(240) },
                label = { Text(if (showHindi) "नोट (जरूरी नहीं)" else "Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isReceive) {
                        if (showHindi) "यह ${partyName.ifBlank { "पार्टी" }} से आपको लेना है।"
                        else "You will receive this from ${partyName.ifBlank { "this party" }}."
                    } else {
                        if (showHindi) "यह ${partyName.ifBlank { "पार्टी" }} को आपको देना है।"
                        else "You need to give this to ${partyName.ifBlank { "this party" }}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            Button(
                onClick = {
                    onSubmit(
                        partyName.trim(),
                        metal,
                        direction,
                        qtyGrams,
                        note.trim()
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_obligation_button")
            ) {
                Text(
                    text = if (isSaving) {
                        if (showHindi) "सेव हो रहा है..." else "Saving..."
                    } else {
                        if (showHindi) "सेव करें" else "Save Entry"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SheetTitleBar(
    title: String,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close")
        }
    }
}

internal fun formatCleanNum(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
}
