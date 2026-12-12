package com.takakoi.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.TxnEdit
import kotlinx.coroutines.flow.Flow

// Sync-ready: string ids, updatedAt on every row the owner or the ledger changes.

@Entity(tableName = "raw_sms", indices = [Index("date")])
data class RawSmsEntity(@PrimaryKey val key: String, val sender: String, val date: Long, val body: String)

@Entity(tableName = "account", primaryKeys = ["id"])
data class AccountEntity(@Embedded val a: LedgerAccount, val updatedAt: Long)

@Entity(tableName = "txn", primaryKeys = ["id"], indices = [Index("accountId"), Index("occurredAt")])
data class TxnEntity(@Embedded val t: LedgerTxn, val updatedAt: Long)

@Entity(tableName = "txn_edit", primaryKeys = ["txnId"])
data class TxnEditEntity(@Embedded val e: TxnEdit, val updatedAt: Long)

@Entity(tableName = "category")
data class CategoryEntity(@PrimaryKey val id: String, val name: String, val income: Boolean, val isDefault: Boolean, val sort: Int, val updatedAt: Long)

@Dao
interface LedgerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertRaw(rows: List<RawSmsEntity>): List<Long>
    @Query("SELECT * FROM raw_sms") suspend fun allRaw(): List<RawSmsEntity>
    @Query("SELECT MAX(date) FROM raw_sms") suspend fun lastSmsDate(): Long?
    @Query("SELECT COUNT(*) FROM raw_sms") suspend fun rawCount(): Int

    @Query("SELECT * FROM txn_edit") suspend fun edits(): List<TxnEditEntity>
    @Upsert suspend fun upsertEdit(e: TxnEditEntity)

    @Query("SELECT * FROM account") suspend fun accountsNow(): List<AccountEntity>
    @Query("SELECT * FROM txn") suspend fun txnsNow(): List<TxnEntity>
    @Upsert suspend fun upsertAccounts(rows: List<AccountEntity>)
    @Upsert suspend fun upsertTxns(rows: List<TxnEntity>)
    @Query("DELETE FROM account WHERE id IN (:ids)") suspend fun deleteAccounts(ids: List<String>)
    @Query("DELETE FROM txn WHERE id IN (:ids)") suspend fun deleteTxns(ids: List<String>)

    @Transaction
    suspend fun applyLedger(accounts: Diff<AccountEntity>, txns: Diff<TxnEntity>) {
        if (accounts.deletes.isNotEmpty()) deleteAccounts(accounts.deletes)
        if (txns.deletes.isNotEmpty()) txns.deletes.chunked(500).forEach { deleteTxns(it) }
        if (accounts.upserts.isNotEmpty()) upsertAccounts(accounts.upserts)
        if (txns.upserts.isNotEmpty()) upsertTxns(txns.upserts)
    }

    @Query("SELECT * FROM account ORDER BY bank") fun accounts(): Flow<List<AccountEntity>>
    @Query(
        """SELECT * FROM txn WHERE occurredAt >= :from AND occurredAt < :to
           AND (:accountId IS NULL OR accountId = :accountId) AND (:categoryId IS NULL OR categoryId = :categoryId)
           ORDER BY occurredAt DESC, id DESC""",
    )
    fun txns(from: Long, to: Long, accountId: String?, categoryId: String?): Flow<List<TxnEntity>>
    @Query("SELECT * FROM txn WHERE id = :id") fun txn(id: String): Flow<TxnEntity?>
    @Query("SELECT * FROM txn WHERE id = :id") suspend fun txnNow(id: String): TxnEntity?
    @Query("SELECT * FROM txn WHERE occurredAt BETWEEN :from AND :to AND accountId != :notAccount AND kind IN ('EXPENSE','INCOME') ORDER BY occurredAt")
    suspend fun linkCandidates(from: Long, to: Long, notAccount: String): List<TxnEntity>
    @Query("SELECT * FROM txn_edit WHERE txnId = :id") suspend fun editNow(id: String): TxnEditEntity?

    @Query("SELECT * FROM category ORDER BY income, sort, name") fun categories(): Flow<List<CategoryEntity>>
    @Query("SELECT COUNT(*) FROM category") suspend fun categoryCount(): Int
    @Upsert suspend fun upsertCategories(rows: List<CategoryEntity>)
    @Query("UPDATE category SET name = :name, updatedAt = :now WHERE id = :id") suspend fun renameCategory(id: String, name: String, now: Long)
}

@Database(entities = [RawSmsEntity::class, AccountEntity::class, TxnEntity::class, TxnEditEntity::class, CategoryEntity::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        private val ADD_OWED = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) = db.execSQL("ALTER TABLE account ADD COLUMN owed INTEGER")
        }
        private val ADD_BILLS = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) = db.execSQL("ALTER TABLE account ADD COLUMN bills TEXT")
        }

        fun open(context: Context) = Room.databaseBuilder(context, AppDatabase::class.java, "takakoi.db").addMigrations(ADD_OWED, ADD_BILLS).build()
    }
}

data class Diff<T>(val upserts: List<T>, val deletes: List<String>)

/** Rows that are new or changed, and ids that disappeared. */
fun <T> diff(old: List<T>, new: List<T>, id: (T) -> String): Diff<T> {
    val before = old.associateBy(id)
    val after = new.map(id).toHashSet()
    return Diff(new.filter { before[id(it)] != it }, old.map(id).filter { it !in after })
}
