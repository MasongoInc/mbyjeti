package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String, // "CON", "SFI", "REC", "DEV", "SOC"
    val name: String,
    val balance: Double,
    val allocationPercentage: Double // e.g. 50.0 for REC (50%)
)

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val debtorId: String, // borrowing account (e.g. REC)
    val creditorId: String, // lending account (e.g. SFI)
    val amount: Double, // outstanding debt amount
    val originalAmount: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val isRepaid: Boolean = false
)

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val accountId: String, // "CON", "SFI", etc.
    val type: String, // "DEPOSIT", "WITHDRAWAL", "SEND_MONEY", "PAY_BILL", "BUY_GOODS", "DEBT_LOAN", "DEBT_REPAY"
    val amount: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val description: String,
    val mpesaRef: String? = null,
    val mpesaPhone: String? = null,
    val mpesaBusinessNo: String? = null,
    val mpesaAccountNo: String? = null
)

@Entity(tableName = "mpesa_config")
data class MpesaConfig(
    @PrimaryKey val id: Int = 1,
    val consumerKey: String = "",
    val consumerSecret: String = "",
    val passkey: String = "",
    val shortcode: String = "174379",
    val phoneNumber: String = "254700000000",
    val isSandbox: Boolean = true
)
