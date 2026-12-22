package com.example.ui.viewmodel

import com.example.data.ProfileCurrency
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CurrencyOption
import com.example.data.CurrencyTotal
import com.example.data.Money
import com.example.data.money
import com.example.data.totalsByCurrency
import java.io.File
import com.example.data.MonthlyPoint
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.PendingPayment
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.UiState
import com.example.data.GoalPhotoChange
import com.example.data.PhotoStorage
import com.example.data.SavingsEstimate
import com.example.data.computeSavingsEstimate
import com.example.ui.components.GoalPhotoRevision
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
    val userId: String,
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
    val averageMonthlyPace: Double,
    val estimatedMonthsLeft: Int?,
    val activeMonthsCount: Int,
    val recentDeposits: List<SavingsDeposit>,
    val selectedMonthDeposits: List<SavingsDeposit>,
    /** Home: total saved across all goals. */
    val homeSaved: Double = 0.0,
    /** Home: total target across all goals. */
    val homeTarget: Double = 0.0,
    /** Home: estimate based only on real deposits. */
    val homeEstimate: SavingsEstimate = SavingsEstimate.NoDeposits,
    /** One total per currency across all goals (never mixed). */
    val goalTotals: List<CurrencyTotal> = emptyList()
) {
    /** Totals of goals in a currency other than the profile's (shown apart, never added). */
    val otherCurrencyTotals: List<CurrencyTotal>
        get() = goalTotals.filter { it.money != profile.money }
}

class MotoMetaViewModel(
    private val repository: MotoMetaRepository,
    private val currentUserId: String,
    private val appContext: Context? = null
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

        // Amounts in different currencies are never added together: every total below uses only
        // the goals (and their deposits) in the profile's currency. Other currencies are listed apart.
        // Must be set before any Money/format call so "Otra" shows the profile's own symbol
        ProfileCurrency.customSymbol = profile.currencySymbol
        val primaryMoney = profile.money
        val primaryGoals = goals.filter { it.money(profile.currencyCode) == primaryMoney }
        val goalById = goals.associateBy { it.id }
        val primaryDeposits = deposits.filter { dep ->
            val goal = goalById[dep.goalId]
            goal == null || goal.money(profile.currencyCode) == primaryMoney
        }
        val goalTotals = totalsByCurrency(goals, profile.currencyCode)

        val totalSaved = primaryGoals.sumOf { it.savedAmount }
        val totalGoalsTarget = primaryGoals.sumOf { it.targetAmount }
        val primaryTargetPrice = when {
            moto != null && moto.targetPrice > 0.0 -> maxOf(moto.targetPrice, totalGoalsTarget)
            totalGoalsTarget > 0.0 -> totalGoalsTarget
            else -> 0.0
        }

        val thisMonthSaved = primaryDeposits
            .filter { it.year.toInt() == currentYear && it.month.toInt() == currentMonth }
            .sumOf { it.amount }

        val yearDeposits = primaryDeposits.filter { it.year.toInt() == selYear }
        val carryOverPriorYears = primaryDeposits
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

        val activeMonthTotals = primaryDeposits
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

        val selectedMonthDeposits = deposits
            .filter { it.year.toInt() == selYear && it.month.toInt() == selMonth }

        val homeEstimate = computeSavingsEstimate(
            deposits = primaryDeposits,
            totalTarget = totalGoalsTarget,
            totalSaved = totalSaved,
            currentYear = currentYear,
            currentMonth = currentMonth
        )

        UiState.Success(
            MotoMetaDashboardSnapshot(
                userId = currentUserId,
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
                averageMonthlyPace = averagePace,
                estimatedMonthsLeft = estMonths,
                activeMonthsCount = activeMonthsCount,
                recentDeposits = deposits.take(4),
                selectedMonthDeposits = selectedMonthDeposits,
                homeSaved = totalSaved,
                homeTarget = totalGoalsTarget,
                homeEstimate = homeEstimate,
                goalTotals = goalTotals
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

    /** Changes only the name shown in the app (Firebase account display name). */
    fun updateDisplayName(name: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repository.updateDisplayName(name)
            result.onFailure { _messages.tryEmit("No se pudo guardar tu nombre.") }
            onResult(result.isSuccess)
        }
    }

    /** Auto-save of the monthly target (Perfil). No toast: the screen shows "Guardado" itself. */
    fun saveMonthlyTarget(profile: UserProfile, monthlyTarget: Double, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repository.saveUserPreferences(monthlyTarget, profile.currencyCode, profile.currencySymbol)
            onResult(result.isSuccess)
        }
    }

    /**
     * Changes the main currency. Amounts are never converted: goals saved without their own
     * currency first get the current one written on them, so they keep showing the same money.
     */
    fun changeMainCurrency(profile: UserProfile, currencyCode: String, currencySymbol: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repository.pinLegacyGoalsCurrency(profile.currencyCode, profile.currencySymbol)
                .mapCatching {
                    repository.saveUserPreferences(profile.monthlyTarget, currencyCode, currencySymbol).getOrThrow()
                }
            result.onFailure { err -> _messages.tryEmit(err.message ?: "No se pudo cambiar la moneda.") }
            onResult(result.isSuccess)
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
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String,
        currencySymbol: String,
        photoChange: GoalPhotoChange = GoalPhotoChange.Keep,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createGoal(title, targetAmount, targetDate, notes, currencyCode, currencySymbol)
            result.getOrNull()?.let { newId -> applyGoalPhotoChange(newId, photoChange) }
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
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String,
        currencySymbol: String,
        photoChange: GoalPhotoChange = GoalPhotoChange.Keep,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Meta actualizada") {
            val goalResult = repository.updateGoal(goalId, title, targetAmount, targetDate, notes, currencyCode, currencySymbol)
            if (goalResult.isSuccess) applyGoalPhotoChange(goalId, photoChange)
            goalResult.also { if (it.isSuccess) onSuccess() }
        }
    }

    fun deleteGoal(goalId: String, onSuccess: () -> Unit = {}) {
        runMutation("Meta eliminada") {
            repository.deleteGoalAndDeposits(goalId).also {
                if (it.isSuccess) {
                    applyGoalPhotoChange(goalId, GoalPhotoChange.Remove)
                    onSuccess()
                }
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
            }.map { }
        }
    }

    /**
     * One-tap deposit from Home. Reports the new deposit id so the UI can offer "Deshacer".
     * Ignored while another save is running, to avoid double taps creating duplicates.
     */
    fun quickDeposit(goalId: String, amount: Double, onAdded: (depositId: String) -> Unit) {
        if (_isSaving.value) return
        val now = Calendar.getInstance()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addDeposit(
                goalId = goalId,
                amount = amount,
                year = now.get(Calendar.YEAR),
                month = now.get(Calendar.MONTH) + 1,
                day = now.get(Calendar.DAY_OF_MONTH),
                note = "Aporte rápido"
            )
            _isSaving.value = false
            result.onSuccess { id -> onAdded(id) }
                .onFailure { err -> _messages.tryEmit(err.message ?: "No se pudo registrar el aporte.") }
        }
    }

    /** Reverts a quick deposit (removes it and subtracts it from its goal). */
    fun undoQuickDeposit(depositId: String, goalId: String, amount: Double) {
        runMutation("Aporte deshecho") {
            repository.deleteDeposit(SavingsDeposit(id = depositId, goalId = goalId, amount = amount))
        }
    }

    /** Sets a goal's photo straight from the Goals list ("Agregar foto"), without opening the form. */
    fun setGoalPhoto(goalId: String, draft: File) {
        viewModelScope.launch {
            applyGoalPhotoChange(goalId, GoalPhotoChange.Replace(draft))
            _messages.tryEmit("Foto guardada")
        }
    }

    private suspend fun applyGoalPhotoChange(goalId: String, change: GoalPhotoChange) {
        val ctx = appContext ?: return
        when (change) {
            GoalPhotoChange.Keep -> return
            GoalPhotoChange.Remove -> PhotoStorage.deleteGoalPhoto(ctx, goalId)
            is GoalPhotoChange.Replace -> PhotoStorage.commitGoalPhoto(ctx, goalId, change.draft)
                .onFailure { _messages.tryEmit("La meta se guardó, pero no se pudo guardar la foto.") }
        }
        GoalPhotoRevision.bump()
    }

    /** Deletes right away; [onDeleted] shows the "Deshacer" bar (no extra toast). */
    fun deleteDeposit(deposit: SavingsDeposit, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDeposit(deposit)
                .onSuccess { onDeleted() }
                .onFailure { err -> _messages.tryEmit(err.message ?: "No se pudo borrar el aporte.") }
        }
    }

    /** "Deshacer": puts the deposit back with its same id, date, goal and note. */
    fun restoreDeposit(deposit: SavingsDeposit) {
        viewModelScope.launch {
            repository.restoreDeposit(deposit)
                .onFailure { err -> _messages.tryEmit(err.message ?: "No se pudo recuperar el aporte.") }
        }
    }

    /** Progreso always opens on the current month. */
    fun showCurrentMonth() {
        _selectedYear.value = currentYear
        _selectedMonth.value = currentMonth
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
        currencySymbol: String = "",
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
                qrBase64 = qrBase64,
                currencySymbol = currencySymbol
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
