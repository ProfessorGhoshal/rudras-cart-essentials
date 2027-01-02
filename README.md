\# Rudra's Cart Essentials

A **100% client-side 24-module Fabric 26.3 TNT minecart PvP utility & QoL suite**, bundled into **one single Jar-in-Jar release** (`rudras-cart-essentials-1.2.0.jar`).

> **Disclaimer:** Designed for singleplayer practice drills and private/friendly TNT minecart PvP matches. Always check server rules before using client-side combat utilities on public servers.

---

## Requirements & Installation
- **Minecraft:** `26.3` (Java `25`)
- **Mod Loader:** Fabric Loader (`>=0.19.5`)
- **Required Dependency:** **Fabric API** (`0.165.2+26.3` or matching 26.3 build)
- **Optional:** ModMenu (shows the embedded bundle icon & opens **Rudy's Cart Config**)

Drop `rudras-cart-essentials-1.2.0.jar` and `Fabric API` into your `.minecraft/mods` folder — no need to install 24 separate JARs!

---

## What's Included (24 Modules)

### Core Combat & Placement
- **`xbowcart`** — One-key X-Bow Cart with **8-direction flat & sloped Guard Block**, **1x–4x Stack Mode**, multi-slot auto-reload, and smart blast-guard buffer.
- **`instacart`** — Flame-bow Insta-Cart with Guard Block, **1x–4x Stack Mode**, and arrow-flight sync.
- **`rudyreverse`** — Unbound **Reverse-Cart** (`180°` behind-you Guard Block + rail + stacked cart trap with instant camera snap-back).
- **`rudywebcart`** — Unbound **Web-Cart** (cobweb lockdown chained straight into a Guard-Blocked stacked cart).
- **`rudypearlcart`** — Live Ender Pearl landing predictor, `180°` shield cone + **cyan blind-spot rail tile**, and ping-safe **Pearl-Flank** combo.
- **`rudycartsnipe`** — Magenta outline on enemy (non-owned) TNT minecarts + unbound **Snap-Snipe** keybind.

### Visuals, HUD & Situational Awareness
- **`rudycartsight`** — Rail/fire/Guard Block preview boxes (lime = strong, amber = fragile), predicted bolt impact dot, **Wet Rail** pulsing blue alert, and safe blast ring.
- **`rudyreticle`** — Crosshair status dots, bow bar, angle tag, cyan shield-bypass indicator, `WET` tag, and **micro-pip strip** (cart stack + `B` block + `P` pearl ready).
- **`rudyblastcalc`** — Real-time `YOU vs FOE` TNT minecart damage estimator (exact gear for you, Prot IV Netherite baseline for foes), foot-ring radar, and escape vector.
- **`rudypop`** — Enemy Totem Pop counter (`FOE POPS: X · Y.Ys`) + shrinking `0.5s` double-tap bar.
- **`rudycarthud`** — Compact customizable HUD showing carts, rails, totems, F&S durability, crossbow state, and session pace.
- **`rudyalerts`** — Low-stock / equipment alerts with configurable cooldown.

### Comfort, Safety & Feel
- **`rudyautototem`** — Smart Auto-Totem with configurable delay & Low-HP trigger mode.
- **`rudyfeel`** — Optional feedback tick/flash, damage-tilt dampener, stack thump, escalating pop chimes, and lightweight client Mixin for **Clean-Pop** & **Low-Smoke**.
- **`rudylib`** — Shared config, events, blast math, owned-cart tracker, and Guard Block solver.
- **Additional QoL modules** — Crossbow quick-loader + ready chime, hotbar kits, slot lock (`Q`), sequence strip, and HUD/stats bridges.

### Config & Session Tracking
- **`rudycartconfig`** — Clean 9-tab in-game config screen (`Totem`, `Carts`, `Sight`, `Quick`, `HUD`, `Tech`, `Extra`, `Assist`, `Guide`) with `Stack: 1x–4x` stepper, one-click presets, and live **24-module keybind Guide**.
- **`rudycartassistant`** — Tracks session & all-time stats (Carts, Pace, Guard Block Saves, Stacked Combos, Enemy Pops, Shield Bypasses, Best Streak), tailored tips, copyable summary card, and **Top-Down Rep Angle Radar**.

---

## Default Keybinds & Safety
All new v1.2.0 tech keybinds (**Snap-Snipe**, **Reverse-Cart**, **Web-Cart**, **Pearl-Flank**) ship **Unbound** by default so nothing triggers by accident. Bind only the ones you want in **Options → Controls → Key Binds** (or jump straight there from the **`Guide`** tab in **Rudy's Cart Config**).

---

## Building from Source
Requires **Java 25**. Run:
```bash
./gradlew build bundleJar
