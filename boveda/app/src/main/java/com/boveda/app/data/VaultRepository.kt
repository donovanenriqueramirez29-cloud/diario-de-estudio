package com.boveda.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Punto único de acceso a los datos. Las pantallas (a través del ViewModel)
 * nunca hablan directamente con Room: hablan con el repositorio.
 */
class VaultRepository(private val db: AppDatabase) {

    private val categoryDao = db.categoryDao()
    private val itemDao = db.itemDao()
    private val debtDao = db.debtDao()
    private val savingsDao = db.savingsDao()
    private val historyDao = db.passwordHistoryDao()

    val categories: Flow<List<Category>> = categoryDao.observeAll()
    val items: Flow<List<Item>> = itemDao.observeAll()
    val debts: Flow<List<DebtWithPayments>> = debtDao.observeAll()
    val goals: Flow<List<GoalWithMovements>> = savingsDao.observeAll()

    suspend fun insertDefaultCategoriesIfEmpty() {
        if (categoryDao.getAll().isEmpty()) categoryDao.insertAll(DEFAULT_CATEGORIES)
    }

    suspend fun getItem(id: Long): Item? = itemDao.getById(id)

    fun observeItem(id: Long): Flow<Item?> = itemDao.observeById(id)

    /**
     * Guarda un elemento. Si es una contraseña y CAMBIÓ, la anterior se guarda
     * en el historial y se anota la fecha del cambio. Todo en una transacción:
     * o se guardan las dos cosas, o ninguna.
     */
    suspend fun saveItem(item: Item): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        if (item.id == 0L) {
            val changed = if (item.type == ItemType.PASSWORD && item.password.isNotEmpty()) now else null
            itemDao.insert(item.copy(createdAt = now, updatedAt = now, passwordChangedAt = changed))
        } else {
            val old = itemDao.getById(item.id)
            var toSave = item.copy(updatedAt = now)
            if (old != null && old.password != item.password) {
                if (old.password.isNotEmpty()) historyDao.insert(PasswordHistory(itemId = item.id, password = old.password, changedAt = now))
                toSave = toSave.copy(passwordChangedAt = now)
            }
            itemDao.update(toSave)
            item.id
        }
    }

    fun passwordHistory(itemId: Long): Flow<List<PasswordHistory>> = historyDao.observeFor(itemId)

    suspend fun deleteItem(item: Item) = itemDao.delete(item)

    suspend fun toggleFavorite(item: Item) = itemDao.update(item.copy(favorite = !item.favorite))

    suspend fun addCategory(name: String, emoji: String, color: Int) {
        categoryDao.insert(Category(name = name, emoji = emoji, color = color, sortOrder = categoryDao.nextSortOrder()))
    }

    suspend fun updateCategory(category: Category) = categoryDao.update(category)

    suspend fun deleteCategory(category: Category) = categoryDao.delete(category)

    // ---------------------------------------------------------------- Deudas

    fun observeDebt(id: Long): Flow<DebtWithPayments?> = debtDao.observeById(id)

    suspend fun getDebt(id: Long): Debt? = debtDao.getById(id)

    suspend fun saveDebt(debt: Debt): Long {
        val now = System.currentTimeMillis()
        return if (debt.id == 0L) {
            debtDao.insert(debt.copy(createdAt = now, updatedAt = now))
        } else {
            debtDao.update(debt.copy(updatedAt = now))
            debt.id
        }
    }

    suspend fun deleteDebt(debt: Debt) = debtDao.delete(debt) // sus abonos se borran en cascada

    suspend fun addPayment(payment: DebtPayment) = debtDao.insertPayment(payment)

    suspend fun deletePayment(payment: DebtPayment) = debtDao.deletePayment(payment)

    // --------------------------------------------------------------- Ahorros

    fun observeGoal(id: Long): Flow<GoalWithMovements?> = savingsDao.observeById(id)

    /** Guarda la meta; si es nueva y trae [initialCents], registra ese primer depósito. */
    suspend fun saveGoal(goal: SavingsGoal, initialCents: Long = 0): Long = db.withTransaction {
        if (goal.id == 0L) {
            val id = savingsDao.insert(goal)
            if (initialCents > 0) savingsDao.insertMovement(SavingsMovement(goalId = id, amountCents = initialCents, note = "Saldo inicial"))
            id
        } else {
            savingsDao.update(goal)
            goal.id
        }
    }

    suspend fun deleteGoal(goal: SavingsGoal) = savingsDao.delete(goal)

    suspend fun addMovement(m: SavingsMovement) = savingsDao.insertMovement(m)

    suspend fun deleteMovement(m: SavingsMovement) = savingsDao.deleteMovement(m)

    // ---------------------------------------------------------- Respaldo (JSON)

    suspend fun exportJson(): ByteArray {
        val root = JSONObject()
        root.put("version", 4)
        root.put("categories", JSONArray().apply {
            categoryDao.getAll().forEach { c ->
                put(JSONObject().put("id", c.id).put("name", c.name).put("emoji", c.emoji).put("sortOrder", c.sortOrder).put("color", c.color))
            }
        })
        root.put("items", JSONArray().apply {
            itemDao.getAll().forEach { i ->
                put(
                    JSONObject()
                        .put("type", i.type.name).put("title", i.title).put("url", i.url)
                        .put("username", i.username).put("password", i.password).put("notes", i.notes)
                        .put("categoryId", i.categoryId ?: JSONObject.NULL).put("favorite", i.favorite)
                        .put("createdAt", i.createdAt).put("updatedAt", i.updatedAt)
                        .put("id", i.id).put("serviceId", i.serviceId).put("serviceKind", i.serviceKind)
                        .put("iconEmoji", i.iconEmoji).put("iconColor", i.iconColor)
                        .put("iconImage", i.iconImage?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) } ?: JSONObject.NULL)
                        .put("recoveryCodes", i.recoveryCodes)
                        .put("passwordChangedAt", i.passwordChangedAt ?: JSONObject.NULL)
                )
            }
        })
        root.put("passwordHistory", JSONArray().apply {
            historyDao.getAll().forEach { h ->
                put(JSONObject().put("itemId", h.itemId).put("password", h.password).put("changedAt", h.changedAt))
            }
        })
        root.put("debts", JSONArray().apply {
            debtDao.getAllDebts().forEach { d ->
                put(
                    JSONObject()
                        .put("id", d.id).put("direction", d.direction.name).put("person", d.person)
                        .put("concept", d.concept).put("amountCents", d.amountCents).put("currency", d.currency)
                        .put("date", d.date).put("dueDate", d.dueDate ?: JSONObject.NULL).put("notes", d.notes)
                        .put("createdAt", d.createdAt).put("updatedAt", d.updatedAt)
                )
            }
        })
        root.put("debtPayments", JSONArray().apply {
            debtDao.getAllPayments().forEach { p ->
                put(
                    JSONObject().put("debtId", p.debtId).put("amountCents", p.amountCents)
                        .put("date", p.date).put("note", p.note)
                )
            }
        })
        root.put("savingsGoals", JSONArray().apply {
            savingsDao.getAllGoals().forEach { g ->
                put(
                    JSONObject()
                        .put("id", g.id).put("name", g.name).put("emoji", g.emoji).put("color", g.color)
                        .put("targetCents", g.targetCents ?: JSONObject.NULL).put("currency", g.currency)
                        .put("deadline", g.deadline ?: JSONObject.NULL).put("notes", g.notes)
                        .put("archived", g.archived).put("createdAt", g.createdAt)
                )
            }
        })
        root.put("savingsMovements", JSONArray().apply {
            savingsDao.getAllMovements().forEach { m ->
                put(JSONObject().put("goalId", m.goalId).put("amountCents", m.amountCents).put("date", m.date).put("note", m.note))
            }
        })
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    /**
     * Importa un respaldo AGREGANDO sus elementos a los actuales (no borra nada).
     * Las categorías se emparejan por nombre; si no existe, se crea.
     * Devuelve cuántos elementos se importaron.
     */
    suspend fun importJson(bytes: ByteArray): Int = db.withTransaction {
        val root = JSONObject(String(bytes, Charsets.UTF_8))

        val existing = categoryDao.getAll().associateBy { it.name.lowercase() }.toMutableMap()
        val idMap = mutableMapOf<Long, Long>() // id en el respaldo -> id en este teléfono
        val cats = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until cats.length()) {
            val c = cats.getJSONObject(i)
            val name = c.getString("name")
            val localId = existing[name.lowercase()]?.id ?: categoryDao.insert(
                Category(
                    name = name, emoji = c.optString("emoji", "📁"), color = c.optInt("color", 0),
                    sortOrder = categoryDao.nextSortOrder(),
                )
            ).also { existing[name.lowercase()] = Category(id = it, name = name, emoji = "") }
            idMap[c.getLong("id")] = localId
        }

        val arr = root.optJSONArray("items") ?: JSONArray()
        val oldItemIds = mutableListOf<Long?>()
        val items = (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            oldItemIds += if (o.has("id")) o.getLong("id") else null
            Item(
                type = runCatching { ItemType.valueOf(o.getString("type")) }.getOrDefault(ItemType.NOTE),
                title = o.optString("title"),
                url = o.optString("url"),
                username = o.optString("username"),
                password = o.optString("password"),
                notes = o.optString("notes"),
                categoryId = if (o.isNull("categoryId")) null else idMap[o.getLong("categoryId")],
                favorite = o.optBoolean("favorite"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                serviceId = o.optString("serviceId"),
                serviceKind = o.optString("serviceKind"),
                iconEmoji = o.optString("iconEmoji"),
                iconColor = o.optInt("iconColor", 0),
                iconImage = if (o.isNull("iconImage") || !o.has("iconImage")) null
                    else runCatching { android.util.Base64.decode(o.getString("iconImage"), android.util.Base64.NO_WRAP) }.getOrNull(),
                recoveryCodes = o.optString("recoveryCodes"),
                passwordChangedAt = if (o.isNull("passwordChangedAt") || !o.has("passwordChangedAt")) null else o.optLong("passwordChangedAt"),
            )
        }
        // Insertamos uno por uno para conocer el id nuevo de cada elemento (lo necesita el historial).
        val itemIdMap = mutableMapOf<Long, Long>()
        items.forEachIndexed { idx, item ->
            val newId = itemDao.insert(item)
            oldItemIds[idx]?.let { itemIdMap[it] = newId }
        }
        val histArr = root.optJSONArray("passwordHistory") ?: JSONArray()
        historyDao.insertAll((0 until histArr.length()).mapNotNull { idx ->
            val o = histArr.getJSONObject(idx)
            val itemId = itemIdMap[o.getLong("itemId")] ?: return@mapNotNull null
            PasswordHistory(itemId = itemId, password = o.optString("password"), changedAt = o.optLong("changedAt"))
        })

        // Deudas (los respaldos de la versión 1.0/1.1 no las tienen: entonces no se importa ninguna).
        val debtIdMap = mutableMapOf<Long, Long>()
        val debtsArr = root.optJSONArray("debts") ?: JSONArray()
        for (idx in 0 until debtsArr.length()) {
            val o = debtsArr.getJSONObject(idx)
            val newId = debtDao.insert(
                Debt(
                    direction = runCatching { DebtDirection.valueOf(o.getString("direction")) }.getOrDefault(DebtDirection.OWED_TO_ME),
                    person = o.optString("person"),
                    concept = o.optString("concept"),
                    amountCents = o.optLong("amountCents"),
                    currency = o.optString("currency", "C$"),
                    date = o.optLong("date"),
                    dueDate = if (o.isNull("dueDate")) null else o.optLong("dueDate"),
                    notes = o.optString("notes"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                )
            )
            debtIdMap[o.getLong("id")] = newId
        }
        val payArr = root.optJSONArray("debtPayments") ?: JSONArray()
        val payments = (0 until payArr.length()).mapNotNull { idx ->
            val o = payArr.getJSONObject(idx)
            val debtId = debtIdMap[o.getLong("debtId")] ?: return@mapNotNull null
            DebtPayment(debtId = debtId, amountCents = o.optLong("amountCents"), date = o.optLong("date"), note = o.optString("note"))
        }
        debtDao.insertPayments(payments)

        // Ahorros (no existen en respaldos anteriores a la 1.4).
        val goalIdMap = mutableMapOf<Long, Long>()
        val goalsArr = root.optJSONArray("savingsGoals") ?: JSONArray()
        for (idx in 0 until goalsArr.length()) {
            val o = goalsArr.getJSONObject(idx)
            goalIdMap[o.getLong("id")] = savingsDao.insert(
                SavingsGoal(
                    name = o.optString("name"),
                    emoji = o.optString("emoji", "🐷"),
                    color = o.optInt("color", 0),
                    targetCents = if (o.isNull("targetCents")) null else o.optLong("targetCents"),
                    currency = o.optString("currency", "C$"),
                    deadline = if (o.isNull("deadline")) null else o.optLong("deadline"),
                    notes = o.optString("notes"),
                    archived = o.optBoolean("archived"),
                    createdAt = o.optLong("createdAt"),
                )
            )
        }
        val movArr = root.optJSONArray("savingsMovements") ?: JSONArray()
        savingsDao.insertMovements((0 until movArr.length()).mapNotNull { idx ->
            val o = movArr.getJSONObject(idx)
            val goalId = goalIdMap[o.getLong("goalId")] ?: return@mapNotNull null
            SavingsMovement(goalId = goalId, amountCents = o.optLong("amountCents"), date = o.optLong("date"), note = o.optString("note"))
        })

        items.size + debtsArr.length() + goalsArr.length()
    }
}
