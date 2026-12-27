package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BullionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before saving data.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user write." }
        }
        return uid
    }

    private fun userDoc(userId: String) = db.collection("users").document(userId)
    private fun settingsDoc(userId: String) = userDoc(userId).collection("profile").document("settings")
    private fun tradesCol(userId: String) = userDoc(userId).collection("trades")
    private fun partiesCol(userId: String) = userDoc(userId).collection("parties")
    private fun adjustmentsCol(userId: String) = userDoc(userId).collection("adjustments")
    private fun obligationsCol(userId: String) = userDoc(userId).collection("obligations")
    private fun rateHistoryCol(userId: String) = userDoc(userId).collection("rate_history")

    // --- Real-time Streams ---

    fun observeSettings(userId: String): Flow<VaultSettings> {
        val path = "users/$userId/profile/settings"
        return settingsDoc(userId).snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        VaultSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: VaultSettings()
                } else {
                    VaultSettings()
                }
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.GET, path)
                throw error
            }
    }

    fun observeTrades(userId: String): Flow<List<BullionTrade>> {
        val path = "users/$userId/trades"
        return tradesCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    BullionTrade::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeParties(userId: String): Flow<List<PartyAccount>> {
        val path = "users/$userId/parties"
        return partiesCol(userId)
            .orderBy("name", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    PartyAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeAdjustments(userId: String): Flow<List<StockAdjustment>> {
        val path = "users/$userId/adjustments"
        return adjustmentsCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    StockAdjustment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeObligations(userId: String): Flow<List<PartyObligation>> {
        val path = "users/$userId/obligations"
        return obligationsCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    PartyObligation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    fun observeRateHistory(userId: String): Flow<List<RateHistoryEntry>> {
        val path = "users/$userId/rate_history"
        return rateHistoryCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    RateHistoryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).reversed()
            }
            .catch { error ->
                logIfActiveUser(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    private fun logIfActiveUser(
        error: Throwable,
        userId: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        if (auth.currentUser?.uid == userId) {
            handleFirestoreError(firestoreError ?: error, operationType, path)
        }
    }

    // --- Settings Mutations ---

    suspend fun saveLiveRates(
        userId: String,
        currentSettings: VaultSettings,
        goldRatePer10g: Double,
        silverRatePer1kg: Double,
        note: String = ""
    ): Result<Unit> {
        val path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            require(goldRatePer10g in 0.0..100_000_000.0) { "Invalid gold rate" }
            require(silverRatePer1kg in 0.0..100_000_000.0) { "Invalid silver rate" }

            val docRef = settingsDoc(uid)
            val exists = docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    buildCreateSettingsPayload(
                        currentSettings.copy(
                            goldLiveRatePer10g = goldRatePer10g,
                            silverLiveRatePer1kg = silverRatePer1kg
                        ),
                        includeRateTimestamp = true
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "goldLiveRatePer10g" to goldRatePer10g,
                        "silverLiveRatePer1kg" to silverRatePer1kg,
                        "rateUpdatedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (goldRatePer10g > 0.0 && silverRatePer1kg > 0.0) {
                val historyMap = linkedMapOf<String, Any>(
                    "goldRatePer10g" to goldRatePer10g,
                    "silverRatePer1kg" to silverRatePer1kg,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                val trimmedNote = note.trim().take(120)
                if (trimmedNote.isNotEmpty()) historyMap["note"] = trimmedNote
                rateHistoryCol(uid).document().set(historyMap).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveOpeningAndThresholds(
        userId: String,
        currentSettings: VaultSettings,
        goldOpeningGrams: Double,
        goldOpeningAvgPer10g: Double,
        silverOpeningGrams: Double,
        silverOpeningAvgPer1kg: Double,
        goldLowStockGrams: Double,
        silverLowStockGrams: Double
    ): Result<Unit> {
        val path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            val docRef = settingsDoc(uid)
            val exists = docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    buildCreateSettingsPayload(
                        currentSettings.copy(
                            goldOpeningGrams = goldOpeningGrams.coerceAtLeast(0.0),
                            goldOpeningAvgPer10g = goldOpeningAvgPer10g.coerceAtLeast(0.0),
                            silverOpeningGrams = silverOpeningGrams.coerceAtLeast(0.0),
                            silverOpeningAvgPer1kg = silverOpeningAvgPer1kg.coerceAtLeast(0.0),
                            goldLowStockGrams = goldLowStockGrams.coerceAtLeast(0.0),
                            silverLowStockGrams = silverLowStockGrams.coerceAtLeast(0.0)
                        ),
                        includeRateTimestamp = currentSettings.goldLiveRatePer10g > 0 || currentSettings.silverLiveRatePer1kg > 0
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "goldOpeningGrams" to goldOpeningGrams.coerceAtLeast(0.0),
                        "goldOpeningAvgPer10g" to goldOpeningAvgPer10g.coerceAtLeast(0.0),
                        "silverOpeningGrams" to silverOpeningGrams.coerceAtLeast(0.0),
                        "silverOpeningAvgPer1kg" to silverOpeningAvgPer1kg.coerceAtLeast(0.0),
                        "goldLowStockGrams" to goldLowStockGrams.coerceAtLeast(0.0),
                        "silverLowStockGrams" to silverLowStockGrams.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun savePreferencesAndLinks(
        userId: String,
        currentSettings: VaultSettings,
        goldUnit: WeightUnit,
        silverUnit: WeightUnit,
        languageMode: LanguageMode,
        goldUrl: String,
        silverUrl: String
    ): Result<Unit> {
        val path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            val safeGoldUrl = goldUrl.trim().take(300)
            val safeSilverUrl = silverUrl.trim().take(300)
            val docRef = settingsDoc(uid)
            val exists = docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    buildCreateSettingsPayload(
                        currentSettings.copy(
                            goldUnit = goldUnit.name,
                            silverUnit = silverUnit.name,
                            languageMode = languageMode.name,
                            moneycontrolGoldUrl = safeGoldUrl,
                            moneycontrolSilverUrl = safeSilverUrl
                        ),
                        includeRateTimestamp = false
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "goldUnit" to goldUnit.name,
                        "silverUnit" to silverUnit.name,
                        "languageMode" to languageMode.name,
                        "moneycontrolGoldUrl" to safeGoldUrl,
                        "moneycontrolSilverUrl" to safeSilverUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun buildCreateSettingsPayload(
        settings: VaultSettings,
        includeRateTimestamp: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "goldLiveRatePer10g" to settings.goldLiveRatePer10g.coerceIn(0.0, 100_000_000.0),
            "silverLiveRatePer1kg" to settings.silverLiveRatePer1kg.coerceIn(0.0, 100_000_000.0),
            "goldOpeningGrams" to settings.goldOpeningGrams.coerceIn(0.0, 100_000_000.0),
            "goldOpeningAvgPer10g" to settings.goldOpeningAvgPer10g.coerceIn(0.0, 100_000_000.0),
            "silverOpeningGrams" to settings.silverOpeningGrams.coerceIn(0.0, 100_000_000.0),
            "silverOpeningAvgPer1kg" to settings.silverOpeningAvgPer1kg.coerceIn(0.0, 100_000_000.0),
            "goldLowStockGrams" to settings.goldLowStockGrams.coerceIn(0.0, 100_000_000.0),
            "silverLowStockGrams" to settings.silverLowStockGrams.coerceIn(0.0, 100_000_000.0),
            "goldUnit" to settings.goldUnitEnum.name,
            "silverUnit" to settings.silverUnitEnum.name,
            "languageMode" to settings.languageModeEnum.name,
            "moneycontrolGoldUrl" to settings.moneycontrolGoldUrl.trim().take(300),
            "moneycontrolSilverUrl" to settings.moneycontrolSilverUrl.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeRateTimestamp) {
            map["rateUpdatedAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    // --- Trades ---

    suspend fun addTrade(
        userId: String,
        metal: MetalType,
        side: TradeSide,
        quantityGrams: Double,
        ratePerUnit: Double,
        partyName: String,
        settlementStatus: SettlementStatus,
        note: String,
        tradeDateMillis: Long = System.currentTimeMillis(),
        paymentStatus: PaymentStatus = PaymentStatus.PAID,
        paymentDueMillis: Long = 0L,
        purityPct: Double = 99.9,
        invoiceNo: String = ""
    ): Result<BullionTrade> {
        val path = "users/$userId/trades"
        return try {
            val uid = requireUserId(userId)
            val cleanParty = partyName.trim().take(80)
            require(cleanParty.isNotEmpty()) { "Party name is required" }
            require(quantityGrams > 0.0 && quantityGrams <= 100_000_000.0) { "Enter a valid positive weight" }
            require(ratePerUnit > 0.0 && ratePerUnit <= 100_000_000.0) { "Enter a valid positive rate" }

            val safePurity = purityPct.coerceIn(0.1, 100.0)
            val safeInvoice = invoiceNo.trim().take(40).ifBlank { generateInvoiceNumber(tradeDateMillis) }
            val totalAmount = BullionCalculations.computeTradeValue(metal, quantityGrams, ratePerUnit)
            val docRef = tradesCol(uid).document()
            val payload = linkedMapOf<String, Any>(
                "metal" to metal.name,
                "side" to side.name,
                "quantityGrams" to quantityGrams,
                "ratePerUnit" to ratePerUnit,
                "totalAmountInr" to totalAmount,
                "partyName" to cleanParty,
                "settlementStatus" to settlementStatus.name,
                "tradeDateMillis" to tradeDateMillis.coerceIn(0L, 4_102_444_800_000L),
                "paymentStatus" to paymentStatus.name,
                "paymentDueMillis" to if (paymentStatus == PaymentStatus.PENDING) paymentDueMillis.coerceIn(0L, 4_102_444_800_000L) else 0L,
                "purityPct" to safePurity,
                "invoiceNo" to safeInvoice,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNote = note.trim().take(240)
            if (cleanNote.isNotEmpty()) payload["note"] = cleanNote

            docRef.set(payload).await()
            Result.success(
                BullionTrade(
                    id = docRef.id,
                    metal = metal.name,
                    side = side.name,
                    quantityGrams = quantityGrams,
                    ratePerUnit = ratePerUnit,
                    totalAmountInr = totalAmount,
                    partyName = cleanParty,
                    settlementStatus = settlementStatus.name,
                    tradeDateMillis = tradeDateMillis,
                    paymentStatus = paymentStatus.name,
                    paymentDueMillis = if (paymentStatus == PaymentStatus.PENDING) paymentDueMillis else 0L,
                    purityPct = safePurity,
                    invoiceNo = safeInvoice,
                    note = cleanNote
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveParty(
        userId: String,
        name: String,
        partyType: PartyType,
        phone: String,
        address: String,
        note: String,
        existingId: String? = null
    ): Result<Unit> {
        val path = "users/$userId/parties"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Party name is required" }

            val cleanPhone = phone.trim().take(20)
            val cleanAddress = address.trim().take(160)
            val cleanNote = note.trim().take(200)

            if (!existingId.isNullOrBlank()) {
                partiesCol(uid).document(existingId).update(
                    mapOf(
                        "name" to cleanName,
                        "partyType" to partyType.name,
                        "phone" to cleanPhone,
                        "address" to cleanAddress,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = linkedMapOf<String, Any>(
                    "name" to cleanName,
                    "partyType" to partyType.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone.isNotEmpty()) payload["phone"] = cleanPhone
                if (cleanAddress.isNotEmpty()) payload["address"] = cleanAddress
                if (cleanNote.isNotEmpty()) payload["note"] = cleanNote
                partiesCol(uid).document().set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteParty(userId: String, partyId: String): Result<Unit> {
        val path = "users/$userId/parties/$partyId"
        return try {
            val uid = requireUserId(userId)
            partiesCol(uid).document(partyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun generateInvoiceNumber(millis: Long): String {
        val day = java.text.SimpleDateFormat("yyMMdd", java.util.Locale.US).format(java.util.Date(millis))
        val suffix = ((millis / 100L) % 10000L).toString().padStart(4, '0')
        return "BK-$day-$suffix"
    }

    suspend fun updateTradeSettlement(
        userId: String,
        tradeId: String,
        status: SettlementStatus
    ): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Missing trade ID" }
            tradesCol(uid).document(tradeId).update(
                mapOf(
                    "settlementStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTradePaymentStatus(
        userId: String,
        tradeId: String,
        status: PaymentStatus,
        dueMillis: Long = 0L
    ): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Missing trade ID" }
            val fields = if (status == PaymentStatus.PAID) {
                mapOf(
                    "paymentStatus" to status.name,
                    "paymentDueMillis" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "paymentStatus" to status.name,
                    "paymentDueMillis" to dueMillis.coerceIn(0L, 4_102_444_800_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            tradesCol(uid).document(tradeId).update(fields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrade(userId: String, tradeId: String): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            tradesCol(uid).document(tradeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Stock Adjustments ---

    suspend fun recordStockAdjustment(
        userId: String,
        currentSettings: VaultSettings,
        metal: MetalType,
        type: AdjustmentType,
        deltaOrNewOpeningGrams: Double,
        reason: String
    ): Result<Unit> {
        val path = "users/$userId/adjustments"
        return try {
            val uid = requireUserId(userId)
            val cleanReason = reason.trim().take(200)
            require(cleanReason.isNotEmpty()) { "Reason is required" }

            val deltaToLog = if (type == AdjustmentType.OPENING_UPDATE) {
                val oldOpening = if (metal == MetalType.GOLD) currentSettings.goldOpeningGrams else currentSettings.silverOpeningGrams
                val newOpening = deltaOrNewOpeningGrams.coerceAtLeast(0.0)
                val diff = newOpening - oldOpening
                saveOpeningAndThresholds(
                    userId = uid,
                    currentSettings = currentSettings,
                    goldOpeningGrams = if (metal == MetalType.GOLD) newOpening else currentSettings.goldOpeningGrams,
                    goldOpeningAvgPer10g = currentSettings.goldOpeningAvgPer10g,
                    silverOpeningGrams = if (metal == MetalType.SILVER) newOpening else currentSettings.silverOpeningGrams,
                    silverOpeningAvgPer1kg = currentSettings.silverOpeningAvgPer1kg,
                    goldLowStockGrams = currentSettings.goldLowStockGrams,
                    silverLowStockGrams = currentSettings.silverLowStockGrams
                ).getOrThrow()
                if (diff == 0.0) return Result.success(Unit) else diff
            } else {
                require(deltaOrNewOpeningGrams != 0.0 && deltaOrNewOpeningGrams in -100_000_000.0..100_000_000.0) {
                    "Adjustment quantity cannot be zero"
                }
                deltaOrNewOpeningGrams
            }

            adjustmentsCol(uid).document().set(
                mapOf(
                    "metal" to metal.name,
                    "adjustmentType" to type.name,
                    "deltaGrams" to deltaToLog,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAdjustment(userId: String, adjustmentId: String): Result<Unit> {
        val path = "users/$userId/adjustments/$adjustmentId"
        return try {
            val uid = requireUserId(userId)
            adjustmentsCol(uid).document(adjustmentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Party Obligations ---

    suspend fun addObligation(
        userId: String,
        partyName: String,
        metal: MetalType,
        direction: ObligationDirection,
        quantityGrams: Double,
        ratePerUnit: Double,
        note: String
    ): Result<Unit> {
        val path = "users/$userId/obligations"
        return try {
            val uid = requireUserId(userId)
            val cleanParty = partyName.trim().take(80)
            require(cleanParty.isNotEmpty()) { "Party name is required" }
            require(quantityGrams > 0.0 && quantityGrams <= 100_000_000.0) { "Enter a valid positive weight" }

            val payload = linkedMapOf<String, Any>(
                "partyName" to cleanParty,
                "metal" to metal.name,
                "direction" to direction.name,
                "quantityGrams" to quantityGrams,
                "status" to ObligationStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (ratePerUnit >= 0.0 && ratePerUnit <= 100_000_000.0) {
                payload["ratePerUnit"] = ratePerUnit
            }
            val cleanNote = note.trim().take(240)
            if (cleanNote.isNotEmpty()) payload["note"] = cleanNote

            obligationsCol(uid).document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun settleObligation(userId: String, obligationId: String): Result<Unit> {
        val path = "users/$userId/obligations/$obligationId"
        return try {
            val uid = requireUserId(userId)
            obligationsCol(uid).document(obligationId).update(
                mapOf(
                    "status" to ObligationStatus.SETTLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteObligation(userId: String, obligationId: String): Result<Unit> {
        val path = "users/$userId/obligations/$obligationId"
        return try {
            val uid = requireUserId(userId)
            obligationsCol(uid).document(obligationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
