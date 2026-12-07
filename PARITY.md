# Flux iOS -> Android parity

Source of truth: the iOS project (`Flux/`, SwiftUI). Android: `app/` (Kotlin + Jetpack Compose).
Status: DONE = ported, PARTIAL = ported with gaps (noted), TODO = not yet ported.

## Auth and session
| iOS | Android | Status |
|---|---|---|
| AuthView: sign in / sign up, local accounts | AuthScreen: email -> password; sign up -> 5-digit test code (resend, auto-verify) | DONE |
| PasswordHasher (PBKDF2) + Keychain | PasswordHasher (PBKDF2-SHA256 100k) + Android Keystore AES-GCM | DONE |
| SessionStore: session kept between launches | SessionRepo (DataStore) | DONE |
| Delete account | EditProfileScreen: chats, messages, media, gifts, photo, password | DONE |
| Change password | EditProfileScreen (current + new, PBKDF2 re-hash) | DONE |
| Avatar photo upload | Photo picker -> 512 px JPEG in filesDir/avatars, remove photo; shown in chat list, chats, tab bar, settings, profile, pickers | DONE |

## Navigation
| iOS | Android | Status |
|---|---|---|
| Floating glass tab bar (Chats, Settings) + compose button | Floating glass tab bar (Chats, Contacts, Settings, Profile) + compose button, Haze blur on API 31+ | DONE |
| Glass compose menu (new contact / group / channel) | Compose dropdown | DONE |
| Push transitions, swipe back | Navigation Compose slide transitions, predictive back enabled | DONE |

## Chat list
| iOS | Android | Status |
|---|---|---|
| Header, search, folder chips with unread counts | ChatListScreen | DONE |
| Rows: avatar, title, last message, time, unread badge, pin, mute | ChatRow | DONE |
| Swipes: pin, read/unread (left); delete, archive, mute (right) | SwipeRow: revealed buttons on both sides, long swipe runs the first one | DONE |
| Archive (separate list) | Archive row + archived list, header button, IDs in DataStore (chats.archived) | DONE |
| Saved Messages | Saved chat created at sign up | DONE |
| Global search of local accounts | People section in search | DONE |
| New contact / group / channel sheets | NewContactScreen, CreateGroupScreen; a channel requires a public @username (3-32, latin / digits / _), the link `flux.app/@name` is generated and shown in the channel profile | DONE |

## Chat
| iOS | Android | Status |
|---|---|---|
| Header: back with unread count, name + status, avatar | Solid capsules | DONE |
| Header menu: info, search, call, mute, clear history | Avatar menu + confirm dialog | DONE |
| ChatInfoSheet | ModalBottomSheet: profile, notifications, send gift, clear history, delete chat | DONE |
| (Android only) Profile of another person | UserProfileScreen: photo + their pinned gifts, @username (copy), bio, member since, Message / Send a gift / Mute, visible gifts | DONE |
| (Android only) Group / channel profile | GroupProfileScreen: title, count, description, mute, clear history, member list (opens profiles), delete | DONE |
| Bubbles with tail, grouping, time + ticks inside, reply quote | Bubble + BubbleShape | DONE |
| Sender names in groups | Bubble(showSender) | DONE |
| Day pills, conversation-start pill | Translucent pills | DONE |
| Wallpaper: drifting gradient spots + muted pattern | ChatWallpaper | DONE |
| Input: attach, field with emoji toggle, mic -> send morph | Solid input bar | DONE |
| Emoji panel | EmojiPanel grid | DONE |
| Context menu: reply, copy, share, delete; swipe left to reply | DropdownMenu + drag | DONE |
| Photo / file attachments, file export | Photo picker (up to 10, 1600 px) and document picker; files in filesDir/media; open / share via FileProvider | DONE |
| Voice messages (record, play) | MediaRecorder AAC .m4a, recording row; shared MediaPlayer with waveform progress | DONE |
| Gift messages (GiftBubble) | Gift card in chat: regular gift (model, "Gift for <name>", note, View) and NFT card (backdrop gradient + pattern, "Title #number", Model / Symbol / Backdrop rows, ribbon, View); service line "You sent a gift worth N stars" / "You transferred the gift to a new owner — Name" | DONE |
| Message search in chat | Header search filters text and file names | DONE |

## Settings
| iOS section | Android | Status |
|---|---|---|
| Header: avatar with gift orbit, name, username, stars | Telegram-style header: avatar + camera badge, name, username, stars pill, QR / search / menu | PARTIAL: gift orbit TODO (with gifts) |
| My profile | MyProfileScreen (also Profile tab) | PARTIAL: gift orbit + grid TODO |
| Edit profile | EditProfileScreen | DONE |
| Notifications (4 toggles) | SectionScreen("notifications") | DONE |
| Privacy (4 pickers + local note) | SectionScreen("privacy") | DONE |
| Appearance (mode, accent, wallpaper, motion, text size, radius, reset, live preview) | AppearanceScreen | DONE |
| Language | LanguageScreen | DONE |
| Folders | SectionScreen("folders") | DONE |
| Power saving | SectionScreen("power") | DONE |
| Storage (counts, clear cache) | SectionScreen("storage") | DONE |
| Devices | SectionScreen("devices") | DONE |
| Advanced (reset settings, data notes) | SectionScreen("advanced") | DONE |
| Stars (balance, top up) | StarsScreen | DONE |
| Flux+ | PlusScreen | DONE |
| Gifts / Send a gift | - | TODO (next stage) |
| Settings search | Search in top bar | DONE |
| Log out | Help card + menu | DONE |

## NFT gifts
| iOS | Android | Status |
|---|---|---|
| Gift shop: collection chips, cards with star price and limits | GiftShopScreen (chips, 3-column lazy grid, static cached previews, collection showcase) | DONE |
| Buy / send gift, star balance | SendGiftSheet + GiftRepo.send (stars, limit, serial, chat message) | DONE |
| Unupgraded gift: transparent model, no backdrop | GiftTile / GiftOrbit | DONE |
| Floating gift card (hero, title + number, Transfer / Wear / Sell, table with rarity badges, visibility row, upgrade button) | GiftCardHost / GiftCard | DONE |
| Upgrade: compact card, model / backdrop / symbol roulette (12 / 16 / 16 steps, iOS intervals), drum values, rarity after stop | GiftCard.startUpgrade + Drum + SlotValue | DONE |
| One salvo of fireworks, full screen, not blocking touches | FireworksLayer | DONE |
| Random result by rarity, number + value saved | NftCollection.roll + GiftRepo.upgrade (Room) | DONE |
| Profile orbit (fixed slots, max 8, bob <= 3 dp), gift grid | GiftOrbit + GiftGrid; only gifts the owner pinned ("Pin to profile") go around the avatar | DONE (differs from iOS, which falls back to all NFTs) |
| Transfer, wear, sell, pin, hide, copy name | GiftCard menu and actions | DONE |
| Convert to stars (unupgraded) | Sell gives 85% of price, as iOS sellPrice | DONE |
| Gift bubble in chat | GiftMessage card (regular / NFT) + SystemChip | DONE |
| Assets: NFT packs + Plush Pepe | Gradle copyGiftAssets + verifyGiftAssets -> assets/gifts | DONE |

## Design
| Item | Status |
|---|---|
| Roboto fonts, iOS palette tokens (dark + light, 7 accents, 6 wallpapers) | DONE |
| Solid surfaces with thin borders; glass only on tab bar and top round buttons | DONE |
| No rectangular ripple: press = scale in the control's own shape | DONE |
| Repo layout: iOS project moved to `ios/` | TODO |

## Cloud sync (Android only, not in iOS)
| Item | Status |
|---|---|
| Firebase Auth (same email + password as the app), account linking on sign-in | DONE |
| Firestore sync: chats, messages, read ticks, drafts, pin / mute, profile, gifts | DONE — see [FIREBASE.md](FIREBASE.md); inactive without `app/google-services.json` |
| Media in Firebase Storage, avatar sync | TODO (Storage not connected yet) |
| Push notifications (FCM) | TODO |
