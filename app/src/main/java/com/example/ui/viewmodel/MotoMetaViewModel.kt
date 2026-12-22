package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CategoryBreakdown
import com.example.data.CurrencyOption
import com.example.data.GoalCategory
import com.example.data.MonthlyPoint
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.PendingPayment
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.estimateMonthsRemaining
import com.example.data.friendlyFirestoreMessage
import com.example.data.monthFullName
import com.example.data.monthShortName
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class MotoMetaDashboardSnapshot(
    val profile: UserProfile,
    val motorcycle: Motorcycle?,
    val goals: List<SavingsGoal>,
    val deposits: List<SavingsDeposit>,
    val selectedYear: Int,
    val selectedMonth: Int,
    val currentYear: Int,
    val currentMonth: Int,
    val totalSaved: Double,
    val totalGoalsTarget: Double,
    val primaryTargetPrice: Double,
    val thisMonthSaved: Double,
    val monthlySeries: List<MonthlyPoint>,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val averageMonthlyPace: Double,
    val estimatedMonthsLeft: Int?,
    val activeMonthsCount: Int,
    val recentDeposits: List<SavingsDeposit>,
    val selectedMonthDeposits: List<SavingsDeposit>
)

class MotoMetaViewModel(
    private val repository: MotoMetaRepository,
    private val currentUserId: String
) : ViewModel() {

    private val calendar = Calendar.getInstance()
    private val currentYear = calendar.get(Calendar.YEAR)
    private val currentMonth = calendar.get(Calendar.MONTH) + 1

    private val _selectedYear = MutableStateFlow(currentYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(currentMonth)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    @Volatile
    private var attemptedMotoGoalSync = false

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists()
        }
    }

    private val profileFlow: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile()
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError(error, "No se pudo cargar tu perfil.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val motoFlow: StateFlow<UiState<Motorcycle?>> =
        repository.observePrimaryMotorcycle()
            .map<Motorcycle?, UiState<Motorcycle?>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError(error, "No se pudo cargar tu moto.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val goalsFlow: StateFlow<UiState<List<SavingsGoal>>> =
        repository.observeGoals()
            .map<List<SavingsGoal>, UiState<List<SavingsGoal>>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError(error, "No se pudieron cargar tus metas.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val depositsFlow: StateFlow<UiState<List<SavingsDeposit>>> =
        repository.observeDeposits()
            .map<List<SavingsDeposit>, UiState<List<SavingsDeposit>>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError(error, "No se pudieron cargar tus aportes.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val paymentAccounts: StateFlow<List<PaymentAccount>> =
        repository.observePaymentAccounts()
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingPayments: StateFlow<List<PendingPayment>> =
        repository.observePendingPayments()
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val uiState: StateFlow<UiState<MotoMetaDashboardSnapshot>> = combine(
        profileFlow,
        motoFlow,
        goalsFlow,
        depositsFlow,
        combine(_selectedYear, _selectedMonth) { y, m -> y to m }
    ) { profileState, motoState, goalsState, depositsState, (selYear, selMonth) ->
        val firstError = listOf(profileState, motoState, goalsState, depositsState)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (firstError != null) return@combine firstError

        val anyLoading = profileState is UiState.Loading ||
            motoState is UiState.Loading ||
            goalsState is UiState.Loading ||
            depositsState is UiState.Loading
        if (anyLoading) return@combine UiState.Loading

        val profile = (profileState as UiState.Success).data
            ?: UserProfile(userId = currentUserId, monthlyTarget = 500.0, currencyCode = CurrencyOption.PEN.code)
        val moto = (motoState as UiState.Success).data
        val goals = (goalsState as UiState.Success).data
            .sortedByDescending { it.createdAtMillis }
        if (!attemptedMotoGoalSync && moto != null && moto.targetPrice > 0.0 && goals.isEmpty()) {
            attemptedMotoGoalSync = true
            viewModelScope.launch {
                repository.ensurePrimaryMotoGoal(moto)
            }
        }
        val deposits = (depositsState as UiState.Success).data
            .sortedWith(
                compareByDescending<SavingsDeposit> { it.year }
                    .thenByDescending { it.month }
                    .thenByDescending { it.day }
                    .thenByDescending { it.createdAtMillis }
            )

        val totalSaved = goals.sumOf { it.savedAmount }
        val totalGoalsTarget = goals.sumOf { it.targetAmount }
        val primaryTargetPrice = when {
            moto != null && moto.targetPrice > 0.0 -> maxOf(moto.targetPrice, totalGoalsTarget)
            totalGoalsTarget > 0.0 -> totalGoalsTarget
            else -> 0.0
        }

        val thisMonthSaved = deposits
            .filter { it.year.toInt() == currentYear && it.month.toInt() == currentMonth }
            .sumOf { it.amount }

        val yearDeposits = deposits.filter { it.year.toInt() == selYear }
        val carryOverPriorYears = deposits
            .filter { it.year.toInt() < selYear }
            .sumOf { it.amount }
        var runningTotal = carryOverPriorYears
        val monthlySeries = (1..12).map { month ->
            val monthDeps = yearDeposits.filter { it.month.toInt() == month }
            val monthSum = monthDeps.sumOf { it.amount }
            runningTotal += monthSum
            MonthlyPoint(
                month = month,
                shortLabel = monthShortName(month),
                fullLabel = monthFullName(month),
                amount = monthSum,
                cumulativeAmount = runningTotal,
                depositCount = monthDeps.size
            )
        }

        val activeMonthTotals = deposits
            .groupBy { it.year.toInt() to it.month.toInt() }
            .values
            .map { list -> list.sumOf { it.amount } }
        val activeMonthsCount = activeMonthTotals.size
        val averagePace = if (activeMonthsCount > 0) {
            activeMonthTotals.average()
        } else {
            profile.monthlyTarget
        }
        val remaining = (primaryTargetPrice - totalSaved).coerceAtLeast(0.0)
        val estMonths = if (primaryTargetPrice > 0.0) {
            estimateMonthsRemaining(remaining, averagePace)
        } else null

        val categoryBreakdowns = goals
            .groupBy { it.categoryEnum }
            .map { (cat, list) ->
                val catSaved = list.sumOf { it.savedAmount }
                val catTarget = list.sumOf { it.targetAmount }
                val share = if (totalSaved > 0.0) (catSaved / totalSaved).toFloat().coerceIn(0f, 1f) else 0f
                CategoryBreakdown(cat, catSaved, catTarget, share)
            }
            .sortedByDescending { it.target }

        val selectedMonthDeposits = deposits
            .filter { it.year.toInt() == selYear && it.month.toInt() == selMonth }

        UiState.Success(
            MotoMetaDashboardSnapshot(
                profile = profile,
                motorcycle = moto,
                goals = goals,
                deposits = deposits,
                selectedYear = selYear,
                selectedMonth = selMonth,
                currentYear = currentYear,
                currentMonth = currentMonth,
                totalSaved = totalSaved,
                totalGoalsTarget = totalGoalsTarget,
                primaryTargetPrice = primaryTargetPrice,
                thisMonthSaved = thisMonthSaved,
                monthlySeries = monthlySeries,
                categoryBreakdowns = categoryBreakdowns,
                averageMonthlyPace = averagePace,
                estimatedMonthsLeft = estMonths,
                activeMonthsCount = activeMonthsCount,
                recentDeposits = deposits.take(4),
                selectedMonthDeposits = selectedMonthDeposits
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private fun handleFlowError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        return UiState.Error(friendlyFirestoreMessage(rootError, fallback))
    }

    fun selectYear(year: Int) {
        _selectedYear.value = year.coerceIn(2020, currentYear + 1)
    }

    fun selectMonth(month: Int) {
        _selectedMonth.value = month.coerceIn(1, 12)
    }

    fun savePreferences(monthlyTarget: Double, currencyCode: String, onSuccess: () -> Unit = {}) {
        runMutation("Preferencias actualizadas") {
            repository.saveUserPreferences(monthlyTarget, currencyCode).also {
                if (it.isSuccess) onSuccess()
            }
        }
    }

    fun saveMotorcycle(
        name: String,
        brand: String,
        model: String,
        year: Long,
        engineCc: Long,
        targetPrice: Double,
        color: String,
        notes: String,
        photoThumbnailBase64: String?,
        currencyCode: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Tu moto se guardó en la nube") {
            val motoResult = repository.saveMotorcycle(
                name = name,
                brand = brand,
                model = model,
                year = year,
                engineCc = engineCc,
                targetPrice = targetPrice,
                color = color,
                notes = notes,
                photoThumbnailBase64 = photoThumbnailBase64
            )
            if (motoResult.isSuccess && !currencyCode.isNullOrBlank()) {
                val currResult = repository.updateUserCurrency(currencyCode)
                if (currResult.isFailure) return@runMutation currResult
            }
            motoResult.also { if (it.isSuccess) onSuccess() }
        }
    }

    fun createGoal(
        title: String,
        category: GoalCategory,
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createGoal(title, category, targetAmount, targetDate, notes)
            if (result.isSuccess && !currencyCode.isNullOrBlank()) {
                repository.updateUserCurrency(currencyCode)
            }
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Meta creada")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Error al crear la meta.")
            }
        }
    }

    fun updateGoal(
        goalId: String,
        title: String,
        category: GoalCategory,
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Meta actualizada") {
            val goalResult = repository.updateGoal(goalId, title, category, targetAmount, targetDate, notes)
            if (goalResult.isSuccess && !currencyCode.isNullOrBlank()) {
                val currResult = repository.updateUserCurrency(currencyCode)
                if (currResult.isFailure) return@runMutation currResult
            }
            goalResult.also { if (it.isSuccess) onSuccess() }
        }
    }

    fun deleteGoal(goalId: String, onSuccess: () -> Unit = {}) {
        runMutation("Meta eliminada") {
            repository.deleteGoalAndDeposits(goalId).also {
                if (it.isSuccess) onSuccess()
            }
        }
    }

    fun addDeposit(
        goalId: String,
        amount: Double,
        year: Int,
        month: Int,
        day: Int,
        note: String,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Aporte registrado") {
            repository.addDeposit(goalId, amount, year, month, day, note).also {
                if (it.isSuccess) {
                    _selectedYear.value = year
                    _selectedMonth.value = month
                    onSuccess()
                }
            }
        }
    }

    fun deleteDeposit(deposit: SavingsDeposit) {
        runMutation("Aporte eliminado") {
            repository.deleteDeposit(deposit)
        }
    }

    fun savePaymentAccount(
        existingId: String?,
        type: PaymentAccountType,
        label: String,
        holderName: String,
        accountNumber: String,
        interbankCode: String,
        currencyCode: String,
        notes: String,
        qrBase64: String,
        onSuccess: () -> Unit = {}
    ) {
        val message = if (existingId == null) "Cuenta guardada" else "Cuenta actualizada"
        runMutation(message) {
            repository.savePaymentAccount(
                existingId = existingId,
                type = type,
                label = label,
                holderName = holderName,
                accountNumber = accountNumber,
                interbankCode = interbankCode,
                currencyCode = currencyCode,
                notes = notes,
                qrBase64 = qrBase64
            ).also { if (it.isSuccess) onSuccess() }
        }
    }

    fun deletePaymentAccount(accountId: String, onSuccess: () -> Unit = {}) {
        runMutation("Cuenta eliminada") {
            repository.deletePaymentAccount(accountId).also {
                if (it.isSuccess) onSuccess()
            }
        }
    }

    fun dismissPendingPayment(paymentId: String) {
        viewModelScope.launch {
            repository.deletePendingPayment(paymentId)
        }
    }

    fun notifyMessage(message: String) {
        _messages.tryEmit(message)
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = block()
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(successMessage)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Ocurrió un error al guardar los cambios.")
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
