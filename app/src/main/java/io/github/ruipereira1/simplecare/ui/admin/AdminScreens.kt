package io.github.ruipereira1.simplecare.ui.admin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ruipereira1.simplecare.R
import io.github.ruipereira1.simplecare.data.FavoriteContact
import io.github.ruipereira1.simplecare.data.Settings
import io.github.ruipereira1.simplecare.data.TextSize
import io.github.ruipereira1.simplecare.domain.AppCategory
import io.github.ruipereira1.simplecare.domain.HomeTiles
import io.github.ruipereira1.simplecare.domain.searchable
import io.github.ruipereira1.simplecare.ui.AppIcon
import io.github.ruipereira1.simplecare.ui.BigButton
import io.github.ruipereira1.simplecare.ui.Initials
import io.github.ruipereira1.simplecare.ui.LauncherState
import io.github.ruipereira1.simplecare.ui.LauncherViewModel
import io.github.ruipereira1.simplecare.ui.Page
import io.github.ruipereira1.simplecare.ui.Screen

@Composable
fun AdminScreen(
    isDefaultHome: Boolean,
    viewModel: LauncherViewModel,
    onChooseHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onAndroidSettings: () -> Unit,
) {
    Page(stringResource(R.string.admin_title), viewModel::back) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(
                    stringResource(R.string.admin_notice),
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(16.dp),
                )
            }
            if (isDefaultHome) {
                Text(stringResource(R.string.admin_home_default), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            } else {
                BigButton(stringResource(R.string.admin_home_set), onChooseHome)
            }
            MenuRow(R.string.admin_apps) { viewModel.show(Screen.ADMIN_APPS) }
            MenuRow(R.string.admin_contacts) { viewModel.show(Screen.ADMIN_CONTACTS) }
            MenuRow(R.string.admin_display) { viewModel.show(Screen.ADMIN_DISPLAY) }
            MenuRow(R.string.admin_change_pin, viewModel::changePin)
            // Saída sempre disponível: a família nunca fica presa no SimpleCare.
            MenuRow(R.string.admin_home_change, onHomeSettings)
            MenuRow(R.string.admin_android_settings, onAndroidSettings)
        }
    }
}

@Composable
private fun MenuRow(title: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), fontSize = 20.sp, lineHeight = 26.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAppsScreen(state: LauncherState, viewModel: LauncherViewModel) {
    var query by remember { mutableStateOf("") }
    val categories = state.authorized.associate { it.packageName to it.category }
    val onHome = HomeTiles.select(AppCategory.APP, state.authorized, state.installed)
    val found = state.installed.filter { query.searchable() in it.label.searchable() }

    Page(stringResource(R.string.admin_apps), viewModel::back) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text(stringResource(R.string.search_apps)) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (query.isBlank() && onHome.size > 1) {
                item { SectionTitle(R.string.order_title) }
                itemsIndexed(onHome, key = { _, app -> "order:" + app.packageName }) { index, app ->
                    ItemCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app.packageName, viewModel, 40.dp)
                            Text(app.label, fontSize = 18.sp, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                            MoveButtons(app.label, index, onHome.size) { viewModel.moveApp(app.packageName, it) }
                        }
                    }
                }
                item { SectionTitle(R.string.all_apps) }
            }
            items(found, key = { it.packageName }) { app ->
                ItemCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app.packageName, viewModel, 44.dp)
                        Text(
                            app.label,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    val current = categories[app.packageName]
                    // Passa para a linha seguinte quando a letra é grande, em vez de cortar.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice(R.string.category_hidden, current == null) { viewModel.authorize(app.packageName, null) }
                        Choice(R.string.category_app, current == AppCategory.APP) {
                            if (current != AppCategory.APP) viewModel.authorize(app.packageName, AppCategory.APP)
                        }
                        Choice(R.string.category_game, current == AppCategory.GAME) {
                            if (current != AppCategory.GAME) viewModel.authorize(app.packageName, AppCategory.GAME)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminContactsScreen(
    contacts: List<FavoriteContact>,
    directCalls: Boolean,
    viewModel: LauncherViewModel,
    onAdd: () -> Unit,
    onAllowCalls: () -> Unit,
) {
    Page(stringResource(R.string.admin_contacts), viewModel::back) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { BigButton(stringResource(R.string.contact_add), onAdd, icon = R.drawable.ic_add) }
            itemsIndexed(contacts, key = { _, contact -> contact.id }) { index, contact ->
                ItemCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Initials(contact.name, 48.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(contact.name, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text(contact.number, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        MoveButtons(contact.name, index, contacts.size) { viewModel.moveContact(contact.id, it) }
                        SmallIcon(R.drawable.ic_delete, stringResource(R.string.contact_remove, contact.name), true) {
                            viewModel.removeContact(contact.id)
                        }
                    }
                }
            }
            item {
                if (directCalls) {
                    Text(stringResource(R.string.direct_calls_on), fontSize = 17.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.direct_calls_hint), fontSize = 17.sp, lineHeight = 23.sp)
                        BigButton(stringResource(R.string.direct_calls_allow), onAllowCalls)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDisplayScreen(settings: Settings, viewModel: LauncherViewModel) {
    val sizes = listOf(
        TextSize.NORMAL to R.string.text_normal,
        TextSize.LARGE to R.string.text_large,
        TextSize.HUGE to R.string.text_huge,
    )
    Page(stringResource(R.string.admin_display), viewModel::back) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(R.string.text_size)
            ItemCard {
                sizes.forEach { (size, label) ->
                    val selected = settings.textSize == size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(selected = selected, role = Role.RadioButton) { viewModel.setTextSize(size) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(stringResource(label), fontSize = 20.sp, modifier = Modifier.padding(start = 14.dp))
                    }
                }
            }
            ItemCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = settings.singleColumn, role = Role.Switch) { viewModel.setSingleColumn(it) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.single_column), fontSize = 20.sp, lineHeight = 26.sp)
                        Text(
                            stringResource(R.string.single_column_hint),
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.singleColumn, onCheckedChange = null)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: Int) {
    Text(
        stringResource(text),
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun ItemCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Choice(label: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label), fontSize = 16.sp) },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun MoveButtons(name: String, index: Int, count: Int, onMove: (Int) -> Unit) {
    SmallIcon(R.drawable.ic_up, stringResource(R.string.move_up, name), index > 0) { onMove(-1) }
    SmallIcon(R.drawable.ic_down, stringResource(R.string.move_down, name), index < count - 1) { onMove(1) }
}

@Composable
private fun SmallIcon(@DrawableRes icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(26.dp))
    }
}
