package com.flux.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.chat.BubbleShape
import com.flux.app.ui.chat.ChatWallpaper
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.FluxField
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.solid
import com.flux.app.ui.components.pressable
import com.flux.app.ui.theme.Accent
import com.flux.app.ui.theme.AppearanceMode
import com.flux.app.ui.theme.Brand
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.Palette
import com.flux.app.ui.theme.Wallpaper
import com.flux.app.ui.theme.hex
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

/** Header for pushed settings screens: round back button, centred title (Telegram Android style). */
@Composable
fun SubHeader(title: String, onBack: (() -> Unit)?) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp).heightIn(min = 44.dp)) {
        if (onBack != null) {
            Box(Modifier.size(44.dp).pressable(onClick = onBack).glass(CircleShape).align(Alignment.CenterStart), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ChevronLeft, tr("back"), tint = p.text)
            }
        }
        Text(title, style = rob(18f, FontWeight.Bold), color = p.text, maxLines = 1,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = rob(12f, FontWeight.Medium), color = LocalPalette.current.muted,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("section_appearance"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Live preview
            Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(22.dp))) {
                ChatWallpaper(st.animatedWallpaper)
                Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().solid(CircleShape).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar("Flux", 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Flux", style = rob(13f, FontWeight.Medium), color = p.text)
                            Text(tr("last_seen_recently"), style = rob(10f), color = p.muted)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewBubble(tr("preview_in"), false, p, st.fontSize, st.bubbleRadius)
                    PreviewBubble(tr("preview_out"), true, p, st.fontSize, st.bubbleRadius)
                }
            }
            SectionLabel(tr("appearance_mode"))
            Row(Modifier.fillMaxWidth().solid(CircleShape, p.card).padding(4.dp)) {
                AppearanceMode.entries.forEach { mode ->
                    val active = st.appearance == mode
                    Box(
                        Modifier.weight(1f).height(38.dp).pressable { c.settings.setAppearance(mode) }
                            .background(if (active) p.accent else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(tr(mode.key), style = rob(14f, FontWeight.Medium), color = if (active) Color.White else p.text) }
                }
            }
            SectionLabel(tr("accent_color"))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card).padding(vertical = 8.dp)) {
                Accent.entries.forEach { a ->
                    val active = st.accent == a
                    Box(Modifier.weight(1f).height(44.dp).pressable { c.settings.setAccent(a) }, contentAlignment = Alignment.Center) {
                        if (active) Box(Modifier.size(38.dp).border(2.dp, a.color, CircleShape))
                        Box(Modifier.size(30.dp).background(a.color, CircleShape), contentAlignment = Alignment.Center) {
                            if (active) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            SectionLabel(tr("wallpaper"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Wallpaper.entries) { w ->
                    val active = st.wallpaper == w
                    val walls = w.hexes(!p.isLight, st.accent).map { hex(it) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.pressable { c.settings.setWallpaper(w) }) {
                        Box(
                            Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(walls[1], walls[0], walls[2])))
                                .border(if (active) 2.5.dp else 1.dp, if (active) p.accent else p.border, RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(tr(w.key), style = rob(12f, if (active) FontWeight.Medium else FontWeight.Normal), color = if (active) p.accent else p.muted)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(tr("wallpaper_motion"), style = rob(16f), color = p.text, modifier = Modifier.weight(1f))
                Switch(st.animatedWallpaper, { c.settings.setAnimatedWallpaper(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = p.accent))
            }
            SectionLabel(tr("message_font_size"))
            SliderCard(st.fontSize, 12f..20f, 7, "${st.fontSize.toInt()} pt") { c.settings.setFontSize(it) }
            SectionLabel(tr("bubble_radius"))
            SliderCard(st.bubbleRadius, 4f..24f, 19, "${st.bubbleRadius.toInt()} pt") { c.settings.setBubbleRadius(it) }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(46.dp).pressable { c.settings.resetAppearance() }.solid(RoundedCornerShape(16.dp), p.card), contentAlignment = Alignment.Center) {
                Text(tr("reset"), style = rob(15f, FontWeight.Medium), color = p.accent)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SliderCard(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, label: String, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Slider(value, onChange, valueRange = range, steps = steps, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.border))
        Spacer(Modifier.width(10.dp))
        Text(label, style = rob(13f, FontWeight.Medium), color = p.text)
    }
}

@Composable
private fun PreviewBubble(text: String, out: Boolean, p: Palette, font: Float, radius: Float) {
    val shape = BubbleShape(radius.dp, tail = true, groupedTop = false, groupedBottom = false)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (out) Alignment.CenterEnd else Alignment.CenterStart) {
        Row(
            Modifier.graphicsLayerMirror(!out).clip(shape).background(if (out) p.bubbleOut else p.bubbleIn)
                .graphicsLayerMirror(!out).padding(start = if (out) 11.dp else 17.dp, end = if (out) 17.dp else 11.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(text, style = rob(font), color = if (out) p.bubbleOutText else p.text)
            Spacer(Modifier.width(6.dp))
            Text("12:30", style = rob(10f), color = if (out) p.timeOut else p.timeIn)
        }
    }
}

private fun Modifier.graphicsLayerMirror(mirror: Boolean): Modifier =
    if (mirror) this.graphicsLayer { scaleX = -1f } else this

@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("section_language"), onBack)
        Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card)) {
            listOf("en" to "English", "ru" to "Русский", "uk" to "Українська").forEachIndexed { i, (code, name) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).pressable(scaleTo = 0.985f) { c.settings.setLanguage(code) }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = rob(16f), color = p.text, modifier = Modifier.weight(1f))
                    if (st.language == code) Icon(Icons.Rounded.Check, null, tint = p.accent)
                }
                if (i < 2) HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = p.border)
            }
        }
    }
}

/** iOS EditProfileView: photo (pick / remove), name, username, bio, change password, delete account. */
@Composable
fun EditProfileScreen(meId: String, onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    var loaded by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    // A picked photo lives in filesDir/avatars until it is saved or discarded.
    var newPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var removePhoto by rememberSaveable { mutableStateOf(false) }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val savedMsg = tr("profile_saved")
    val changedMsg = tr("password_changed")
    val failedMsg = tr("save_failed")
    val lang = LocalSettings.current.language
    LaunchedEffect(me) {
        val acc = me ?: return@LaunchedEffect
        if (!loaded) { name = acc.name; username = acc.username; bio = acc.bio; loaded = true }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = c.media.importAvatar(uri, meId)
            if (path == null) { toast.show(failedMsg); return@launch }
            c.media.delete(newPhoto)
            newPhoto = path
            removePhoto = false
        }
    }
    // Leaving without saving drops the unsaved photo file (kept across rotation, where the state survives).
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    val pendingPhoto by rememberUpdatedState(newPhoto)
    val wasSaved by rememberUpdatedState(saved)
    DisposableEffect(Unit) {
        onDispose { if (!wasSaved && activity?.isChangingConfigurations != true) c.media.delete(pendingPhoto) }
    }

    val shownPhoto = if (removePhoto) null else newPhoto ?: me?.avatarPath
    Column(Modifier.fillMaxSize().background(p.bg).imePadding()) {
        SubHeader(tr("section_edit"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.pressable { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Avatar(name.ifEmpty { me?.name ?: "" }, 96.dp, gold = true, photo = shownPhoto)
                Box(Modifier.align(Alignment.BottomEnd).size(30.dp).border(2.dp, p.bg, CircleShape).background(p.accent, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CameraAlt, tr("change_photo"), tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
            if (shownPhoto != null) {
                Text(tr("remove_photo"), style = rob(13f), color = p.danger, modifier = Modifier.pressable {
                    c.media.delete(newPhoto); newPhoto = null; removePhoto = true
                })
            }
            Spacer(Modifier.height(6.dp))
            FieldLabel(tr("full_name_label"))
            FluxField(name, { name = it }, tr("full_name_label"), p.text, p.muted, p.card, p.border, p.accent)
            FieldLabel(tr("username_label"))
            FluxField(username, { username = it }, "username", p.text, p.muted, p.card, p.border, p.accent)
            FieldLabel(tr("bio"))
            FluxField(bio, { bio = it }, tr("bio_placeholder"), p.text, p.muted, p.card, p.border, p.accent, singleLine = false)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(50.dp).pressable {
                scope.launch {
                    val err = c.session.updateProfile(meId, name, username, bio, avatarPath = newPhoto, removeAvatar = removePhoto)
                    if (err == null) {
                        saved = true
                        toast.show(savedMsg)
                        onBack()
                    } else toast.show(com.flux.app.ui.L10n.t(err, lang))
                }
            }.background(p.accent, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text(tr("save"), style = rob(16f, FontWeight.Medium), color = Color.White)
            }

            FieldLabel(tr("change_password"))
            FluxField(oldPassword, { oldPassword = it }, tr("current_password"), p.text, p.muted, p.card, p.border, p.accent, password = true)
            FluxField(newPassword, { newPassword = it }, tr("new_password"), p.text, p.muted, p.card, p.border, p.accent, password = true)
            Box(Modifier.fillMaxWidth().height(50.dp).pressable {
                scope.launch {
                    val err = c.session.changePassword(meId, oldPassword, newPassword)
                    if (err == null) { oldPassword = ""; newPassword = ""; toast.show(changedMsg) }
                    else toast.show(com.flux.app.ui.L10n.t(err, lang))
                }
            }.solid(RoundedCornerShape(14.dp), p.card), contentAlignment = Alignment.Center) {
                Text(tr("change_password"), style = rob(16f, FontWeight.Medium), color = p.text)
            }

            Spacer(Modifier.height(12.dp))
            SettingsCard {
                SettingsRowItem(Icons.Rounded.Delete, p.danger, tr("delete_account"), titleColor = p.danger, chevron = false) { confirmDelete = true }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false }, containerColor = p.surface,
            title = { Text(tr("delete_account_confirm"), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({ confirmDelete = false; c.scope.launch { c.session.deleteAccount(meId) } }) {
                Text(tr("delete_account"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text.uppercase(), style = rob(12f, FontWeight.Medium), color = LocalPalette.current.muted,
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 8.dp))
}
