package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MotoMetaRepository(
    private val db: MotoMetaDatabase,
    private val userId: String
) {
    private val userDao = db.userDao()
    private val motoDao = db.motorcycleDao()
    private val goalsDao = db.goalsDao()
    private val depositsDao = db.depositsDao()

    fun observeUserProfile(targetUserId: String): Flow<UserProfile?> =
        userDao.observeById(targetUserId).map { entity ->
            entity?.let {
                UserProfile(
                    userId = it.id,
                    displayName = it.displayName,
                    email = it.email,
                    monthlyTarget = it.monthlyTarget,
                    currencyCode = it.currencyCode,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    fun observePrimaryMotorcycle(targetUserId: String): Flow<Motorcycle?> =
        motoDao.observeByUser(targetUserId).map { entity ->
            entity?.let {
                Motorcycle(
                    userId = it.userId,
                    name = it.name,
                    brand = it.brand,
                    model = it.model,
                    year = it.year,
                    engineCc = it.engineCc,
                    targetPrice = it.targetPrice,
                    color = it.color,
                    notes = it.notes,
                    photoThumbnailBase64 = it.photoThumbnailBase64,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    fun observeGoals(targetUserId: String): Flow<List<SavingsGoal>> =
        goalsDao.observeByUser(targetUserId).map { list ->
            list.map {
                SavingsGoal(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    category = it.category,
                    targetAmount = it.targetAmount,
                    savedAmount = it.savedAmount,
                    targetDate = it.targetDate,
                    notes = it.notes,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    fun observeDeposits(targetUserId: String): Flow<List<SavingsDeposit>> =
        depositsDao.observeByUser(targetUserId).map { list ->
            list.map {
                SavingsDeposit(
                    id = it.id,
                    userId = it.userId,
                    goalId = it.goalId,
                    goalTitle = it.goalTitle,
                    category = it.category,
                    amount = it.amount,
                    year = it.year,
                    month = it.month,
                    day = it.day,
                    note = it.note,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    suspend fun saveUserPreferences(
        monthlyTarget: Double,
        currencyCode: String
    ): Result<Unit> = runMutation {
        require(monthlyTarget > 0.0 && monthlyTarget <= MAX_AMOUNT) {
            "La meta mensual debe ser mayor a 0."
        }
        val validCurrency = CurrencyOption.fromCode(currencyCode).code
        userDao.updatePreferences(userId, monthlyTarget, validCurrency, System.currentTimeMillis())
    }

    suspend fun saveMotorcycle(
        name: String,
        brand: String,
        model: String,
        year: Long,
        engineCc: Long,
        targetPrice: Double,
        color: String,
        notes: String,
        photoThumbnailBase64: String?
    ): Result<Unit> = runMutation {
        val cleanName = name.trim()
        val cleanBrand = brand.trim()
        val cleanModel = model.trim()
        val cleanColor = color.trim().take(40)
        val cleanNotes = notes.trim().take(300)
        require(cleanName.length in 1..60) { "El nombre debe tener entre 1 y 60 caracteres." }
        require(cleanBrand.length in 1..40) { "La marca debe tener entre 1 y 40 caracteres." }
        require(cleanModel.length in 1..50) { "El modelo debe tener entre 1 y 50 caracteres." }
        require(year in 1950L..2035L) { "El año debe estar entre 1950 y 2035." }
        require(engineCc in 0L..3500L) { "La cilindrada debe estar entre 0 y 3500 cc." }
        require(targetPrice > 0.0 && targetPrice <= MAX_AMOUNT) { "El precio meta debe ser mayor a 0." }

        val existing = motoDao.getByUser(userId)
        val now = System.currentTimeMillis()
        val safeThumb = photoThumbnailBase64?.takeIf { it.length <= MAX_THUMB_BASE64 }
            ?: existing?.photoThumbnailBase64
            ?: ""

        motoDao.upsert(
            MotorcycleEntity(
                userId = userId,
                name = cleanName,
                brand = cleanBrand,
                model = cleanModel,
                year = year,
                engineCc = engineCc,
                targetPrice = targetPrice,
                color = cleanColor,
                notes = cleanNotes,
                photoThumbnailBase64 = safeThumb,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun createGoal(
        title: String,
        category: GoalCategory,
        targetAmount: Double,
        targetDate: String,
        notes: String
    ): Result<String> = try {
        val cleanTitle = title.trim()
        val cleanDate = targetDate.trim()
        val cleanNotes = notes.trim().take(240)
        require(cleanTitle.length in 1..60) { "El título debe tener entre 1 y 60 caracteres." }
        require(targetAmount > 0.0 && targetAmount <= MAX_AMOUNT) { "La meta debe ser mayor a 0." }
        require(cleanDate.isEmpty() || ISO_DATE_REGEX.matches(cleanDate)) {
            "La fecha debe tener formato AAAA-MM-DD."
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        goalsDao.insert(
            SavingsGoalEntity(
                id = id,
                userId = userId,
                title = cleanTitle,
                category = category.name,
                targetAmount = targetAmount,
                savedAmount = 0.0,
                targetDate = cleanDate,
                notes = cleanNotes,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateGoal(
        goalId: String,
        title: String,
        category: GoalCategory,
        targetAmount: Double,
        targetDate: String,
        notes: String
    ): Result<Unit> = runMutation {
        require(goalId.isNotBlank()) { "ID de meta inválido." }
        val cleanTitle = title.trim()
        val cleanDate = targetDate.trim()
        val cleanNotes = notes.trim().take(240)
        require(cleanTitle.length in 1..60) { "El título debe tener entre 1 y 60 caracteres." }
        require(targetAmount > 0.0 && targetAmount <= MAX_AMOUNT) { "La meta debe ser mayor a 0." }
        require(cleanDate.isEmpty() || ISO_DATE_REGEX.matches(cleanDate)) {
            "La fecha debe tener formato AAAA-MM-DD."
        }
        goalsDao.updateMetadata(
            goalId = goalId,
            userId = userId,
            title = cleanTitle,
            category = category.name,
            targetAmount = targetAmount,
            targetDate = cleanDate,
            notes = cleanNotes,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteGoalAndDeposits(goalId: String): Result<Unit> = runMutation {
        require(goalId.isNotBlank()) { "ID de meta inválido." }
        goalsDao.deleteForUser(goalId, userId)
    }

    suspend fun addDeposit(
        goalId: String,
        amount: Double,
        year: Int,
        month: Int,
        day: Int,
        note: String
    ): Result<Unit> = runMutation {
        require(goalId.isNotBlank()) { "Selecciona una meta válida." }
        require(amount > 0.0 && amount <= MAX_AMOUNT) { "El monto debe ser mayor a 0." }
        require(year in 2000..2100) { "Año inválido." }
        require(month in 1..12) { "Mes inválido." }
        require(day in 1..31) { "Día inválido." }
        val cleanNote = note.trim().take(180)

        db.withTransaction {
            val goal = goalsDao.getByIdForUser(goalId, userId)
                ?: throw IllegalStateException("La meta seleccionada ya no existe.")
            val now = System.currentTimeMillis()
            val updatedSaved = (goal.savedAmount + amount).coerceAtMost(MAX_AMOUNT)
            goalsDao.updateSavedAmount(goalId, userId, updatedSaved, now)
            depositsDao.insert(
                SavingsDepositEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    goalId = goalId,
                    goalTitle = goal.title.take(60),
                    category = GoalCategory.fromRaw(goal.category).name,
                    amount = amount,
                    year = year.toLong(),
                    month = month.toLong(),
                    day = day.toLong(),
                    note = cleanNote,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }
    }

    suspend fun deleteDeposit(deposit: SavingsDeposit): Result<Unit> = runMutation {
        require(deposit.id.isNotBlank()) { "ID de aporte inválido." }
        db.withTransaction {
            val existing = depositsDao.getByIdForUser(deposit.id, userId) ?: return@withTransaction
            val goal = goalsDao.getByIdForUser(existing.goalId, userId)
            val now = System.currentTimeMillis()
            if (goal != null) {
                val updatedSaved = (goal.savedAmount - existing.amount).coerceAtLeast(0.0)
                goalsDao.updateSavedAmount(goal.id, userId, updatedSaved, now)
            }
            depositsDao.deleteForUser(existing.id, userId)
        }
    }

    private suspend fun runMutation(block: suspend () -> Unit): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        const val MAX_AMOUNT = 100_000_000.0
        const val MAX_THUMB_BASE64 = 160_000
        private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
