package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val email: String,
    val passwordSalt: String,
    val passwordHash: String,
    val monthlyTarget: Double = 500.0,
    val currencyCode: String = CurrencyOption.USD.code,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "motorcycles",
    foreignKeys = [
        ForeignKey(
            entity = UserAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class MotorcycleEntity(
    @PrimaryKey val userId: String,
    val name: String,
    val brand: String,
    val model: String,
    val year: Long,
    val engineCc: Long,
    val targetPrice: Double,
    val color: String = "",
    val notes: String = "",
    val photoThumbnailBase64: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = UserAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val targetAmount: Double,
    val savedAmount: Double,
    val targetDate: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "deposits",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"]), Index(value = ["goalId"])]
)
data class SavingsDepositEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val goalId: String,
    val goalTitle: String,
    val category: String,
    val amount: Double,
    val year: Long,
    val month: Long,
    val day: Long,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): UserAccountEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getById(userId: String): UserAccountEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeById(userId: String): Flow<UserAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserAccountEntity)

    @Query("UPDATE users SET monthlyTarget = :monthlyTarget, currencyCode = :currencyCode, updatedAtMillis = :updatedAt WHERE id = :userId")
    suspend fun updatePreferences(userId: String, monthlyTarget: Double, currencyCode: String, updatedAt: Long)

    @Query("UPDATE users SET displayName = :displayName, updatedAtMillis = :updatedAt WHERE id = :userId")
    suspend fun updateDisplayName(userId: String, displayName: String, updatedAt: Long)

    @Query("UPDATE users SET passwordSalt = :salt, passwordHash = :hash, updatedAtMillis = :updatedAt WHERE id = :userId")
    suspend fun updatePassword(userId: String, salt: String, hash: String, updatedAt: Long)
}

@Dao
interface MotorcycleDao {
    @Query("SELECT * FROM motorcycles WHERE userId = :userId LIMIT 1")
    fun observeByUser(userId: String): Flow<MotorcycleEntity?>

    @Query("SELECT * FROM motorcycles WHERE userId = :userId LIMIT 1")
    suspend fun getByUser(userId: String): MotorcycleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(moto: MotorcycleEntity)
}

@Dao
interface GoalsDao {
    @Query("SELECT * FROM goals WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeByUser(userId: String): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :goalId AND userId = :userId LIMIT 1")
    suspend fun getByIdForUser(goalId: String, userId: String): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: SavingsGoalEntity)

    @Query("UPDATE goals SET title = :title, category = :category, targetAmount = :targetAmount, targetDate = :targetDate, notes = :notes, updatedAtMillis = :updatedAt WHERE id = :goalId AND userId = :userId")
    suspend fun updateMetadata(
        goalId: String,
        userId: String,
        title: String,
        category: String,
        targetAmount: Double,
        targetDate: String,
        notes: String,
        updatedAt: Long
    )

    @Query("UPDATE goals SET savedAmount = :savedAmount, updatedAtMillis = :updatedAt WHERE id = :goalId AND userId = :userId")
    suspend fun updateSavedAmount(goalId: String, userId: String, savedAmount: Double, updatedAt: Long)

    @Query("DELETE FROM goals WHERE id = :goalId AND userId = :userId")
    suspend fun deleteForUser(goalId: String, userId: String)
}

@Dao
interface DepositsDao {
    @Query("SELECT * FROM deposits WHERE userId = :userId ORDER BY year DESC, month DESC, day DESC, createdAtMillis DESC")
    fun observeByUser(userId: String): Flow<List<SavingsDepositEntity>>

    @Query("SELECT * FROM deposits WHERE id = :depositId AND userId = :userId LIMIT 1")
    suspend fun getByIdForUser(depositId: String, userId: String): SavingsDepositEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(deposit: SavingsDepositEntity)

    @Query("DELETE FROM deposits WHERE id = :depositId AND userId = :userId")
    suspend fun deleteForUser(depositId: String, userId: String)
}

@Database(
    entities = [
        UserAccountEntity::class,
        MotorcycleEntity::class,
        SavingsGoalEntity::class,
        SavingsDepositEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MotoMetaDatabase : RoomDatabase() {
    abstract fun userDao(): UserAccountDao
    abstract fun motorcycleDao(): MotorcycleDao
    abstract fun goalsDao(): GoalsDao
    abstract fun depositsDao(): DepositsDao

    companion object {
        @Volatile
        private var INSTANCE: MotoMetaDatabase? = null

        fun getInstance(context: Context): MotoMetaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MotoMetaDatabase::class.java,
                    "motometa_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
