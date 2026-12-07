package com.flux.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.flux.app.FluxApplication
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.settings.MyProfileScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.pressable
import com.flux.app.ui.settings.SettingsScreen
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr

/**
 * Four tab roots under a floating glass capsule (Chats, Contacts, Settings, Profile), as in
 * Telegram for Android. The bar is the only blurred surface: on API 31+ it blurs the content
 * behind it (Haze), older versions get the translucent fill only.
 */
@Composable
fun HomeScreen(meId: String, unread: Int, onOpenChat: (String) -> Unit, onNewChat: (String) -> Unit, onOpen: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val hazeState = remember { HazeState() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().haze(hazeState)) {
            when (tab) {
                0 -> ChatListScreen(meId, onOpenChat = onOpenChat, onAvatar = { tab = 2 })
                1 -> PeopleScreen(meId, onBack = null, onOpenChat = onOpenChat)
                2 -> SettingsScreen(meId, onOpen = onOpen)
                else -> MyProfileScreen(meId, onBack = null, onEdit = { onOpen("profile") }, onSendGift = { onOpen("gifts") })
            }
        }
        TabBarRow(
            tab = tab, unread = unread, meId = meId, hazeState = hazeState, onSelect = { tab = it }, onCompose = onNewChat,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun TabBarRow(tab: Int, unread: Int, meId: String, hazeState: HazeState, onSelect: (Int) -> Unit,
                      onCompose: (String) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalSettings.current.haptics
    var composeMenu by remember { mutableStateOf(false) }
    val me by remember(meId) { FluxApplication.container.session.account(meId) }.collectAsState(initial = null)
    val barStyle = HazeStyle(backgroundColor = p.bg, tint = null, blurRadius = 24.dp, noiseFactor = 0f)
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(1f).height(64.dp).shadow(14.dp, CircleShape, clip = false)
            .clip(CircleShape).hazeChild(hazeState, barStyle).glass(CircleShape).padding(5.dp)) {
            val itemWidth = maxWidth / 4
            val pillX by animateDpAsState(itemWidth * tab, spring(dampingRatio = 0.8f, stiffness = 500f), label = "pill")
            Box(
                Modifier.offset(x = pillX).width(itemWidth).fillMaxHeight()
                    .background(p.accent.copy(alpha = if (p.isLight) 0.13f else 0.2f), CircleShape)
            )
            Row(Modifier.fillMaxSize()) {
                listOf(Icons.Rounded.Forum to "tab_chats", Icons.Rounded.AccountCircle to "tab_contacts",
                    Icons.Rounded.Settings to "tab_settings", Icons.Rounded.Person to "tab_profile").forEachIndexed { i, (icon, key) ->
                    val active = i == tab
                    Column(
                        Modifier.weight(1f).fillMaxHeight().pressable {
                            if (i != tab && hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box {
                            if (i == 3) Avatar(me?.name ?: "", 24.dp, gold = true, photo = me?.avatarPath)
                            else Icon(icon, null, tint = if (active) p.accent else p.text.copy(alpha = 0.75f), modifier = Modifier.size(24.dp))
                            if (i == 0 && unread > 0) {
                                Text(
                                    if (unread > 99) "99+" else unread.toString(),
                                    style = rob(11f, FontWeight.Bold), color = Color.White,
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-6).dp)
                                        .widthIn(min = 18.dp).background(p.danger, CircleShape)
                                        .border(1.5.dp, if (p.isLight) Color.White else p.bg, CircleShape)
                                        .padding(horizontal = 5.dp),
                                )
                            }
                        }
                        Text(tr(key), style = rob(11f, FontWeight.Medium), color = if (active) p.accent else p.text.copy(alpha = 0.75f),
                            maxLines = 1)
                    }
                }
            }
        }
        AnimatedVisibility(tab == 0, enter = scaleIn(spring(0.7f, 600f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
            Box(
                Modifier.size(64.dp).shadow(14.dp, CircleShape, clip = false).clip(CircleShape).hazeChild(hazeState, barStyle)
                    .pressable { composeMenu = true }.glass(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Edit, tr("new_message"), tint = p.text, modifier = Modifier.size(24.dp))
                DropdownMenu(composeMenu, { composeMenu = false }, shape = RoundedCornerShape(18.dp), containerColor = p.surface) {
                    listOf("newcontact" to "new_contact", "newgroup" to "new_group", "newchannel" to "new_channel").forEach { (route, key) ->
                        DropdownMenuItem(text = { Text(tr(key), style = rob(15f), color = p.text) },
                            onClick = { composeMenu = false; onCompose(route) })
                    }
                }
            }
        }
    }
}
