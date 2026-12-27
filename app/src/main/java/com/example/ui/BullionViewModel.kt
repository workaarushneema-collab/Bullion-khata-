package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BullionCalculations
import com.example.data.BullionRepository
import com.example.data.BullionTrade
import com.example.data.MetalType
import com.example.data.ObligationDirection
import com.example.data.PartyAccount
import com.example.data.PartyObligation
import com.example.data.PartyType
import com.example.data.PaymentStatus
import com.example.data.PortfolioSummary
import com.example.data.SettlementStatus
import com.example.data.StockAdjustment
import com.example.data.TradeSide
import com.example.data.VaultSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BullionUiState {
    data object Loading : BullionUiState
    data class Success(
        val settings: VaultSettings,
        val trades: List<BullionTrade>,
        val parties: List<PartyAccount>,
        val adjustments: List<StockAdjustment>,
        val obligations: List<PartyObligation>,
        val portfolio: PortfolioSummary
    ) : BullionUiState
    data class Error(val message: String) : BullionUiState
}

class BullionViewModel(
    private val repository: BullionRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<BullionUiState> = combine(
        repository.observeSettings(currentUserId),
        repository.observeTrades(currentUserId),
        repository.observeParties(currentUserId),
        repository.observeAdjustments(currentUserId),
        repository.observeObligations(currentUserId)
    ) { settings, trades, parties, adjustments, obligations ->
        val portfolio = BullionCalculations.computePortfolio(
            settings = settings,
            trades = trades,
            adjustments = adjustments,
            obligations = obligations
        )
        BullionUiState.Success(
            settings = settings,
            trades = trades,
            parties = parties,
            adjustments = adjustments,
            obligations = obligations,
            portfolio = portfolio
        ) as BullionUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing Khata state", rootError)
            emit(BullionUiState.Error(rootError.localizedMessage ?: "Failed to load Khata."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = BullionUiState.Loading
        )

    private fun currentSettingsOrDefault(): VaultSettings =
        (uiState.value as? BullionUiState.Success)?.settings ?: VaultSettings()

    fun saveStartingStock(
        goldOpeningGrams: Double,
        silverOpeningGrams: Double,
        onSuccess: () -> Unit = {}
    ) {
        val current = currentSettingsOrDefault()
        launchMutation(successMessage = "Starting stock saved") {
            repository.saveOpeningAndThresholds(
                userId = currentUserId,
                currentSettings = current,
                goldOpeningGrams = goldOpeningGrams,
                goldOpeningAvgPer10g = current.goldOpeningAvgPer10g,
                silverOpeningGrams = silverOpeningGrams,
                silverOpeningAvgPer1kg = current.silverOpeningAvgPer1kg,
                goldLowStockGrams = current.goldLowStockGrams,
                silverLowStockGrams = current.silverLowStockGrams
            ).also { if (it.isSuccess) onSuccess() }
        }
    }

    fun addParty(
        name: String,
        partyType: PartyType,
        phone: String,
        address: String,
        note: String,
        existingId: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        val msg = if (existingId.isNullOrBlank()) "Party added" else "Party updated"
        launchMutation(successMessage = msg) {
            repository.saveParty(
                userId = currentUserId,
                name = name,
                partyType = partyType,
                phone = phone,
                address = address,
                note = note,
                existingId = existingId
            ).also { if (it.isSuccess) onSuccess() }
        }
    }

    fun deleteParty(partyId: String) {
        launchMutation(successMessage = "Party removed") {
            repository.deleteParty(currentUserId, partyId)
        }
    }

    fun addTrade(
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
        onSuccess: (BullionTrade) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = repository.addTrade(
                    userId = currentUserId,
                    metal = metal,
                    side = side,
                    quantityGrams = quantityGrams,
                    ratePerUnit = ratePerUnit,
                    partyName = partyName,
                    settlementStatus = settlementStatus,
                    note = note,
                    tradeDateMillis = tradeDateMillis,
                    paymentStatus = paymentStatus,
                    paymentDueMillis = paymentDueMillis,
                    purityPct = purityPct
                )
                result.onSuccess { created ->
                    _events.tryEmit(if (side == TradeSide.BUY) "Purchase saved" else "Sale saved")
                    onSuccess(created)
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not save trade.")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun settleTrade(tradeId: String) {
        launchMutation(successMessage = "Metal marked done") {
            repository.updateTradeSettlement(currentUserId, tradeId, SettlementStatus.SETTLED)
        }
    }

    fun markPaymentPaid(tradeId: String) {
        launchMutation(successMessage = "Payment marked paid") {
            repository.updateTradePaymentStatus(
                userId = currentUserId,
                tradeId = tradeId,
                status = PaymentStatus.PAID
            )
        }
    }

    fun deleteTrade(tradeId: String) {
        launchMutation(successMessage = "Entry deleted") {
            repository.deleteTrade(currentUserId, tradeId)
        }
    }

    fun addObligation(
        partyName: String,
        metal: MetalType,
        direction: ObligationDirection,
        quantityGrams: Double,
        note: String,
        onSuccess: () -> Unit = {}
    ) {
        launchMutation(successMessage = "Party entry saved") {
            repository.addObligation(
                userId = currentUserId,
                partyName = partyName,
                metal = metal,
                direction = direction,
                quantityGrams = quantityGrams,
                ratePerUnit = 0.0,
                note = note
            ).also { if (it.isSuccess) onSuccess() }
        }
    }

    fun settleObligation(obligationId: String) {
        launchMutation(successMessage = "Marked settled") {
            repository.settleObligation(currentUserId, obligationId)
        }
    }

    fun deleteObligation(obligationId: String) {
        launchMutation(successMessage = "Party entry deleted") {
            repository.deleteObligation(currentUserId, obligationId)
        }
    }

    private fun launchMutation(successMessage: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = block()
                if (result.isSuccess) {
                    if (successMessage != null) _events.tryEmit(successMessage)
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Could not save. Please try again."
                    _events.tryEmit(msg)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    private companion object {
        const val TAG = "BullionKhataVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
