package com.flux.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.data.AccountEntity
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.pressable
import com.flux.app.ui.gifts.GiftGrid
import com.flux.app.ui.gifts.GiftOrbit
import com.flux.app.ui.gifts.LocalGiftCard
import com.flux.app.ui.gifts.orbitGifts
import com.flux.app.ui.settings.SettingsCard
import com.flux.app.ui.settings.SubHeader
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Another person's profile: photo with their pinned gifts, name, @username, bio, member since,
 * Message / Send a gift / mute, and their visible gifts. Their hidden gifts are not shown.
 */
@Composable
fun UserProfileScreen(meId: String, userId: String, onBack: () -> Unit, onOpenChat: (String) -> Unit, onSendGift: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val clipboard = LocalClipboardManager.current
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val user by remember(userId) { c.session.account(userId) }.collectAsState(initial = null)
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val chat by remember(meId, userId) { c.chats.direct(meId, userId) }.collectAsState(initial = null)
    val gifts by remember(userId) { c.gifts.gifts(userId) }.collectAsState(initial = emptyList())
    val giftCard = LocalGiftCard.current
    val visible = remember(gifts) { gifts.filter { !it.hidden } }
    val orbit = remember(gifts) { orbitGifts(gifts) }
    val copied = tr("copied")
    var confirmDelete by remember { mutableStateOf(false) }
    val u = user

    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("tab_profile"), onBack)
        if (u == null) return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GiftOrbit(orbit, 104.dp, onTap = { giftCard.open(it.id) }) { Avatar(u.name, 104.dp, photo = u.avatarPath) }
            Text(u.name, style = rob(24f, FontWeight.Bold), color = p.text, textAlign = TextAlign.Center)
            Text(tr("last_seen_recently"), style = rob(14f), color = p.muted)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileAction(Icons.Rounded.Chat, tr("send_message"), Modifier.weight(1f)) {
                    val mine = me ?: return@ProfileAction
                    scope.launch { onOpenChat(c.chats.openDirect(mine, u).id) }
                }
                ProfileAction(Icons.Rounded.CardGiftcard, tr("send_gift"), Modifier.weight(1f)) { onSendGift(u.id) }
                val ch = chat
                if (ch != null) ProfileAction(if (ch.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                    tr(if (ch.isMuted) "unmute" else "mute"), Modifier.weight(1f)) { scope.launch { c.chats.toggleMute(ch) } }
            }

            SettingsCard {
                InfoLine(Icons.Rounded.AlternateEmail, u.handle, tr("username_label"), valueColor = p.accent) {
                    clipboard.setText(AnnotatedString(u.handle)); toast.show(copied)
                }
                if (u.bio.isNotEmpty()) { LineDivider(); InfoLine(Icons.Rounded.Info, u.bio, tr("bio")) }
                LineDivider()
                InfoLine(Icons.Rounded.CalendarMonth, DateFormat.getDateInstance(DateFormat.LONG, Locale(lang)).format(Date(u.createdAt)),
                    tr("member_since"))
            }

            SettingsCard(tr("section_gifts") + if (visible.isNotEmpty()) " · ${visible.size}" else "") {
                if (visible.isEmpty()) Text(tr("no_gifts"), style = rob(14f), color = p.muted, modifier = Modifier.padding(16.dp))
                else Box(Modifier.padding(12.dp)) { GiftGrid(visible) { giftCard.open(it.id) } }
            }

            val ch = chat
            if (ch != null) SettingsCard {
                InfoLine(Icons.Rounded.Delete, tr("delete_chat"), null, valueColor = p.danger, iconTint = p.danger) { confirmDelete = true }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    val ch = chat
    if (confirmDelete && ch != null) DeleteChatDialog({ confirmDelete = false }) { c.scope.launch { c.chats.deleteChat(ch) }; onBack() }
}

/**
 * Group or channel profile: avatar, title, member / subscriber count, description, mute, the member
 * list (tap opens a member's profile), clear history and delete.
 */
@Composable
fun GroupProfileScreen(meId: String, chatId: String, onBack: () -> Unit, onOpenUser: (String) -> Unit, onClosedChat: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val clipboard = LocalClipboardManager.current
    val copied = tr("copied")
    val scope = rememberCoroutineScope()
    val chat by remember(chatId) { c.chats.chat(chatId) }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val ch = chat
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("chat_info"), onBack)
        if (ch == null) return@Column
        val ids = ch.members.split(",").filter { it.isNotBlank() }
        // The creator is the first member (ChatRepo.createGroup puts the owner first).
        val creatorId = ids.firstOrNull()
        val members: List<AccountEntity> = ids.mapNotNull { id -> accounts.firstOrNull { it.id == id } }
        val isChannel = ch.kind == "channel"
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(8.dp))
            ChatAvatar(ch, 104.dp)
            Text(ch.title, style = rob(24f, FontWeight.Bold), color = p.text, textAlign = TextAlign.Center)
            Text(String.format(tr(if (isChannel) "subscribers_count" else "members_count"), ids.size), style = rob(14f), color = p.muted)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileAction(if (ch.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                    tr(if (ch.isMuted) "unmute" else "mute"), Modifier.weight(1f)) { scope.launch { c.chats.toggleMute(ch) } }
                ProfileAction(Icons.Rounded.Delete, tr("clear_history"), Modifier.weight(1f)) { confirmClear = true }
            }

            if (ch.about.isNotEmpty()) SettingsCard { InfoLine(Icons.Rounded.Info, ch.about, tr("description_label")) }

            // Channels: the public @username and the link generated from it, tap to copy.
            val handle = ch.username ?: ""
            if (isChannel && handle.isNotEmpty()) {
                val link = "https://flux.app/@$handle"
                SettingsCard(tr("channel_link_label")) {
                    InfoLine(Icons.Rounded.AlternateEmail, "@$handle", tr("channel_username_label"), valueColor = p.accent) {
                        clipboard.setText(AnnotatedString("@$handle"))
                        toast.show(copied)
                    }
                    LineDivider()
                    InfoLine(Icons.Rounded.Link, link, tr("channel_link_label")) {
                        clipboard.setText(AnnotatedString(link))
                        toast.show(copied)
                    }
                }
            }

            SettingsCard(tr(if (isChannel) "subscribers_label" else "members_label") + " · ${members.size}") {
                members.forEachIndexed { i, a ->
                    MemberRow(a, isMe = a.id == meId, isOwner = a.id == creatorId) { if (a.id != meId) onOpenUser(a.id) }
                    if (i < members.size - 1) HorizontalDivider(Modifier.padding(start = 70.dp), thickness = 0.5.dp,
                        color = p.border.copy(alpha = 0.6f))
                }
            }

            SettingsCard {
                InfoLine(Icons.Rounded.Delete, tr("delete_chat"), null, valueColor = p.danger, iconTint = p.danger) { confirmDelete = true }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmClear && ch != null) {
        AlertDialog(
            onDismissRequest = { confirmClear = false }, containerColor = p.surface,
            title = { Text(tr("clear_history_confirm"), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({ confirmClear = false; scope.launch { c.chats.clearHistory(ch) } }) {
                Text(tr("clear_history"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmClear = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
    if (confirmDelete && ch != null) DeleteChatDialog({ confirmDelete = false }) {
        c.scope.launch { c.chats.deleteChat(ch) }
        onClosedChat()
    }
}

@Composable
private fun DeleteChatDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        title = { Text(tr("delete_chat"), style = rob(17f, FontWeight.Medium), color = p.text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(tr("delete"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
    )
}

@Composable
private fun MemberRow(a: AccountEntity, isMe: Boolean, isOwner: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().pressable(scaleTo = 0.985f, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Avatar(a.name, 42.dp, photo = a.avatarPath)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name + if (isMe) " (${tr("you")})" else "", style = rob(16f), color = p.text, maxLines = 1)
            Text(a.handle, style = rob(13f), color = p.muted, maxLines = 1)
        }
        if (isOwner) Text(tr("owner"), style = rob(12f), color = p.accent)
    }
}

/** Square-ish button under the profile header (Telegram style: icon above label). */
@Composable
private fun ProfileAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(modifier.height(64.dp).pressable(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(p.card),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = rob(12f, FontWeight.Medium), color = p.accent, maxLines = 1)
    }
}

/** Value on top, caption under it (Telegram profile info rows). */
@Composable
private fun ColumnScope.InfoLine(icon: ImageVector, value: String, caption: String?, valueColor: Color = LocalPalette.current.text,
                                 iconTint: Color = LocalPalette.current.muted, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(scaleTo = 0.985f, onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(value, style = rob(16f), color = valueColor)
            if (caption != null) Text(caption, style = rob(13f), color = p.muted)
        }
    }
}

@Composable
private fun LineDivider() = HorizontalDivider(Modifier.padding(start = 52.dp), thickness = 0.5.dp,
    color = LocalPalette.current.border.copy(alpha = 0.6f))
