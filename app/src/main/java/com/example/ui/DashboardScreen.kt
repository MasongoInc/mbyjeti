package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Account
import com.example.data.model.Debt
import com.example.data.model.MpesaConfig
import com.example.data.model.Transaction
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: AppViewModel) {
    val accounts by viewModel.accounts.collectAsState()
    val debts by viewModel.debts.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val mpesaConfig by viewModel.mpesaConfig.collectAsState()

    var activeTab by remember { mutableStateOf("dashboard") } // "dashboard", "ledger", "debts"

    // Calculate sum of subaccounts balance
    val subaccountsTotal = accounts.filter { it.id != "CON" }.sumOf { it.balance }
    // Consolidated Fund displayed balance
    val consolidatedAccount = accounts.find { it.id == "CON" }
    val consolidatedBalance = consolidatedAccount?.balance ?: 0.0

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground,
                    titleContentColor = TextWhite
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MpesaGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = "Logo",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "MBYJETI",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextWhite,
                                letterSpacing = 1.5.sp
                            )
                            Text(
                                text = "Consolidated & Subaccounts Manager",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "M-Pesa API Config",
                            tint = TextMuted
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = DarkSurface,
                contentColor = TextMuted,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = activeTab == "dashboard",
                    onClick = { activeTab = "dashboard" },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = MpesaGreen,
                        indicatorColor = MpesaGreen,
                        unselectedIconColor = WarmSlate,
                        unselectedTextColor = WarmSlate
                    )
                )
                NavigationBarItem(
                    selected = activeTab == "ledger",
                    onClick = { activeTab = "ledger" },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Ledger") },
                    label = { Text("M-Pesa Ledger") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = MpesaGreen,
                        indicatorColor = MpesaGreen,
                        unselectedIconColor = WarmSlate,
                        unselectedTextColor = WarmSlate
                    )
                )
                NavigationBarItem(
                    selected = activeTab == "debts",
                    onClick = { activeTab = "debts" },
                    icon = { 
                        Box {
                            Icon(Icons.Default.SyncAlt, contentDescription = "Inter-Account Debts")
                            // Show small dot if active debts exist
                            val activeCount = debts.filter { !it.isRepaid }.size
                            if (activeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(SafariGold, CircleShape)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                    },
                    label = { Text("Intra Debts") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = MpesaGreen,
                        indicatorColor = MpesaGreen,
                        unselectedIconColor = WarmSlate,
                        unselectedTextColor = WarmSlate
                    )
                )
            }
        },
        containerColor = DarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                "dashboard" -> DashboardView(
                    viewModel = viewModel,
                    accounts = accounts,
                    totalLiquids = subaccountsTotal,
                    consolidatedReceived = consolidatedBalance,
                    activeDebts = debts.filter { !it.isRepaid }
                )
                "ledger" -> LedgerView(
                    viewModel = viewModel,
                    transactions = transactions,
                    accounts = accounts
                )
                "debts" -> DebtsView(
                    viewModel = viewModel,
                    debts = debts,
                    accounts = accounts
                )
            }

            // SIM Toolkit PIN Prompt Overlay
            if (viewModel.showPinOverlay) {
                SimulatedPinOverlay(viewModel = viewModel)
            }

            // Dialog Popups
            if (viewModel.showDepositDialog) {
                DepositDialog(viewModel = viewModel, defaultPhone = mpesaConfig?.phoneNumber ?: "")
            }
            if (viewModel.showSendMoneyDialog) {
                SendMoneyDialog(viewModel = viewModel, accounts = accounts.filter { it.id != "CON" })
            }
            if (viewModel.showPayBillDialog) {
                PayBillDialog(viewModel = viewModel, accounts = accounts.filter { it.id != "CON" })
            }
            if (viewModel.showBuyGoodsDialog) {
                BuyGoodsDialog(viewModel = viewModel, accounts = accounts.filter { it.id != "CON" })
            }
            if (viewModel.showMoveFundsDialog) {
                MoveFundsDialog(viewModel = viewModel, accounts = accounts.filter { it.id != "CON" })
            }
            if (viewModel.showSettingsDialog) {
                SettingsDialog(viewModel = viewModel, config = mpesaConfig ?: MpesaConfig())
            }
            if (viewModel.showCustomSubaccountsDialog) {
                CustomSubaccountsDialog(viewModel = viewModel, accounts = accounts)
            }
        }
    }
}

@Composable
fun DashboardView(
    viewModel: AppViewModel,
    accounts: List<Account>,
    totalLiquids: Double,
    consolidatedReceived: Double,
    activeDebts: List<Debt>
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Consolidated Balance Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(CardOverlayColor, DarkSurface)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CONSOLIDATED WALLET BALANCE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SafariGold,
                            letterSpacing = 1.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MpesaGreen.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "M-PESA SYNCD",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MpesaGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "KSh ${String.format(Locale.getDefault(), "%,.2f", totalLiquids)}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextWhite,
                        fontFamily = FontFamily.SansSerif
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Total Cumulative Ingress: KSh ${String.format(Locale.getDefault(), "%,.2f", consolidatedReceived)}",
                        fontSize = 12.sp,
                        color = TextMuted
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Divider(color = CardOverlayColor)
                    Spacer(modifier = Modifier.height(16.dp))

                    // Mini Percentage visual
                    val subList = accounts.filter { it.id != "CON" }
                    if (subList.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(CardOverlayColor)
                        ) {
                            subList.forEachIndexed { index, sub ->
                                val weightValue = maxOf(0.1f, sub.allocationPercentage.toFloat())
                                val subColor = when (index % 5) {
                                    0 -> MpesaGreen
                                    1 -> SafariGold
                                    2 -> LoanBlue
                                    3 -> InfoPurple
                                    else -> Color(0xFFE57373) // soft red
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(weightValue)
                                        .background(subColor)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dynamic grid/flow/row to display the allocation legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            subList.take(6).forEachIndexed { index, sub ->
                                val subColor = when (index % 5) {
                                    0 -> MpesaGreen
                                    1 -> SafariGold
                                    2 -> LoanBlue
                                    3 -> InfoPurple
                                    else -> Color(0xFFE57373)
                                }
                                LegendItem("${sub.id} (${sub.allocationPercentage.toInt()}%)", subColor)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Main Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.showDepositDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCard,
                                contentDescription = "Deposit",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Receive Cash",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Button(
                            onClick = { viewModel.showMoveFundsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            border = BorderStroke(1.2.dp, WarmSlate)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Move/Borrow",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Intra Borrow",
                                color = TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Section header for subaccounts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SUBACCOUNT DISTRIBUTION",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = WarmSlate,
                    letterSpacing = 1.sp
                )
                TextButton(
                    onClick = { viewModel.showCustomSubaccountsDialog = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MpesaGreen),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Customize",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Customize",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // List of subaccounts
        val subaccounts = accounts.filter { it.id != "CON" }
        items(subaccounts) { acc ->
            val idx = subaccounts.indexOf(acc)
            val colorIndicator = when (acc.id) {
                "REC" -> MpesaGreen
                "SFI" -> SafariGold
                "SOC" -> LoanBlue
                "DEV" -> InfoPurple
                else -> {
                    when (idx % 5) {
                        0 -> MpesaGreen
                        1 -> SafariGold
                        2 -> LoanBlue
                        3 -> InfoPurple
                        else -> Color(0xFFE57373)
                    }
                }
            }

            // Check if this subaccount owes anything or is owed anything
            val oweOthersAmt = activeDebts.filter { it.debtorId == acc.id }.sumOf { it.amount }
            val owedByOthersAmt = activeDebts.filter { it.creditorId == acc.id }.sumOf { it.amount }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectAccount(acc.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (viewModel.selectedAccountId == acc.id) CardOverlayColor else DarkSurface
                ),
                border = BorderStroke(
                    1.dp,
                    if (viewModel.selectedAccountId == acc.id) colorIndicator.copy(alpha = 0.5f) else Color.Transparent
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(colorIndicator)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = acc.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = TextWhite
                                )
                                Text(
                                    text = "Source Capitation: ${acc.allocationPercentage.toInt()}%",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                        Text(
                            text = "KSh ${String.format(Locale.getDefault(), "%,.2f", acc.balance)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = TextWhite
                        )
                    }

                    // Debt labels if any
                    if (oweOthersAmt > 0.0 || owedByOthersAmt > 0.0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (oweOthersAmt > 0.0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(DangerRed.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "OWES OTHERS: KSh ${String.format(Locale.getDefault(), "%.1f", oweOthersAmt)}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DangerRed
                                    )
                                }
                            }
                            if (owedByOthersAmt > 0.0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LoanBlue.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "CREDITOR: KSh ${String.format(Locale.getDefault(), "%.1f", owedByOthersAmt)} due",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LoanBlue
                                    )
                                }
                            }
                        }
                    }

                    // Expand controls if selected
                    AnimatedVisibility(
                        visible = viewModel.selectedAccountId == acc.id,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "LIPA NA M-PESA FROM ${acc.id} AS SOURCE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = WarmSlate,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MpesaQuickButton(
                                    label = "Send Money",
                                    icon = Icons.Default.Send,
                                    color = MpesaGreen,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    viewModel.showSendMoneyDialog = true
                                }
                                MpesaQuickButton(
                                    label = "Paybill",
                                    icon = Icons.Default.Receipt,
                                    color = SafariGold,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    viewModel.showPayBillDialog = true
                                }
                                MpesaQuickButton(
                                    label = "Buy Goods",
                                    icon = Icons.Default.Store,
                                    color = LoanBlue,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    viewModel.showBuyGoodsDialog = true
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.sp, color = TextMuted)
    }
}

@Composable
fun MpesaQuickButton(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CardOverlayColor),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.sp, color = TextWhite, fontWeight = FontWeight.Bold)
    }
}

// -------------------- LEDGER VIEW --------------------
@Composable
fun LedgerView(
    viewModel: AppViewModel,
    transactions: List<Transaction>,
    accounts: List<Account>
) {
    var filterAccountId by remember { mutableStateOf<String?>("ALL") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "LEDGER TRANSACTION JOURNAL",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = WarmSlate,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Filters list
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val filters = listOf("ALL" to "All Logs", "CON" to "Consolidated", "SFI" to "SFI", "REC" to "REC", "DEV" to "DEV", "SOC" to "SOC")
            filters.forEach { (id, label) ->
                val selected = filterAccountId == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) MpesaGreen else DarkSurface)
                        .clickable { filterAccountId = id }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.Black else TextWhite
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val filteredTransactions = remember(transactions, filterAccountId) {
            if (filterAccountId == "ALL") {
                transactions
            } else {
                transactions.filter { it.accountId == filterAccountId }
            }
        }

        if (filteredTransactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.RequestQuote,
                        contentDescription = "No trans",
                        tint = WarmSlate,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No recorded transactions for this view",
                        fontSize = 13.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredTransactions) { tx ->
                    val acc = accounts.find { it.id == tx.accountId }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        border = BorderStroke(0.5.dp, CardOverlayColor)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val (color, label) = when (tx.type) {
                                        "DEPOSIT" -> MpesaGreen to "M-PESA IN"
                                        "SEND_MONEY" -> DangerRed to "M-PESA SENT"
                                        "PAY_BILL" -> SafariGold to "PAYBILL OUT"
                                        "BUY_GOODS" -> LoanBlue to "TILL OUT"
                                        "DEBT_LOAN" -> InfoPurple to "DEBT LOAN"
                                        "DEBT_REPAY_OUT" -> DangerRed to "DEBT REPAY OUT"
                                        "DEBT_REPAY_IN" -> MpesaGreen to "DEBT REPAY IN"
                                        else -> WarmSlate to "SYSTEM"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color.copy(alpha = 0.15f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = color
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = acc?.name ?: tx.accountId,
                                        fontSize = 11.sp,
                                        color = TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = "${if (tx.type in listOf("SEND_MONEY", "PAY_BILL", "BUY_GOODS", "DEBT_REPAY_OUT")) "-" else "+"} KSh ${String.format(Locale.getDefault(), "%,.1f", tx.amount)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.type in listOf("SEND_MONEY", "PAY_BILL", "BUY_GOODS", "DEBT_REPAY_OUT")) DangerRed else MpesaGreen
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = tx.description,
                                fontSize = 13.sp,
                                color = TextWhite
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(tx.timestamp)),
                                    fontSize = 10.sp,
                                    color = TextMuted
                                )
                                if (tx.mpesaRef != null) {
                                    Text(
                                        text = "Ref: ${tx.mpesaRef}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = SafariGold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------- DEBTS VIEW --------------------
@Composable
fun DebtsView(
    viewModel: AppViewModel,
    debts: List<Debt>,
    accounts: List<Account>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Explanatory Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardOverlayColor)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Info",
                    tint = SafariGold,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AUTONOMOUS DEBT REPAYMENT RULE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SafariGold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Funds moved between subaccounts are denominated as debts. The next time the borrower subaccount receives a Consolidated allocation, Room intercepts it & auto-offsets the lending subaccount at source before refreshing liquid balances.",
                        fontSize = 11.sp,
                        color = TextWhite,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "INTRA-ACCOUNT ARREARS MATRIX",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = WarmSlate,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        val activeDebts = debts.filter { !it.isRepaid }
        val repaidDebts = debts.filter { it.isRepaid }

        if (debts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ThumbUp,
                        contentDescription = "Clean ledger",
                        tint = MpesaGreen,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "All clean! No inter-account debts registered.",
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeDebts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Unpaid Inter-account Debts (${activeDebts.size})",
                            fontSize = 11.sp,
                            color = SafariGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(activeDebts) { d ->
                        val debtor = accounts.find { it.id == d.debtorId }
                        val creditor = accounts.find { it.id == d.creditorId }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = "Owed",
                                            tint = DangerRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${debtor?.name ?: d.debtorId} owes ${creditor?.name ?: d.creditorId}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextWhite
                                        )
                                    }
                                    Text(
                                        text = "KSh ${String.format(Locale.getDefault(), "%,.1f", d.amount)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = DangerRed
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Total initial loan: KSh ${String.format(Locale.getDefault(), "%,.1f", d.originalAmount)} (Borrowed on ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(d.timestamp))})",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                if (repaidDebts.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Recently Settled/Repaid (${repaidDebts.size})",
                            fontSize = 11.sp,
                            color = MpesaGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(repaidDebts) { d ->
                        val debtor = accounts.find { it.id == d.debtorId }
                        val creditor = accounts.find { it.id == d.creditorId }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            border = BorderStroke(0.5.dp, MpesaGreen.copy(alpha = 0.2f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Settled",
                                            tint = MpesaGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${debtor?.name ?: d.debtorId} repaid ${creditor?.name ?: d.creditorId}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextMuted
                                        )
                                    }
                                    Text(
                                        text = "Fully Paid",
                                        fontSize = 10.sp,
                                        color = MpesaGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Offset sum: KSh ${String.format(Locale.getDefault(), "%,.1f", d.originalAmount)}",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------- SIMULATED PIN OVERLAY (STK STYLISH EMULATOR) --------------------
@Composable
fun SimulatedPinOverlay(viewModel: AppViewModel) {
    Dialog(onDismissRequest = { viewModel.showPinOverlay = false }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2421)), // Mpesa STK menu dark background
            border = BorderStroke(1.5.dp, MpesaGreen)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Toolkit Sim Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "STK",
                        tint = MpesaGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "M-PESA SECURE PIN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MpesaGreen,
                        letterSpacing = 1.5.sp
                    )
                }

                Text(
                    text = viewModel.pinOverlayTitle,
                    textAlign = TextAlign.Center,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = viewModel.pinOverlayAmount,
                    textAlign = TextAlign.Center,
                    color = SafariGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Enter M-PESA PIN to validate transaction:",
                    color = TextMuted,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Four dot indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    for (i in 0..3) {
                        val entered = viewModel.pinEnteredValue.length > i
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (entered) MpesaGreen else Color.DarkGray)
                                .border(1.dp, if (entered) MpesaGreen else Color.Gray, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Custom virtual key pad
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("Clear", "0", "Send")
                    )

                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { buttonText ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (buttonText == "Send") MpesaGreen 
                                            else if (buttonText == "Clear") DangerRed.copy(alpha = 0.2f)
                                            else DarkSurface
                                        )
                                        .clickable {
                                            when (buttonText) {
                                                "Clear" -> {
                                                    if (viewModel.pinEnteredValue.isNotEmpty()) {
                                                        viewModel.pinEnteredValue = viewModel.pinEnteredValue.dropLast(1)
                                                    }
                                                }
                                                "Send" -> {
                                                    viewModel.submitSimulatedPin()
                                                }
                                                else -> {
                                                    if (viewModel.pinEnteredValue.length < 4) {
                                                        viewModel.pinEnteredValue += buttonText
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = buttonText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (buttonText == "Send") Color.Black else TextWhite
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    onClick = { viewModel.showPinOverlay = false }
                ) {
                    Text("Cancel Transaction", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

// -------------------- MODAL DIALOGS --------------------

@Composable
fun DepositDialog(viewModel: AppViewModel, defaultPhone: String) {
    var amountText by remember { mutableStateOf("") }
    var sourceName by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf(defaultPhone) }

    Dialog(onDismissRequest = { viewModel.showDepositDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, MpesaGreen.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "RECEIVE SOURCE CAPITAL",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MpesaGreen
                )

                Text(
                    text = "Consolidated Fund (CON) automatically distributes: SFI 20%, REC 50%, DEV 10%, SOC 20%. Active subaccount debts will be auto-repaid at source.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 15.sp
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (KSh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MpesaGreen,
                        unfocusedBorderColor = CardOverlayColor,
                        focusedLabelColor = MpesaGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = sourceName,
                    onValueChange = { sourceName = it },
                    label = { Text("Source Depositor Name") },
                    placeholder = { Text("e.g. Salary, Client Payment") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MpesaGreen,
                        unfocusedBorderColor = CardOverlayColor,
                        focusedLabelColor = MpesaGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { phoneText = it },
                    label = { Text("M-Pesa Mobile Number") },
                    placeholder = { Text("e.g. 254712345678") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MpesaGreen,
                        unfocusedBorderColor = CardOverlayColor,
                        focusedLabelColor = MpesaGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { viewModel.showDepositDialog = false }) {
                        Text("Cancel", color = WarmSlate)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            val source = sourceName.ifBlank { "M-Pesa Deposit" }
                            viewModel.initiateDeposit(amt, source, phoneText)
                        }
                    ) {
                        Text("Trigger STK", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SendMoneyDialog(viewModel: AppViewModel, accounts: List<Account>) {
    val currentAccountId = viewModel.selectedAccountId
    val activeAccount = accounts.find { it.id == currentAccountId } ?: accounts.firstOrNull()

    var amountText by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }

    if (activeAccount == null) return

    Dialog(onDismissRequest = { viewModel.showSendMoneyDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "M-PESA SEND MONEY",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MpesaGreen
                )

                Text(
                    text = "Paying from subaccount: ${activeAccount.name} (Balance: KSh ${String.format(Locale.getDefault(), "%,.1f", activeAccount.balance)})",
                    fontSize = 11.sp,
                    color = TextMuted
                )

                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { phoneText = it },
                    label = { Text("Recipient Phone No (e.g. +2547...)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (KSh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Description / Reason") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { viewModel.showSendMoneyDialog = false }) {
                        Text("Cancel", color = WarmSlate)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            viewModel.initiateMpesaSpend(
                                accountId = activeAccount.id,
                                type = "SEND_MONEY",
                                amount = amt,
                                recipient = phoneText,
                                description = descriptionText.ifBlank { "Personal Transfer" }
                            )
                        }
                    ) {
                        Text("Send", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PayBillDialog(viewModel: AppViewModel, accounts: List<Account>) {
    val currentAccountId = viewModel.selectedAccountId
    val activeAccount = accounts.find { it.id == currentAccountId } ?: accounts.firstOrNull()

    var businessNo by remember { mutableStateOf("") }
    var accountNo by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }

    if (activeAccount == null) return

    Dialog(onDismissRequest = { viewModel.showPayBillDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "LIPA NA M-PESA PAYBILL",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = SafariGold
                )

                Text(
                    text = "Source subaccount: ${activeAccount.name} (${String.format(Locale.getDefault(), "KSh %,.1f", activeAccount.balance)})",
                    fontSize = 11.sp,
                    color = TextMuted
                )

                OutlinedTextField(
                    value = businessNo,
                    onValueChange = { businessNo = it },
                    label = { Text("Business Number (Paybill)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = accountNo,
                    onValueChange = { accountNo = it },
                    label = { Text("Account Number") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (KSh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Description") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { viewModel.showPayBillDialog = false }) {
                        Text("Cancel", color = WarmSlate)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = SafariGold),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            viewModel.initiateMpesaSpend(
                                accountId = activeAccount.id,
                                type = "PAY_BILL",
                                amount = amt,
                                recipient = businessNo,
                                accountNo = accountNo,
                                description = descriptionText.ifBlank { "Paybill Out" }
                            )
                        }
                    ) {
                        Text("Pay Bill", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun BuyGoodsDialog(viewModel: AppViewModel, accounts: List<Account>) {
    val currentAccountId = viewModel.selectedAccountId
    val activeAccount = accounts.find { it.id == currentAccountId } ?: accounts.firstOrNull()

    var tillNo by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }

    if (activeAccount == null) return

    Dialog(onDismissRequest = { viewModel.showBuyGoodsDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "LIPA NA M-PESA BUY GOODS",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = LoanBlue
                )

                Text(
                    text = "Source subaccount: ${activeAccount.name} (KSh ${String.format(Locale.getDefault(), "%,.1f", activeAccount.balance)})",
                    fontSize = 11.sp,
                    color = TextMuted
                )

                OutlinedTextField(
                    value = tillNo,
                    onValueChange = { tillNo = it },
                    label = { Text("Merchant Till Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LoanBlue, focusedLabelColor = LoanBlue),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (KSh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LoanBlue, focusedLabelColor = LoanBlue),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Description") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LoanBlue, focusedLabelColor = LoanBlue),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { viewModel.showBuyGoodsDialog = false }) {
                        Text("Cancel", color = WarmSlate)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = LoanBlue),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            viewModel.initiateMpesaSpend(
                                accountId = activeAccount.id,
                                type = "BUY_GOODS",
                                amount = amt,
                                recipient = tillNo,
                                description = descriptionText.ifBlank { "Buy Goods" }
                            )
                        }
                    ) {
                        Text("Buy Goods", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MoveFundsDialog(viewModel: AppViewModel, accounts: List<Account>) {
    var lenderId by remember { mutableStateOf("SFI") }
    var borrowerId by remember { mutableStateOf("REC") }
    var amountText by remember { mutableStateOf("") }
    var reasonText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = { viewModel.showMoveFundsDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, SafariGold.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "INTRA-SUBACCOUNT LOAN",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = SafariGold
                )

                Text(
                    text = "Borrow money from another subaccount. This registers as a DEBT to the lender. The next time the borrower subaccount gets an allocation, it automatically repayments the debt at resource source.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 15.sp
                )

                // Lender Selector
                Text("Lending Subaccount (Creditor):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextWhite)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        val selected = lenderId == acc.id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) MpesaGreen.copy(alpha = 0.2f) else DarkBackground)
                                .border(1.dp, if (selected) MpesaGreen else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { lenderId = acc.id }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(acc.id, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextWhite)
                                Text("${acc.balance.toInt()}", fontSize = 10.sp, color = TextMuted)
                            }
                        }
                    }
                }

                // Borrower Selector
                Text("Borrowing Subaccount (Debtor):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextWhite)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        val selected = borrowerId == acc.id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) DangerRed.copy(alpha = 0.2f) else DarkBackground)
                                .border(1.dp, if (selected) DangerRed else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { borrowerId = acc.id }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(acc.id, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextWhite)
                                Text("${acc.balance.toInt()}", fontSize = 10.sp, color = TextMuted)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Transfer Amount (KSh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text("Reason (e.g. Urgent Fees)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SafariGold, focusedLabelColor = SafariGold),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { viewModel.showMoveFundsDialog = false }) {
                        Text("Cancel", color = WarmSlate)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = SafariGold),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            val reason = reasonText.ifBlank { "Inter-account Help" }
                            viewModel.moveFundsAsDebt(lenderId, borrowerId, amt, reason)
                        }
                    ) {
                        Text("Create Debt", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(viewModel: AppViewModel, config: MpesaConfig) {
    var key by remember { mutableStateOf(config.consumerKey) }
    var secret by remember { mutableStateOf(config.consumerSecret) }
    var passkey by remember { mutableStateOf(config.passkey) }
    var shortcode by remember { mutableStateOf(config.shortcode) }
    var phone by remember { mutableStateOf(config.phoneNumber) }
    var sandbox by remember { mutableStateOf(config.isSandbox) }

    Dialog(onDismissRequest = { viewModel.showSettingsDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface)
        ) {
            LazyColumn(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "DARJA API CONFIGURATION",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MpesaGreen
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Enter your Safaricom Daraja Developer credentials to link with a live or sandbox M-Pesa account. If left blank, the app runs in full interactive Offline Simulation mode.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        lineHeight = 15.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                item {
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it },
                        label = { Text("Consumer Key") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text("Consumer Secret") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = passkey,
                        onValueChange = { passkey = it },
                        label = { Text("Online Passkey") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = shortcode,
                        onValueChange = { shortcode = it },
                        label = { Text("Shortcode (Paybill)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Tester Phone No (2547...)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sandbox Mode", color = TextWhite, fontSize = 13.sp)
                        Switch(
                            checked = sandbox,
                            onCheckedChange = { sandbox = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = MpesaGreen)
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { viewModel.showSettingsDialog = false }) {
                            Text("Cancel", color = WarmSlate)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen),
                            shape = RoundedCornerShape(8.dp),
                            onClick = {
                                viewModel.updateMpesaConfig(key, secret, passkey, shortcode, phone, sandbox)
                            }
                        ) {
                            Text("Save Credentials", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomSubaccountsDialog(viewModel: AppViewModel, accounts: List<Account>) {
    var newAccountName by remember { mutableStateOf("") }
    var newAccountPercent by remember { mutableStateOf("") }

    val subaccounts = accounts.filter { it.id != "CON" }
    val totalPercentage = subaccounts.sumOf { it.allocationPercentage }

    Dialog(onDismissRequest = { viewModel.showCustomSubaccountsDialog = false }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            border = BorderStroke(1.dp, MpesaGreen.copy(alpha = 0.3f))
        ) {
            LazyColumn(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "MANAGE SUBACCOUNTS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MpesaGreen,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Configure custom subaccounts and their allocation ratios. Funds from Consolidated source deposits will split automatically among them.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        lineHeight = 15.sp
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Allocation Sum Status Header
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CardOverlayColor,
                        border = BorderStroke(1.dp, if (totalPercentage == 100.0) MpesaGreen.copy(alpha = 0.3f) else SafariGold.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total Configured Allocation:",
                                    fontSize = 12.sp,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${totalPercentage.toInt()}%",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totalPercentage == 100.0) MpesaGreen else SafariGold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    totalPercentage == 100.0 -> "Perfect allocation! 100% of all deposits will be split amongst subaccounts."
                                    totalPercentage < 100.0 -> "Note: Remaining ${(100.0 - totalPercentage).toInt()}% will stay in Consolidated Fund."
                                    else -> "Note: Exceeds 100%! Ratios will be normalized proportionally to equal 100% on deposit."
                                },
                                fontSize = 10.sp,
                                color = if (totalPercentage == 100.0) MpesaGreen else SafariGold,
                                lineHeight = 13.sp
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Active Subaccounts",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmSlate
                    )
                }

                // Subaccounts List item editors
                items(subaccounts) { acc ->
                    var isEditing by remember { mutableStateOf(false) }
                    var editedName by remember { mutableStateOf(acc.name) }
                    var editedPercent by remember { mutableStateOf(acc.allocationPercentage.toInt().toString()) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardOverlayColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (isEditing) {
                                OutlinedTextField(
                                    value = editedName,
                                    onValueChange = { editedName = it },
                                    label = { Text("Account Name") },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = editedPercent,
                                    onValueChange = { editedPercent = it },
                                    label = { Text("Allocation Percentage (%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { 
                                        isEditing = false
                                        editedName = acc.name
                                        editedPercent = acc.allocationPercentage.toInt().toString()
                                    }) {
                                        Text("Cancel", color = WarmSlate, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Button(
                                        onClick = {
                                            val pct = editedPercent.toDoubleOrNull() ?: acc.allocationPercentage
                                            viewModel.modifySubaccount(acc.id, editedName, pct)
                                            isEditing = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Save", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = TextWhite
                                        )
                                        Text(
                                            text = "ID: ${acc.id} | Ratio: ${acc.allocationPercentage.toInt()}% | Balance: KSh ${String.format(Locale.getDefault(), "%,.1f", acc.balance)}",
                                            fontSize = 11.sp,
                                            color = TextMuted
                                        )
                                    }
                                    
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { isEditing = true }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit subaccount",
                                                tint = TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        
                                        IconButton(onClick = { viewModel.removeSubaccount(acc.id) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete subaccount",
                                                tint = DangerRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Add New Subaccount Section
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Add Custom Subaccount",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MpesaGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardOverlayColor, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newAccountName,
                            onValueChange = { newAccountName = it },
                            label = { Text("Account Name (e.g. Tax Pot)") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen)
                        )
                        
                        OutlinedTextField(
                            value = newAccountPercent,
                            onValueChange = { newAccountPercent = it },
                            label = { Text("Allocation Percentage (%)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MpesaGreen, focusedLabelColor = MpesaGreen)
                        )
                        
                        Button(
                            onClick = {
                                val pct = newAccountPercent.toDoubleOrNull() ?: 0.0
                                viewModel.addCustomSubaccount(newAccountName, pct)
                                newAccountName = ""
                                newAccountPercent = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MpesaGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add", tint = Color.Black)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create Subaccount", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Close Button
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = WarmSlate),
                            shape = RoundedCornerShape(8.dp),
                            onClick = { viewModel.showCustomSubaccountsDialog = false }
                        ) {
                            Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
