package com.flux.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.solid
import com.flux.app.ui.components.pressable
import com.flux.app.ui.settings.SubHeader
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

/** New message: every account registered on this device (all local, like iOS). */
@Composable
fun PeopleScreen(meId: String, onBack: (() -> Unit)?, onOpenChat: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val q = query.trim().lowercase().removePrefix("@")
    val list = accounts.filter { it.id != meId && (q.isEmpty() || it.name.lowercase().contains(q) || it.username.lowercase().contains(q)) }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr(if (onBack == null) "tab_contacts" else "new_message"), onBack)
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(42.dp).solid(CircleShape, p.card).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = p.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(tr("contact_query_placeholder"), style = rob(15f), color = p.muted)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = rob(15f).copy(color = p.text),
                    cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
            }
        }
        if (list.isEmpty()) {
            Text(tr("contact_hint"), style = rob(14f), color = p.muted, modifier = Modifier.padding(24.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 110.dp)) {
            items(list, key = { it.id }) { person ->
                Row(Modifier.fillMaxWidth().pressable(scaleTo = 0.98f) {
                    val mine = me ?: return@pressable
                    scope.launch { onOpenChat(c.chats.openDirect(mine, person).id) }
                }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(person.name, 50.dp, photo = person.avatarPath)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(person.name, style = rob(16f, FontWeight.Medium), color = p.text)
                        Text(person.handle, style = rob(13f), color = p.accent)
                    }
                }
            }
        }
    }
}
