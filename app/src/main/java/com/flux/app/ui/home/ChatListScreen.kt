package com.flux.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.data.AccountEntity
import com.flux.app.data.ChatEntity
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.chatListStamp
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.pressable
import com.flux.app.ui.components.solid
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.hex
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class ChatFolder(val key: String) {
    All("folder_all"), Unread("folder_unread"), Personal("folder_personal"), Groups("folder_groups"), Channels("folder_channels");

    fun includes(c: ChatEntity): Boolean = when (this) {
        All -> true
        Unread -> c.unread > 0
        Personal -> c.kind == "direct" || c.kind == "saved"
        Groups -> c.kind == "group"
        Channels -> c.kind == "channel"
    }
}

/** iOS ChatAvatar. A direct chat shows the peer's current profile photo. */
@Composable
fun ChatAvatar(chat: ChatEntity, size: Dp) {
    val p = LocalPalette.current
    if (chat.kind == "direct" && chat.peerId != null) {
        val peer by remember(chat.peerId) { FluxApplication.container.session.account(chat.peerId) }.collectAsState(initial = null)
        Avatar(peer?.name ?: chat.title, size, photo = peer?.avatarPath)
    } else if (chat.kind == "saved") {
        Box(Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(p.accent, p.accent2))),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Bookmark, null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
        }
    } else if (chat.kind == "group" || chat.kind == "channel") {
        Box(Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(hex(0x34D399), hex(0x059669)))),
            contentAlignment = Alignment.Center) {
            Text(chat.title.take(1).uppercase(), style = rob(size.value * 0.4f, FontWeight.Medium), color = Color.White)
        }
    } else Avatar(chat.title, size)
}

/** One revealed swipe button. */
private class SwipeAction(val icon: ImageVector, val label: String, val color: Color, val run: () -> Unit)

/**
 * Chat list (iOS ChatListView): header (avatar, title, archive), search, folder chips, swipe rows
 * (pin / read on the left; delete / archive / mute on the right), archive as a separate list.
 */
@Composable
fun ChatListScreen(meId: String, onOpenChat: (String) -> Unit, onAvatar: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    val toast = LocalToast.current
    val lang = st.language
    val chats by remember(meId) { c.chats.chats(meId) }.collectAsState(initial = emptyList())
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var folder by rememberSaveable { mutableStateOf(ChatFolder.All) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var openRow by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val savedTitle = tr("saved_messages")
    val archivedToast = tr("chat_archived")
    val archived = st.archivedChats

    val q = query.trim().lowercase()
    val searching = q.isNotEmpty()
    // Search covers everything; otherwise the archive and the main list are separate (iOS visibleChats).
    val visible = chats.filter { ch ->
        val isArchived = ch.id in archived
        if (!searching && isArchived != showArchive) return@filter false
        if (!showArchive && !folder.includes(ch)) return@filter false
        !searching || (if (ch.kind == "saved") savedTitle else ch.title).lowercase().contains(q) || ch.lastMessageText.lowercase().contains(q)
    }
    val archivedChats = chats.filter { it.id in archived }
    val people: List<AccountEntity> = if (!searching) emptyList() else accounts.filter { a ->
        a.id != meId && chats.none { it.kind == "direct" && it.peerId == a.id } && c.session.matches(a, query)
    }

    BackHandler(showArchive) { showArchive = false }

    Column(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.statusBarsPadding().padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showArchive) {
                    Box(Modifier.size(44.dp).pressable { showArchive = false }.glass(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.ChevronLeft, tr("back"), tint = p.text)
                    }
                } else {
                    Box(Modifier.size(44.dp).pressable(onClick = onAvatar).glass(CircleShape), contentAlignment = Alignment.Center) {
                        Avatar(me?.name ?: "", 36.dp, photo = me?.avatarPath)
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AnimatedContent(showArchive, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "title") { a ->
                        Text(tr(if (a) "archived_chats" else "tab_chats"), style = rob(20f, FontWeight.Bold), color = p.text)
                    }
                }
                if (archivedChats.isNotEmpty() && !showArchive) {
                    Box(Modifier.size(44.dp).pressable { showArchive = true }.glass(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Archive, tr("archived_chats"), tint = p.text, modifier = Modifier.size(22.dp))
                    }
                } else Spacer(Modifier.size(44.dp))
            }
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(42.dp).solid(CircleShape, p.card).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = p.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(tr("search"), style = rob(15f), color = p.muted)
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = rob(15f).copy(color = p.text),
                        cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
                }
                if (query.isNotEmpty()) Icon(Icons.Rounded.Close, tr("cancel"), tint = p.muted,
                    modifier = Modifier.size(20.dp).pressable { query = "" })
            }
            if (!searching && !showArchive && st.showFolders) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChatFolder.entries) { f ->
                        val active = f == folder
                        val count = if (f == ChatFolder.All) 0 else chats.count { f.includes(it) && it.unread > 0 && it.id !in archived }
                        Row(
                            Modifier.height(34.dp).pressable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); folder = f
                            }.solid(CircleShape, if (active) p.accent else p.card, stroke = !active).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr(f.key), style = rob(13f, FontWeight.Medium), color = if (active) Color.White else p.text)
                            if (count > 0) {
                                Spacer(Modifier.width(5.dp))
                                Text("$count", style = rob(11f, FontWeight.Bold), color = if (active) p.accent else Color.White,
                                    modifier = Modifier.widthIn(min = 17.dp).background(if (active) Color.White else p.accent, CircleShape)
                                        .padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                        }
                    }
                }
            }
        }

        val showArchiveRow = !showArchive && !searching && archivedChats.isNotEmpty()
        if (visible.isEmpty() && people.isEmpty() && !showArchiveRow) {
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text(tr(if (searching) "nothing_found" else "welcome_title"), style = rob(19f, FontWeight.Bold), color = p.text)
                Spacer(Modifier.height(6.dp))
                Text(tr(if (searching) "nothing_found_hint" else "welcome_subtitle"), style = rob(14f), color = p.muted,
                    textAlign = TextAlign.Center)
                Spacer(Modifier.height(120.dp))
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                if (showArchiveRow) item(key = "archive") {
                    ArchiveRow(archivedChats.size, archivedChats.count { it.unread > 0 }) { showArchive = true }
                }
                items(visible, key = { it.id }) { chat ->
                    val isArchived = chat.id in archived
                    val leading = listOf(
                        SwipeAction(Icons.Rounded.PushPin, tr(if (chat.isPinned) "unpin" else "pin"), hex(0x16A34A)) {
                            scope.launch { c.chats.togglePin(chat) }
                        },
                        SwipeAction(if (chat.unread > 0) Icons.Rounded.Drafts else Icons.Rounded.MarkEmailUnread,
                            tr(if (chat.unread > 0) "mark_read" else "mark_unread"), p.accent) {
                            scope.launch { if (chat.unread > 0) c.chats.markRead(chat.id, meId) else c.chats.markUnread(chat) }
                        },
                    )
                    val trailing = listOf(
                        SwipeAction(Icons.Rounded.Delete, tr("delete"), p.danger) { scope.launch { c.chats.deleteChat(chat) } },
                        SwipeAction(if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            tr(if (isArchived) "unarchive" else "archive"), hex(0xF59E0B)) {
                            c.settings.toggleArchive(chat.id)
                            if (!isArchived) toast.show(archivedToast)
                        },
                        SwipeAction(if (chat.isMuted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            tr(if (chat.isMuted) "unmute" else "mute"), hex(0x64748B)) { scope.launch { c.chats.toggleMute(chat) } },
                    )
                    SwipeRow(chat.id, openRow, onOpenChange = { openRow = it }, leading = leading, trailing = trailing,
                        modifier = Modifier.animateItem()) {
                        ChatRow(chat, savedTitle, lang) {
                            if (openRow != null) openRow = null else { query = ""; onOpenChat(chat.id) }
                        }
                    }
                }
                if (people.isNotEmpty()) {
                    item { Text(tr("global_search"), style = rob(12f, FontWeight.Medium), color = p.muted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    items(people, key = { "p" + it.id }) { person ->
                        Row(
                            Modifier.fillMaxWidth().background(p.bg).pressable(scaleTo = 0.98f) {
                                val meAcc = me ?: return@pressable
                                scope.launch {
                                    val chat = c.chats.openDirect(meAcc, person)
                                    query = ""
                                    onOpenChat(chat.id)
                                }
                            }.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(person.name, 54.dp, photo = person.avatarPath)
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
    }
}

/**
 * Row with iOS-style swipe actions: drag reveals the buttons, a long drag runs the first one on that
 * side (allowsFullSwipe). Only one row stays open at a time.
 */
@Composable
private fun SwipeRow(
    id: String, openRow: String?, onOpenChange: (String?) -> Unit,
    leading: List<SwipeAction>, trailing: List<SwipeAction>, modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val buttonPx = with(density) { 74.dp.toPx() }
    val leadW = buttonPx * leading.size
    val trailW = buttonPx * trailing.size
    val fullPx = with(density) { 240.dp.toPx() }
    val springSpec = spring<Float>(dampingRatio = 0.85f, stiffness = 500f)
    val isOpen = openRow == id
    val currentOpen by rememberUpdatedState(isOpen)
    // Another row opened (or a tap closed everything): snap this one shut.
    androidx.compose.runtime.LaunchedEffect(isOpen) { if (!isOpen && offset.value != 0f) offset.animateTo(0f, springSpec) }

    fun close() { onOpenChange(null); scope.launch { offset.animateTo(0f, springSpec) } }

    Box(modifier.fillMaxWidth().clipToBounds()) {
        val x = offset.value
        if (x > 0f) Row(Modifier.matchParentSize()) {
            leading.forEach { a -> ActionButton(a, Modifier.width(with(density) { (x / leading.size).toDp() })) { close(); a.run() } }
            Spacer(Modifier.weight(1f))
        } else if (x < 0f) Row(Modifier.matchParentSize()) {
            Spacer(Modifier.weight(1f))
            trailing.asReversed().forEach { a -> ActionButton(a, Modifier.width(with(density) { (-x / trailing.size).toDp() })) { close(); a.run() } }
        }
        Box(Modifier.graphicsLayer { translationX = offset.value }.pointerInput(id) {
            detectHorizontalDragGestures(
                onDragStart = { if (!currentOpen) onOpenChange(id) },
                onDragEnd = {
                    val v = offset.value
                    scope.launch {
                        when {
                            v > fullPx && leading.isNotEmpty() -> { offset.animateTo(0f, springSpec); onOpenChange(null); leading.first().run() }
                            v < -fullPx && trailing.isNotEmpty() -> { offset.animateTo(0f, springSpec); onOpenChange(null); trailing.first().run() }
                            v > leadW / 2 -> offset.animateTo(leadW, springSpec)
                            v < -trailW / 2 -> offset.animateTo(-trailW, springSpec)
                            else -> { offset.animateTo(0f, springSpec); onOpenChange(null) }
                        }
                    }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f, springSpec) } },
            ) { change, dx ->
                val max = if (leading.isEmpty()) 0f else fullPx * 1.3f
                val min = if (trailing.isEmpty()) 0f else -fullPx * 1.3f
                val prev = offset.value
                val next = (prev + dx).coerceIn(min, max)
                if (abs(next - prev) > 0f) change.consume()
                if ((abs(prev) < fullPx) != (abs(next) < fullPx)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch { offset.snapTo(next) }
            }
        }) { content() }
    }
}

@Composable
private fun ActionButton(a: SwipeAction, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().background(a.color).pressable(scaleTo = 1f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(a.icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(a.label, style = rob(11f, FontWeight.Medium), color = Color.White, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

/** iOS ArchiveRow: "Archived chats" entry at the top of the list. */
@Composable
private fun ArchiveRow(count: Int, unread: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.background(p.bg)) {
        Row(Modifier.fillMaxWidth().pressable(scaleTo = 0.985f, onClick = onClick).padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).background(hex(0x94A3B8), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Archive, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("archived_chats"), style = rob(16f, FontWeight.Medium), color = p.text)
                Text("$count", style = rob(14f), color = p.muted)
            }
            if (unread > 0) Text("$unread", style = rob(12f, FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 22.dp).background(hex(0x94A3B8), CircleShape).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        HorizontalDivider(Modifier.padding(start = 78.dp), thickness = 0.5.dp, color = p.border.copy(alpha = 0.7f))
    }
}

@Composable
private fun ChatRow(chat: ChatEntity, savedTitle: String, lang: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.background(p.bg)) {
        Row(
            Modifier.fillMaxWidth().pressable(scaleTo = 0.985f, onClick = onClick).padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatAvatar(chat, 54.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (chat.kind == "group" || chat.kind == "channel") {
                        Icon(if (chat.kind == "group") Icons.Rounded.Groups else Icons.Rounded.Campaign, null, tint = p.muted,
                            modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(if (chat.kind == "saved") savedTitle else chat.title, style = rob(16f, FontWeight.Medium), color = p.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (chat.isMuted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.VolumeOff, null, tint = p.muted, modifier = Modifier.size(13.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(chatListStamp(chat.lastActivity, lang), style = rob(12f),
                        color = if (chat.unread > 0 && !chat.isMuted) p.accent else p.muted)
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Text(chat.lastMessageText.ifEmpty { " " }, style = rob(14f), color = p.muted, maxLines = 2, minLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (chat.unread > 0) {
                        Text(if (chat.unread > 99) "99+" else chat.unread.toString(), style = rob(12f, FontWeight.Bold), color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp).widthIn(min = 22.dp)
                                .background(if (chat.isMuted) hex(0x94A3B8) else p.accent, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp))
                    } else if (chat.isPinned) {
                        Icon(Icons.Rounded.PushPin, null, tint = p.muted, modifier = Modifier.padding(start = 6.dp, top = 2.dp).size(16.dp))
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(start = 78.dp), thickness = 0.5.dp, color = p.border.copy(alpha = 0.7f))
    }
}
