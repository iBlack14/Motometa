package com.example.ui

import com.example.data.Money
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.MotoMetaRepository
import com.example.data.SavingsGoal
import com.example.data.UiState
import com.example.notifications.EfectibankPaymentBus
import com.example.notifications.GmailEfectibankSync
import com.example.notifications.GmailSyncOutcome
import com.example.ui.auth.findActivity
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.FloatingDockItem
import com.example.ui.components.FloatingNavDock
import com.example.ui.components.MotoMetaIsotipo
import com.example.ui.components.MotoMetaWordmarkLogo
import com.example.ui.components.MotoToastData
import com.example.ui.components.MotoToastHost
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.ProgressScreen
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Target
import com.composables.icons.lucide.TrendingUp
import com.example.ui.sheets.DepositSheet
import com.example.ui.sheets.GoalDetailSheet
import com.example.ui.sheets.GoalFormScreen
import com.example.data.formatMoney
import com.example.data.money
import com.example.ui.sheets.MotorcycleEditorSheet
import com.example.ui.sheets.AccountsScreen
import com.example.ui.sheets.ProfileScreen
import com.example.ui.viewmodel.MotoMetaViewModel
import com.example.ui.components.GoalPhotoRevision
import com.example.ui.theme.HomeBackground
import com.example.data.formatCurrency
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

private enum class MotoTab(
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String
) {
    HOME("Inicio", Lucide.House, Lucide.House, "nav_home"),
    GOALS("Metas", Lucide.Target, Lucide.Target, "nav_goals"),
    PROGRESS("Progreso", Lucide.TrendingUp, Lucide.TrendingUp, "nav_progress")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotoMetaApp(
    currentUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentUserId = currentUser.uid
    val databaseId = remember(context) { context.applicationContext.getString(R.string.firestore_database_id) }
    val firestoreResult = remember(databaseId) { runCatching { FirebaseFirestore.getInstance(databaseId) } }
    val firestore = firestoreResult.getOrNull()
    if (firestore == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No se pudo conectar con la base de datos en la nube (${firestoreResult.exceptionOrNull()?.message ?: "error de inicio"}).",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
        return
    }
    val viewModel: MotoMetaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                MotoMetaViewModel(
                    repository = MotoMetaRepository(firestore),
                    currentUserId = currentUserId,
                    appContext = context.applicationContext
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val paymentAccounts by viewModel.paymentAccounts.collectAsStateWithLifecycle()
    val pendingPayments by viewModel.pendingPayments.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var activeToast by remember { mutableStateOf<MotoToastData?>(null) }
    val undoSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var nextToastId by remember { mutableIntStateOf(0) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            nextToastId++
            activeToast = MotoToastData(id = nextToastId.toLong(), message = message)
        }
    }

    var currentTab by remember { mutableStateOf(MotoTab.HOME) }
    // Progreso always opens on the current month
    LaunchedEffect(currentTab) {
        if (currentTab == MotoTab.PROGRESS) viewModel.showCurrentMonth()
    }
    var photoRevision by remember { mutableIntStateOf(0) }

    var showMotoSheet by remember { mutableStateOf(false) }
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var detailGoalId by remember { mutableStateOf<String?>(null) }
    var showDepositSheet by remember { mutableStateOf(false) }
    var depositPreselectedGoalId by remember { mutableStateOf<String?>(null) }
    var depositPrefillAmount by remember { mutableStateOf("") }
    var depositPrefillNote by remember { mutableStateOf("") }
    var activePendingPaymentId by remember { mutableStateOf<String?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showPaymentAccountsSheet by remember { mutableStateOf(false) }

    val pendingEfectibankPayment by EfectibankPaymentBus.pendingPayment.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastGmailSyncAt by remember { mutableStateOf(0L) }
    LaunchedEffect(currentUserId) {
        if (GmailEfectibankSync.isLinked(context)) {
            val activity = context.findActivity() ?: return@LaunchedEffect
            lastGmailSyncAt = System.currentTimeMillis()
            val outcome = GmailEfectibankSync.authorizeAndSync(activity)
            if (outcome is GmailSyncOutcome.Synced) {
                EfectibankPaymentBus.emitAll(outcome.payments)
            }
        }
    }
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && GmailEfectibankSync.isLinked(context)) {
                val now = System.currentTimeMillis()
                if (now - lastGmailSyncAt >= 15_000L) {
                    lastGmailSyncAt = now
                    val activity = context.findActivity()
                    if (activity != null) {
                        scope.launch {
                            val outcome = GmailEfectibankSync.authorizeAndSync(activity)
                            if (outcome is GmailSyncOutcome.Synced) {
                                outcome.payments.firstOrNull()?.let { EfectibankPaymentBus.emit(it) }
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(pendingEfectibankPayment, uiState) {
        val payment = pendingEfectibankPayment ?: return@LaunchedEffect
        val snapshot = (uiState as? UiState.Success)?.data ?: return@LaunchedEffect
        val targetGoal = snapshot.goals.firstOrNull { !it.completed }
            ?: snapshot.goals.firstOrNull()
        if (targetGoal != null) {
            val cal = java.util.Calendar.getInstance()
            val yr = cal.get(java.util.Calendar.YEAR)
            val mo = cal.get(java.util.Calendar.MONTH) + 1
            val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
            EfectibankPaymentBus.consume()
            viewModel.addDeposit(
                goalId = targetGoal.id,
                amount = payment.amount,
                year = yr,
                month = mo,
                day = day,
                note = payment.note
            ) {
                viewModel.notifyMessage("Pago Efectibank registrado: S/ ${payment.amountText} en ${targetGoal.title}")
            }
        } else {
            depositPreselectedGoalId = null
            depositPrefillAmount = payment.amountText
            depositPrefillNote = payment.note
            showDepositSheet = true
            EfectibankPaymentBus.consume()
        }
    }

    if (currentTab != MotoTab.HOME) {
        BackHandler { currentTab = MotoTab.HOME }
    }

    val dockItems = remember {
        MotoTab.entries.map {
            FloatingDockItem(
                id = it.name,
                label = it.label,
                activeIcon = it.activeIcon,
                inactiveIcon = it.inactiveIcon,
                testTag = it.testTag
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(HomeBackground)
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    MotoTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.statusBars,
                    containerColor = Color.Transparent,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            title = {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                                    },
                                    label = "topbar_brand"
                                ) { tab ->
                                    if (tab == MotoTab.HOME) {
                                        MotoMetaWordmarkLogo(
                                            onDarkBackground = false,
                                            height = 28.dp
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            MotoMetaIsotipo(size = 28.dp)
                                            Text(
                                                text = when (tab) {
                                                    MotoTab.GOALS -> "Mis metas"
                                                    MotoTab.PROGRESS -> "Progreso"
                                                    MotoTab.HOME -> ""
                                                },
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            )
                                        }
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showProfileSheet = true },
                                    modifier = Modifier.testTag("open_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = "Cuenta y preferencias",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        if (useRail && uiState is UiState.Success) {
                            FloatingActionButton(
                                onClick = {
                                    val snap = (uiState as UiState.Success).data
                                    if (currentTab == MotoTab.GOALS || snap.goals.isEmpty()) {
                                        editingGoal = null
                                        showGoalEditor = true
                                    } else {
                                        depositPreselectedGoalId = snap.goals.firstOrNull()?.id
                                        showDepositSheet = true
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Acción rápida")
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (val state = uiState) {
                            UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "Cargando tu garaje...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val snapshot = state.data
                                val contentModifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)

                                // Smooth directional slide + fade transition between tabs
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        val forward = targetState.ordinal >= initialState.ordinal
                                        val slideOffset = { width: Int -> if (forward) width / 8 else -width / 8 }
                                        (slideInHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            initialOffsetX = slideOffset
                                        ) + fadeIn(tween(240))) togetherWith
                                            (slideOutHorizontally(
                                                animationSpec = tween(180),
                                                targetOffsetX = { width -> if (forward) -width / 10 else width / 10 }
                                            ) + fadeOut(tween(150)))
                                    },
                                    label = "tab_content_transition"
                                ) { tab ->
                                    when (tab) {
                                        MotoTab.HOME -> DashboardScreen(
                                            userId = currentUserId,
                                            snapshot = snapshot,
                                            photoRevision = photoRevision,
                                            isSaving = isSaving,
                                            onEditMotorcycle = { showMotoSheet = true },
                                            onQuickDeposit = { goal, amount ->
                                                viewModel.quickDeposit(goal.id, amount) { depositId ->
                                                    scope.launch {
                                                        undoSnackbar.currentSnackbarData?.dismiss()
                                                        val result = undoSnackbar.showSnackbar(
                                                            message = "Aportaste ${formatCurrency(amount, snapshot.profile.currencyCode)} a ${goal.title}",
                                                            actionLabel = "Deshacer",
                                                            withDismissAction = true,
                                                            duration = SnackbarDuration.Long
                                                        )
                                                        if (result == SnackbarResult.ActionPerformed) {
                                                            viewModel.undoQuickDeposit(depositId, goal.id, amount)
                                                        }
                                                    }
                                                }
                                            },
                                            onOpenGoal = { goal -> detailGoalId = goal.id },
                                            onEditGoal = { goal ->
                                                editingGoal = goal
                                                showGoalEditor = true
                                            },
                                            onOpenGoals = { currentTab = MotoTab.GOALS },
                                            onOpenProgress = { currentTab = MotoTab.PROGRESS },
                                            onCreateGoal = {
                                                editingGoal = null
                                                showGoalEditor = true
                                            },
                                            modifier = contentModifier
                                        )
                                        MotoTab.GOALS -> GoalsScreen(
                                            snapshot = snapshot,
                                            onCreateGoal = {
                                                editingGoal = null
                                                showGoalEditor = true
                                            },
                                            onOpenGoalDetail = { goal -> detailGoalId = goal.id },
                                            onEditGoal = { goal ->
                                                editingGoal = goal
                                                showGoalEditor = true
                                            },
                                            onDepositToGoal = { goal ->
                                                depositPreselectedGoalId = goal.id
                                                showDepositSheet = true
                                            },
                                            onSetGoalPhoto = { goal, draft -> viewModel.setGoalPhoto(goal.id, draft) },
                                            onEditMotorcycle = { showMotoSheet = true },
                                            modifier = contentModifier
                                        )
                                        MotoTab.PROGRESS -> ProgressScreen(
                                            snapshot = snapshot,
                                            onSelectYear = viewModel::selectYear,
                                            onSelectMonth = viewModel::selectMonth,
                                            onEditMonthlyTarget = { showProfileSheet = true },
                                            onAddDeposit = {
                                                depositPreselectedGoalId = null
                                                showDepositSheet = true
                                            },
                                            onDeleteDeposit = { dep ->
                                                val depMoney = snapshot.goals.firstOrNull { it.id == dep.goalId }
                                                    ?.money(snapshot.profile.currencyCode)
                                                    ?: Money.of(snapshot.profile.currencyCode)
                                                viewModel.deleteDeposit(dep) {
                                                    scope.launch {
                                                        undoSnackbar.currentSnackbarData?.dismiss()
                                                        // Shown for 6 seconds; "Deshacer" puts it back in the same place
                                                        val result = withTimeoutOrNull(6_000) {
                                                            undoSnackbar.showSnackbar(
                                                                message = "Aporte de ${formatMoney(dep.amount, depMoney)} borrado",
                                                                actionLabel = "Deshacer",
                                                                duration = SnackbarDuration.Indefinite
                                                            )
                                                        }
                                                        if (result == SnackbarResult.ActionPerformed) {
                                                            viewModel.restoreDeposit(dep)
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = contentModifier
                                        )
                                    }
                                }

                                // --- Modal Sheets ---
                                if (showMotoSheet) {
                                    MotorcycleEditorSheet(
                                        userId = currentUserId,
                                        existing = snapshot.motorcycle,
                                        currencyCode = snapshot.profile.currencyCode,
                                        isSaving = isSaving,
                                        onDismiss = { showMotoSheet = false },
                                        onSave = { name, brand, model, year, cc, price, color, notes, thumb, currency ->
                                            viewModel.saveMotorcycle(
                                                name, brand, model, year, cc, price, color, notes, thumb,
                                                currencyCode = currency,
                                                onSuccess = {
                                                    photoRevision++
                                                    GoalPhotoRevision.bump()
                                                    showMotoSheet = false
                                                }
                                            )
                                        }
                                    )
                                }

                                if (showGoalEditor) {
                                    val target = editingGoal
                                    val targetDeposits = target?.let { g -> snapshot.deposits.filter { it.goalId == g.id } }.orEmpty()
                                    GoalFormScreen(
                                        existing = target,
                                        defaultCurrencyCode = snapshot.profile.currencyCode,
                                        userId = currentUserId,
                                        motorcycle = snapshot.motorcycle,
                                        isSaving = isSaving,
                                        existingDepositsCount = targetDeposits.size,
                                        existingDepositsTotal = target?.takeIf { targetDeposits.isNotEmpty() }?.let { g ->
                                            formatMoney(targetDeposits.sumOf { it.amount }, g.money(snapshot.profile.currencyCode))
                                        },
                                        onDismiss = {
                                            showGoalEditor = false
                                            editingGoal = null
                                        },
                                        onSave = { form ->
                                            if (target == null) {
                                                viewModel.createGoal(
                                                    form.title, form.amount, form.targetDateIso, form.notes,
                                                    currencyCode = form.currencyCode,
                                                    currencySymbol = form.currencySymbol,
                                                    photoChange = form.photoChange
                                                ) {
                                                    showGoalEditor = false
                                                }
                                            } else {
                                                viewModel.updateGoal(
                                                    target.id, form.title, form.amount, form.targetDateIso, form.notes,
                                                    currencyCode = form.currencyCode,
                                                    currencySymbol = form.currencySymbol,
                                                    photoChange = form.photoChange
                                                ) {
                                                    showGoalEditor = false
                                                    editingGoal = null
                                                }
                                            }
                                        },
                                        onDelete = target?.let { g ->
                                            {
                                                viewModel.deleteGoal(g.id) {
                                                    showGoalEditor = false
                                                    editingGoal = null
                                                    detailGoalId = null
                                                }
                                            }
                                        },
                                        onEditMotoPhoto = {
                                            showGoalEditor = false
                                            editingGoal = null
                                            showMotoSheet = true
                                        }
                                    )
                                }

                                val activeDetailGoal = detailGoalId?.let { id ->
                                    snapshot.goals.firstOrNull { it.id == id }
                                }
                                if (activeDetailGoal != null) {
                                    val goalDeposits = snapshot.deposits.filter { it.goalId == activeDetailGoal.id }
                                    GoalDetailSheet(
                                        goal = activeDetailGoal,
                                        deposits = goalDeposits,
                                        currencyCode = snapshot.profile.currencyCode,
                                        onDismiss = { detailGoalId = null },
                                        onAddDeposit = {
                                            detailGoalId = null
                                            depositPreselectedGoalId = activeDetailGoal.id
                                            showDepositSheet = true
                                        },
                                        onEditGoal = {
                                            detailGoalId = null
                                            editingGoal = activeDetailGoal
                                            showGoalEditor = true
                                        },
                                        onDeleteDeposit = viewModel::deleteDeposit,
                                        userId = currentUserId,
                                        motorcycle = snapshot.motorcycle
                                    )
                                }

                                if (showDepositSheet) {
                                    DepositSheet(
                                        goals = snapshot.goals,
                                        preselectedGoalId = depositPreselectedGoalId,
                                        currencyCode = snapshot.profile.currencyCode,
                                        isSaving = isSaving,
                                        userId = currentUserId,
                                        motorcycle = snapshot.motorcycle,
                                        initialAmount = depositPrefillAmount,
                                        initialNote = depositPrefillNote,
                                        onDismiss = {
                                            showDepositSheet = false
                                            depositPrefillAmount = ""
                                            depositPrefillNote = ""
                                            activePendingPaymentId = null
                                        },
                                        onCreateGoalRequested = {
                                            showDepositSheet = false
                                            depositPrefillAmount = ""
                                            depositPrefillNote = ""
                                            activePendingPaymentId = null
                                            editingGoal = null
                                            showGoalEditor = true
                                        },
                                        onSave = { goalId, amount, yr, mo, day, note ->
                                            val pendingIdToClear = activePendingPaymentId
                                            viewModel.addDeposit(goalId, amount, yr, mo, day, note) {
                                                if (pendingIdToClear != null) {
                                                    viewModel.dismissPendingPayment(pendingIdToClear)
                                                }
                                                showDepositSheet = false
                                                depositPrefillAmount = ""
                                                depositPrefillNote = ""
                                                activePendingPaymentId = null
                                            }
                                        }
                                    )
                                }

                                val nextCloudPayment = pendingPayments.firstOrNull()
                                if (nextCloudPayment != null && !showDepositSheet) {
                                    val amountLabel = if (nextCloudPayment.amount % 1.0 == 0.0) {
                                        nextCloudPayment.amount.toLong().toString()
                                    } else {
                                        String.format(java.util.Locale.US, "%.2f", nextCloudPayment.amount)
                                    }
                                    androidx.compose.material3.AlertDialog(
                                        onDismissRequest = { },
                                        title = {
                                            Text(
                                                text = "Pago Efectibank detectado",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        text = {
                                            val detail = buildString {
                                                append("Monto recibido: S/ $amountLabel")
                                                if (nextCloudPayment.senderName.isNotBlank()) {
                                                    append("\nDe: ${nextCloudPayment.senderName}")
                                                }
                                                if (nextCloudPayment.rawDate.isNotBlank()) {
                                                    append("\nFecha: ${nextCloudPayment.rawDate}")
                                                }
                                            }
                                            Text(detail)
                                        },
                                        confirmButton = {
                                            androidx.compose.material3.Button(
                                                onClick = {
                                                    depositPreselectedGoalId = snapshot.goals.firstOrNull { !it.completed }?.id
                                                        ?: snapshot.goals.firstOrNull()?.id
                                                    depositPrefillAmount = amountLabel
                                                    depositPrefillNote = nextCloudPayment.note.ifBlank {
                                                        if (nextCloudPayment.senderName.isNotBlank()) {
                                                            "Efectibank • ${nextCloudPayment.senderName}"
                                                        } else {
                                                            "Pago Efectibank"
                                                        }
                                                    }
                                                    activePendingPaymentId = nextCloudPayment.id
                                                    showDepositSheet = true
                                                }
                                            ) {
                                                Text("Registrar ingreso")
                                            }
                                        },
                                        dismissButton = {
                                            androidx.compose.material3.TextButton(
                                                onClick = {
                                                    viewModel.dismissPendingPayment(nextCloudPayment.id)
                                                }
                                            ) {
                                                Text("Ignorar")
                                            }
                                        }
                                    )
                                }

                                if (showProfileSheet) {
                                    ProfileScreen(
                                        userId = currentUserId,
                                        userEmail = currentUser.email,
                                        userName = currentUser.displayName,
                                        userPhotoUrl = currentUser.photoUrl?.toString(),
                                        profile = snapshot.profile,
                                        motorcycle = snapshot.motorcycle,
                                        remainingToGoals = (snapshot.homeTarget - snapshot.homeSaved).coerceAtLeast(0.0),
                                        hasGoals = snapshot.homeTarget > 0.0,
                                        onDismiss = { showProfileSheet = false },
                                        onSaveMonthlyTarget = { value, done ->
                                            viewModel.saveMonthlyTarget(snapshot.profile, value, done)
                                        },
                                        onChangeCurrency = { code, symbol, done ->
                                            viewModel.changeMainCurrency(snapshot.profile, code, symbol, done)
                                        },
                                        onSaveName = viewModel::updateDisplayName,
                                        onEditMotorcycle = {
                                            showProfileSheet = false
                                            showMotoSheet = true
                                        },
                                        // Accounts open on top of the profile: closing them goes back to it
                                        onOpenAccounts = { showPaymentAccountsSheet = true },
                                        onSignOut = {
                                            showProfileSheet = false
                                            onSignOut()
                                        }
                                    )
                                }

                                if (showPaymentAccountsSheet) {
                                    AccountsScreen(
                                        accounts = paymentAccounts,
                                        isSaving = isSaving,
                                        defaultCurrencyCode = snapshot.profile.currencyCode,
                                        defaultCurrencySymbol = snapshot.profile.currencySymbol,
                                        onDismiss = { showPaymentAccountsSheet = false },
                                        onSaveAccount = { existing, r, onSuccess ->
                                            viewModel.savePaymentAccount(
                                                existingId = existing?.id,
                                                type = r.type,
                                                label = r.label,
                                                holderName = r.holderName,
                                                accountNumber = r.accountNumber,
                                                interbankCode = r.interbankCode,
                                                currencyCode = r.currencyCode,
                                                notes = r.notes,
                                                qrBase64 = r.qrBase64,
                                                currencySymbol = r.currencySymbol,
                                                onSuccess = onSuccess
                                            )
                                        },
                                        onDeleteAccount = viewModel::deletePaymentAccount,
                                        onNotify = viewModel::notifyMessage
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Pill Navigation Dock + Quick Action "+"
                if (!useRail && uiState is UiState.Success) {
                    val snapshot = (uiState as UiState.Success).data
                    FloatingNavDock(
                        items = dockItems,
                        selectedIndex = currentTab.ordinal,
                        onSelect = { idx -> currentTab = MotoTab.entries[idx] },
                        onQuickAction = {
                            if (snapshot.goals.isEmpty()) {
                                editingGoal = null
                                showGoalEditor = true
                            } else {
                                // "+ Ahorrar" asks which goal the money is for.
                                depositPreselectedGoalId = null
                                showDepositSheet = true
                            }
                        },
                        quickActionLabel = "Ahorrar",
                        quickActionContentDescription = if (snapshot.goals.isEmpty()) {
                            "Ahorrar: primero crea una meta"
                        } else {
                            "Ahorrar: registrar un aporte"
                        },
                        backgroundColor = HomeBackground,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // "Deshacer" bar for quick deposits, shown just above the bottom menu
                SnackbarHost(
                    hostState = undoSnackbar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Color(0xFF0F1B2A),
                        contentColor = Color.White,
                        actionColor = Color(0xFF7CC4F0),
                        dismissActionContentColor = Color.White
                    )
                }

                // Floating top-pill notification toast (never overlaps CTA or dock)
                MotoToastHost(
                    toast = activeToast,
                    onDismiss = { activeToast = null },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
