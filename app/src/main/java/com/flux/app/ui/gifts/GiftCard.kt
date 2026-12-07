package com.flux.app.ui.gifts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.data.OwnedGiftEntity
import com.flux.app.gifts.Nft
import com.flux.app.gifts.NftBackdrop
import com.flux.app.gifts.NftModel
import com.flux.app.gifts.NftPattern
import androidx.compose.material.icons.rounded.PushPin
import com.flux.app.ui.L10n
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.glass
import com.flux.app.ui.components.pressable
import com.flux.app.ui.components.solid
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.pow

/** Opens the floating gift card from anywhere (profile, orbit, grid). */
@Stable
class GiftCardController {
    var openId by mutableStateOf<String?>(null)
        private set
    fun open(id: String) { openId = id }
    fun close() { openId = null }
}

val LocalGiftCard = staticCompositionLocalOf { GiftCardController() }

/**
 * Full-screen layer above the whole app: dim, floating card (10 dp sides, bottom inset, 38 dp corners,
 * spring in / drag-free tap-out), and the fireworks on top of everything without blocking touches.
 */
@Composable
fun GiftCardHost(meId: String, controller: GiftCardController) {
    val id = controller.openId
    var lastId by remember { mutableStateOf<String?>(null) }
    if (id != null) lastId = id
    var fireToken by remember { mutableIntStateOf(0) }
    var fireColors by remember { mutableStateOf(listOf<Color>()) }
    BackHandler(enabled = id != null) { controller.close() }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(id != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .clickable(remember { MutableInteractionSource() }, null) { controller.close() })
        }
        AnimatedVisibility(id != null, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 380f)) { it } + fadeIn(),
            exit = slideOutVertically(spring(dampingRatio = 1f, stiffness = 500f)) { it } + fadeOut()) {
            lastId?.let { gid ->
                GiftCard(gid, meId, onClose = { controller.close() }, onFire = { colors -> fireColors = colors; fireToken++ })
            }
        }
        FireworksLayer(fireToken, fireColors)
    }
}

private fun intervals(count: Int, from: Double, to: Double): List<Long> = (0 until count).map { i ->
    val t = i.toDouble() / maxOf(count - 1, 1)
    ((from + (to - from) * t.pow(2.2)) * 1000).toLong()
}

private fun fadeFor(ms: Long): Int = (ms * 0.55).toInt().coerceIn(120, 420)

@Composable
private fun GiftCard(giftId: String, meId: String, onClose: () -> Unit, onFire: (List<Color>) -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val st = LocalSettings.current
    val toast = LocalToast.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val gift by remember(giftId) { c.gifts.gift(giftId) }.collectAsState(initial = null)
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    val g: OwnedGiftEntity = gift ?: return
    val coll = Nft.collection(g.catalogId)
    if (coll == null || coll.isEmpty) {
        Column(Modifier.navigationBarsPadding().padding(10.dp).fillMaxWidth().clip(RoundedCornerShape(38.dp)).background(p.bg).padding(24.dp)) {
            Text("Gift data missing: ${g.catalogId} ${Nft.error(g.catalogId) ?: ""}", style = rob(14f), color = p.danger)
        }
        return
    }
    val cfg = coll.config
    val isMine = g.ownerId == meId
    val look = coll.look(g.nftModel, g.nftBackdrop, g.nftPattern)
    val owner = accounts.firstOrNull { it.id == g.ownerId }

    // Upgrade state (iOS GiftUpgradeViewModel): 0 idle, 1 model, 2 backdrop, 3 symbol, 4 committing
    var phase by remember(giftId) { mutableIntStateOf(0) }
    var compact by remember(giftId) { mutableStateOf(false) }
    var shownModel by remember(giftId) { mutableStateOf<NftModel?>(null) }
    var shownBackdrop by remember(giftId) { mutableStateOf<NftBackdrop?>(null) }
    var shownPattern by remember(giftId) { mutableStateOf<NftPattern?>(null) }
    var stopped by remember(giftId) { mutableIntStateOf(0) } // 1 model, 2 + backdrop, 3 + symbol
    var fadeMs by remember(giftId) { mutableIntStateOf(300) }
    var menu by remember { mutableStateOf(false) }
    var transferMenu by remember { mutableStateOf(false) }
    var confirmSell by remember { mutableStateOf(false) }
    val upgrading = phase in 1..4 && look == null

    val modelFile = when {
        upgrading -> shownModel?.file ?: coll.originalFile
        look != null -> look.model.file
        else -> coll.originalFile
    }
    val backdrop = if (upgrading) shownBackdrop else look?.backdrop
    val pattern = if (upgrading) shownPattern else look?.pattern
    val plain = backdrop == null
    val titleColor = if (plain) p.text else Color.White
    val subColor = backdrop?.text ?: p.muted

    val strNotEnough = tr("not_enough_stars")
    val strUpgraded = tr("gift_upgraded")
    val strNeedUpgrade = tr("gift_wear_need_upgrade")
    val strTransferred = tr("gift_transferred")
    val strNobody = tr("gift_transfer_nobody")
    val strSoldFmt = tr("gift_sold")
    val lang = st.language

    fun tick(last: Boolean) {
        if (!st.haptics) return
        haptic.performHapticFeedback(if (last) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    }

    fun startUpgrade() {
        if (phase != 0) return
        scope.launch {
            if (!c.gifts.canPay(meId, Nft.UPGRADE_PRICE)) { toast.show(strNotEnough); return@launch }
            // All heavy work before the animation: roll the result and decode every frame we will show.
            val result = withContext(Dispatchers.Default) { coll.roll() } ?: return@launch
            withContext(Dispatchers.IO) { Nft.prewarm(coll, 256) }
            compact = true
            phase = 1
            delay(320)
            for ((i, ms) in intervals(12, 0.22, 0.85).withIndex()) {
                val last = i == 11
                fadeMs = fadeFor(ms)
                shownModel = if (last) result.model else coll.randomModel(shownModel?.name)
                tick(last); delay(ms)
            }
            stopped = 1
            phase = 2
            for ((i, ms) in intervals(16, 0.12, 0.6).withIndex()) {
                val last = i == 15
                fadeMs = fadeFor(ms)
                shownBackdrop = if (last) result.backdrop else coll.randomBackdrop(shownBackdrop?.name)
                tick(last); delay(ms)
            }
            stopped = 2
            phase = 3
            for ((i, ms) in intervals(16, 0.12, 0.6).withIndex()) {
                val last = i == 15
                fadeMs = fadeFor(ms)
                shownPattern = if (last) result.pattern else coll.randomPattern(shownPattern?.name)
                tick(last); delay(ms)
            }
            stopped = 3
            phase = 4
            val err = c.gifts.upgrade(g.id, meId, result, cfg)
            if (err != null) {
                toast.show(L10n.t(err, lang)); phase = 0; stopped = 0; compact = false; return@launch
            }
            onFire(listOf(result.backdrop.center, result.backdrop.edge, result.backdrop.pattern, result.backdrop.text, Color.White, p.accent))
            toast.show(strUpgraded)
            delay(700)
            fadeMs = 300
            compact = false
            phase = 0
        }
    }

    val screenH = LocalConfiguration.current.screenHeightDp.dp
    Column(
        Modifier.navigationBarsPadding().padding(start = 10.dp, end = 10.dp, bottom = 8.dp).statusBarsPadding()
            .fillMaxWidth().heightIn(max = screenH)
            .shadow(24.dp, RoundedCornerShape(38.dp), clip = false)
            .clip(RoundedCornerShape(38.dp)).background(p.bg)
            .clickable(remember { MutableInteractionSource() }, null) {}
            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = 320f))
            .verticalScroll(rememberScrollState()),
    ) {
        // Hero
        Box(Modifier.fillMaxWidth().height(if (compact) 260.dp else 300.dp).background(if (plain) p.surface else Color.Transparent)) {
            NftArt(coll, modelFile, backdrop, pattern, Modifier.fillMaxSize(), animated = !upgrading, modelScale = 0.5f,
                centerY = 0.42f, fadeMs = fadeMs)
            Box(Modifier.padding(14.dp).size(36.dp).pressable(onClick = onClose).glass(CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, tr("close"), tint = titleColor, modifier = Modifier.size(20.dp))
            }
            if (isMine && !upgrading) {
                Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                    Box(Modifier.size(36.dp).pressable { menu = true }.glass(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.MoreHoriz, tr("more"), tint = titleColor, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(16.dp), containerColor = p.surface) {
                        DropdownMenuItem(text = { Text(tr(if (g.isPinned) "unpin_from_profile" else "pin_to_profile"), style = rob(15f), color = p.text) },
                            onClick = { menu = false; scope.launch { c.gifts.togglePin(g)?.let { toast.show(L10n.t(it, st.language)) } } })
                        DropdownMenuItem(text = { Text(tr(if (g.hidden) "gift_show" else "gift_hide"), style = rob(15f), color = p.text) },
                            onClick = { menu = false; scope.launch { c.gifts.toggleHidden(g) } })
                        if (g.nftNumber != null) DropdownMenuItem(text = { Text(tr("gift_copy_name"), style = rob(15f), color = p.text) },
                            onClick = { menu = false; clipboard.setText(AnnotatedString("${coll.giftName} #${g.nftNumber}")) })
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(coll.giftName + (g.nftNumber?.let { " #$it" } ?: ""), style = rob(24f, FontWeight.Bold), color = titleColor,
                    textAlign = TextAlign.Center, maxLines = 1)
                val subtitle = when {
                    upgrading -> shownModel?.name ?: tr("nft_upgrading")
                    look != null -> look.model.name
                    else -> tr("nft_collectible")
                }
                Drum(subtitle, rob(15f, FontWeight.Medium), subColor, 22.dp, durationMs = fadeMs.coerceAtMost(320),
                    alignment = Alignment.Center)
            }
        }

        // Actions: Transfer / Wear / Sell
        AnimatedVisibility(!compact && isMine, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    ActionButton(Icons.Rounded.Send, tr("gift_transfer")) {
                        if (accounts.none { it.id != meId }) toast.show(strNobody) else transferMenu = true
                    }
                    DropdownMenu(transferMenu, { transferMenu = false }, shape = RoundedCornerShape(16.dp), containerColor = p.surface) {
                        accounts.filter { it.id != meId }.forEach { a ->
                            DropdownMenuItem(text = { Text(a.name, style = rob(15f), color = p.text) }, leadingIcon = { Avatar(a.name, 28.dp, photo = a.avatarPath) },
                                onClick = { transferMenu = false; scope.launch { c.gifts.transfer(g, a); toast.show(strTransferred); onClose() } })
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    ActionButton(Icons.Rounded.WorkspacePremium, tr(if (g.worn) "gift_take_off" else "gift_wear")) {
                        if (!g.isNft) toast.show(strNeedUpgrade) else scope.launch { c.gifts.toggleWorn(g) }
                    }
                }
                Box(Modifier.weight(1f)) { ActionButton(Icons.Rounded.LocalOffer, tr("gift_sell")) { confirmSell = true } }
            }
        }

        // Info table
        Column(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.card).padding(vertical = 4.dp)) {
            AnimatedVisibility(!compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    InfoRow(tr("nft_owner")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(owner?.name ?: g.nftOwnerName ?: "", 26.dp, photo = owner?.avatarPath)
                            Spacer(Modifier.width(8.dp))
                            Text(owner?.name ?: g.nftOwnerName ?: "", style = rob(15f, FontWeight.Medium), color = p.accent, maxLines = 1)
                        }
                    }
                    RowDivider()
                }
            }
            val random = tr("nft_random")
            InfoRow(tr("nft_model")) {
                SlotValue(if (upgrading) shownModel?.name ?: random else look?.model?.name ?: random,
                    if (upgrading) (if (stopped >= 1) shownModel?.rarity else null) else look?.model?.rarity, fadeMs)
            }
            RowDivider()
            InfoRow(tr("nft_symbol")) {
                SlotValue(if (upgrading) shownPattern?.name ?: random else look?.pattern?.name ?: random,
                    if (upgrading) (if (stopped >= 3) shownPattern?.rarity else null) else look?.pattern?.rarity, fadeMs)
            }
            RowDivider()
            InfoRow(tr("nft_backdrop")) {
                SlotValue(if (upgrading) shownBackdrop?.name ?: random else look?.backdrop?.name ?: random,
                    if (upgrading) (if (stopped >= 2) shownBackdrop?.rarity else null) else look?.backdrop?.rarity, fadeMs)
            }
            AnimatedVisibility(!compact, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    RowDivider()
                    val sold = c.gifts.sold(cfg.catalogId)
                    InfoRow(tr("nft_availability")) {
                        Text(if (g.isNft) String.format(tr("nft_issued_fmt"), Nft.grouped(g.nftIssued ?: 0), Nft.grouped(g.nftTotal ?: cfg.supply))
                        else String.format(tr("nft_issued_fmt"), Nft.grouped(sold), Nft.grouped(cfg.limit)),
                            style = rob(15f, FontWeight.Medium), color = p.text)
                    }
                }
            }
            RowDivider()
            InfoRow(tr("nft_value")) { StarPrice(g.nftValueStars ?: cfg.price, size = 15f) }
        }

        AnimatedVisibility(!compact && isMine, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Text(tr(if (g.hidden) "gift_hidden_in_profile" else "gift_visible_in_profile"), style = rob(13f), color = p.muted)
                Spacer(Modifier.width(6.dp))
                Text(tr(if (g.hidden) "gift_show" else "gift_hide"), style = rob(13f, FontWeight.Medium), color = p.accent,
                    modifier = Modifier.pressable { scope.launch { c.gifts.toggleHidden(g) } }.padding(horizontal = 6.dp, vertical = 4.dp))
            }
        }

        // Around the avatar only by choice: pinning puts the gift on the profile orbit.
        AnimatedVisibility(!compact && isMine && !g.hidden, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp).fillMaxWidth().height(46.dp)
                .pressable { scope.launch { c.gifts.togglePin(g)?.let { toast.show(L10n.t(it, st.language)) } } }
                .solid(RoundedCornerShape(16.dp), p.card), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PushPin, null, tint = p.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(if (g.isPinned) "unpin_from_profile" else "pin_to_profile"), style = rob(15f, FontWeight.Medium), color = p.accent)
                }
            }
        }

        AnimatedVisibility(!compact && isMine && !g.isNft, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp).fillMaxWidth().height(52.dp)
                .pressable(onClick = ::startUpgrade).background(p.accent, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                Text(String.format(tr("nft_upgrade_for"), Nft.UPGRADE_PRICE), style = rob(16f, FontWeight.Medium), color = Color.White)
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmSell) {
        val price = c.gifts.sellPrice(g)
        AlertDialog(
            onDismissRequest = { confirmSell = false }, containerColor = p.surface,
            title = { Text(String.format(tr("gift_sell_confirm"), price), style = rob(17f, FontWeight.Medium), color = p.text) },
            confirmButton = { TextButton({
                confirmSell = false
                scope.launch { val stars = c.gifts.sell(g, meId); toast.show(String.format(strSoldFmt, stars)); onClose() }
            }) { Text(tr("gift_sell"), color = p.danger, style = rob(15f, FontWeight.Medium)) } },
            dismissButton = { TextButton({ confirmSell = false }) { Text(tr("cancel"), color = p.accent, style = rob(15f)) } },
        )
    }
}

@Composable
private fun ActionButton(icon: ImageVector, title: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().height(62.dp).pressable(onClick = onClick).solid(RoundedCornerShape(16.dp), p.card),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = p.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(title, style = rob(13f, FontWeight.Medium), color = p.text, maxLines = 1)
    }
}

@Composable
private fun InfoRow(label: String, value: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = rob(15f), color = p.muted, modifier = Modifier.width(110.dp))
        Box(Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = LocalPalette.current.border.copy(alpha = 0.6f))

/** Drum value + rarity badge that appears only once the value has stopped. */
@Composable
private fun SlotValue(text: String, rarity: Int?, fadeMs: Int) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Drum(text, rob(15f, FontWeight.Medium), p.text, 22.dp, Modifier.weight(1f), durationMs = fadeMs.coerceAtMost(320))
        var lastRarity by remember { mutableStateOf(rarity) }
        if (rarity != null) lastRarity = rarity
        val shown by androidx.compose.animation.core.animateFloatAsState(if (rarity != null) 1f else 0f,
            spring(dampingRatio = 0.6f, stiffness = 500f), label = "rarity")
        Box(Modifier.width(56.dp), contentAlignment = Alignment.CenterEnd) {
            if (lastRarity != null) {
                Text(lastRarity?.let { Nft.rarity(it) } ?: "", style = rob(12f, FontWeight.Medium), color = p.accent,
                    modifier = Modifier.graphicsLayer { alpha = shown; scaleX = 0.6f + 0.4f * shown; scaleY = 0.6f + 0.4f * shown }
                        .background(p.accent.copy(alpha = 0.15f), CircleShape).padding(horizontal = 9.dp, vertical = 3.dp))
            }
        }
    }
}

@Suppress("unused") private val keepIcon = Icons.Rounded.Redeem
