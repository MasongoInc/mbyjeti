package com.example.data.repository

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.api.DarajaApi
import com.example.data.api.StkPushRequest
import com.example.data.dao.AppDao
import com.example.data.database.AppDatabase
import com.example.data.model.Account
import com.example.data.model.Debt
import com.example.data.model.MpesaConfig
import com.example.data.model.Transaction
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AppRepository private constructor(
    private val appDao: AppDao
) {
    val allAccounts: Flow<List<Account>> = appDao.getAllAccounts()
    val allDebts: Flow<List<Debt>> = appDao.getAllDebts()
    val allTransactions: Flow<List<Transaction>> = appDao.getAllTransactions()
    val mpesaConfigFlow: Flow<MpesaConfig?> = appDao.getMpesaConfigFlow()

    companion object {
        @Volatile
        private var INSTANCE: AppRepository? = null

        fun getInstance(context: Context): AppRepository {
            return INSTANCE ?: synchronized(this) {
                val db = AppDatabase.getDatabase(context)
                val repo = AppRepository(db.appDao())
                INSTANCE = repo
                repo
            }
        }
    }

    // Initialize database default accounts and settings
    suspend fun initializeDefaults() = withContext(Dispatchers.IO) {
        try {
            val existingAccounts = allAccounts.firstOrNull() ?: emptyList()
            if (existingAccounts.isEmpty()) {
                val defaults = listOf(
                    Account("CON", "Consolidated Fund", 0.0, 100.0),
                    Account("SFI", "Saving for Investment", 0.0, 20.0),
                    Account("REC", "Recurrent Expenditure", 0.0, 50.0),
                    Account("DEV", "Development Fund", 0.0, 10.0),
                    Account("SOC", "Social Responsibilities", 0.0, 20.0)
                )
                appDao.insertAccounts(defaults)
                
                // Log setting up
                appDao.insertTransaction(
                    Transaction(
                        accountId = "CON",
                        type = "SYSTEM",
                        amount = 100.0,
                        description = "Consolidated Fund initialized. Allocations: SFI (20%), REC (50%), DEV (10%), SOC (20%)"
                    )
                )
            }

            val existingConfig = appDao.getMpesaConfig()
            if (existingConfig == null) {
                appDao.insertMpesaConfig(MpesaConfig())
            }
        } catch (e: Exception) {
            Log.e("AppRepository", "Failed to initialize database defaults", e)
            throw e // re-throw to trigger recovery in ViewModel
        }
    }

    // Helper to generate Safaricom-like receipt numbers e.g. RC28A3K9LM
    private fun generateMpesaRef(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return "MP" + (1..8).map { chars.random() }.joinToString("")
    }

    // Save Mpesa configuration
    suspend fun saveMpesaConfig(config: MpesaConfig) = withContext(Dispatchers.IO) {
        appDao.insertMpesaConfig(config)
    }

    // Recieve cash in Consolidated fund and split allocate with auto-debt repayment
    suspend fun receiveConsolidatedDeposit(amount: Double, sourceName: String) = withContext(Dispatchers.IO) {
        if (amount <= 0.0) return@withContext

        val mpesaRef = generateMpesaRef()
        // 1. Log deposit on Consolidated
        val depositDesc = "Consolidated deposit from $sourceName via M-Pesa STK"
        appDao.insertTransaction(
            Transaction(
                accountId = "CON",
                type = "DEPOSIT",
                amount = amount,
                description = depositDesc,
                mpesaRef = mpesaRef
            )
        )
        
        // 2. Adjust CON balance
        val conAccount = appDao.getAccountById("CON") ?: Account("CON", "Consolidated Fund", 0.0, 100.0)
        appDao.updateAccount(conAccount.copy(balance = conAccount.balance + amount))

        // 3. Process allocations to subaccounts dynamically from Database
        val subaccounts = appDao.getSubaccountsList()
        val totalAllocationPercentage = subaccounts.sumOf { it.allocationPercentage }
        val divisor = maxOf(100.0, totalAllocationPercentage)

        var totalDistributed = 0.0

        for (subAccount in subaccounts) {
            val subId = subAccount.id
            val rawAllocAmount = amount * (subAccount.allocationPercentage / divisor)
            if (rawAllocAmount <= 0.0) continue

            totalDistributed += rawAllocAmount
            var currentAllocBudget = rawAllocAmount
            var accumulativeRepayments = 0.0

            // Query active debts debtor owes to others
            val activeDebts = appDao.getActiveDebtsForDebtor(subId)
            
            for (debt in activeDebts) {
                if (currentAllocBudget <= 0.0) break

                val owedAmount = debt.amount
                val repayAmount = minOf(currentAllocBudget, owedAmount)

                if (repayAmount > 0.0) {
                    // Update debt state
                    val updatedDebt = debt.copy(
                        amount = owedAmount - repayAmount,
                        isRepaid = (owedAmount - repayAmount) <= 0.01
                    )
                    appDao.updateDebt(updatedDebt)

                    // Credit the lender subaccount
                    val creditorAccount = appDao.getAccountById(debt.creditorId)
                    if (creditorAccount != null) {
                        appDao.updateAccount(creditorAccount.copy(balance = creditorAccount.balance + repayAmount))
                        
                        // Log for creditor
                        appDao.insertTransaction(
                            Transaction(
                                accountId = creditorAccount.id,
                                type = "DEBT_REPAY_IN",
                                amount = repayAmount,
                                description = "Received debt auto-repayment from ${subAccount.name} allocation",
                                mpesaRef = mpesaRef
                            )
                        )
                    }

                    // Log for debtor
                    appDao.insertTransaction(
                        Transaction(
                            accountId = subAccount.id,
                            type = "DEBT_REPAY_OUT",
                            amount = repayAmount,
                            description = "Repaid debt to ${creditorAccount?.name ?: debt.creditorId} automatically from incoming funds",
                            mpesaRef = mpesaRef
                        )
                    )

                    currentAllocBudget -= repayAmount
                    accumulativeRepayments += repayAmount
                }
            }

            // Crediting the subaccount with remaining allocation
            val finalNewBalance = subAccount.balance + currentAllocBudget
            appDao.updateAccount(subAccount.copy(balance = finalNewBalance))

            // Log normal subaccount allocation
            appDao.insertTransaction(
                Transaction(
                    accountId = subAccount.id,
                    type = "DEPOSIT",
                    amount = rawAllocAmount,
                    description = if (accumulativeRepayments > 0.0) {
                        "Allocated KSh ${String.format(Locale.getDefault(), "%.2f", rawAllocAmount)} (Net: KSh ${String.format(Locale.getDefault(), "%.2f", currentAllocBudget)} | Repaid: KSh ${String.format(Locale.getDefault(), "%.2f", accumulativeRepayments)})"
                    } else {
                        "Allocated source funds of KSh ${String.format(Locale.getDefault(), "%.2f", rawAllocAmount)} @ " + subAccount.name
                    },
                    mpesaRef = mpesaRef
                )
            )
        }

        // 4. Adjust CON balance to hold only any unallocated remainder residue
        val conAccountUpdated = appDao.getAccountById("CON")
        if (conAccountUpdated != null) {
            val netConBalance = maxOf(0.0, conAccountUpdated.balance - totalDistributed)
            appDao.updateAccount(conAccountUpdated.copy(balance = netConBalance))
        }
    }

    // Create or add a custom subaccount
    suspend fun addSubaccount(name: String, percentage: Double) = withContext(Dispatchers.IO) {
        val uniqueId = "SUB_" + UUID.randomUUID().toString().take(6).uppercase()
        val account = Account(
            id = uniqueId,
            name = name,
            balance = 0.0,
            allocationPercentage = percentage
        )
        appDao.insertAccount(account)
        appDao.insertTransaction(
            Transaction(
                accountId = "CON",
                type = "SYSTEM",
                amount = 0.0,
                description = "Created custom subaccount: $name with allocation ratio of $percentage%"
            )
        )
    }

    // Update single subaccount percentage / details
    suspend fun updateSubaccount(id: String, name: String, percentage: Double) = withContext(Dispatchers.IO) {
        val account = appDao.getAccountById(id) ?: return@withContext
        val updated = account.copy(name = name, allocationPercentage = percentage)
        appDao.updateAccount(updated)

        appDao.insertTransaction(
            Transaction(
                accountId = "CON",
                type = "SYSTEM",
                amount = 0.0,
                description = "Updated subaccount ${account.name} allocation ratio to $percentage%"
            )
        )
    }

    // Delete subaccount
    suspend fun deleteSubaccount(id: String) = withContext(Dispatchers.IO) {
        val account = appDao.getAccountById(id) ?: return@withContext
        appDao.deleteAccount(account)

        appDao.insertTransaction(
            Transaction(
                accountId = "CON",
                type = "SYSTEM",
                amount = 0.0,
                description = "Deleted subaccount: ${account.name}. Allocation of ${account.allocationPercentage}% released."
            )
        )
    }

    // Transfer money across subaccounts and register outstanding debts
    suspend fun moveFundsAndCreateDebt(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        reason: String
    ): Boolean = withContext(Dispatchers.IO) {
        val fromAccount = appDao.getAccountById(fromAccountId) ?: return@withContext false
        val toAccount = appDao.getAccountById(toAccountId) ?: return@withContext false

        if (fromAccount.balance < amount) return@withContext false

        // 1. Adjust balances
        appDao.updateAccount(fromAccount.copy(balance = fromAccount.balance - amount))
        appDao.updateAccount(toAccount.copy(balance = toAccount.balance + amount))

        // 2. Register debtor/creditor debt. Recipient owes sender!
        // Debtor = toAccountId (borrower), Creditor = fromAccountId (lender)
        val debt = Debt(
            debtorId = toAccountId,
            creditorId = fromAccountId,
            amount = amount,
            originalAmount = amount
        )
        appDao.insertDebt(debt)

        // 3. Log transactions
        val ref = generateMpesaRef()
        appDao.insertTransaction(
            Transaction(
                accountId = fromAccountId,
                type = "DEBT_LOAN",
                amount = amount,
                description = "Lent KSh $amount to ${toAccount.name} ($reason). Outstanding debt recorded.",
                mpesaRef = ref
            )
        )

        appDao.insertTransaction(
            Transaction(
                accountId = toAccountId,
                type = "DEBT_LOAN",
                amount = amount,
                description = "Borrowed KSh $amount from ${fromAccount.name} ($reason). Repayment scheduled automatically.",
                mpesaRef = ref
            )
        )

        return@withContext true
    }

    // Initiate simulated Send Money, Buy Goods or Pay Bill transactions inside subaccounts
    suspend fun performMpesaSpend(
        accountId: String,
        type: String, // "SEND_MONEY", "PAY_BILL", "BUY_GOODS"
        amount: Double,
        recipient: String, // Phone, Till code, or Business Paybill number
        accountNo: String? = null, // for Paybill
        description: String
    ): String? = withContext(Dispatchers.IO) {
        val account = appDao.getAccountById(accountId) ?: return@withContext null
        if (account.balance < amount) return@withContext null

        val ref = generateMpesaRef()

        // Deduct balance
        appDao.updateAccount(account.copy(balance = account.balance - amount))

        // Log transaction
        val fullDesc = when (type) {
            "SEND_MONEY" -> "Sent KSh $amount via M-Pesa to $recipient ($description)"
            "PAY_BILL" -> "Paid KSh $amount via M-Pesa Paybill $recipient Acc: $accountNo ($description)"
            "BUY_GOODS" -> "Paid KSh $amount via M-Pesa Buy Goods Till $recipient ($description)"
            else -> "M-Pesa transaction KSh $amount to $recipient"
        }

        appDao.insertTransaction(
            Transaction(
                accountId = accountId,
                type = type,
                amount = amount,
                description = fullDesc,
                mpesaRef = ref,
                mpesaPhone = if (type == "SEND_MONEY") recipient else null,
                mpesaBusinessNo = if (type != "SEND_MONEY") recipient else null,
                mpesaAccountNo = accountNo
            )
        )

        // If also performing from a subaccount, make sure Consolidated Fund logs total outgoing too if requested,
        // but keeping subaccount balance deduction isolated is correct to prevent double spent!
        // To keep consolidated history up to date with total balances, the sum of all subaccounts equals the liquid total.
        // Let's also deduct from CON balance to keep the Consolidated Fund total visual balance congruent!
        val conAccount = appDao.getAccountById("CON")
        if (conAccount != null && accountId != "CON") {
            appDao.updateAccount(conAccount.copy(balance = maxOf(0.0, conAccount.balance - amount)))
            appDao.insertTransaction(
                Transaction(
                    accountId = "CON",
                    type = type,
                    amount = amount,
                    description = "$fullDesc [Spent from subaccount: ${account.name}]",
                    mpesaRef = ref
                )
            )
        }

        return@withContext ref
    }

    // Real API integration function: triggers a real STK Push if Daraja credentials are provided
    suspend fun triggerRealStkPush(
        amount: Double,
        phone: String,
        accountName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val config = appDao.getMpesaConfig() ?: return@withContext Result.failure(Exception("M-Pesa credentials not configured"))
            
            if (config.consumerKey.isBlank() || config.consumerSecret.isBlank()) {
                return@withContext Result.failure(Exception("Consumer Key or Secret is blank. Please configure M-Pesa keys in Settings."))
            }

            val baseUrl = if (config.isSandbox) {
                "https://sandbox.safaricom.co.ke/"
            } else {
                "https://api.safaricom.co.ke/"
            }

            val moshi = Moshi.Builder()
                .add(KotlinJsonAdapterFactory())
                .build()

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .client(client)
                .build()

            val api = retrofit.create(DarajaApi::class.java)

            // 1. Get Access Token
            val keys = "${config.consumerKey}:${config.consumerSecret}"
            val base64Keys = Base64.encodeToString(keys.toByteArray(), Base64.NO_WRAP)
            val tokenAuth = "Basic $base64Keys"

            val tokenResponse = api.getAccessToken(tokenAuth)
            if (!tokenResponse.isSuccessful || tokenResponse.body() == null) {
                val errorMsg = tokenResponse.errorBody()?.string() ?: "OAuth Failed"
                return@withContext Result.failure(Exception("OAuth authentication failed: $errorMsg"))
            }

            val accessToken = tokenResponse.body()!!.access_token
            val bearerHeader = "Bearer $accessToken"

            // 2. Perform STK Push
            val timestamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(Date())
            val passkey = if (config.passkey.isBlank()) "bfb279f9aa9bdbcf158e97dd71a467cd2e0c893059b10f78e6b72ada1ed2c919" else config.passkey
            val shortcode = if (config.shortcode.isBlank()) "174379" else config.shortcode
            
            val rawPassword = shortcode + passkey + timestamp
            val password = Base64.encodeToString(rawPassword.toByteArray(), Base64.NO_WRAP)

            val cleanedPhone = if (phone.startsWith("+")) {
                phone.substring(1)
            } else if (phone.startsWith("0")) {
                "254" + phone.substring(1)
            } else {
                phone
            }

            val pushRequest = StkPushRequest(
                BusinessShortCode = shortcode,
                Password = password,
                Timestamp = timestamp,
                TransactionType = "CustomerPayBillOnline",
                Amount = amount.toInt().toString(),
                PartyA = cleanedPhone,
                PartyB = shortcode,
                PhoneNumber = cleanedPhone,
                CallBackURL = "https://callback.myfinancialapp.com/stk", // placeholder
                AccountReference = accountName.take(12),
                TransactionDesc = "Consolidated Deposit"
            )

            val pushResponse = api.getStkPush(bearerHeader, pushRequest)
            if (pushResponse.isSuccessful && pushResponse.body() != null) {
                val responseBody = pushResponse.body()!!
                if (responseBody.ResponseCode == "0") {
                    return@withContext Result.success("STK push initialized successfully. Please approve on your handset.")
                } else {
                    return@withContext Result.failure(Exception("STK Error code: ${responseBody.ResponseCode} - ${responseBody.ResponseDescription}"))
                }
            } else {
                val errorBody = pushResponse.errorBody()?.string() ?: "Push request failed"
                return@withContext Result.failure(Exception("Failed to trigger STK Push: $errorBody"))
            }
        } catch (e: Exception) {
            Log.e("DarajaIntegration", "Error triggering STK", e)
            return@withContext Result.failure(e)
        }
    }
}
