package com.flux.app.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.ui.L10n
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.pressable
import com.flux.app.ui.theme.Brand
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.hex
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

private data class Entry(val key: String, val sub: String?, val icon: ImageVector, val color: Color, val route: String?, val value: String? = null)

/** Settings tab in the Telegram-for-Android layout, with the iOS sections. */
@Composable
fun SettingsScreen(meId: String, onOpen: (String) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    val toast = LocalToast.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    var confirmLogout by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 } }
    val langName = when (st.language) { "en" -> "English"; "uk" -> "Українська"; else -> "Русский" }
    val handle = me?.handle ?: ""
    val gifts by remember(meId) { c.gifts.gifts(meId) }.collectAsState(initial = emptyList())
    val giftCard = com.flux.app.ui.gifts.LocalGiftCard.current
    val orbitGifts = remember(gifts) { com.flux.app.ui.gifts.orbitGifts(gifts) }

    val groups: List<Pair<String?, List<Entry>>> = listOf(
        null to listOf(
            Entry("section_my_profile", "sub_my_profile", Icons.Rounded.Person, hex(0x3B82F6), "myprofile"),
            Entry("section_edit", "sub_edit", Icons.Rounded.Edit, hex(0x64748B), "profile"),
        ),
        null to listOf(
            Entry("section_notifications", "sub_notifications", Icons.Rounded.Notifications, hex(0xEF4444), "section/notifications"),
            Entry("section_privacy", "sub_privacy", Icons.Rounded.Lock, hex(0x22C55E), "section/privacy"),
            Entry("section_appearance", "sub_appearance", Icons.Rounded.Palette, hex(0x06B6D4), "appearance", tr(st.appearance.key)),
            Entry("section_language", null, Icons.Rounded.Language, hex(0x8B5CF6), "language", langName),
            Entry("section_folders", "sub_folders", Icons.Rounded.Folder, hex(0x0EA5E9), "section/folders"),
        ),
        null to listOf(
            Entry("section_power", "sub_power", Icons.Rounded.BatteryChargingFull, hex(0xF97316), "section/power"),
            Entry("section_storage", "sub_storage", Icons.Rounded.Storage, hex(0x16A34A), "section/storage"),
            Entry("section_devices", "sub_devices", Icons.Rounded.PhoneAndroid, hex(0x14B8A6), "section/devices", "1"),
            Entry("section_advanced", "sub_advanced", Icons.Rounded.Tune, hex(0x78716C), "section/advanced"),
        ),
        null to listOf(
            Entry("section_stars", null, Icons.Rounded.Star, hex(0xEAB308), "stars", "${me?.stars ?: 0}"),
            Entry("section_fluxplus", null, Icons.Rounded.AutoAwesome, hex(0xA855F7), "plus", if (me?.plusActive == true) tr("active") else null),
            Entry("send_gift_row", null, Icons.Rounded.CardGiftcard, hex(0xEC4899), "gifts"),
        ),
        tr("help") to listOf(Entry("log_out", null, Icons.Rounded.Logout, hex(0xEF4444), "logout")),
    )
    val q = query?.trim()?.lowercase().orEmpty()
    val lang = st.language
    val shown = if (q.isEmpty()) groups else listOf(null to groups.flatMap { it.second }.filter { L10n.t(it.key, lang).lowercase().contains(q) })

    fun open(route: String) = when (route) {
        "logout" -> confirmLogout = true
        else -> onOpen(route)
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 44.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val scale = if (listState.firstVisibleItemIndex == 0) (1f - listState.firstVisibleItemScrollOffset / 900f).coerceIn(0.7f, 1f) else 0.7f
                    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale; alpha = scale }) {
                        com.flux.app.ui.gifts.GiftOrbit(orbitGifts, 100.dp, onTap = { giftCard.open(it.id) }) {
                            Box {
                                Avatar(me?.name ?: "", 100.dp, gold = true, photo = me?.avatarPath)
                                Box(Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(32.dp).pressable { onOpen("profile") }
                                    .background(p.accent, CircleShape).padding(2.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(me?.name ?: "", style = rob(24f, FontWeight.Bold), color = p.text, maxLines = 1)
                        if (me?.plusActive == true) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.AutoAwesome, null, tint = hex(0xA855F7), modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(handle, style = rob(15f), color = p.muted)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.height(34.dp).pressable { onOpen("stars") }.clip(CircleShape).background(p.card).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, null, tint = Brand.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${me?.stars ?: 0}", style = rob(15f, FontWeight.Bold), color = p.text)
                    }
                }
            }
            items(shown.size) { gi ->
                val (header, entries) = shown[gi]
                SettingsCard(header) {
                    entries.forEachIndexed { i, e ->
                        SettingsRowItem(e.icon, e.color, tr(e.key), e.sub?.let { tr(it) }, e.value, chevron = e.route != "logout",
                            titleColor = if (e.route == "logout") p.danger else p.text) { e.route?.let { open(it) } }
                        if (i < entries.size - 1) HorizontalDivider(Modifier.padding(start = 64.dp), thickness = 0.5.dp, color = p.border.copy(alpha = 0.6f))
                    }
                }
            }
            item { Text("Flux for Android 1.0", style = rob(12f), color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }

        // Top bar: QR (left), title appears when collapsed, search + menu capsule (right). Only glass on this screen.
        Box(Modifier.fillMaxWidth().background(if (collapsed) p.bg else Color.Transparent).statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Box(Modifier.size(44.dp).pressable { toast.show(handle) }.glass(CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.QrCode2, null, tint = p.text)
            }
            if (query != null) {
                Row(Modifier.align(Alignment.Center).padding(horizontal = 56.dp).fillMaxWidth().height(40.dp).glass(CircleShape).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(query ?: "", { query = it }, singleLine = true,
                        textStyle = rob(15f).copy(color = p.text), cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
                        modifier = Modifier.weight(1f))
                }
            } else if (collapsed) {
                Text(tr("settings_title"), style = rob(18f, FontWeight.Bold), color = p.text, modifier = Modifier.align(Alignment.Center))
            }
            Row(Modifier.align(Alignment.CenterEnd).height(44.dp).glass(CircleShape), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressable { query = if (query == null) "" else null }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, tr("search"), tint = p.text)
                }
                Box(Modifier.size(44.dp).pressable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, tr("more"), tint = p.text)
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(16.dp), containerColor = p.surface) {
                        DropdownMenuItem(text = { Text(tr("section_edit"), style = rob(15f), color = p.text) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = p.text) }, onClick = { menu = false; onOpen("profile") })
                        DropdownMenuItem(text = { Text(tr("log_out"), style = rob(15f), color = p.danger) },
                            leadingIcon = { Icon(Icons.Rounded.Logout, null, tint = p.danger) }, onClick = { menu = false; confirmLogout = true })
                    }
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false }, containerColor = p.surface,
            title = { Text(tr("log_out_confirm"), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({ confirmLogout = false; scope.launch { c.session.signOut() } }) {
                Text(tr("log_out"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmLogout = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
}

@Composable
fun SettingsCard(header: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(vertical = 4.dp)) {
        if (header != null) Text(header, style = rob(15f, FontWeight.Medium), color = p.accent,
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
        content()
    }
}

@Composable
fun SettingsRowItem(icon: ImageVector?, color: Color, title: String, sub: String? = null, value: String? = null, chevron: Boolean = true,
                    titleColor: Color = LocalPalette.current.text, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (onClick != null) Modifier.pressable(scaleTo = 0.985f, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(34.dp).background(color, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = rob(16f), color = titleColor, maxLines = 1)
            if (sub != null) Text(sub, style = rob(13f), color = p.muted, maxLines = 2)
        }
        if (value != null) Text(value, style = rob(15f), color = p.accent, modifier = Modifier.padding(start = 8.dp))
        if (trailing != null) trailing()
        else if (chevron && onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = p.muted.copy(alpha = 0.7f))
    }
}

@Composable
fun ToggleItem(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    SettingsRowItem(null, p.accent, title, sub, trailing = {
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = Color.White))
    }, onClick = { onChange(!checked) })
}

@Composable
private fun SectionPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(title, onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content)
    }
}

/** iOS SettingsSectionView: notifications, privacy, power, storage, devices, folders, advanced. */
@Composable
fun SectionScreen(name: String, meId: String, onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    val toast = LocalToast.current
    val s = c.settings
    when (name) {
        "notifications" -> SectionPage(tr("section_notifications"), onBack) {
            SettingsCard {
                ToggleItem(tr("notif_messages"), tr("notif_messages_sub"), st.notifications) { s.setFlag("notifications", it) }
                ToggleItem(tr("notif_sound"), null, st.notificationSound) { s.setFlag("notificationSound", it) }
                ToggleItem(tr("notif_preview"), null, st.messagePreview) { s.setFlag("messagePreview", it) }
                ToggleItem(tr("haptics"), tr("haptics_sub"), st.haptics) { s.setFlag("haptics", it) }
            }
        }
        "privacy" -> SectionPage(tr("section_privacy"), onBack) {
            SettingsCard {
                listOf("lastSeenPrivacy" to "privacy_last_seen", "avatarPrivacy" to "privacy_avatar",
                    "forwardPrivacy" to "privacy_forwards", "giftPrivacy" to "privacy_gifts").forEach { (field, key) ->
                    val current = when (field) {
                        "lastSeenPrivacy" -> st.lastSeenPrivacy; "avatarPrivacy" -> st.avatarPrivacy
                        "forwardPrivacy" -> st.forwardPrivacy; else -> st.giftPrivacy
                    }
                    var open by remember { mutableStateOf(false) }
                    Box {
                        SettingsRowItem(null, p.accent, tr(key), value = tr("privacy_$current")) { open = true }
                        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(16.dp), containerColor = p.surface) {
                            listOf("everybody", "contacts", "nobody").forEach { level ->
                                DropdownMenuItem(text = { Text(tr("privacy_$level"), style = rob(15f), color = p.text) },
                                    trailingIcon = { if (level == current) Icon(Icons.Rounded.Check, null, tint = p.accent) },
                                    onClick = { open = false; s.setChoice(field, level) })
                            }
                        }
                    }
                }
            }
            SettingsCard { SettingsRowItem(Icons.Rounded.Lock, hex(0x22C55E), tr("privacy_local"), tr("privacy_local_sub"), chevron = false) }
        }
        "power" -> SectionPage(tr("section_power"), onBack) {
            SettingsCard {
                ToggleItem(tr("reduce_animations"), tr("reduce_animations_sub"), st.reduceAnimations) { s.setFlag("reduceAnimations", it) }
                ToggleItem(tr("autoplay_media"), null, st.autoplayMedia) { s.setFlag("autoplayMedia", it) }
            }
        }
        "storage" -> {
            var stats by remember { mutableStateOf(Triple(0, 0, 0L)) }
            LaunchedEffect(meId) { stats = c.session.storageStats(meId) }
            val cleared = tr("cache_cleared")
            val ctx = androidx.compose.ui.platform.LocalContext.current
            SectionPage(tr("section_storage"), onBack) {
                SettingsCard {
                    SettingsRowItem(null, p.accent, tr("storage_chats"), value = "${stats.first}", chevron = false)
                    SettingsRowItem(null, p.accent, tr("storage_messages"), value = "${stats.second}", chevron = false)
                    SettingsRowItem(null, p.accent, tr("storage_media"), value = android.text.format.Formatter.formatShortFileSize(ctx, stats.third),
                        chevron = false)
                }
                SettingsCard {
                    SettingsRowItem(Icons.Rounded.Delete, p.danger, tr("clear_cache"), titleColor = p.danger, chevron = false) {
                        ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                        toast.show(cleared)
                    }
                }
            }
        }
        "devices" -> SectionPage(tr("section_devices"), onBack) {
            SettingsCard {
                SettingsRowItem(Icons.Rounded.PhoneAndroid, hex(0x14B8A6), "${Build.MANUFACTURER} ${Build.MODEL}",
                    "Android ${Build.VERSION.RELEASE} · Flux 1.0", chevron = false,
                    trailing = { Text(tr("this_device"), style = rob(12f), color = p.success) })
            }
            SettingsCard { SettingsRowItem(null, p.accent, tr("offline_mode"), tr("offline_mode_sub"), chevron = false) }
        }
        "folders" -> SectionPage(tr("section_folders"), onBack) {
            SettingsCard { ToggleItem(tr("show_folders"), tr("show_folders_sub"), st.showFolders) { s.setFlag("showFolders", it) } }
            SettingsCard {
                listOf("folder_all", "folder_unread", "folder_personal", "folder_groups", "folder_channels").forEach {
                    SettingsRowItem(Icons.Rounded.Folder, hex(0x0EA5E9), tr(it), chevron = false)
                }
            }
        }
        else -> {
            val done = tr("settings_reset")
            SectionPage(tr("section_advanced"), onBack) {
                SettingsCard {
                    SettingsRowItem(Icons.Rounded.Tune, hex(0x78716C), tr("reset_settings"), chevron = false) { s.resetAll(); toast.show(done) }
                }
                SettingsCard(tr("sync_title")) {
                    val syncState by c.sync.state.collectAsState()
                    val status = when (val state = syncState) {
                        com.flux.app.data.SyncState.Disabled -> tr("sync_no_config")
                        com.flux.app.data.SyncState.Off -> tr("sync_off")
                        com.flux.app.data.SyncState.SignedOut -> tr("sync_sign_in")
                        is com.flux.app.data.SyncState.Online -> state.email
                        is com.flux.app.data.SyncState.Error -> state.message
                    }
                    SettingsRowItem(null, p.accent, tr("sync_status"), status, chevron = false)
                    ToggleItem(tr("sync_enabled"), tr("sync_enabled_sub"), st.syncEnabled) {
                        s.setSyncEnabled(it)
                        c.sync.restart()
                    }
                    SettingsRowItem(null, p.accent, tr("sync_media_note"), null, chevron = false)
                }
                SettingsCard {
                    SettingsRowItem(null, p.accent, tr("data_location"), tr("data_location_sub"), chevron = false)
                    SettingsRowItem(null, p.accent, tr("password_storage"), tr("password_storage_sub"), chevron = false)
                }
                if (com.flux.app.BuildConfig.DEBUG) {
                    val stats = remember { com.flux.app.gifts.Nft.stats() }
                    SettingsCard("Debug: gift assets") {
                        Text(stats, style = rob(13f), color = p.muted, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun StarsScreen(meId: String, onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val added = tr("stars_added")
    SectionPage(tr("section_stars"), onBack) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Star, null, tint = Brand.gold, modifier = Modifier.size(72.dp))
            Text("${me?.stars ?: 0}", style = rob(34f, FontWeight.Bold), color = p.text)
            Text(tr("stars_balance"), style = rob(14f), color = p.muted)
        }
        SettingsCard(tr("stars_top_up")) {
            listOf(100, 500, 1000, 2500, 10000).forEach { amount ->
                SettingsRowItem(Icons.Rounded.Star, hex(0xEAB308), "+$amount", chevron = false) {
                    scope.launch { c.session.addStars(meId, amount); toast.show(added) }
                }
            }
        }
        Text(tr("stars_local_note"), style = rob(13f), color = p.muted, modifier = Modifier.padding(horizontal = 8.dp))
    }
}

@Composable
fun PlusScreen(meId: String, onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val lang = LocalSettings.current.language
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val price = 500
    val ok = tr("plus_activated")
    SectionPage(tr("section_fluxplus"), onBack) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = hex(0xA855F7), modifier = Modifier.size(72.dp))
            Text("Flux+", style = rob(28f, FontWeight.Bold), color = p.text)
            Text(tr("plus_pitch"), style = rob(14f), color = p.muted, textAlign = TextAlign.Center)
        }
        SettingsCard {
            listOf("plus_perk_badge", "plus_perk_themes", "plus_perk_gifts", "plus_perk_upgrades").forEach {
                SettingsRowItem(Icons.Rounded.Check, hex(0xA855F7), tr(it), chevron = false)
            }
        }
        Box(Modifier.fillMaxWidth().height(50.dp).pressable {
            scope.launch {
                val err = c.session.activatePlus(meId, price)
                toast.show(if (err == null) ok else L10n.t(err, lang))
            }
        }.background(hex(0xA855F7), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Text(String.format(tr("plus_activate"), price), style = rob(16f, FontWeight.Medium), color = Color.White)
        }
        if (me?.plusActive == true) Text(tr("active"), style = rob(14f, FontWeight.Medium), color = p.success,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

/** My profile (iOS MyProfileView): gift orbit around the avatar, bio, gift grid, send a gift. */
@Composable
fun MyProfileScreen(meId: String, onBack: (() -> Unit)?, onEdit: () -> Unit, onSendGift: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    val gifts by remember(meId) { c.gifts.gifts(meId) }.collectAsState(initial = emptyList())
    val giftCard = com.flux.app.ui.gifts.LocalGiftCard.current
    val visible = remember(gifts) { gifts.filter { !it.hidden } }
    val orbit = remember(gifts) { com.flux.app.ui.gifts.orbitGifts(gifts) }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("section_my_profile"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.flux.app.ui.gifts.GiftOrbit(orbit, 104.dp, onTap = { giftCard.open(it.id) }) {
                Avatar(me?.name ?: "", 104.dp, gold = true, photo = me?.avatarPath)
            }
            Text(me?.name ?: "", style = rob(24f, FontWeight.Bold), color = p.text)
            Text(me?.handle ?: "", style = rob(15f), color = p.accent)
            val since = me?.createdAt?.let {
                java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG, java.util.Locale(LocalSettings.current.language)).format(java.util.Date(it))
            } ?: ""
            SettingsCard {
                SettingsRowItem(null, p.accent, tr("bio"), (me?.bio ?: "").ifEmpty { tr("bio_placeholder") }, chevron = false)
                SettingsRowItem(Icons.Rounded.Email, hex(0x0EA5E9), me?.email ?: "", tr("email_label"), chevron = false)
                SettingsRowItem(Icons.Rounded.CalendarMonth, hex(0xF97316), since, tr("member_since"), chevron = false)
                SettingsRowItem(Icons.Rounded.Edit, hex(0x64748B), tr("section_edit"), onClick = onEdit)
                SettingsRowItem(Icons.Rounded.CardGiftcard, hex(0xEC4899), tr("send_gift"), onClick = onSendGift)
            }
            SettingsCard(tr("section_gifts") + if (gifts.isNotEmpty()) " · ${gifts.size}" else "") {
                if (gifts.isEmpty()) Text(tr("no_gifts"), style = rob(14f), color = p.muted, modifier = Modifier.padding(16.dp))
                else Column(Modifier.padding(12.dp)) {
                    if (orbit.isEmpty()) Text(tr("gift_pin_hint"), style = rob(13f), color = p.muted, modifier = Modifier.padding(bottom = 10.dp))
                    com.flux.app.ui.gifts.GiftGrid(gifts) { giftCard.open(it.id) }
                }
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}
