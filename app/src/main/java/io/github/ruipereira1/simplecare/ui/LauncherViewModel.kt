package io.github.ruipereira1.simplecare.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.ruipereira1.simplecare.SimpleCareApp
import io.github.ruipereira1.simplecare.data.FavoriteContact
import io.github.ruipereira1.simplecare.data.PinResult
import io.github.ruipereira1.simplecare.data.Settings
import io.github.ruipereira1.simplecare.data.TextSize
import io.github.ruipereira1.simplecare.domain.AppCategory
import io.github.ruipereira1.simplecare.domain.AuthorizedApp
import io.github.ruipereira1.simplecare.domain.InstalledApp
import io.github.ruipereira1.simplecare.domain.PinRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen(val admin: Boolean = false) {
    HOME, GAMES, CONTACTS, PIN,
    ADMIN(true), ADMIN_APPS(true), ADMIN_CONTACTS(true), ADMIN_DISPLAY(true),
}

data class LauncherState(
    val installed: List<InstalledApp>,
    val authorized: List<AuthorizedApp>,
    val contacts: List<FavoriteContact>,
    val settings: Settings,
)

enum class PinStage { ENTER, CREATE, CONFIRM, SHOW_RECOVERY, ENTER_RECOVERY }

enum class PinError { WRONG, WEAK, MISMATCH, RECOVERY_WRONG }

data class PinState(
    val stage: PinStage = PinStage.ENTER,
    val digits: String = "",
    val error: PinError? = null,
    val lockedUntil: Long = 0,
    val busy: Boolean = false,
    val recoveryCode: String = "",
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SimpleCareApp
    private val repository = app.repository
    private val apps = app.installedApps

    private val installed = MutableStateFlow<List<InstalledApp>?>(null)
    private val _screen = MutableStateFlow(Screen.HOME)
    private val _pin = MutableStateFlow(PinState())
    private val _homeVisits = MutableStateFlow(0)
    private var firstPin = ""
    private var leftAt = 0L

    val screen: StateFlow<Screen> = _screen.asStateFlow()
    val pin: StateFlow<PinState> = _pin.asStateFlow()

    /** Aumenta a cada regresso ao início, para o ecrã voltar ao topo. */
    val homeVisits: StateFlow<Int> get() = _homeVisits

    /** Nulo enquanto os dados locais não estiverem carregados. */
    val state: StateFlow<LauncherState?> = combine(
        installed, repository.authorized, repository.contacts, repository.settings,
    ) { installed, authorized, contacts, settings ->
        installed?.let { LauncherState(it, authorized, contacts, settings) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                apps.forgetIcons()
                apps.load().also { repository.seedDefaults(apps.suggestedDefaults(it)) }
            }
            installed.value = list
        }
    }

    suspend fun icon(packageName: String): Bitmap? = withContext(Dispatchers.IO) { apps.icon(packageName) }

    /** Confirma a autorização no momento de abrir, e não apenas ao desenhar o ecrã. */
    fun open(packageName: String, launch: (Intent?) -> Unit) {
        viewModelScope.launch {
            launch(if (repository.isAuthorized(packageName)) apps.launchIntent(packageName) else null)
        }
    }

    // Navegação

    fun goHome() {
        resetPin(PinStage.ENTER)
        _screen.value = Screen.HOME
        _homeVisits.update { it + 1 }
    }

    fun back() {
        when (_screen.value) {
            Screen.ADMIN_APPS, Screen.ADMIN_CONTACTS, Screen.ADMIN_DISPLAY -> _screen.value = Screen.ADMIN
            // O código só aparece uma vez: sair deste ecrã exige confirmar que foi guardado.
            Screen.PIN -> if (_pin.value.stage != PinStage.SHOW_RECOVERY && !_pin.value.busy) goHome()
            else -> goHome()
        }
    }

    fun show(screen: Screen) {
        // Os ecrãs de gestão só se abrem a partir da gestão já desbloqueada.
        if (screen.admin && !_screen.value.admin) return
        _screen.value = screen
    }

    fun openAdmin() {
        // Sem dados carregados não se sabe se já existe PIN: nunca oferecer a criação de outro.
        val settings = state.value?.settings ?: return
        resetPin(if (settings.hasPin) PinStage.ENTER else PinStage.CREATE)
        _screen.value = Screen.PIN
    }

    fun onLeave() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onReturn() {
        val away = SystemClock.elapsedRealtime() - leftAt
        val sensitive = _screen.value.admin || _screen.value == Screen.PIN
        if (leftAt > 0 && away > ADMIN_TIMEOUT_MS && sensitive) goHome()
    }

    // PIN

    fun changePin() {
        resetPin(PinStage.CREATE)
        _screen.value = Screen.PIN
    }

    fun forgotPin() = resetPin(PinStage.ENTER_RECOVERY)

    fun eraseDigit() = _pin.update { it.copy(digits = it.digits.dropLast(1)) }

    fun addDigit(digit: Char) {
        val current = _pin.value
        if (current.busy || current.digits.length >= PinRules.LENGTH) return
        if (current.lockedUntil > SystemClock.elapsedRealtime()) return
        val digits = current.digits + digit
        _pin.value = current.copy(digits = digits, error = null)
        if (digits.length == PinRules.LENGTH) submit(current.stage, digits)
    }

    private fun submit(stage: PinStage, digits: String) {
        when (stage) {
            PinStage.ENTER -> verify(digits)
            PinStage.CREATE ->
                if (PinRules.isAcceptable(digits)) {
                    firstPin = digits
                    _pin.value = PinState(PinStage.CONFIRM)
                } else {
                    _pin.value = PinState(PinStage.CREATE, error = PinError.WEAK)
                }
            PinStage.CONFIRM ->
                if (digits == firstPin) {
                    savePin(digits)
                } else {
                    resetPin(PinStage.CREATE)
                    _pin.update { it.copy(error = PinError.MISMATCH) }
                }
            PinStage.SHOW_RECOVERY, PinStage.ENTER_RECOVERY -> Unit
        }
    }

    private fun verify(digits: String) {
        _pin.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = repository.checkPin(digits)
            // Se entretanto se carregou no botão de início, a gestão não pode abrir sozinha.
            if (_screen.value != Screen.PIN) return@launch
            when (result) {
                PinResult.Ok -> {
                    resetPin(PinStage.ENTER)
                    _screen.value = Screen.ADMIN
                }
                PinResult.Wrong -> _pin.value = PinState(error = PinError.WRONG)
                is PinResult.Locked ->
                    _pin.value = PinState(lockedUntil = SystemClock.elapsedRealtime() + result.millis)
            }
        }
    }

    private fun savePin(digits: String) {
        _pin.update { it.copy(busy = true) }
        viewModelScope.launch {
            val code = repository.setPin(digits)
            firstPin = ""
            _pin.value = PinState(PinStage.SHOW_RECOVERY, recoveryCode = code)
            _screen.value = Screen.PIN
        }
    }

    fun recoverySaved() {
        if (_pin.value.stage != PinStage.SHOW_RECOVERY) return
        resetPin(PinStage.ENTER)
        _screen.value = Screen.ADMIN
    }

    fun submitRecovery(code: String) {
        if (_pin.value.busy) return
        _pin.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val ok = repository.checkRecovery(code)
            if (_screen.value != Screen.PIN) return@launch
            if (ok) resetPin(PinStage.CREATE)
            else _pin.value = PinState(PinStage.ENTER_RECOVERY, error = PinError.RECOVERY_WRONG)
        }
    }

    private fun resetPin(stage: PinStage) {
        firstPin = ""
        _pin.value = PinState(stage)
    }

    // Gestão

    fun authorize(packageName: String, category: AppCategory?) = edit { repository.authorize(packageName, category) }

    fun moveApp(packageName: String, offset: Int) =
        edit { repository.moveApp(packageName, offset, installed.value.orEmpty()) }

    fun addContact(name: String, number: String) {
        viewModelScope.launch { repository.addContact(name, number) }
    }

    fun removeContact(id: Long) = edit { repository.removeContact(id) }

    fun moveContact(id: Long, offset: Int) = edit { repository.moveContact(id, offset) }

    fun setTextSize(size: TextSize) = edit { repository.setTextSize(size) }

    fun setSingleColumn(enabled: Boolean) = edit { repository.setSingleColumn(enabled) }

    private fun edit(block: suspend () -> Unit) {
        if (_screen.value.admin) viewModelScope.launch { block() }
    }

    private companion object {
        const val ADMIN_TIMEOUT_MS = 120_000L
    }
}
