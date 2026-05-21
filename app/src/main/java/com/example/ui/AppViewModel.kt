package com.example.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Account
import com.example.data.model.Debt
import com.example.data.model.MpesaConfig
import com.example.data.model.Transaction
import com.example.data.repository.AppRepository
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository.getInstance(application)

    // Raw Flows from Repository with resilient catch operators
    val accounts: StateFlow<List<Account>> = repository.allAccounts
        .catch { err -> 
            Log.e("AppViewModel", "Error loading accounts from Room database", err)
            emit(emptyList()) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<Debt>> = repository.allDebts
        .catch { err -> 
            Log.e("AppViewModel", "Error loading debts from Room database", err)
            emit(emptyList()) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<Transaction>> = repository.allTransactions
        .catch { err -> 
            Log.e("AppViewModel", "Error loading transactions from Room database", err)
            emit(emptyList()) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mpesaConfig: StateFlow<MpesaConfig?> = repository.mpesaConfigFlow
        .catch { err -> 
            Log.e("AppViewModel", "Error loading M-pesa config from Room database", err)
            emit(null) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // UI interactive states
    var selectedAccountId by mutableStateOf("CON")
        private set

    var showDepositDialog by mutableStateOf(false)
    var showSendMoneyDialog by mutableStateOf(false)
    var showPayBillDialog by mutableStateOf(false)
    var showBuyGoodsDialog by mutableStateOf(false)
    var showMoveFundsDialog by mutableStateOf(false)
    var showSettingsDialog by mutableStateOf(false)
    var showCustomSubaccountsDialog by mutableStateOf(false)

    // PIN validation overlay state
    var showPinOverlay by mutableStateOf(false)
    var pinOverlayTitle by mutableStateOf("")
    var pinOverlayAmount by mutableStateOf("")
    var pinEnteredValue by mutableStateOf("")
    
    // Status and operation messages
    var snackbarMessage by mutableStateOf<String?>(null)
    var isOperating by mutableStateOf(false)

    // Callback action holder after PIN validation
    private var onPinSuccessCallback: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            try {
                repository.initializeDefaults()
            } catch (e: Exception) {
                Log.e("AppViewModel", "Error initializing Room defaults, attempting database delete and repair", e)
                try {
                    application.deleteDatabase("consolidated_fund_database")
                    repository.initializeDefaults()
                } catch (ex: Exception) {
                    Log.e("AppViewModel", "Critical database recreation failure", ex)
                }
            }
        }
    }

    fun selectAccount(id: String) {
        selectedAccountId = id
    }

    fun showSnackbar(message: String) {
        snackbarMessage = message
    }

    fun clearSnackbar() {
        snackbarMessage = null
    }

    // Trigger STK Push / Sim Deposit
    fun initiateDeposit(amount: Double, sourceName: String, phone: String) {
        if (amount <= 0.0) {
            showSnackbar("Please enter a valid amount greater than 0")
            return
        }
        if (phone.isBlank()) {
            showSnackbar("Please enter a M-Pesa phone number")
            return
        }

        viewModelScope.launch {
            isOperating = true
            // Check if user has real API configured and wants to trigger real STK push
            val config = mpesaConfig.value
            val hasRealApi = config != null && config.consumerKey.isNotBlank() && config.consumerSecret.isNotBlank()

            if (hasRealApi) {
                showSnackbar("Triggering real M-Pesa STK Push to $phone...")
                val result = repository.triggerRealStkPush(amount, phone, "CON DEP")
                result.onSuccess { successMsg ->
                    showSnackbar(successMsg)
                    // Add real allocation upon successful PIN verification mock/notification or immediately in our ledger
                    repository.receiveConsolidatedDeposit(amount, sourceName)
                }.onFailure { err ->
                    showSnackbar("Real M-PESA API Error: ${err.message}. Running in simulation mode instead.")
                    // Fallback to simulation PIN
                    triggerSimulatedPinPrompt("Deposit Deposit KSh $amount to Consolidated Fund", amount) {
                        viewModelScope.launch {
                            repository.receiveConsolidatedDeposit(amount, sourceName)
                            showSnackbar("Simulated M-Pesa Deposit of KSh $amount Complete!")
                        }
                    }
                }
            } else {
                // Fully simulated PIN screen
                triggerSimulatedPinPrompt("Deposit KSh $amount to Consolidated Fund", amount) {
                    viewModelScope.launch {
                        repository.receiveConsolidatedDeposit(amount, sourceName)
                        showSnackbar("Simulated KSh $amount allocated: SFI 20%, REC 50%, DEV 10%, SOC 20%")
                    }
                }
            }
            isOperating = false
            showDepositDialog = false
        }
    }

    // Trigger Mpesa Spending within subaccounts e.g. Send Money, Paybill, Till
    fun initiateMpesaSpend(
        accountId: String,
        type: String, // "SEND_MONEY", "PAY_BILL", "BUY_GOODS"
        amount: Double,
        recipient: String,
        accountNo: String? = null,
        description: String
    ) {
        val acc = accounts.value.find { it.id == accountId }
        if (acc == null) {
            showSnackbar("Account not found")
            return
        }
        if (acc.balance < amount) {
            showSnackbar("Insufficient funds in ${acc.name}. Current: KSh ${acc.balance}")
            return
        }

        val actionLabel = when (type) {
            "SEND_MONEY" -> "Send KSh $amount to $recipient"
            "PAY_BILL" -> "Pay KSh $amount to Paybill $recipient"
            "BUY_GOODS" -> "Buy Goods KSh $amount to Till $recipient"
            else -> "M-Pesa Spend KSh $amount"
        }

        triggerSimulatedPinPrompt(actionLabel, amount) {
            viewModelScope.launch {
                val ref = repository.performMpesaSpend(accountId, type, amount, recipient, accountNo, description)
                if (ref != null) {
                    showSnackbar("Transaction successful! Ref: $ref. Deducted KSh $amount from ${acc.name}")
                } else {
                    showSnackbar("Failed to perform transaction. Please check balance.")
                }
            }
        }

        // Hide dialogues
        showSendMoneyDialog = false
        showPayBillDialog = false
        showBuyGoodsDialog = false
    }

    // Transfer money across subaccounts and record as debt
    fun moveFundsAsDebt(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        reason: String
    ) {
        if (fromAccountId == toAccountId) {
            showSnackbar("Lender and Borrower accounts cannot be the same!")
            return
        }
        if (amount <= 0.0) {
            showSnackbar("Amount must be greater than 0")
            return
        }

        val lender = accounts.value.find { it.id == fromAccountId }
        val borrower = accounts.value.find { it.id == toAccountId }
        if (lender == null || borrower == null) {
            showSnackbar("Accounts not found")
            return
        }

        if (lender.balance < amount) {
            showSnackbar("Insufficient funds in ${lender.name} (Available: KSh ${lender.balance}) to lend.")
            return
        }

        viewModelScope.launch {
            val success = repository.moveFundsAndCreateDebt(fromAccountId, toAccountId, amount, reason)
            if (success) {
                showSnackbar("Transferred KSh $amount to ${borrower.name}. ${borrower.name} owes ${lender.name}. Automatic repayment scheduled on next allocation.")
                showMoveFundsDialog = false
            } else {
                showSnackbar("Error executing inter-account transfer.")
            }
        }
    }

    // Save developer settings
    fun updateMpesaConfig(
        consumerKey: String,
        consumerSecret: String,
        passkey: String,
        shortcode: String,
        phone: String,
        isSandbox: Boolean
    ) {
        viewModelScope.launch {
            repository.saveMpesaConfig(
                MpesaConfig(
                    consumerKey = consumerKey,
                    consumerSecret = consumerSecret,
                    passkey = passkey,
                    shortcode = shortcode,
                    phoneNumber = phone,
                    isSandbox = isSandbox
                )
            )
            showSnackbar("M-Pesa credentials saved successfully!")
            showSettingsDialog = false
        }
    }

    // Subaccount dynamic allocation adjustments and CRUD operations
    fun addCustomSubaccount(name: String, percentage: Double) {
        if (name.isBlank()) {
            showSnackbar("Please enter a valid subaccount name")
            return
        }
        if (percentage < 0.0 || percentage > 100.0) {
            showSnackbar("Allocation percentage must be between 0% and 100%")
            return
        }
        viewModelScope.launch {
            repository.addSubaccount(name, percentage)
            showSnackbar("Subaccount '$name' ($percentage%) created successfully!")
        }
    }

    fun modifySubaccount(id: String, name: String, percentage: Double) {
        if (name.isBlank()) {
            showSnackbar("Please enter a valid name")
            return
        }
        if (percentage < 0.0 || percentage > 100.0) {
            showSnackbar("Allocation percentage must be between 0% and 100%")
            return
        }
        viewModelScope.launch {
            repository.updateSubaccount(id, name, percentage)
            showSnackbar("Subaccount '$name' updated!")
        }
    }

    fun removeSubaccount(id: String) {
        if (id == "CON") {
            showSnackbar("Cannot delete Consolidated Fund!")
            return
        }
        viewModelScope.launch {
            repository.deleteSubaccount(id)
            showSnackbar("Subaccount deleted.")
            if (selectedAccountId == id) {
                selectedAccountId = "CON"
            }
        }
    }

    // Helper to start SIM Toolkit PIN Overlay
    private fun triggerSimulatedPinPrompt(title: String, amount: Double, onSuccess: () -> Unit) {
        pinOverlayTitle = title
        pinOverlayAmount = "KSh " + String.format(Locale.getDefault(), "%.2f", amount)
        pinEnteredValue = ""
        onPinSuccessCallback = onSuccess
        showPinOverlay = true
    }

    fun submitSimulatedPin() {
        if (pinEnteredValue.length == 4) {
            showPinOverlay = false
            onPinSuccessCallback?.invoke()
            onPinSuccessCallback = null
        } else {
            showSnackbar("Please enter a valid 4-digit M-Pesa PIN")
        }
    }
}
