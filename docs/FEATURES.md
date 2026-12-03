# iCall 27 — Feature Overview

iCall 27 is a Kotlin & Jetpack Compose Material 3 phone, contacts, and call-screening experience designed with an iOS 27 Liquid Glass visual language.

## Core Modules

### 1. Tactile Liquid Glass Design System
- **Adaptive Pure Black OLED & Soft Light Canvases** (`#000000` / `#F2F2F7`) with 3-orb radial backdrop glow (`LiquidBackdrop`), 30dp `LiquidGlassCard` specular borders, and a floating 70dp pill navigation bar (`LiquidFloatingNavBar`).
- **Spring / Jelly Press Feedback** (`0.92f` scale, `0.45f` damping) with automatic reduced-motion fallback when OS animator scale is `0`.
- **Theme & Personalization**: System / Light / Dark modes, 6 iOS accent swatches, glass specular intensity slider, Liquid vs. Monochrome icon styles, and Blurred Poster vs. Pure Glass call screens.

### 2. Smart Dialer Keypad
- Hero auto-shrinking phone number readout (`libphonenumber` formatting, region selector, paste chip, and *Add to Contacts* link).
- 82dp frosted glass keys with DTMF tones, light/heavy haptics, long-press `0` -> `+`, long-press `1` -> Voicemail, and long-press `2..9` -> Speed Dial.
- Instant T9 name & number smart suggestions, Dual-SIM selector capsule, USSD/MMI handler (`*#06#`, etc.), and inline spam-risk pill.

### 3. Native Telecom In-Call Experience (`InCallService` & `InCallActivity`)
- Full-bleed blurred contact poster with lock-screen support (`showWhenLocked`, `turnScreenOn`), ringing avatar pulse, and live call timer.
- 3x2 glass control grid (Mute, Keypad, Speaker/Audio Route picker, Add Call, Hold/Swap/Merge, Contacts) plus RTT request and Bluetooth/Speaker/Earpiece endpoint routing (guarded for API 24–33 and API 34+ `CallEndpoint`).
- **Dynamic Island Mini-Call Pill** overlay when minimizing an active call back into the app.
- Incoming call Answer/Decline controls with customizable Quick Reply SMS chips and Remind Me callback scheduling (`WorkManager`).
- Automatic stale-call cleanup and immediate notification cancellation on disconnect.

### 4. Contacts, Recents & Favorites
- **Contacts**: Collapsing Large Title, glass search capsule, **My Card**, sticky A–Z section headers + right-edge drag A–Z index, group filters, swipe-right to call / swipe-left to message, duplicate scanner & merge sheet, and 30-day Recently Deleted trash recovery.
- **Contact Editor**: Android Photo Picker avatar selection, multiple phones/emails, company, birthday, notes, per-contact SIM, custom ringtone, speed dial digit (2–9), and group tags.
- **Recents**: Consecutive call grouping, filters (`All`, `Missed`, `Spam`, `Blocked`, `Unknown`, `SIM 1`, `SIM 2`), batch multi-select delete, call statistics, Visual Voicemail viewer (`VoicemailContract` when supported by carrier/role), CSV/JSON export, and AI note summarization.
- **Favorites**: 2-column glass grid with drag/button reorder mode, per-favorite action sheet (Call / Video / Message / Info / Remove), and Home-Screen Favorites AppWidget.

### 5. Call Screening, Security & System Integration
- Real-time `ICallScreeningService` with exact & wildcard (`140*`) block rules, Favorites-Only quiet mode, unknown caller silencing, and offline heuristic / opt-in Gemini (`Firebase AI Logic`) spam analysis.
- Quick Settings Tile (`Call Screening`), Home-screen launcher shortcuts (`Keypad`, `Favorites`, `Last Called`), and multi-language resources (`en`, `es`, `fr`, `ar`, `hi`).
