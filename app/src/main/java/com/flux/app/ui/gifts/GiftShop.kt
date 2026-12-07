package com.flux.app.ui.gifts

import android.util.Log
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flux.app.FluxApplication
import com.flux.app.gifts.Nft
import com.flux.app.gifts.NftConfig
import com.flux.app.ui.L10n
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.components.Avatar
import com.flux.app.ui.components.FluxField
import com.flux.app.ui.components.pressable
import com.flux.app.ui.components.solid
import com.flux.app.ui.home.PrimaryButton
import com.flux.app.ui.settings.SubHeader
import com.flux.app.ui.theme.Brand
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.hex
import com.flux.app.ui.theme.rob
import com.flux.app.ui.tr
import kotlinx.coroutines.launch

@Composable
fun StarPrice(value: Int, color: Color = Brand.gold, textColor: Color = LocalPalette.current.text, size: Float = 13f) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, null, tint = color, modifier = Modifier.size((size + 2).dp))
        Spacer(Modifier.width(3.dp))
        Text(Nft.grouped(value), style = rob(size, FontWeight.Bold), color = textColor)
    }
}

/** iOS GiftShopView: collection chips, cards with star price and limit, collection showcase, send sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftShopScreen(meId: String, presetRecipient: String?, onBack: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var selling by remember { mutableStateOf<NftConfig?>(null) }
    var soldTick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { Log.i("FluxGifts", "shop opened: ${Nft.stats().lineSequence().first()}") }
    val shown = if (filter == null) Nft.configs else Nft.configs.filter { it.catalogId == filter }
    val collection = filter?.let { Nft.collection(it) }

    Column(Modifier.fillMaxSize().background(p.bg)) {
        SubHeader(tr("send_gift"), onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("stars_balance"), style = rob(14f), color = p.muted, modifier = Modifier.weight(1f))
            StarPrice(me?.stars ?: 0, size = 15f)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip(tr("gifts_all"), filter == null) { filter = null } }
            items(Nft.configs, key = { it.catalogId }) { cfg -> Chip(cfg.title, filter == cfg.catalogId) { filter = cfg.catalogId } }
        }
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.catalogId }) { cfg ->
                @Suppress("UNUSED_EXPRESSION") soldTick
                GiftShopCard(cfg) { selling = cfg }
            }
            if (collection != null) {
                item(span = { GridItemSpan(3) }, key = "showcase") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(tr("gift_collection_models"), style = rob(16f, FontWeight.Bold), color = p.text)
                        Text(String.format(tr("gift_collection_counts"), collection.models.size, collection.backdrops.size, collection.patterns.size),
                            style = rob(13f), color = p.muted)
                        Nft.error(collection.config.catalogId)?.let { Text(it, style = rob(12f), color = p.danger) }
                    }
                }
                items(collection.models, key = { "m" + it.file }) { m ->
                    Column(Modifier.clip(RoundedCornerShape(14.dp)).background(p.card).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ModelImage(collection, m.file, Modifier.size(64.dp), px = 128)
                        Text(m.name, style = rob(11f, FontWeight.Medium), color = p.text, maxLines = 1)
                        Text(Nft.rarity(m.rarity), style = rob(10f), color = p.accent)
                    }
                }
            }
        }
    }

    val cfg = selling
    if (cfg != null) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { selling = null }, sheetState = state, containerColor = p.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            SendGiftSheet(meId, cfg, presetRecipient) { selling = null; soldTick++ }
        }
    }
}

@Composable
private fun Chip(text: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.height(34.dp).pressable(onClick = onClick).solid(CircleShape, if (active) p.accent else p.card, stroke = !active)
        .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, style = rob(13f, FontWeight.Medium), color = if (active) Color.White else p.text)
    }
}

@Composable
private fun GiftShopCard(cfg: NftConfig, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = Nft.collection(cfg.catalogId)
    val remaining = FluxApplication.container.gifts.remaining(cfg)
    Column(
        Modifier.pressable(scaleTo = 0.96f, onClick = onClick).clip(RoundedCornerShape(16.dp)).background(p.card)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
            if (c != null && !c.isEmpty) ModelImage(c, c.originalFile, Modifier.size(76.dp), px = 192)
            else Text("!", style = rob(24f, FontWeight.Bold), color = p.danger)
        }
        Spacer(Modifier.height(6.dp))
        Text(cfg.title, style = rob(13f, FontWeight.Medium), color = p.text, maxLines = 1, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.background(Brand.gold.copy(alpha = 0.16f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
            StarPrice(cfg.price, size = 12f)
        }
        Spacer(Modifier.height(4.dp))
        Text(if (remaining <= 0) tr("gift_sold_out") else "$remaining/${cfg.limit}", style = rob(11f),
            color = if (remaining <= 0) p.danger else p.muted)
    }
}

@Composable
private fun SendGiftSheet(meId: String, cfg: NftConfig, presetRecipient: String?, onDone: () -> Unit) {
    val c = FluxApplication.container
    val p = LocalPalette.current
    val toast = LocalToast.current
    val lang = LocalSettings.current.language
    val accounts by remember { c.session.allAccounts() }.collectAsState(initial = emptyList())
    val me by remember(meId) { c.session.account(meId) }.collectAsState(initial = null)
    var recipient by remember { mutableStateOf(presetRecipient ?: meId) }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val coll = Nft.collection(cfg.catalogId)
    val sent = tr("gift_sent")
    val ordered = accounts.sortedBy { if (it.id == meId) 0 else 1 }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (coll != null) AnimatedModel(coll, coll.originalFile, Modifier.size(140.dp))
        Text(cfg.title, style = rob(22f, FontWeight.Bold), color = p.text)
        Text(String.format(tr("gift_collection_counts"), coll?.models?.size ?: 0, coll?.backdrops?.size ?: 0, coll?.patterns?.size ?: 0),
            style = rob(13f), color = p.muted)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            items(ordered, key = { it.id }) { a ->
                val active = a.id == recipient
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).pressable { recipient = a.id }) {
                    Box(Modifier.size(56.dp).border(if (active) 2.5.dp else 0.dp, if (active) p.accent else Color.Transparent, CircleShape)
                        .padding(4.dp)) { Avatar(a.name, 48.dp, photo = a.avatarPath) }
                    Text(if (a.id == meId) tr("saved_messages").take(10) else a.name, style = rob(11f), color = if (active) p.accent else p.text, maxLines = 1)
                }
            }
        }
        FluxField(note, { note = it }, tr("gift_note"), p.text, p.muted, p.card, p.border, p.accent)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("stars_balance"), style = rob(13f), color = p.muted, modifier = Modifier.weight(1f))
            StarPrice(me?.stars ?: 0)
        }
        PrimaryButton(String.format(tr("send_for_stars"), cfg.price)) {
            val to = accounts.firstOrNull { it.id == recipient } ?: return@PrimaryButton
            scope.launch {
                val err = c.gifts.send(cfg, meId, to, note)
                if (err == null) { toast.show(sent); onDone() } else toast.show(L10n.t(err, lang))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    @Suppress("UNUSED_EXPRESSION") hex(0)
}
