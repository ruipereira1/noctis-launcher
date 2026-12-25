package io.github.ruipereira1.simplecare.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.ruipereira1.simplecare.R
import io.github.ruipereira1.simplecare.data.FavoriteContact

@Composable
fun ContactsScreen(
    contacts: List<FavoriteContact>,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onEmergency: () -> Unit,
) {
    var calling by remember { mutableStateOf<FavoriteContact?>(null) }
    val colors = MaterialTheme.colorScheme

    Page(stringResource(R.string.contacts), onBack) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (contacts.isEmpty()) {
                item { Text(stringResource(R.string.contacts_empty), fontSize = 20.sp, lineHeight = 28.sp) }
            }
            items(contacts) { contact ->
                Surface(
                    onClick = { calling = contact },
                    shape = MaterialTheme.shapes.large,
                    color = colors.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 96.dp).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Initials(contact.name, 64.dp)
                        Text(contact.name, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                // Abre o telefone com o 112 marcado: evita chamadas de emergência por engano.
                BigButton(
                    text = stringResource(R.string.emergency),
                    onClick = onEmergency,
                    icon = R.drawable.ic_phone,
                    container = colors.error,
                    content = colors.onError,
                )
            }
        }
    }

    calling?.let { contact ->
        Dialog(onDismissRequest = { calling = null }) {
            Surface(shape = MaterialTheme.shapes.large, color = colors.surface) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Initials(contact.name, 88.dp)
                    Text(
                        text = stringResource(R.string.call_question, contact.name),
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    BigButton(
                        text = stringResource(R.string.call),
                        icon = R.drawable.ic_phone,
                        onClick = {
                            calling = null
                            onCall(contact.number)
                        },
                    )
                    BigButton(
                        text = stringResource(R.string.cancel),
                        onClick = { calling = null },
                        container = colors.surfaceVariant,
                        content = colors.onSurface,
                    )
                }
            }
        }
    }
}
