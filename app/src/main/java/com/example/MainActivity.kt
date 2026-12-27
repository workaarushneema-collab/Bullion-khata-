package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.BullionRepository
import com.example.data.BullionTrade
import com.example.data.PartyAccount
import com.example.data.PartySummary
import com.example.data.TradeSide
import com.example.ui.BullionUiState
import com.example.ui.BullionViewModel
import com.example.ui.screens.PartyLedgerSheet
import com.example.ui.screens.SimpleKhataScreen
import com.example.ui.screens.SimpleKhataSignInCard
import com.example.ui.sheets.AddObligationSheet
import com.example.ui.sheets.AddPartySheet
import com.example.ui.sheets.AddTradeSheet
import com.example.ui.sheets.InvoiceBillSheet
import com.example.ui.sheets.StartingStockSheet
import com.example.ui.theme.BullionKhataTheme
import com.example.ui.theme.HindiFontFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BullionKhataTheme {
                KhataAppRoot()
            }
        }
    }
}

@Composable
private fun KhataAppRoot() {
    val snackbarHostState = remember { SnackbarHostState() }
    var showHindi by remember { mutableStateOf(false) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        // Zero Firestore access while signed out
        KhataScaffold(
            showHindi = showHindi,
            isSignedIn = false,
            snackbarHostState = snackbarHostState,
            onToggleLanguage = { showHindi = !showHindi },
            onSignOutClick = {}
        ) {
            SimpleKhataSignInCard(
                showHindi = showHindi,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            val vm: BullionViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        BullionViewModel(BullionRepository(db), user.uid)
                    }
                }
            )
            SignedInKhataHost(
                viewModel = vm,
                showHindi = showHindi,
                snackbarHostState = snackbarHostState,
                onToggleLanguage = { showHindi = !showHindi }
            )
        }
    }
}

@Composable
private fun SignedInKhataHost(
    viewModel: BullionViewModel,
    showHindi: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleLanguage: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var tradeSheetSide by remember { mutableStateOf<TradeSide?>(null) }
    var tradeInitialPartyName by remember { mutableStateOf("") }
    var showStartingStockSheet by remember { mutableStateOf(false) }
    var showAddObligationSheet by remember { mutableStateOf(false) }
    var showAddPartySheet by remember { mutableStateOf(false) }
    var editingParty by remember { mutableStateOf<PartyAccount?>(null) }
    var invoiceTrade by remember { mutableStateOf<BullionTrade?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var selectedPartyName by remember { mutableStateOf<String?>(null) }

    val successState = uiState as? BullionUiState.Success

    KhataScaffold(
        showHindi = showHindi,
        isSignedIn = true,
        snackbarHostState = snackbarHostState,
        onToggleLanguage = onToggleLanguage,
        onSignOutClick = { showSignOutDialog = true }
    ) {
        when (val current = uiState) {
            is BullionUiState.Loading -> Box(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Text(
                        text = if (showHindi) "खाता खुल रहा है..." else "Opening your Khata...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is BullionUiState.Error -> Box(Modifier.fillMaxSize()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (showHindi) "खाता खुल नहीं पाया" else "Could not open Khata",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            is BullionUiState.Success -> SimpleKhataScreen(
                state = current,
                showHindi = showHindi,
                onOpenBuyEntry = {
                    tradeInitialPartyName = ""
                    tradeSheetSide = TradeSide.BUY
                },
                onOpenSellEntry = {
                    tradeInitialPartyName = ""
                    tradeSheetSide = TradeSide.SELL
                },
                onOpenStartingStock = { showStartingStockSheet = true },
                onOpenAddParty = {
                    editingParty = null
                    showAddPartySheet = true
                },
                onOpenAddPartyDue = { showAddObligationSheet = true },
                onOpenInvoice = { trade -> invoiceTrade = trade },
                onSettleTrade = { viewModel.settleTrade(it) },
                onMarkPaymentPaid = { viewModel.markPaymentPaid(it) },
                onDeleteTrade = { viewModel.deleteTrade(it) },
                onSettleObligation = { viewModel.settleObligation(it) },
                onDeleteObligation = { viewModel.deleteObligation(it) },
                onOpenPartyLedger = { name -> selectedPartyName = name }
            )
        }
    }

    if (successState != null) {
        val knownParties = remember(successState.parties, successState.portfolio.partySummaries) {
            (successState.parties.map { it.name } + successState.portfolio.partySummaries.map { it.partyName })
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
        }

        selectedPartyName?.let { name ->
            val partyAccount = successState.parties.firstOrNull {
                it.name.equals(name, ignoreCase = true)
            }
            val party = successState.portfolio.partySummaries.firstOrNull {
                it.partyName.equals(name, ignoreCase = true)
            } ?: partyAccount?.let { acc ->
                PartySummary.empty(acc.name)
            }
            if (party != null) {
                PartyLedgerSheet(
                    party = party,
                    partyAccount = partyAccount,
                    allTrades = successState.trades,
                    allObligations = successState.obligations,
                    showHindi = showHindi,
                    onDismiss = { selectedPartyName = null },
                    onAddCredit = {
                        tradeInitialPartyName = party.partyName
                        tradeSheetSide = TradeSide.BUY
                    },
                    onAddDebit = {
                        tradeInitialPartyName = party.partyName
                        tradeSheetSide = TradeSide.SELL
                    },
                    onEditParty = {
                        editingParty = partyAccount ?: PartyAccount(name = party.partyName)
                        showAddPartySheet = true
                    },
                    onOpenInvoice = { trade -> invoiceTrade = trade },
                    onMarkMetalDone = { viewModel.settleTrade(it) },
                    onMarkPaymentPaid = { viewModel.markPaymentPaid(it) },
                    onMarkObligationDone = { viewModel.settleObligation(it) }
                )
            } else {
                selectedPartyName = null
            }
        }

        tradeSheetSide?.let { initialSide ->
            AddTradeSheet(
                initialSide = initialSide,
                initialPartyName = tradeInitialPartyName,
                showHindi = showHindi,
                knownParties = knownParties,
                isSaving = isSaving,
                onDismiss = {
                    tradeSheetSide = null
                    tradeInitialPartyName = ""
                },
                onSubmit = { metal, side, grams, rate, party, status, note, tradeDateMillis, paymentStatus, paymentDueMillis, purityPct ->
                    viewModel.addTrade(
                        metal = metal,
                        side = side,
                        quantityGrams = grams,
                        ratePerUnit = rate,
                        partyName = party,
                        settlementStatus = status,
                        note = note,
                        tradeDateMillis = tradeDateMillis,
                        paymentStatus = paymentStatus,
                        paymentDueMillis = paymentDueMillis,
                        purityPct = purityPct
                    ) { createdTrade ->
                        tradeSheetSide = null
                        tradeInitialPartyName = ""
                        invoiceTrade = createdTrade
                    }
                }
            )
        }

        if (showAddPartySheet) {
            AddPartySheet(
                existingParty = editingParty,
                showHindi = showHindi,
                isSaving = isSaving,
                onDismiss = {
                    showAddPartySheet = false
                    editingParty = null
                },
                onSave = { name, type, phone, address, note, existingId ->
                    viewModel.addParty(
                        name = name,
                        partyType = type,
                        phone = phone,
                        address = address,
                        note = note,
                        existingId = existingId
                    ) {
                        showAddPartySheet = false
                        editingParty = null
                    }
                }
            )
        }

        invoiceTrade?.let { trade ->
            val matchingParty = successState.parties.firstOrNull {
                it.name.equals(trade.partyName, ignoreCase = true)
            }
            InvoiceBillSheet(
                trade = trade,
                party = matchingParty,
                showHindi = showHindi,
                onDismiss = { invoiceTrade = null }
            )
        }

        if (showStartingStockSheet) {
            StartingStockSheet(
                settings = successState.settings,
                showHindi = showHindi,
                isSaving = isSaving,
                onDismiss = { showStartingStockSheet = false },
                onSave = { goldGrams, silverGrams ->
                    viewModel.saveStartingStock(goldGrams, silverGrams) {
                        showStartingStockSheet = false
                    }
                }
            )
        }

        if (showAddObligationSheet) {
            AddObligationSheet(
                showHindi = showHindi,
                knownParties = knownParties,
                isSaving = isSaving,
                onDismiss = { showAddObligationSheet = false },
                onSubmit = { party, metal, direction, grams, note ->
                    viewModel.addObligation(party, metal, direction, grams, note) {
                        showAddObligationSheet = false
                    }
                }
            )
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = {
                Text(
                    text = if (showHindi) "साइन आउट करें?" else "Sign out?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (showHindi) {
                        "आपका पूरा खाता सुरक्षित सेव है। कभी भी वापस साइन इन कर सकते हैं।"
                    } else {
                        "Your Khata entries are safely saved. You can sign back in anytime."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOut(credentialManager, scope)
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(if (showHindi) "हाँ, साइन आउट" else "Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(if (showHindi) "नहीं" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataScaffold(
    showHindi: Boolean,
    isSignedIn: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleLanguage: () -> Unit,
    onSignOutClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Column {
                        Text(
                            text = if (showHindi) "सोना-चांदी खाता" else "BullionKhata",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = if (showHindi) HindiFontFamily else MaterialTheme.typography.titleLarge.fontFamily
                            ),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (showHindi) "आसान बही-खाता" else "Simple Gold & Silver Khata",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindiFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .padding(end = if (isSignedIn) 4.dp else 10.dp)
                            .testTag("language_toggle_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (showHindi) "English" else "हिन्दी",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = HindiFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isSignedIn) {
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("topbar_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            content()
        }
    }
}
