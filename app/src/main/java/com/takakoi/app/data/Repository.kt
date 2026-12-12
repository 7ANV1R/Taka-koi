package com.takakoi.app.data

import android.content.SharedPreferences
import com.takakoi.app.core.LedgerAccount
import com.takakoi.app.core.LedgerTxn
import com.takakoi.app.core.Owner
import com.takakoi.app.core.RawSms
import com.takakoi.app.core.TxnEdit
import com.takakoi.app.ledger.buildLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class Repository(private val db: AppDatabase, private val sms: SmsSource, private val prefs: SharedPreferences) {
    private val dao = db.dao()
    private val lock = Mutex()
    private val _usdRate = MutableStateFlow(prefs.getLong(KEY_USD, 13000))
    private val _owner = MutableStateFlow(Owner(prefs.set(KEY_WALLETS), prefs.set(KEY_NAMES)))
    val owner = _owner.asStateFlow()
    val usdRate = _usdRate.asStateFlow()
    private val _syncing = MutableStateFlow(false)
    val syncing = _syncing.asStateFlow()

    fun accounts() = dao.accounts()
    fun txns(from: Long, to: Long, accountId: String? = null, categoryId: String? = null) = dao.txns(from, to, accountId, categoryId)
    fun txn(id: String) = dao.txn(id)
    fun categories() = dao.categories()
    suspend fun edit(id: String) = dao.editNow(id)?.e
    suspend fun linkCandidates(t: LedgerTxn) = dao.linkCandidates(t.occurredAt - WEEK, t.occurredAt + WEEK, t.accountId).map { it.t }
        .filter { it.outflow != t.outflow }

    /** Reads new bank SMS from the inbox and rebuilds the ledger. Returns how many new SMS were stored. */
    suspend fun sync(): Int = lock.withLock {
        _syncing.value = true
        try { withContext(Dispatchers.IO) {
            seedCategories()
            val since = (dao.lastSmsDate() ?: 0) - DAY
            val added = dao.insertRaw(sms.readSince(since).map { RawSmsEntity(it.key, it.sender, it.date, it.body) }).count { it != -1L }
            // Rebuild until the ledger holds every stored SMS under the current rules. Survives a crash or a killed
            // receiver between insert and rebuild, and an app update that changed the rules.
            if (prefs.getString(KEY_BUILT, null) != builtMark()) rebuild()
            added
        } } finally { _syncing.value = false }
    }

    /** Debug import and tests: store SMS that did not come from the inbox. */
    suspend fun importRaw(raws: List<RawSms>): Int = lock.withLock {
        withContext(Dispatchers.IO) {
            seedCategories()
            val added = dao.insertRaw(raws.filter { com.takakoi.app.core.Bank.of(it.sender) != null }.map { RawSmsEntity(it.key, it.sender, it.date, it.body) }).count { it != -1L }
            rebuild(); added
        }
    }

    suspend fun saveEdit(e: TxnEdit) = change { dao.upsertEdit(TxnEditEntity(e, now())) }

    /** Your own wallet numbers and names: changing them re-reads every transfer. */
    suspend fun setOwner(owner: Owner) = change {
        prefs.edit().putStringSet(KEY_WALLETS, owner.walletNumbers).putStringSet(KEY_NAMES, owner.names).apply()
        _owner.value = owner
    }

    suspend fun setUsdRate(poisha: Long) = change { prefs.edit().putLong(KEY_USD, poisha).apply(); _usdRate.value = poisha }

    /**
     * An owner's change, then a rebuild (seconds on years of SMS). It finishes even if the screen that asked closes.
     * If the app dies first, the cleared mark makes the next sync rebuild, so the change never sits stored but unshown.
     */
    private suspend fun change(write: suspend () -> Unit) = withContext(NonCancellable + Dispatchers.IO) {
        lock.withLock { prefs.edit().remove(KEY_BUILT).commit(); write(); rebuild() }
    }

    suspend fun addCategory(name: String, income: Boolean) = withContext(Dispatchers.IO) {
        dao.upsertCategories(listOf(CategoryEntity("c_" + java.util.UUID.randomUUID(), name.trim(), income, false, 100, now())))
    }

    suspend fun renameCategory(id: String, name: String) = withContext(Dispatchers.IO) { dao.renameCategory(id, name.trim(), now()) }

    /** True when the last rebuild ran out of memory: the ledger shown is the last good one and new SMS are missing. */
    val tooBig = MutableStateFlow(false)

    /**
     * Out of memory (measured: ~230k SMS, about 35 years at 15 a day, on a 192 MB heap) keeps the last good ledger
     * and raises [tooBig] instead of crashing whatever screen asked. The mark stays stale, so the next sync tries again.
     */
    private suspend fun rebuild() = try { rebuildAll(); tooBig.value = false } catch (e: OutOfMemoryError) { tooBig.value = true }

    private suspend fun rebuildAll() {
        val raws = dao.allRaw().map { RawSms(it.key, it.sender, it.date, it.body) }
        val edits = dao.edits().associate { it.e.txnId to it.e }
        val ledger = buildLedger(raws, edits, _usdRate.value, _owner.value)
        val t = now()
        val acc = diff(dao.accountsNow().map { it.a }, ledger.accounts, LedgerAccount::id)
        val txn = diff(dao.txnsNow().map { it.t }, ledger.txns, LedgerTxn::id)
        dao.applyLedger(Diff(acc.upserts.map { AccountEntity(it, t) }, acc.deletes), Diff(txn.upserts.map { TxnEntity(it, t) }, txn.deletes))
        prefs.edit().putString(KEY_BUILT, builtMark(raws.size)).apply()
    }

    private suspend fun builtMark(count: Int? = null) = "$LEDGER_VERSION:${count ?: dao.rawCount()}"

    private suspend fun seedCategories() {
        if (dao.categoryCount() > 0) return
        val t = now()
        dao.upsertCategories(DEFAULT_CATEGORIES.mapIndexed { i, (id, name, income) -> CategoryEntity(id, name, income, true, i, t) })
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val KEY_USD = "usd_rate_poisha"
        private const val WEEK = 7 * 24 * 3_600_000L
        private const val DAY = 24 * 3_600_000L
        /** Bump when buildLedger's rules change, so installed apps rebuild once. */
        const val LEDGER_VERSION = 8
        private const val KEY_WALLETS = "owner_wallets"
        private const val KEY_NAMES = "owner_names"
        private fun SharedPreferences.set(key: String) = getStringSet(key, emptySet())!!.toSet()
        private const val KEY_BUILT = "ledger_built"
        val DEFAULT_CATEGORIES = listOf(
            Triple("food", "Food & Dining", false), Triple("groceries", "Groceries", false), Triple("transport", "Transport", false),
            Triple("mobile", "Mobile & Internet", false), Triple("bills", "Bills & Utilities", false), Triple("shopping", "Shopping", false),
            Triple("health", "Health", false), Triple("subscriptions", "Subscriptions", false), Triple("cash", "Cash Withdrawal", false),
            Triple("loan", "Loan EMI", false), Triple("fee", "Bank Fee", false), Triple("send", "Send Money", false), Triple("other", "Other", false),
            Triple("salary", "Salary", true), Triple("received", "Received Money", true), Triple("refund", "Refund & Cashback", true),
            Triple("savings", "Savings Return", true), Triple("other_income", "Other Income", true),
        )
    }
}
