package io.github.ruipereira1.simplecare

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ruipereira1.simplecare.domain.isEmergencyNumber
import io.github.ruipereira1.simplecare.ui.ContactsScreen
import io.github.ruipereira1.simplecare.ui.GamesScreen
import io.github.ruipereira1.simplecare.ui.HomeScreen
import io.github.ruipereira1.simplecare.ui.LauncherState
import io.github.ruipereira1.simplecare.ui.LauncherViewModel
import io.github.ruipereira1.simplecare.ui.LoadingScreen
import io.github.ruipereira1.simplecare.ui.Screen
import io.github.ruipereira1.simplecare.ui.SimpleCareTheme
import io.github.ruipereira1.simplecare.ui.admin.AdminAppsScreen
import io.github.ruipereira1.simplecare.ui.admin.AdminContactsScreen
import io.github.ruipereira1.simplecare.ui.admin.AdminDisplayScreen
import io.github.ruipereira1.simplecare.ui.admin.AdminScreen
import io.github.ruipereira1.simplecare.ui.admin.PinScreen

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()
    private var isDefaultHome by mutableStateOf(false)
    private var canCall by mutableStateOf(false)

    // O seletor do Android devolve só o número escolhido, sem dar acesso a toda a agenda.
    private val pickContact = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let(::saveContact)
    }
    private val requestCalls = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStatus() }
    private val requestHome = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshStatus()
        // Depois de recusada, a janela do Android pode deixar de aparecer: resta a página das definições.
        if (!isDefaultHome) start(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = viewModel.refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageChanges, filter)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            SimpleCareTheme(textScale = state?.settings?.textSize?.scale ?: 1f) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    val loaded = state
                    if (loaded != null) Content(loaded) else LoadingScreen(onDial = { dial("") })
                }
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(packageChanges)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onReturn()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onStop() {
        viewModel.onLeave()
        super.onStop()
    }

    /** Carregar no botão de início volta sempre ao ecrã principal e fecha a gestão. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) viewModel.goHome()
    }

    @Composable
    private fun Content(state: LauncherState) {
        val screen by viewModel.screen.collectAsStateWithLifecycle()
        val pin by viewModel.pin.collectAsStateWithLifecycle()

        // No ecrã inicial, "voltar" não faz nada: não há para onde sair.
        BackHandler { viewModel.back() }

        when (screen) {
            Screen.HOME -> HomeScreen(state, viewModel, onDial = { dial("") }, onOpen = ::openApp)
            Screen.GAMES -> GamesScreen(state, viewModel, onOpen = ::openApp)
            Screen.CONTACTS -> ContactsScreen(
                contacts = state.contacts,
                onBack = viewModel::back,
                onCall = ::call,
                onEmergency = { dial("112") },
            )
            Screen.PIN -> PinScreen(pin, viewModel)
            Screen.ADMIN -> AdminScreen(
                isDefaultHome = isDefaultHome,
                viewModel = viewModel,
                onChooseHome = ::chooseHome,
                onHomeSettings = { start(Intent(Settings.ACTION_HOME_SETTINGS)) },
                onAndroidSettings = { start(Intent(Settings.ACTION_SETTINGS)) },
            )
            Screen.ADMIN_APPS -> AdminAppsScreen(state, viewModel)
            Screen.ADMIN_CONTACTS -> AdminContactsScreen(
                contacts = state.contacts,
                directCalls = canCall,
                viewModel = viewModel,
                onAdd = ::chooseContact,
                onAllowCalls = { requestCalls.launch(Manifest.permission.CALL_PHONE) },
            )
            Screen.ADMIN_DISPLAY -> AdminDisplayScreen(state.settings, viewModel)
        }
    }

    private fun openApp(packageName: String) = viewModel.open(packageName) { intent ->
        if (intent == null) showLaunchError() else start(intent)
    }

    private fun dial(number: String) {
        val intent = Intent(Intent.ACTION_DIAL)
        if (number.isNotEmpty()) intent.data = Uri.fromParts("tel", number, null)
        start(intent)
    }

    private fun call(number: String) {
        if (canCall && !isEmergencyNumber(number)) {
            start(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
        } else {
            dial(number)
        }
    }

    private fun chooseContact() {
        try {
            pickContact.launch(Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE))
        } catch (_: ActivityNotFoundException) {
            showLaunchError()
        }
    }

    private fun saveContact(uri: Uri) {
        val columns = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER)
        try {
            contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val number = cursor.getString(1).orEmpty()
                    val name = cursor.getString(0) ?: number
                    if (number.isNotBlank()) viewModel.addContact(name, number)
                }
            }
        } catch (_: SecurityException) {
            // Algumas marcas não dão acesso ao contacto escolhido.
            showLaunchError()
        }
    }

    private fun chooseHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                requestHome.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        }
        start(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private fun refreshStatus() {
        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        isDefaultHome = home?.activityInfo?.packageName == packageName
        canCall = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }

    private fun start(intent: Intent) {
        try {
            // Sem isto, o telefone abriria dentro do próprio launcher e fecharia com o botão de início.
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            showLaunchError()
        } catch (_: SecurityException) {
            showLaunchError()
        }
    }

    private fun showLaunchError() = Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_LONG).show()
}
