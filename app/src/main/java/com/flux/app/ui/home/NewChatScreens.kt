package com.flux.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.ui.L10n
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.FluxField
import com.flux.app.ui.components.pressable
import com.flux.app.ui.settings.SettingsCard
import com.flux.app.ui.settings.SubHeader
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

/** iOS NewContactSheet: live search of local accounts by name, @username or email; tap opens the chat. */
@Composable
fun NewContactScreen(meId: String, onBack: () -> Unit, onOpenChat: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val results = accounts.filter { it.id != meId && c.session.matches(it, query) }
    Column(Modifier.fillMaxSize().background(p.bg).imePadding()) {
        SubHeader(tr("new_contact"), onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FluxField(query, { query = it }, tr("contact_query_placeholder"), p.text, p.muted, p.card, p.border, p.accent,
                keyboard = androidx.compose.ui.text.input.KeyboardType.Email)
            Text(tr("contact_hint"), style = rob(12f), color = p.muted)
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            results.forEach { a ->
                Row(Modifier.fillMaxWidth().pressable(scaleTo = 0.985f) {
                    val mine = me ?: return@pressable
                    scope.launch { onOpenChat(c.chats.openDirect(mine, a).id) }
                }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(a.name, 54.dp, photo = a.avatarPath)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(a.name, style = rob(16f, FontWeight.Medium), color = p.text)
                        Text(a.handle, style = rob(13f), color = p.accent)
                    }
                }
            }
            if (query.isNotBlank() && results.isEmpty()) {
                Text(tr("user_not_found"), style = rob(14f), color = p.muted, modifier = Modifier.padding(24.dp))
            }
        }
    }
}

/** iOS CreateGroupSheet for groups and channels: title, description, members from this phone. */
@Composable
fun CreateGroupScreen(meId: String, kind: String, onBack: () -> Unit, onOpenChat: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    var title by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    val lang = LocalSettings.current.language
    val needName = tr("enter_name")
    val isChannel = kind == "channel"
    val handle = username.trim().removePrefix("@").trim()
    val invalidUsername = tr("invalid_username")
    val takenUsername = tr("username_taken")
    Column(Modifier.fillMaxSize().background(p.bg).imePadding()) {
        SubHeader(tr(if (kind == "channel") "new_channel" else "new_group"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FluxField(title, { title = it }, tr("group_title_label"), p.text, p.muted, p.card, p.border, p.accent)
            if (isChannel) {
                FluxField(username, { username = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '@' } },
                    tr("channel_username_label"), p.text, p.muted, p.card, p.border, p.accent)
                // The channel link is built from the username; this is what people will open.
                Text("flux.app/@" + handle.ifEmpty { "username" }, style = rob(13f, FontWeight.Medium),
                    color = if (handle.isEmpty()) p.muted else p.accent, modifier = Modifier.padding(start = 6.dp))
            }
            FluxField(about, { about = it }, tr("description_label"), p.text, p.muted, p.card, p.border, p.accent, singleLine = false)
            SettingsCard(tr("members_label")) {
                val others = accounts.filter { it.id != meId }
                if (others.isEmpty()) Text(tr("no_accounts_hint"), style = rob(13f), color = p.muted, modifier = Modifier.padding(16.dp))
                others.forEach { a ->
                    val on = a.id in picked
                    Row(Modifier.fillMaxWidth().pressable(scaleTo = 0.985f) { if (on) picked.remove(a.id) else picked.add(a.id) }
                        .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(a.name, 40.dp, photo = a.avatarPath)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = rob(16f), color = p.text)
                            Text(a.handle, style = rob(13f), color = p.muted)
                        }
                        Box(Modifier.size(24.dp).background(if (on) p.accent else p.border, CircleShape), contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            PrimaryButton(tr("create")) {
                val mine = me ?: return@PrimaryButton
                if (title.isBlank()) { toast.show(needName); return@PrimaryButton }
                if (isChannel && !CHANNEL_USERNAME.matches(handle)) { toast.show(invalidUsername); return@PrimaryButton }
                scope.launch {
                    if (isChannel) {
                        // Local copies first, then the public handles collection when signed in.
                        if (c.chats.channelUsernameTaken(handle)) { toast.show(takenUsername); return@launch }
                        if (!c.sync.handleAvailable(handle)) { toast.show(takenUsername); return@launch }
                    }
                    val chat = c.chats.createGroup(mine, kind, title, about, picked.toList(),
                        username = if (isChannel) handle else null)
                    // tr() is @Composable, so inside the coroutine use the plain lookup with the current language.
                    if (isChannel) c.sync.claimHandle(handle, chat.id)?.let { toast.show(L10n.t(it, lang)) }
                    onOpenChat(chat.id)
                }
            }
        }
    }
}

private val CHANNEL_USERNAME = Regex("^[A-Za-z0-9_]{3,32}$")

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(50.dp).pressable(onClick = onClick).background(p.accent, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        Text(text, style = rob(16f, FontWeight.Medium), color = Color.White)
    }
}
