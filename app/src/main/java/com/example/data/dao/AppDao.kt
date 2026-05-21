package com.example.data.dao

import androidx.room.*
import com.example.data.model.Account
import com.example.data.model.Debt
import com.example.data.model.MpesaConfig
import com.example.data.model.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Accounts
    @Query("SELECT * FROM accounts")
    fun getAllAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): Account?

    @Query("SELECT * FROM accounts WHERE id != 'CON'")
    suspend fun getSubaccountsList(): List<Account>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: Account)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<Account>)

    @Update
    suspend fun updateAccount(account: Account)

    @Delete
    suspend fun deleteAccount(account: Account)

    // Debts
    @Query("SELECT * FROM debts ORDER BY timestamp DESC")
    fun getAllDebts(): Flow<List<Debt>>

    @Query("SELECT * FROM debts WHERE isRepaid = 0")
    suspend fun getActiveDebts(): List<Debt>

    @Query("SELECT * FROM debts WHERE debtorId = :debtorId AND isRepaid = 0")
    suspend fun getActiveDebtsForDebtor(debtorId: String): List<Debt>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: Debt)

    @Update
    suspend fun updateDebt(debt: Debt)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getTransactionsForAccount(accountId: String): Flow<List<Transaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: Transaction)

    // Mpesa Config
    @Query("SELECT * FROM mpesa_config WHERE id = 1 LIMIT 1")
    suspend fun getMpesaConfig(): MpesaConfig?

    @Query("SELECT * FROM mpesa_config WHERE id = 1 LIMIT 1")
    fun getMpesaConfigFlow(): Flow<MpesaConfig?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMpesaConfig(config: MpesaConfig)
}
