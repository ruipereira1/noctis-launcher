package io.github.ruipereira1.simplecare.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.ruipereira1.simplecare.R
import io.github.ruipereira1.simplecare.domain.HomeTile
import io.github.ruipereira1.simplecare.domain.HomeTiles
import io.github.ruipereira1.simplecare.domain.InstalledApp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(state: LauncherState, viewModel: LauncherViewModel, onDial: () -> Unit, onOpen: (String) -> Unit) {
    val tiles = remember(state.authorized, state.installed) { HomeTiles.home(state.authorized, state.installed) }
    val wide = useSingleColumn(state)
    val iconSize = if (wide) 64.dp else 76.dp
    val colors = MaterialTheme.colorScheme
    val grid = rememberLazyGridState()
    val visits by viewModel.homeVisits.collectAsStateWithLifecycle()
    LaunchedEffect(visits) { grid.scrollToItem(0) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (wide) 1 else 2),
        state = grid,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Header(viewModel::openAdmin) }
        if (!state.settings.hasPin) {
            item(span = { GridItemSpan(maxLineSpan) }) { SetupCard(viewModel::openAdmin) }
        }
        items(tiles) { tile ->
            when (tile) {
                HomeTile.Phone -> Tile(stringResource(R.string.phone), wide, onDial) {
                    RoundIcon(R.drawable.ic_phone, iconSize, colors.primary, colors.onPrimary)
                }
                HomeTile.Contacts -> Tile(stringResource(R.string.contacts), wide, { viewModel.show(Screen.CONTACTS) }) {
                    RoundIcon(R.drawable.ic_person, iconSize, colors.primaryContainer, colors.primary)
                }
                HomeTile.Games -> Tile(stringResource(R.string.games), wide, { viewModel.show(Screen.GAMES) }) {
                    RoundIcon(R.drawable.ic_games, iconSize, colors.primaryContainer, colors.primary)
                }
                is HomeTile.App -> Tile(tile.app.label, wide, { onOpen(tile.app.packageName) }) {
                    AppIcon(tile.app.packageName, viewModel, iconSize)
                }
            }
        }
    }
}

/** Com letra muito grande, "Fotografias" já não cabe em meia largura e partia a meio da palavra. */
@Composable
private fun useSingleColumn(state: LauncherState): Boolean =
    state.settings.singleColumn || LocalDensity.current.fontScale > 1.25f

/** Normalmente dura um instante. Se algo falhar ao carregar, o telefone continua acessível. */
@Composable
fun LoadingScreen(onDial: () -> Unit) {
    val slow by produceState(false) {
        delay(3_000)
        value = true
    }
    if (slow) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.Center) {
            BigButton(stringResource(R.string.phone), onDial, icon = R.drawable.ic_phone)
        }
    }
}

@Composable
fun GamesScreen(state: LauncherState, viewModel: LauncherViewModel, onOpen: (String) -> Unit) {
    val games: List<InstalledApp> = HomeTiles.games(state.authorized, state.installed)
    val wide = useSingleColumn(state)
    Page(stringResource(R.string.games), viewModel::back) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (wide) 1 else 2),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(games) { game ->
                Tile(game.label, wide, { onOpen(game.packageName) }) {
                    AppIcon(game.packageName, viewModel, if (wide) 64.dp else 76.dp)
                }
            }
        }
    }
}

@Composable
private fun Header(onFamily: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val now by produceState(LocalDateTime.now(), owner) {
        // A espera pára com o telemóvel a dormir: recomeça ao acordar para a hora nunca aparecer atrasada.
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
    val hugeText = LocalDensity.current.fontScale > 1.5f
    val locale = Locale.getDefault()
    val date = remember(now.toLocalDate(), locale) {
        val pattern = if (locale.language == "pt") "EEEE, d 'de' MMMM" else "EEEE, d MMMM"
        now.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
    }
    val battery by batteryToCharge()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = now.format(DateTimeFormatter.ofPattern("HH:mm", locale)),
                fontSize = if (hugeText) 40.sp else 58.sp,
                lineHeight = if (hugeText) 44.sp else 62.sp,
                maxLines = 1,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFamily) { Text(stringResource(R.string.family), fontSize = 16.sp) }
        }
        Text(date, fontSize = 22.sp, lineHeight = 28.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        battery?.let { level ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.battery_low, level),
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

/** Percentagem quando a bateria está fraca e o telemóvel não está a carregar; caso contrário, nulo. */
@Composable
private fun batteryToCharge(): State<Int?> {
    val context = LocalContext.current
    val level = remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val percent = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, scale) * 100 / scale
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                level.value = percent.takeIf { it <= 20 && !plugged }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return level
}

@Composable
private fun SetupCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.setup_card), fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.setup_card_hint), fontSize = 17.sp, lineHeight = 23.sp)
        }
    }
}
