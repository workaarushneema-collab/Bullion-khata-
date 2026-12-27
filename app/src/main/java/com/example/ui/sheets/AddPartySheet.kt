package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PartyAccount
import com.example.data.PartyType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPartySheet(
    existingParty: PartyAccount? = null,
    showHindi: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        partyType: PartyType,
        phone: String,
        address: String,
        note: String,
        existingId: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existingParty?.id) { mutableStateOf(existingParty?.name ?: "") }
    var partyType by remember(existingParty?.id) { mutableStateOf(existingParty?.typeEnum ?: PartyType.JEWELER) }
    var phone by remember(existingParty?.id) { mutableStateOf(existingParty?.phone ?: "") }
    var address by remember(existingParty?.id) { mutableStateOf(existingParty?.address ?: "") }
    var note by remember(existingParty?.id) { mutableStateOf(existingParty?.note ?: "") }

    val canSave = !isSaving && name.trim().isNotEmpty()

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
                Text(
                    text = if (existingParty == null) {
                        if (showHindi) "नई पार्टी जोड़ें" else "Add New Party"
                    } else {
                        if (showHindi) "पार्टी अपडेट करें" else "Edit Party"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text(if (showHindi) "पार्टी / फर्म का नाम *" else "Party / Business Name *") },
                placeholder = { Text("e.g. Shree Mahavir Bullion") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (showHindi) "पार्टी का प्रकार" else "Party Type",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PartyType.entries.forEachIndexed { idx, option ->
                        SegmentedButton(
                            selected = partyType == option,
                            onClick = { partyType = option },
                            shape = SegmentedButtonDefaults.itemShape(idx, PartyType.entries.size),
                            modifier = Modifier.testTag("party_type_${option.name.lowercase()}")
                        ) {
                            Text(
                                text = if (showHindi) option.labelHi.substringBefore(" ") else option.labelEn,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(20) },
                label = { Text(if (showHindi) "मोबाइल / WhatsApp नंबर" else "Phone / WhatsApp Number") },
                placeholder = { Text("e.g. 9876543210") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party_phone_input")
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it.take(160) },
                label = { Text(if (showHindi) "शहर / पता (बिल पर दिखेगा)" else "City / Address (for invoices)") },
                placeholder = { Text("e.g. Zaveri Bazaar, Mumbai") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("party_address_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text(if (showHindi) "नोट (जरूरी नहीं)" else "Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        partyType,
                        phone.trim(),
                        address.trim(),
                        note.trim(),
                        existingParty?.id
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_party_button")
            ) {
                Text(
                    text = if (isSaving) {
                        if (showHindi) "सेव हो रहा है..." else "Saving..."
                    } else {
                        if (showHindi) "पार्टी सेव करें" else "Save Party"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
