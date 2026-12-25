package io.github.ruipereira1.simplecare.data

import androidx.room.withTransaction
import io.github.ruipereira1.simplecare.domain.AppCategory
import io.github.ruipereira1.simplecare.domain.AuthorizedApp
import io.github.ruipereira1.simplecare.domain.InstalledApp
import io.github.ruipereira1.simplecare.domain.PinLockout
import io.github.ruipereira1.simplecare.domain.RecoveryCode
import io.github.ruipereira1.simplecare.domain.SecretHasher
import io.github.ruipereira1.simplecare.domain.moved
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class TextSize(val scale: Float) { NORMAL(1f), LARGE(1.2f), HUGE(1.4f) }

data class Settings(
    val hasPin: Boolean = false,
    val textSize: TextSize = TextSize.NORMAL,
    val singleColumn: Boolean = false,
)

sealed interface PinResult {
    data object Ok : PinResult
    data object Wrong : PinResult
    data class Locked(val millis: Long) : PinResult
}

/** Única porta de entrada para os dados locais. */
class Repository(private val db: SimpleCareDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    private val pinMutex = Mutex()

    val authorized: Flow<List<AuthorizedApp>> = db.apps().observe().map { list -> list.map { it.toDomain() } }
    val contacts: Flow<List<FavoriteContact>> = db.contacts().observe()
    val settings: Flow<Settings> = db.settings().observe().map { list ->
        val values = list.associate { it.name to it.value }
        Settings(
            hasPin = values[PIN] != null,
            textSize = TextSize.entries.firstOrNull { it.name == values[TEXT_SIZE] } ?: TextSize.NORMAL,
            singleColumn = values[SINGLE_COLUMN] == "true",
        )
    }

    // Aplicações

    /** Só corre na primeira utilização, para nunca repor algo que a família retirou. */
    suspend fun seedDefaults(packages: List<String>) = db.withTransaction {
        if (db.settings().get(SEEDED) != null) return@withTransaction
        db.apps().put(packages.mapIndexed { i, name -> AuthorizedAppEntity(name, AppCategory.APP.name, i) })
        set(SEEDED to "true")
    }

    suspend fun isAuthorized(packageName: String): Boolean = db.apps().all().any { it.packageName == packageName }

    /** [category] nula retira a autorização. */
    suspend fun authorize(packageName: String, category: AppCategory?) = db.withTransaction {
        if (category == null) {
            db.apps().remove(packageName)
        } else {
            val next = (db.apps().all().maxOfOrNull { it.position } ?: -1) + 1
            db.apps().put(listOf(AuthorizedAppEntity(packageName, category.name, next)))
        }
    }

    /** Reordena entre as aplicações visíveis, ignorando as que já não estão instaladas. */
    suspend fun moveApp(packageName: String, offset: Int, installed: List<InstalledApp>) = db.withTransaction {
        val present = installed.map { it.packageName }.toSet()
        val all = db.apps().all()
        val (visible, rest) = all.partition { it.category == AppCategory.APP.name && it.packageName in present }
        val ordered = visible.moved(visible.indexOfFirst { it.packageName == packageName }, offset)
        db.apps().put((ordered + rest).mapIndexed { i, app -> app.copy(position = i) })
    }

    // Contactos

    suspend fun addContact(name: String, number: String) = db.withTransaction {
        val all = db.contacts().all()
        if (all.none { it.number.filterNot(Char::isWhitespace) == number.filterNot(Char::isWhitespace) }) {
            val next = (all.maxOfOrNull { it.position } ?: -1) + 1
            db.contacts().put(listOf(FavoriteContact(name = name, number = number, position = next)))
        }
    }

    suspend fun removeContact(id: Long) = db.contacts().remove(id)

    suspend fun moveContact(id: Long, offset: Int) = db.withTransaction {
        val all = db.contacts().all()
        val ordered = all.moved(all.indexOfFirst { it.id == id }, offset)
        db.contacts().put(ordered.mapIndexed { i, contact -> contact.copy(position = i) })
    }

    // Aspeto

    suspend fun setTextSize(size: TextSize) = set(TEXT_SIZE to size.name)

    suspend fun setSingleColumn(enabled: Boolean) = set(SINGLE_COLUMN to enabled.toString())

    // PIN e recuperação

    /** Guarda o novo PIN e devolve um novo código de recuperação, que só é mostrado uma vez. */
    suspend fun setPin(pin: String): String = withContext(Dispatchers.Default) {
        val code = RecoveryCode.generate()
        set(
            PIN to SecretHasher.hash(pin),
            RECOVERY to SecretHasher.hash(RecoveryCode.normalize(code)),
            FAILURES to "0",
            LOCKED_UNTIL to "0",
        )
        code
    }

    suspend fun checkPin(pin: String): PinResult = pinMutex.withLock {
        val lockout = PinLockout(
            failures = db.settings().get(FAILURES)?.toIntOrNull() ?: 0,
            lockedUntil = db.settings().get(LOCKED_UNTIL)?.toLongOrNull() ?: 0,
        )
        val remaining = lockout.remainingMillis(clock())
        if (remaining > 0) return@withLock PinResult.Locked(remaining)

        val stored = db.settings().get(PIN) ?: return@withLock PinResult.Wrong
        if (withContext(Dispatchers.Default) { SecretHasher.verify(pin, stored) }) {
            set(FAILURES to "0", LOCKED_UNTIL to "0")
            PinResult.Ok
        } else {
            val next = lockout.failed(clock())
            set(FAILURES to next.failures.toString(), LOCKED_UNTIL to next.lockedUntil.toString())
            val wait = next.remainingMillis(clock())
            if (wait > 0) PinResult.Locked(wait) else PinResult.Wrong
        }
    }

    suspend fun checkRecovery(code: String): Boolean = pinMutex.withLock {
        val stored = db.settings().get(RECOVERY) ?: return@withLock false
        withContext(Dispatchers.Default) { SecretHasher.verify(RecoveryCode.normalize(code), stored) }
    }

    private suspend fun set(vararg values: Pair<String, String>) =
        db.settings().put(values.map { SettingEntity(it.first, it.second) })

    private fun AuthorizedAppEntity.toDomain() = AuthorizedApp(
        packageName = packageName,
        category = AppCategory.entries.firstOrNull { it.name == category } ?: AppCategory.APP,
        position = position,
    )

    private companion object {
        const val SEEDED = "seeded"
        const val PIN = "pin_hash"
        const val RECOVERY = "recovery_hash"
        const val FAILURES = "pin_failures"
        const val LOCKED_UNTIL = "pin_locked_until"
        const val TEXT_SIZE = "text_size"
        const val SINGLE_COLUMN = "single_column"
    }
}
