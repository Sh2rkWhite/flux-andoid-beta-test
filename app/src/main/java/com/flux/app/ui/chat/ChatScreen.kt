package com.flux.app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.flux.app.FluxApplication
import com.flux.app.data.ChatEntity
import com.flux.app.data.MessageEntity
import com.flux.app.data.OutgoingMessage
import com.flux.app.data.clockText
import com.flux.app.gifts.Nft
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.clock
import com.flux.app.ui.components.pressable
import com.flux.app.ui.components.solid
import com.flux.app.ui.dayTitle
import com.flux.app.ui.gifts.LocalGiftCard
import com.flux.app.ui.gifts.ModelImage
import com.flux.app.ui.gifts.NftArt
import com.flux.app.ui.home.ChatAvatar
import com.flux.app.ui.startOfDay
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.Palette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.min

/** iOS BubbleShape: tail in a 6 dp margin on the sender side, small corners inside a group. */
class BubbleShape(
    private val radius: Dp, private val tail: Boolean, private val groupedTop: Boolean, private val groupedBottom: Boolean,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tw = with(density) { TAIL.toPx() }
        val w = maxOf(size.width - tw, 1f)
        val h = size.height
        val lim = min(w, h) / 2
        val r = min(with(density) { radius.toPx() }, lim)
        val s = min(with(density) { 6.dp.toPx() }, lim)
        val rTR = if (groupedTop) s else r
        val rBR = if (tail) 0f else if (groupedBottom) s else r
        val ten = with(density) { 10.dp.toPx() }
        val p = Path()
        p.moveTo(r, 0f)
        p.lineTo(w - rTR, 0f)
        if (rTR > 0f) p.arcTo(Rect(w - 2 * rTR, 0f, w, 2 * rTR), -90f, 90f, false)
        if (tail) {
            p.lineTo(w, h - ten)
            p.quadraticBezierTo(w + tw * 0.08f, h - tw * 0.25f, w + tw, h)
            p.lineTo(w - ten, h)
        } else {
            p.lineTo(w, h - rBR)
            if (rBR > 0f) p.arcTo(Rect(w - 2 * rBR, h - 2 * rBR, w, h), 0f, 90f, false)
        }
        p.lineTo(r, h)
        if (r > 0f) p.arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
        p.lineTo(0f, r)
        if (r > 0f) p.arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
        p.close()
        return Outline.Generic(p)
    }

    companion object { val TAIL = 6.dp }
}

private sealed interface ChatItem {
    val key: String
    data class Day(val day: Long) : ChatItem { override val key get() = "d$day" }
    data class Msg(val m: MessageEntity, val top: Boolean, val bottom: Boolean) : ChatItem { override val key get() = m.id }
}

private fun buildItems(messages: List<MessageEntity>): List<ChatItem> {
    fun sameRun(a: MessageEntity, b: MessageEntity) =
        a.senderId == b.senderId && abs(b.createdAt - a.createdAt) < 300_000 && startOfDay(a.createdAt) == startOfDay(b.createdAt)
    val out = ArrayList<ChatItem>(messages.size + 8)
    var lastDay = -1L
    messages.forEachIndexed { i, m ->
        val day = startOfDay(m.createdAt)
        if (day != lastDay) { out.add(ChatItem.Day(day)); lastDay = day }
        out.add(ChatItem.Msg(m, i > 0 && sameRun(messages[i - 1], m), i < messages.size - 1 && sameRun(m, messages[i + 1])))
    }
    return out
}

/** Wallpaper: base colour, three drifting soft spots, muted outline-icon pattern drawn once. */
@Composable
fun ChatWallpaper(animated: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val t = if (animated) {
        val inf = rememberInfiniteTransition(label = "wall")
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    } else null
    val icons = listOf(Icons.Rounded.EmojiEmotions, Icons.Rounded.Mic, Icons.Rounded.AttachFile, Icons.Rounded.Reply)
        .map { rememberVectorPainter(it) }
    val patternColor = if (p.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.045f)
    Box(modifier.fillMaxSize().background(p.wall[0])) {
        Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
            val k = t?.value ?: 0.5f
            val w = size.width
            val h = size.height
            val d = maxOf(w, h)
            fun spot(c: Color, cx: Float, cy: Float, rad: Float) =
                drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), Offset(cx, cy), rad), rad, Offset(cx, cy))
            spot(p.wall[1], w * (0.68f - 0.4f * k), h * (0.38f - 0.16f * k), d * 0.48f)
            spot(p.wall[2], w * (0.4f + 0.36f * k), h * (0.8f - 0.22f * k), d * 0.42f)
            spot(p.wall[3], w * (0.8f - 0.25f * k), h * (0.48f + 0.36f * k), d * 0.35f)
        }
        Canvas(Modifier.fillMaxSize()) {
            val step = 54.dp.toPx()
            val icon = 20.dp.toPx()
            var row = 0
            var y = 16.dp.toPx()
            while (y < size.height + step) {
                var x = if (row % 2 == 0) 14.dp.toPx() else 14.dp.toPx() + step / 2
                var col = 0
                while (x < size.width + step) {
                    val painter = icons[(row * 5 + col * 3) % icons.size]
                    translate(x - icon / 2, y - icon / 2) {
                        with(painter) { draw(Size(icon, icon), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(patternColor)) }
                    }
                    x += step; col++
                }
                y += step * 0.86f; row++
            }
        }
    }
}

private val EMOJI = listOf("😀","😂","🥹","😍","😘","😎","🤔","😴","😭","😡","👍","👎","👏","🙏","🔥","❤️","💔","✨","🎉","🎁",
    "⭐","💎","🚀","🌈","☕","🍕","🍑","🐸","🐶","🐱","🌙","☀️","⚡","💯","✅","❌","👀","🤝","💪","🫶")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(meId: String, chatId: String, onBack: () -> Unit, onSendGift: (String) -> Unit,
               onOpenUser: (String) -> Unit, onOpenGroup: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    val toast = LocalToast.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chat by remember(chatId) { c.chats.chat(chatId) }.collectAsState(initial = null)
    val messages by remember(chatId) { c.chats.messages(chatId) }.collectAsState(initial = emptyList())
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val allChats by remember(meId) { c.chats.chats(meId) }.collectAsState(initial = emptyList())
    var draft by rememberSaveable { mutableStateOf("") }
    var draftLoaded by rememberSaveable { mutableStateOf(false) }
    var reply by remember { mutableStateOf<MessageEntity?>(null) }
    var showEmoji by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showInfo by remember { mutableStateOf(false) }
    var everLoaded by remember { mutableStateOf(false) }
    val recorder = c.recorder
    val player = c.player
    val listState = rememberLazyListState()
    val q = searchQuery.trim().lowercase()
    val visible = if (searching && q.isNotEmpty())
        messages.filter { it.text.lowercase().contains(q) || (it.fileName?.lowercase()?.contains(q) ?: false) } else messages
    val items = remember(visible) { buildItems(visible).asReversed() }
    val today = tr("today")
    val yesterday = tr("yesterday")
    val micDenied = tr("mic_denied")
    val latestDraft by rememberUpdatedState(draft)

    fun sendDraft(d: OutgoingMessage) {
        val sender = me ?: return
        scope.launch { c.chats.send(chatId, sender, d) }
    }

    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val r = reply
        reply = null
        scope.launch {
            uris.forEachIndexed { i, uri ->
                val f = c.media.importPhoto(uri) ?: return@forEachIndexed
                me?.let { c.chats.send(chatId, it, OutgoingMessage("image", file = f, replyTo = if (i == 0) r else null)) }
            }
        }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val r = reply
        reply = null
        scope.launch {
            uris.forEachIndexed { i, uri ->
                val f = c.media.importFile(uri) ?: return@forEachIndexed
                me?.let { c.chats.send(chatId, it, OutgoingMessage("file", file = f, replyTo = if (i == 0) r else null)) }
            }
        }
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted || !recorder.start()) toast.show(micDenied)
    }

    LaunchedEffect(chatId, messages.size) { c.chats.markRead(chatId, meId) }
    LaunchedEffect(messages.lastOrNull()?.id) { if (messages.isNotEmpty()) listState.animateScrollToItem(0) }
    LaunchedEffect(chat) {
        val ch = chat
        if (ch != null) {
            everLoaded = true
            if (!draftLoaded) { draft = ch.draft; draftLoaded = true }
        } else if (everLoaded) onBack() // deleted from the info sheet or on another account
    }
    // iOS onDisappear: keep the draft, drop an unfinished voice note, stop playback.
    DisposableEffect(chatId) {
        onDispose {
            val text = latestDraft
            c.scope.launch { c.chats.saveDraft(chatId, text) }
            if (recorder.isRecording) recorder.stop(keep = false)
            player.stop()
        }
    }

    val ch = chat
    val title = if (ch?.kind == "saved") tr("saved_messages") else ch?.title ?: ""
    val membersCount = ch?.members?.split(",")?.count { it.isNotBlank() } ?: 0
    val subtitle = when (ch?.kind) {
        "saved", null -> ""
        "group" -> String.format(tr("members_count"), membersCount)
        "channel" -> String.format(tr("subscribers_count"), membersCount)
        else -> tr("last_seen_recently")
    }
    val isGroup = ch?.kind == "group"
    val otherUnread = allChats.filter { it.id != chatId && !it.isMuted && it.id !in st.archivedChats }.sumOf { it.unread }

    Box(Modifier.fillMaxSize()) {
        ChatWallpaper(st.animatedWallpaper && !st.reduceAnimations)
        Column(Modifier.fillMaxSize().imePadding()) {
            if (ch != null) ChatHeader(ch, title, subtitle, otherUnread, searching, searchQuery,
                onSearchChange = { searchQuery = it }, onBack = onBack,
                onSearch = { searching = it; if (!it) searchQuery = "" }, onInfo = {
                    // Tapping the name opens the profile: the person, or the group / channel page.
                    when {
                        ch.kind == "direct" && ch.peerId != null -> onOpenUser(ch.peerId)
                        ch.kind == "group" || ch.kind == "channel" -> onOpenGroup(ch.id)
                        else -> showInfo = true
                    }
                })

            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                items(items, key = { it.key }) { item ->
                    when (item) {
                        is ChatItem.Day -> Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                            Text(dayTitle(item.day, st.language, today, yesterday), style = rob(12f, FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier.background(Color.Black.copy(alpha = if (p.isLight) 0.16f else 0.32f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                        is ChatItem.Msg -> {
                            val m = item.m
                            val outgoing = m.senderId == meId
                            Box(Modifier.fillMaxWidth().padding(top = if (item.top) 2.dp else 7.dp).animateItem(
                                fadeInSpec = spring(stiffness = 400f), placementSpec = spring(dampingRatio = 0.8f, stiffness = 500f))) {
                                when (m.kind) {
                                    // Service line above a gift: "You sent a gift worth N stars".
                                    "system" -> SystemChip(m.text)
                                    "gift" -> GiftMessage(m, meId)
                                    else -> MessageRow(m, outgoing, p, st.fontSize, st.bubbleRadius, item.top, item.bottom,
                                        isGroup && !outgoing && !item.top,
                                        onReply = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); reply = m },
                                        onCopy = { clipboard.setText(AnnotatedString(m.text)) },
                                        onDelete = { scope.launch { c.chats.deleteMessage(m) } },
                                        onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) })
                                }
                            }
                        }
                    }
                }
                if (visible.isEmpty() && ch != null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(top = 60.dp, start = 32.dp, end = 32.dp), contentAlignment = Alignment.Center) {
                            Text(if (searching && q.isNotEmpty()) tr("nothing_found") else String.format(tr("conversation_start"), title),
                                style = rob(14f, FontWeight.Medium), color = Color.White, textAlign = TextAlign.Center,
                                modifier = Modifier.background(Color.Black.copy(alpha = if (p.isLight) 0.16f else 0.32f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp))
                        }
                    }
                }
            }

            // Reply strip
            AnimatedVisibility(reply != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val r = reply
                Row(
                    Modifier.padding(horizontal = 10.dp).padding(top = 6.dp).fillMaxWidth().solid(RoundedCornerShape(20.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Reply, null, tint = p.accent)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(2.dp).height(32.dp).background(p.accent))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r?.senderName ?: "", style = rob(13f, FontWeight.Medium), color = p.accent)
                        Text(r?.let { c.chats.previewText(it) }?.ifEmpty { tr("attachment") } ?: "", style = rob(13f), color = p.muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.Close, tr("cancel"), tint = p.muted, modifier = Modifier.size(32.dp).pressable { reply = null }.padding(6.dp))
                }
            }

            // Input bar: attach menu, field (or the recording row), mic <-> send.
            val hasText = draft.isNotBlank()
            val recording = recorder.isRecording
            Row(
                Modifier.fillMaxWidth().then(if (showEmoji) Modifier else Modifier.navigationBarsPadding())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!recording) {
                    var attachMenu by remember { mutableStateOf(false) }
                    Box(Modifier.size(44.dp).pressable { attachMenu = true }.solid(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AttachFile, tr("attach"), tint = p.text.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
                        DropdownMenu(attachMenu, { attachMenu = false }, shape = RoundedCornerShape(18.dp), containerColor = p.surface) {
                            MenuItem(Icons.Rounded.Photo, tr("photo")) {
                                attachMenu = false
                                pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            MenuItem(Icons.AutoMirrored.Rounded.InsertDriveFile, tr("file")) {
                                attachMenu = false
                                pickFiles.launch(arrayOf("*/*"))
                            }
                        }
                    }
                }
                Row(Modifier.weight(1f).heightIn(min = 44.dp).solid(RoundedCornerShape(22.dp)), verticalAlignment = Alignment.Bottom) {
                    if (recording) RecordingRow(recorder.elapsed) { recorder.stop(keep = false) }
                    else {
                        Box(Modifier.weight(1f).padding(start = 16.dp, top = 11.dp, bottom = 11.dp)) {
                            if (draft.isEmpty()) Text(tr("message_placeholder"), style = rob(16f), color = p.muted)
                            BasicTextField(draft, { draft = it }, textStyle = rob(16f).copy(color = p.text), maxLines = 6,
                                cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth())
                        }
                        Box(Modifier.size(width = 42.dp, height = 44.dp).pressable { showEmoji = !showEmoji }, contentAlignment = Alignment.Center) {
                            AnimatedContent(showEmoji, transitionSpec = { scaleIn() + fadeIn() togetherWith scaleOut() + fadeOut() }, label = "emoji") { e ->
                                Icon(if (e) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions, tr("emoji"), tint = p.muted)
                            }
                        }
                    }
                }
                // Mic morphs into a filled accent send button while there is text or a recording.
                val filled = hasText || recording
                Box(
                    Modifier.size(44.dp).pressable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        when {
                            recording -> recorder.stop(keep = true)?.let { (f, secs) ->
                                val r = reply
                                reply = null
                                sendDraft(OutgoingMessage("voice", file = f, duration = secs, replyTo = r))
                            }
                            hasText -> {
                                val d = OutgoingMessage(text = draft.trim(), replyTo = reply)
                                draft = ""; reply = null
                                sendDraft(d)
                            }
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                                if (!recorder.start()) toast.show(micDenied)
                            else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        Unit
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(filled, transitionSpec = {
                        (scaleIn(spring(dampingRatio = 0.6f, stiffness = 600f), initialScale = 0.3f) + fadeIn()) togetherWith
                            (scaleOut(targetScale = 0.3f) + fadeOut())
                    }, label = "send") { send ->
                        if (send) Box(Modifier.size(44.dp).background(p.accent, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ArrowUpward, tr("send"), tint = Color.White, modifier = Modifier.size(22.dp))
                        } else Box(Modifier.size(44.dp).solid(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Mic, tr("voice_message"), tint = p.text.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            AnimatedVisibility(showEmoji && !recording, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                LazyVerticalGrid(
                    GridCells.Adaptive(48.dp),
                    Modifier.navigationBarsPadding().padding(horizontal = 10.dp).padding(bottom = 6.dp).fillMaxWidth().height(240.dp)
                        .solid(RoundedCornerShape(26.dp)),
                    contentPadding = PaddingValues(8.dp),
                ) {
                    items(EMOJI) { e ->
                        Box(Modifier.size(48.dp).pressable { draft += e }, contentAlignment = Alignment.Center) {
                            Text(e, style = rob(26f))
                        }
                    }
                }
            }
        }
    }

    if (showInfo && ch != null) ChatInfoSheet(ch, onDismiss = { showInfo = false },
        onSendGift = { peer -> showInfo = false; onSendGift(peer) })
}

@Composable
private fun MenuItem(icon: ImageVector, title: String, color: Color = LocalPalette.current.text, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(title, style = rob(15f), color = color) },
        leadingIcon = { Icon(icon, null, tint = color) }, onClick = onClick)
}

/** iOS ChatHeaderBar: back capsule with unread count, name capsule (opens info), avatar (opens the menu). Search replaces the centre. */
@Composable
private fun ChatHeader(
    chat: ChatEntity, title: String, subtitle: String, unread: Int, searching: Boolean, query: String,
    onSearchChange: (String) -> Unit, onBack: () -> Unit, onSearch: (Boolean) -> Unit, onInfo: () -> Unit,
) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val callsUnavailable = tr("calls_unavailable")
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp).pressable(onClick = onBack).solid(CircleShape)
                .padding(horizontal = if (unread > 0) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.ChevronLeft, tr("back"), tint = p.text, modifier = Modifier.size(24.dp))
            if (unread > 0) Text(if (unread > 99) "99+" else "$unread", style = rob(14f, FontWeight.Medium), color = p.text)
        }
        if (searching) {
            Row(Modifier.weight(1f).height(44.dp).solid(CircleShape).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = p.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(tr("search"), style = rob(15f), color = p.muted)
                    BasicTextField(query, onSearchChange, singleLine = true, textStyle = rob(15f).copy(color = p.text),
                        cursorBrush = SolidColor(p.accent), modifier = Modifier.fillMaxWidth().focusRequester(focus))
                }
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Box(Modifier.size(44.dp).pressable { onSearch(false) }.solid(CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, tr("cancel"), tint = p.text, modifier = Modifier.size(20.dp))
            }
        } else {
            Column(
                Modifier.weight(1f).heightIn(min = 44.dp).pressable(scaleTo = 0.97f, onClick = onInfo).solid(CircleShape)
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(title, style = rob(15f, FontWeight.Medium), color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) Text(subtitle, style = rob(12f), color = p.muted, maxLines = 1)
            }
            Box(Modifier.size(44.dp).pressable { menu = true }, contentAlignment = Alignment.Center) {
                ChatAvatar(chat, 44.dp)
                DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = p.surface) {
                    MenuItem(Icons.Rounded.Info, tr("chat_info")) { menu = false; onInfo() }
                    MenuItem(Icons.Rounded.Search, tr("search")) { menu = false; onSearch(true) }
                    MenuItem(Icons.Rounded.Phone, tr("call")) { menu = false; toast.show(callsUnavailable) }
                    MenuItem(if (chat.isMuted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, tr(if (chat.isMuted) "unmute" else "mute")) {
                        menu = false; scope.launch { c.chats.toggleMute(chat) }
                    }
                    MenuItem(Icons.Rounded.Delete, tr("clear_history"), p.danger) { menu = false; confirmClear = true }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false }, containerColor = p.surface,
            title = { Text(tr("clear_history_confirm"), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({ confirmClear = false; scope.launch { c.chats.clearHistory(chat) } }) {
                Text(tr("clear_history"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmClear = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
}

/** iOS ChatInfoSheet: profile, notifications, send a gift, clear history, delete chat. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatInfoSheet(chat: ChatEntity, onDismiss: () -> Unit, onSendGift: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    val peer by remember(chat.peerId) {
        if (chat.kind == "direct" && chat.peerId != null) c.session.account(chat.peerId) else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChatAvatar(chat, 96.dp)
            Text(if (chat.kind == "saved") tr("saved_messages") else chat.title, style = rob(22f, FontWeight.Medium), color = p.text,
                textAlign = TextAlign.Center)
            val pr = peer
            if (pr != null) {
                Text(pr.handle, style = rob(14f), color = p.accent)
                if (pr.bio.isNotEmpty()) Text(pr.bio, style = rob(14f), color = p.muted, textAlign = TextAlign.Center)
            } else if (chat.about.isNotEmpty()) {
                Text(chat.about, style = rob(14f), color = p.muted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(vertical = 4.dp)) {
                if (chat.kind != "saved") {
                    InfoRow(if (chat.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, tr("notifications"), p.accent,
                        value = tr(if (chat.isMuted) "off" else "on")) { scope.launch { c.chats.toggleMute(chat) } }
                    InfoDivider()
                }
                if (pr != null) {
                    InfoRow(Icons.Rounded.CardGiftcard, tr("send_gift"), p.accent, chevron = true) { onSendGift(pr.id) }
                    InfoDivider()
                }
                InfoRow(Icons.Rounded.Delete, tr("clear_history"), p.danger) { scope.launch { c.chats.clearHistory(chat) } }
                if (chat.kind != "saved") {
                    InfoDivider()
                    InfoRow(Icons.Rounded.Delete, tr("delete_chat"), p.danger, titleColor = p.danger) { confirmDelete = true }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false }, containerColor = p.surface,
            title = { Text(tr("delete_chat"), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({
                confirmDelete = false
                onDismiss()
                // The screen closes itself once the chat row is gone.
                c.scope.launch { c.chats.deleteChat(chat) }
            }) { Text(tr("delete"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, tint: Color, value: String? = null, chevron: Boolean = false,
                    titleColor: Color = LocalPalette.current.text, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).pressable(scaleTo = 0.985f, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = rob(16f), color = titleColor, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = rob(13f), color = p.muted)
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = p.muted.copy(alpha = 0.7f))
    }
}

@Composable
private fun InfoDivider() = HorizontalDivider(Modifier.padding(start = 50.dp), thickness = 0.5.dp,
    color = LocalPalette.current.border.copy(alpha = 0.6f))

/** iOS InputBar recordingRow: cancel, blinking red dot, elapsed time, "Recording". */
@Composable
private fun androidx.compose.foundation.layout.RowScope.RecordingRow(elapsed: Float, onCancel: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.weight(1f).height(44.dp).padding(start = 4.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp, 44.dp).pressable(onClick = onCancel), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Delete, tr("cancel"), tint = p.danger, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(9.dp).graphicsLayer { alpha = if ((elapsed * 2).toInt() % 2 == 0) 1f else 0.3f }.background(p.danger, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(clockText(elapsed.toDouble()), style = rob(15f), color = p.text)
        Spacer(Modifier.weight(1f))
        Text(tr("recording"), style = rob(13f), color = p.muted)
    }
}

/** One message: the bubble, its long-press menu and swipe left to reply (iOS MessageBubble). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.BoxScope.MessageRow(
    m: MessageEntity, outgoing: Boolean, p: Palette, fontSize: Float, radius: Float, top: Boolean, bottom: Boolean, showSender: Boolean,
    onReply: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit, onLongPress: () -> Unit,
) {
    val c = FluxApplication.container
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var menu by remember { mutableStateOf(false) }
    val dragX = remember { Animatable(0f) }
    val maxDrag = with(density) { 72.dp.toPx() }
    val armAt = with(density) { 44.dp.toPx() }
    val armed = dragX.value < -armAt
    val iconScale by animateFloatAsState(if (armed) 1f else 0.6f, label = "replyIcon")
    val currentReply by rememberUpdatedState(onReply)
    Box(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(30.dp)
        .graphicsLayer { alpha = (-dragX.value / armAt).coerceIn(0f, 1f); scaleX = iconScale; scaleY = iconScale }
        .background(Color.Black.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Reply, null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
    Box(Modifier.align(if (outgoing) Alignment.CenterEnd else Alignment.CenterStart)
        .padding(start = if (outgoing) 44.dp else 0.dp, end = if (outgoing) 0.dp else 44.dp)
        .graphicsLayer { translationX = dragX.value }
        .pointerInput(m.id) {
            var wasArmed = false
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (dragX.value < -armAt) currentReply()
                    wasArmed = false
                    scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 500f)) }
                },
                onDragCancel = { wasArmed = false; scope.launch { dragX.animateTo(0f) } },
            ) { change, dx ->
                val next = (dragX.value + dx * 0.8f).coerceIn(-maxDrag, 0f)
                if (next != dragX.value) change.consume()
                scope.launch { dragX.snapTo(next) }
                val now = next < -armAt
                if (now && !wasArmed) onLongPress()
                wasArmed = now
            }
        }) {
        Bubble(m, outgoing, p, fontSize, radius, top, bottom, showSender,
            Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = {}, onLongClick = { onLongPress(); menu = true },
            ))
        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = p.surface) {
            MenuItem(Icons.Rounded.Reply, tr("reply")) { menu = false; onReply() }
            if (m.text.isNotEmpty()) MenuItem(Icons.Rounded.ContentCopy, tr("copy")) { menu = false; onCopy() }
            val path = m.payloadPath
            if (path != null) MenuItem(Icons.Rounded.Share, tr("share")) {
                menu = false; c.media.share(path, m.fileName ?: File(path).name)
            }
            MenuItem(Icons.Rounded.Delete, tr("delete"), p.danger) { menu = false; onDelete() }
        }
    }
}

@Composable
private fun Bubble(m: MessageEntity, outgoing: Boolean, p: Palette, fontSize: Float, radius: Float, top: Boolean, bottom: Boolean,
                   showSender: Boolean, modifier: Modifier) {
    val shape = remember(radius, top, bottom) { BubbleShape(radius.dp, !bottom, top, bottom) }
    val fill = if (outgoing) p.bubbleOut else p.bubbleIn
    val textColor = if (outgoing) p.bubbleOutText else p.text
    val tw = BubbleShape.TAIL
    Box(
        modifier
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                scale(scaleX = if (outgoing) 1f else -1f, scaleY = 1f, pivot = center) {
                    translate(0f, 1.dp.toPx()) { drawOutline(outline, Color.Black.copy(alpha = if (p.isLight) 0.06f else 0.18f)) }
                    drawOutline(outline, fill)
                }
            }
            .padding(start = 10.dp + if (outgoing) 0.dp else tw, end = 10.dp + if (outgoing) tw else 0.dp, top = 7.dp, bottom = 7.dp)
            .wrapContentWidth(),
    ) {
        Column {
            if (showSender) Text(m.senderName, style = rob(13f, FontWeight.Medium), color = p.accent, modifier = Modifier.padding(bottom = 2.dp))
            if (m.replyText != null) {
                Row(Modifier.padding(bottom = 4.dp).background(p.accent.copy(alpha = 0.1f), RoundedCornerShape(6.dp)).padding(end = 6.dp)) {
                    Box(Modifier.width(2.dp).height(34.dp).background(p.accent))
                    Column(Modifier.padding(start = 6.dp)) {
                        Text(m.replySender ?: "", style = rob(12f, FontWeight.Medium), color = p.accent)
                        Text(m.replyText, style = rob(12f), color = textColor.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            when (m.kind) {
                "image" -> {
                    ImageContent(m)
                    if (m.text.isNotEmpty()) TextWithMeta(m.text, m, outgoing, p, fontSize, textColor)
                    else Meta(m, outgoing, p, Modifier.align(Alignment.End).padding(top = 4.dp))
                }
                "file" -> {
                    FileContent(m, outgoing, p, fontSize, textColor)
                    Meta(m, outgoing, p, Modifier.align(Alignment.End))
                }
                "voice" -> {
                    VoiceContent(m, outgoing, p)
                    Meta(m, outgoing, p, Modifier.align(Alignment.End))
                }
                else -> TextWithMeta(m.text, m, outgoing, p, fontSize, textColor)
            }
        }
    }
}

@Composable
private fun TextWithMeta(text: String, m: MessageEntity, outgoing: Boolean, p: Palette, fontSize: Float, textColor: Color) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(text, style = rob(fontSize), color = textColor, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        Meta(m, outgoing, p, Modifier.padding(bottom = 1.dp))
    }
}

/** Time and ticks (app.js statusToTicks: one tick sent, two delivered, two blue read). */
@Composable
private fun Meta(m: MessageEntity, outgoing: Boolean, p: Palette, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(clock(m.createdAt), style = rob(11f), color = if (outgoing) p.timeOut else p.timeIn)
        if (outgoing) {
            Spacer(Modifier.width(3.dp))
            Icon(if (m.status == "read" || m.status == "delivered") Icons.Rounded.DoneAll else Icons.Rounded.Done, null,
                tint = if (m.status == "read") p.readTick else p.timeOut, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ImageContent(m: MessageEntity) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val path = m.payloadPath
    if (path == null || !File(path).exists()) {
        // Sent from another phone: the picture itself is not uploaded (no Firebase Storage yet).
        Box(Modifier.size(180.dp, 120.dp).clip(RoundedCornerShape(12.dp)).background(p.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Photo, null, tint = p.accent, modifier = Modifier.size(40.dp))
        }
        return
    }
    AsyncImage(
        model = File(path), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp))
            .pressable(scaleTo = 0.98f) { c.media.open(path, m.fileName ?: "photo.jpg") },
    )
}

@Composable
private fun FileContent(m: MessageEntity, outgoing: Boolean, p: Palette, fontSize: Float, textColor: Color) {
    val c = FluxApplication.container
    val context = LocalContext.current
    Row(Modifier.padding(end = 12.dp, bottom = 2.dp).pressable(scaleTo = 0.97f) {
        m.payloadPath?.let { c.media.open(it, m.fileName ?: "file") }
    }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(p.accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(m.fileName ?: "file", style = rob(fontSize, FontWeight.Medium), color = textColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(Formatter.formatShortFileSize(context, m.fileSize), style = rob(12f), color = if (outgoing) p.timeOut else p.timeIn)
        }
    }
}

/** iOS VoiceBubble: play / pause, 28 seeded bars filling with progress, duration. */
@Composable
private fun VoiceContent(m: MessageEntity, outgoing: Boolean, p: Palette) {
    val player = FluxApplication.container.player
    val playing = player.playingId == m.id
    val bars = remember(m.id) {
        var seed = m.id.hashCode().toLong()
        List(28) {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            0.25f + ((seed ushr 33) % 75).toFloat() / 100f
        }
    }
    val idle = (if (outgoing) p.timeOut else p.timeIn).copy(alpha = 0.7f)
    Row(Modifier.padding(end = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).pressable { player.toggle(m.id, m.payloadPath) }.background(p.accent, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            val progress = if (playing) player.progress else 0f
            Row(Modifier.height(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                bars.forEachIndexed { i, h ->
                    val filled = playing && i.toFloat() / bars.size <= progress
                    Box(Modifier.width(3.dp).height(22.dp * h).background(if (filled) p.accent else idle, CircleShape))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(clockText(m.duration), style = rob(12f), color = if (outgoing) p.timeOut else p.timeIn)
        }
    }
}

/** Centred service line above a gift ("You sent a gift worth N stars"), like the day pills. */
@Composable
private fun SystemChip(text: String) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
        Text(text, style = rob(12f, FontWeight.Medium), color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.background(Color.Black.copy(alpha = if (p.isLight) 0.16f else 0.32f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

/**
 * Gift card in the chat, as on iOS:
 *  - a regular gift: neutral card, model, "Gift for <name>", the note and a View button;
 *  - an upgraded (NFT) gift: the backdrop gradient and pattern, the model, "Title #number",
 *    Model / Symbol / Backdrop rows and the diagonal "gift" ribbon.
 * View opens the full gift card (read-only when the gift belongs to the other person).
 */
@Composable
private fun GiftMessage(m: MessageEntity, meId: String) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val giftCard = LocalGiftCard.current
    val gift by remember(m.giftId) { c.gifts.gift(m.giftId ?: "") }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    val coll = Nft.collection(m.giftCatalogId)
    val cfg = Nft.config(m.giftCatalogId)
    val g = gift
    val look = if (g != null && coll != null) coll.look(g.nftModel, g.nftBackdrop, g.nftPattern) else null
    val isNft = look != null
    val owner = g?.let { owned -> accounts.firstOrNull { it.id == owned.ownerId } }
    val recipient = when {
        g == null -> ""
        g.ownerId == meId -> tr("gift_for_you")
        else -> String.format(tr("gift_for"), owner?.name ?: "")
    }
    val title = coll?.giftName ?: cfg?.title ?: tr("gift")
    val number = g?.nftNumber
    val ink = look?.backdrop?.text ?: p.text
    val inkMuted = ink.copy(alpha = 0.72f)

    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(24.dp))
                .background(if (isNft) (look?.backdrop?.edge ?: p.card) else p.card),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(if (isNft) 150.dp else 132.dp), contentAlignment = Alignment.Center) {
                    when {
                        isNft && coll != null && look != null ->
                            NftArt(coll, look.model.file, look.backdrop, look.pattern, Modifier.fillMaxSize(),
                                modelScale = 0.58f, centerY = 0.5f)
                        coll != null && !coll.isEmpty -> ModelImage(coll, coll.originalFile, Modifier.size(108.dp), px = 192)
                        else -> Icon(Icons.Rounded.CardGiftcard, null, tint = p.accent, modifier = Modifier.size(56.dp))
                    }
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (isNft && number != null) "$title #${Nft.grouped(number)}" else title,
                        style = rob(17f, FontWeight.Bold), color = ink, textAlign = TextAlign.Center,
                    )
                    if (recipient.isNotEmpty()) {
                        Text(recipient, style = rob(13f), color = if (isNft) inkMuted else p.muted, textAlign = TextAlign.Center)
                    }
                    if (isNft && look != null) {
                        Spacer(Modifier.height(4.dp))
                        GiftInfoRow(tr("nft_model"), look.model.name, ink, inkMuted)
                        GiftInfoRow(tr("nft_symbol"), look.pattern.name, ink, inkMuted)
                        GiftInfoRow(tr("nft_backdrop"), look.backdrop.name, ink, inkMuted)
                    }
                    if (m.text.isNotEmpty()) {
                        Text(m.text, style = rob(14f), color = if (isNft) inkMuted else p.text, textAlign = TextAlign.Center)
                    }
                    if (g != null) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.fillMaxWidth().height(42.dp).pressable { giftCard.open(g.id) }
                                .background(p.accent, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(tr("gift_view"), style = rob(15f, FontWeight.Medium), color = Color.White)
                        }
                    }
                }
            }
            if (isNft) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 18.dp, y = 8.dp).rotate(45f)
                        .background(Color.Black.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 24.dp, vertical = 3.dp),
                ) {
                    Text(tr("gift").lowercase(), style = rob(11f, FontWeight.Medium), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun GiftInfoRow(label: String, value: String, ink: Color, inkMuted: Color) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = rob(13f), color = inkMuted, modifier = Modifier.weight(1f))
        Text(value, style = rob(13f, FontWeight.Medium), color = ink)
    }
}
