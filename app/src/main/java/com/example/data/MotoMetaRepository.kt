package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MotoMetaRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para sincronizar tu garaje.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun motoDoc(uid: String) = userDoc(uid).collection("motorcycles").document(PRIMARY_MOTO_ID)
    private fun goalsCol(uid: String) = userDoc(uid).collection("goals")
    private fun depositsCol(uid: String) = userDoc(uid).collection("deposits")
    private fun paymentAccountsCol(uid: String) = userDoc(uid).collection("paymentAccounts")
    private fun pendingPaymentsCol(uid: String) = userDoc(uid).collection("pendingPayments")

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePrimaryMotorcycle(): Flow<Motorcycle?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/motorcycles/$PRIMARY_MOTO_ID"
        emitAll(
            motoDoc(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(Motorcycle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeGoals(): Flow<List<SavingsGoal>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/goals"
        emitAll(
            goalsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavingsGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDeposits(): Flow<List<SavingsDeposit>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/deposits"
        emitAll(
            depositsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavingsDeposit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePaymentAccounts(): Flow<List<PaymentAccount>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/paymentAccounts"
        emitAll(
            paymentAccountsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePendingPayments(): Flow<List<PendingPayment>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/pendingPayments"
        emitAll(
            pendingPaymentsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PendingPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(): Result<Unit> = runMutation(
        operationType = OperationType.CREATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}" }
    ) {
        val uid = requireUserId()
        val ref = userDoc(uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "monthlyTarget" to DEFAULT_MONTHLY_TARGET,
                    "currencyCode" to CurrencyOption.PEN.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateDisplayName(name: String): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Sesión no válida.")
        val clean = name.trim().take(40)
        require(clean.isNotBlank()) { "Escribe tu nombre." }
        user.updateProfile(
            com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(clean).build()
        ).await()
        Unit
    }

    /**
     * Saves the monthly target and the main currency. `currencySymbol` is only written when it is
     * needed ("Otra", or a symbol was saved before), so profiles in S/, $ or € keep working with
     * the rules that do not know that field yet.
     */
    suspend fun saveUserPreferences(
        monthlyTarget: Double,
        currencyCode: String,
        currencySymbol: String = ""
    ): Result<Unit> = runMutation(
        operationType = OperationType.UPDATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}" }
    ) {
        val uid = requireUserId()
        require(monthlyTarget > 0.0 && monthlyTarget <= MAX_AMOUNT) {
            "La meta mensual debe ser mayor a 0."
        }
        val validCurrency = cleanCurrencyCode(currencyCode)
        val validSymbol = cleanCurrencySymbol(validCurrency, currencySymbol)
        require(validCurrency != CUSTOM_CURRENCY_CODE || validSymbol.isNotBlank()) { "Escribe el símbolo de tu moneda." }
        val ref = userDoc(uid)
        val snap = ref.get().await()
        val writeSymbol = validCurrency == CUSTOM_CURRENCY_CODE || snap.contains("currencySymbol")
        if (snap.exists()) {
            val fields = mutableMapOf<String, Any>(
                "monthlyTarget" to monthlyTarget,
                "currencyCode" to validCurrency,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (writeSymbol) fields["currencySymbol"] = validSymbol
            ref.update(fields).await()
        } else {
            val fields = mutableMapOf<String, Any>(
                "userId" to uid,
                "monthlyTarget" to monthlyTarget,
                "currencyCode" to validCurrency,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (writeSymbol) fields["currencySymbol"] = validSymbol
            ref.set(fields).await()
        }
    }

    /**
     * Before the main currency changes: goals saved without their own currency follow the main
     * one, so they get the current currency written on them and keep showing the same money.
     */
    suspend fun pinLegacyGoalsCurrency(currencyCode: String, currencySymbol: String): Result<Unit> = runMutation(
        operationType = OperationType.UPDATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals" }
    ) {
        val uid = requireUserId()
        val code = cleanCurrencyCode(currencyCode)
        val symbol = cleanCurrencySymbol(code, currencySymbol)
        val legacy = goalsCol(uid).get().await().documents
            .filter { (it.getString("currencyCode") ?: "").isBlank() }
        if (legacy.isEmpty()) return@runMutation
        val batch = db.batch()
        legacy.forEach { doc ->
            batch.update(
                doc.reference,
                mapOf(
                    "currencyCode" to code,
                    "currencySymbol" to symbol,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateUserCurrency(currencyCode: String): Result<Unit> = runMutation(
        operationType = OperationType.UPDATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}" }
    ) {
        val uid = requireUserId()
        val validCurrency = CurrencyOption.fromCode(currencyCode).code
        val ref = userDoc(uid)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "currencyCode" to validCurrency,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "monthlyTarget" to DEFAULT_MONTHLY_TARGET,
                    "currencyCode" to validCurrency,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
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
    ): Result<Unit> = runMutation(
        operationType = OperationType.WRITE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/motorcycles/$PRIMARY_MOTO_ID" }
    ) {
        val uid = requireUserId()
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

        val ref = motoDoc(uid)
        val existingSnap = ref.get().await()
        val existingThumb = if (existingSnap.exists()) existingSnap.getString("photoThumbnailBase64") else null
        val safeThumb = when {
            photoThumbnailBase64 != null && photoThumbnailBase64.length <= MAX_THUMB_BASE64 -> photoThumbnailBase64
            else -> existingThumb
        }

        if (existingSnap.exists()) {
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "brand" to cleanBrand,
                "model" to cleanModel,
                "year" to year,
                "engineCc" to engineCc,
                "targetPrice" to targetPrice,
                "color" to cleanColor,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeThumb != null) {
                updates["photoThumbnailBase64"] = safeThumb
            }
            ref.update(updates).await()
        } else {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "brand" to cleanBrand,
                "model" to cleanModel,
                "year" to year,
                "engineCc" to engineCc,
                "targetPrice" to targetPrice,
                "color" to cleanColor,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!safeThumb.isNullOrEmpty()) {
                payload["photoThumbnailBase64"] = safeThumb
            }
            ref.set(payload).await()
        }
        syncPrimaryMotoGoal(uid = uid, motoName = cleanName, targetPrice = targetPrice)
    }

    /**
     * Ensures a user who has already configured a motorcycle target price has a matching
     * primary MOTO savings goal so progress, deposits, and the Goals tab stay in sync.
     */
    suspend fun ensurePrimaryMotoGoal(moto: Motorcycle): Result<Unit> = runMutation(
        operationType = OperationType.WRITE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$PRIMARY_MOTO_GOAL_ID" }
    ) {
        if (moto.targetPrice <= 0.0) return@runMutation
        val uid = requireUserId()
        val safeName = moto.name.trim().ifBlank { "Mi moto" }.take(60)
        val existingAnyGoal = goalsCol(uid).limit(1).get().await()
        if (existingAnyGoal.isEmpty) {
            val goalRef = goalsCol(uid).document(PRIMARY_MOTO_GOAL_ID)
            goalRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeName,
                    "category" to LegacyCategory.MOTO,
                    "targetAmount" to moto.targetPrice,
                    "savedAmount" to 0.0,
                    "targetDate" to "",
                    "notes" to "Meta principal de tu moto",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun syncPrimaryMotoGoal(uid: String, motoName: String, targetPrice: Double) {
        if (targetPrice <= 0.0) return
        val goalRef = goalsCol(uid).document(PRIMARY_MOTO_GOAL_ID)
        val goalSnap = goalRef.get().await()
        if (goalSnap.exists()) {
            goalRef.update(
                mapOf(
                    "title" to motoName.take(60),
                    "targetAmount" to targetPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val existingAnyGoal = goalsCol(uid).limit(1).get().await()
            if (existingAnyGoal.isEmpty) {
                goalRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to motoName.take(60),
                        "category" to LegacyCategory.MOTO,
                        "targetAmount" to targetPrice,
                        "savedAmount" to 0.0,
                        "targetDate" to "",
                        "notes" to "Meta principal de tu moto",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun createGoal(
        title: String,
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String,
        currencySymbol: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDate = targetDate.trim()
            val cleanNotes = notes.trim().take(240)
            require(cleanTitle.length in 1..60) { "El título debe tener entre 1 y 60 caracteres." }
            require(targetAmount > 0.0 && targetAmount <= MAX_AMOUNT) { "La meta debe ser mayor a 0." }
            require(cleanDate.isEmpty() || ISO_DATE_REGEX.matches(cleanDate)) {
                "La fecha debe tener formato AAAA-MM-DD."
            }

            val ref = goalsCol(uid).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to LegacyCategory.DEFAULT,
                "currencyCode" to cleanCurrencyCode(currencyCode),
                "currencySymbol" to cleanCurrencySymbol(currencyCode, currencySymbol),
                "targetAmount" to targetAmount,
                "savedAmount" to 0.0,
                "targetDate" to cleanDate,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(Exception(friendlyFirestoreMessage(e, "Error al crear la meta."), e))
        }
    }

    suspend fun updateGoal(
        goalId: String,
        title: String,
        targetAmount: Double,
        targetDate: String,
        notes: String,
        currencyCode: String,
        currencySymbol: String
    ): Result<Unit> = runMutation(
        operationType = OperationType.UPDATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId" }
    ) {
        val uid = requireUserId()
        require(goalId.isNotBlank()) { "ID de meta inválido." }
        val cleanTitle = title.trim()
        val cleanDate = targetDate.trim()
        val cleanNotes = notes.trim().take(240)
        require(cleanTitle.length in 1..60) { "El título debe tener entre 1 y 60 caracteres." }
        require(targetAmount > 0.0 && targetAmount <= MAX_AMOUNT) { "La meta debe ser mayor a 0." }
        require(cleanDate.isEmpty() || ISO_DATE_REGEX.matches(cleanDate)) {
            "La fecha debe tener formato AAAA-MM-DD."
        }
        goalsCol(uid).document(goalId).update(
            mapOf(
                "title" to cleanTitle,
                "currencyCode" to cleanCurrencyCode(currencyCode),
                "currencySymbol" to cleanCurrencySymbol(currencyCode, currencySymbol),
                "targetAmount" to targetAmount,
                "targetDate" to cleanDate,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteGoalAndDeposits(goalId: String): Result<Unit> = runMutation(
        operationType = OperationType.DELETE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId" }
    ) {
        val uid = requireUserId()
        require(goalId.isNotBlank()) { "ID de meta inválido." }
        val relatedDeposits = depositsCol(uid)
            .whereEqualTo("goalId", goalId)
            .get()
            .await()

        val batch = db.batch()
        relatedDeposits.documents.forEach { batch.delete(it.reference) }
        batch.delete(goalsCol(uid).document(goalId))
        batch.commit().await()
    }

    suspend fun addDeposit(
        goalId: String,
        amount: Double,
        year: Int,
        month: Int,
        day: Int,
        note: String
    ): Result<String> {
        var createdId = ""
        return runMutation(
        operationType = OperationType.CREATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/deposits" }
    ) {
        val uid = requireUserId()
        require(goalId.isNotBlank()) { "Selecciona una meta válida." }
        require(amount > 0.0 && amount <= MAX_AMOUNT) { "El monto debe ser mayor a 0." }
        require(year in 2000..2100) { "Año inválido." }
        require(month in 1..12) { "Mes inválido." }
        require(day in 1..31) { "Día inválido." }
        val cleanNote = note.trim().take(180)

        val goalRef = goalsCol(uid).document(goalId)
        val depositRef = depositsCol(uid).document()

        db.runTransaction { transaction ->
            val goalSnap = transaction.get(goalRef)
            if (!goalSnap.exists()) {
                throw IllegalStateException("La meta seleccionada ya no existe.")
            }
            val currentSaved = (goalSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
            val goalTitle = goalSnap.getString("title")?.take(60)?.ifBlank { "Meta" } ?: "Meta"
            val goalCategory = LegacyCategory.sanitize(goalSnap.getString("category"))
            val updatedSaved = (currentSaved + amount).coerceAtMost(MAX_AMOUNT)

            transaction.update(
                goalRef,
                mapOf(
                    "savedAmount" to updatedSaved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            transaction.set(
                depositRef,
                mapOf(
                    "userId" to uid,
                    "goalId" to goalId,
                    "goalTitle" to goalTitle,
                    "category" to goalCategory,
                    "amount" to amount,
                    "year" to year.toLong(),
                    "month" to month.toLong(),
                    "day" to day.toLong(),
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        createdId = depositRef.id
    }.map { createdId }
    }

    suspend fun deleteDeposit(deposit: SavingsDeposit): Result<Unit> = runMutation(
        operationType = OperationType.DELETE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/deposits/${deposit.id}" }
    ) {
        val uid = requireUserId()
        require(deposit.id.isNotBlank()) { "ID de aporte inválido." }
        val depositRef = depositsCol(uid).document(deposit.id)
        val goalRef = goalsCol(uid).document(deposit.goalId)

        db.runTransaction { transaction ->
            val depSnap = transaction.get(depositRef)
            if (!depSnap.exists()) return@runTransaction
            val depAmount = (depSnap.get("amount") as? Number)?.toDouble() ?: deposit.amount
            val goalSnap = transaction.get(goalRef)
            if (goalSnap.exists()) {
                val currentSaved = (goalSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                val updatedSaved = (currentSaved - depAmount).coerceAtLeast(0.0)
                transaction.update(
                    goalRef,
                    mapOf(
                        "savedAmount" to updatedSaved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            transaction.delete(depositRef)
        }.await()
    }

    /**
     * Puts back a deposit that was just deleted ("Deshacer"): same id, goal, date, note and
     * createdAt, so it returns to its exact place in every list. Its amount is added back to the goal.
     */
    suspend fun restoreDeposit(deposit: SavingsDeposit): Result<Unit> = runMutation(
        operationType = OperationType.CREATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/deposits/${deposit.id}" }
    ) {
        val uid = requireUserId()
        require(deposit.id.isNotBlank() && deposit.goalId.isNotBlank()) { "Aporte inválido." }
        val goalRef = goalsCol(uid).document(deposit.goalId)
        val depositRef = depositsCol(uid).document(deposit.id)
        db.runTransaction { transaction ->
            val goalSnap = transaction.get(goalRef)
            if (!goalSnap.exists()) throw IllegalStateException("La meta de este aporte ya no existe.")
            if (transaction.get(depositRef).exists()) return@runTransaction
            val currentSaved = (goalSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
            transaction.update(
                goalRef,
                mapOf(
                    "savedAmount" to (currentSaved + deposit.amount).coerceAtMost(MAX_AMOUNT),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            transaction.set(
                depositRef,
                mapOf(
                    "userId" to uid,
                    "goalId" to deposit.goalId,
                    "goalTitle" to (goalSnap.getString("title")?.take(60)?.ifBlank { null } ?: deposit.goalTitle.ifBlank { "Meta" }),
                    "category" to LegacyCategory.sanitize(goalSnap.getString("category")),
                    "amount" to deposit.amount,
                    "year" to deposit.year,
                    "month" to deposit.month,
                    "day" to deposit.day,
                    "note" to deposit.note.take(180),
                    "createdAt" to (deposit.createdAt ?: com.google.firebase.Timestamp.now()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    suspend fun savePaymentAccount(
        existingId: String?,
        type: PaymentAccountType,
        label: String,
        holderName: String,
        accountNumber: String,
        interbankCode: String,
        currencyCode: String,
        notes: String,
        qrBase64: String,
        currencySymbol: String = ""
    ): Result<Unit> = runMutation(
        operationType = if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
        pathProvider = {
            val uid = auth.currentUser?.uid ?: "unauthenticated"
            if (existingId.isNullOrBlank()) "users/$uid/paymentAccounts"
            else "users/$uid/paymentAccounts/$existingId"
        }
    ) {
        val uid = requireUserId()
        val cleanLabel = label.trim().ifBlank { type.defaultLabel }.take(50)
        val cleanHolder = holderName.trim().take(80)
        val cleanNumber = accountNumber.trim().take(60)
        val cleanInterbank = interbankCode.trim().take(60)
        val cleanCurrency = cleanCurrencyCode(currencyCode)
        val cleanSymbol = cleanCurrencySymbol(cleanCurrency, currencySymbol)
        require(cleanCurrency != CUSTOM_CURRENCY_CODE || cleanSymbol.isNotBlank()) { "Escribe el símbolo de la moneda." }
        val cleanNotes = notes.trim().take(180)
        val cleanQr = qrBase64.trim()
        require(cleanNumber.isNotBlank() || cleanInterbank.isNotBlank() || cleanQr.isNotBlank()) {
            "Agrega un número de cuenta o una imagen QR."
        }
        require(cleanQr.length <= MAX_THUMB_BASE64) {
            "La imagen QR es demasiado pesada."
        }

        // Only "Otra" needs the symbol field; other accounts keep the shape the old rules accept.
        val symbolField: Map<String, Any> =
            if (cleanCurrency == CUSTOM_CURRENCY_CODE) mapOf("currencySymbol" to cleanSymbol) else emptyMap()
        if (existingId.isNullOrBlank()) {
            val docRef = paymentAccountsCol(uid).document()
            docRef.set(
                symbolField + mapOf(
                    "userId" to uid,
                    "type" to type.name,
                    "label" to cleanLabel,
                    "holderName" to cleanHolder,
                    "accountNumber" to cleanNumber,
                    "interbankCode" to cleanInterbank,
                    "currencyCode" to cleanCurrency,
                    "notes" to cleanNotes,
                    "qrBase64" to cleanQr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val docRef = paymentAccountsCol(uid).document(existingId)
            val hadSymbol = docRef.get().await().contains("currencySymbol")
            docRef.update(
                (if (hadSymbol) mapOf<String, Any>("currencySymbol" to cleanSymbol) else symbolField) + mapOf(
                    "type" to type.name,
                    "label" to cleanLabel,
                    "holderName" to cleanHolder,
                    "accountNumber" to cleanNumber,
                    "interbankCode" to cleanInterbank,
                    "currencyCode" to cleanCurrency,
                    "notes" to cleanNotes,
                    "qrBase64" to cleanQr,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deletePaymentAccount(accountId: String): Result<Unit> = runMutation(
        operationType = OperationType.DELETE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/paymentAccounts/$accountId" }
    ) {
        val uid = requireUserId()
        require(accountId.isNotBlank()) { "Cuenta inválida." }
        paymentAccountsCol(uid).document(accountId).delete().await()
    }

    suspend fun deletePendingPayment(paymentId: String): Result<Unit> = runMutation(
        operationType = OperationType.DELETE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauthenticated"}/pendingPayments/$paymentId" }
    ) {
        val uid = requireUserId()
        require(paymentId.isNotBlank()) { "Pago pendiente inválido." }
        pendingPaymentsCol(uid).document(paymentId).delete().await()
    }

    private fun logStreamErrorIfStillSignedIn(
        uid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun cleanCurrencyCode(code: String): String =
        if (code == CUSTOM_CURRENCY_CODE) CUSTOM_CURRENCY_CODE else CurrencyOption.fromCode(code).code

    private fun cleanCurrencySymbol(code: String, symbol: String): String =
        if (code == CUSTOM_CURRENCY_CODE) symbol.trim().take(MAX_CUSTOM_SYMBOL_LENGTH) else ""

    private suspend fun runMutation(
        operationType: OperationType,
        pathProvider: () -> String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, operationType, pathProvider())
        Result.failure(Exception(friendlyFirestoreMessage(e, "No se pudieron guardar los cambios."), e))
    }

    companion object {
        const val PRIMARY_MOTO_ID = "primary"
        const val PRIMARY_MOTO_GOAL_ID = "primary_moto_goal"
        const val DEFAULT_MONTHLY_TARGET = 500.0
        const val MAX_AMOUNT = 100_000_000.0
        const val MAX_THUMB_BASE64 = 160_000
        private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
