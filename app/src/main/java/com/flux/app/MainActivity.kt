package com.flux.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.flux.app.data.SessionState
import com.flux.app.ui.LocalSettings
import com.flux.app.ui.LocalToast
import com.flux.app.ui.ToastHost
import com.flux.app.ui.ToastState
import com.flux.app.ui.auth.AuthScreen
import com.flux.app.ui.chat.ChatScreen
import com.flux.app.ui.home.HomeScreen
import com.flux.app.ui.settings.AppearanceScreen
import com.flux.app.ui.settings.EditProfileScreen
import com.flux.app.ui.settings.LanguageScreen
import com.flux.app.ui.theme.AppearanceMode
import com.flux.app.ui.theme.LocalPalette
import com.flux.app.ui.theme.Palette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { FluxRoot(this) }
    }
}

@Composable
private fun FluxRoot(activity: ComponentActivity) {
    val c = FluxApplication.container
    val settings by c.settings.state.collectAsStateWithLifecycle()
    val session by c.session.state.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val loggedIn = session is SessionState.LoggedIn
    val dark = loggedIn && when (settings.appearance) {
        AppearanceMode.System -> systemDark
        AppearanceMode.Light -> false
        AppearanceMode.Dark -> true
    }
    val palette = remember(dark, settings.accent, settings.wallpaper) { Palette.make(dark, settings.accent, settings.wallpaper) }
    val toast = remember { ToastState() }

    // Light status-bar icons on dark backgrounds and on the blue auth gradient.
    LaunchedEffect(dark, loggedIn) {
        val lightIcons = loggedIn && !dark
        val style = if (lightIcons) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    CompositionLocalProvider(LocalPalette provides palette, LocalSettings provides settings, LocalToast provides toast) {
        val scheme = if (dark) darkColorScheme(primary = palette.accent, background = palette.bg, surface = palette.surface)
        else lightColorScheme(primary = palette.accent, background = palette.bg, surface = palette.surface)
        MaterialTheme(colorScheme = scheme) {
            Box(Modifier.fillMaxSize().background(palette.bg)) {
                when (val s = session) {
                    SessionState.Loading -> Unit
                    SessionState.LoggedOut -> AuthScreen()
                    is SessionState.LoggedIn -> MainNav(s.accountId)
                }
                ToastHost(toast)
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") palette.bg.toArgb()
}

@Composable
private fun MainNav(meId: String) {
    val c = FluxApplication.container
    val nav = rememberNavController()
    val chats by remember(meId) { c.chats.chats(meId) }.collectAsState(initial = emptyList())
    val archived = LocalSettings.current.archivedChats
    val unread = chats.count { it.unread > 0 && !it.isMuted && it.id !in archived }
    val giftCard = remember { com.flux.app.ui.gifts.GiftCardController() }
    CompositionLocalProvider(com.flux.app.ui.gifts.LocalGiftCard provides giftCard) {
    Box(Modifier.fillMaxSize()) {
    NavHost(
        nav, startDestination = "home",
        enterTransition = { slideInHorizontally(tween(320)) { it } + fadeIn(tween(200)) },
        exitTransition = { slideOutHorizontally(tween(320)) { -it / 4 } + fadeOut(tween(320)) },
        popEnterTransition = { slideInHorizontally(tween(320)) { -it / 4 } + fadeIn(tween(200)) },
        popExitTransition = { slideOutHorizontally(tween(320)) { it } },
    ) {
        composable("home") {
            HomeScreen(meId, unread,
                onOpenChat = { nav.navigate("chat/$it") },
                onNewChat = { nav.navigate(it) },
                onOpen = { nav.navigate(it) })
        }
        composable("chat/{id}") { entry ->
            ChatScreen(meId, entry.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() },
                onSendGift = { nav.navigate("gifts/$it") },
                onOpenUser = { nav.navigate("user/$it") }, onOpenGroup = { nav.navigate("group/$it") })
        }
        composable("user/{id}") { entry ->
            com.flux.app.ui.home.UserProfileScreen(meId, entry.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() },
                onOpenChat = { id ->
                    // Coming from that chat: just go back to it instead of stacking a second copy.
                    val prev = nav.previousBackStackEntry
                    if (prev?.destination?.route == "chat/{id}" && prev.arguments?.getString("id") == id) nav.popBackStack()
                    else nav.navigate("chat/$id") { popUpTo("home") }
                },
                onSendGift = { nav.navigate("gifts/$it") })
        }
        composable("group/{id}") { entry ->
            com.flux.app.ui.home.GroupProfileScreen(meId, entry.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() },
                onOpenUser = { nav.navigate("user/$it") }, onClosedChat = { nav.popBackStack("home", inclusive = false) })
        }
        composable("people") {
            com.flux.app.ui.home.PeopleScreen(meId, onBack = { nav.popBackStack() }, onOpenChat = { id ->
                nav.navigate("chat/$id") { popUpTo("home") }
            })
        }
        composable("newcontact") {
            com.flux.app.ui.home.NewContactScreen(meId, onBack = { nav.popBackStack() }, onOpenChat = { id ->
                nav.navigate("chat/$id") { popUpTo("home") } })
        }
        composable("newgroup") {
            com.flux.app.ui.home.CreateGroupScreen(meId, "group", onBack = { nav.popBackStack() }, onOpenChat = { id ->
                nav.navigate("chat/$id") { popUpTo("home") } })
        }
        composable("newchannel") {
            com.flux.app.ui.home.CreateGroupScreen(meId, "channel", onBack = { nav.popBackStack() }, onOpenChat = { id ->
                nav.navigate("chat/$id") { popUpTo("home") } })
        }
        composable("section/{name}") { entry ->
            com.flux.app.ui.settings.SectionScreen(entry.arguments?.getString("name") ?: "", meId, onBack = { nav.popBackStack() })
        }
        composable("stars") { com.flux.app.ui.settings.StarsScreen(meId, onBack = { nav.popBackStack() }) }
        composable("plus") { com.flux.app.ui.settings.PlusScreen(meId, onBack = { nav.popBackStack() }) }
        composable("myprofile") {
            com.flux.app.ui.settings.MyProfileScreen(meId, onBack = { nav.popBackStack() }, onEdit = { nav.navigate("profile") },
                onSendGift = { nav.navigate("gifts") })
        }
        composable("appearance") { AppearanceScreen(onBack = { nav.popBackStack() }) }
        composable("language") { LanguageScreen(onBack = { nav.popBackStack() }) }
        composable("profile") { EditProfileScreen(meId, onBack = { nav.popBackStack() }) }
        composable("gifts") { com.flux.app.ui.gifts.GiftShopScreen(meId, null, onBack = { nav.popBackStack() }) }
        composable("gifts/{to}") { entry ->
            com.flux.app.ui.gifts.GiftShopScreen(meId, entry.arguments?.getString("to"), onBack = { nav.popBackStack() })
        }
    }
    com.flux.app.ui.gifts.GiftCardHost(meId, giftCard)
    }
    }
}
