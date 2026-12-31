# Rudra's Cart Essentials

A **100% client-side** 18-mod **Fabric 26.3** utility and QoL suite built for **private, friendly TNT minecart PvP** matches and practice.

> **Fair-Play Notice:** This suite includes client-side automation and assistive features (such as automated cart sequences, Auto-Totem, quick-loading, and placement previews). **Use it only in singleplayer, private worlds, or friendly matches where everyone explicitly agrees.** Do **not** use it on public servers or anywhere it violates server rules.

---

## Requirements

- **Minecraft:** `26.3`
- **Loader:** Fabric
- **Fabric API:** `0.165.2+26.3` or newer
- **Java:** `25`
- **Side:** Client-side only (no server install required)
- **Required Core:** `rudylib` is required by all modules in this suite.

---

## Included Mods (18)

### Core & Configuration
| Mod | Description |
| --- | --- |
| **`rudylib`** | Shared core library for config, targeting, inventory helpers, event bus, and Guard Block math. Required by all other modules. |
| **`rudycartconfig`** | Adds a **Rudy's Cart Config** button to the Pause menu with 7 tabs (`Totem`, `Carts`, `Sight`, `Quick`, `HUD`, `Extra`, `Assist`), presets (`Practice`, `Duel`, `Minimal`), chime tester, and Guard Block / Guard Box toggles. |

### Cart Sequencers & Safety
| Mod | Description |
| --- | --- |
| **`xbowcart`** | 8-way + `-1/0/+1/+2` X-Bow TNT minecart sequencer, 1-slot auto-reload, Blast-Safety Guard, and flat (`dy == 0`) **Guard Block** placement with spawn-corrected bolt clearance. |
| **`instacart`** | Minimum-power Flame-bow Insta-Cart sequencer (8-way + `-1/0/+1/+2`), client-side ballistic gravity solver, silent non-Flame check, and flat (`dy == 0`) **Guard Block** placement. |
| **`rudyautototem`** | Empty-offhand Auto-Totem (default `15` tick delay, backpack-first) with optional Low-HP priority and toggle notification option. |
| **`rudyxloader`** | One-tap Quick-Load Crossbow with auto-stop on slot switch and a customizable charge-ready chime. |

### Visuals & HUD
| Mod | Description |
| --- | --- |
| **`rudycartsight`** | 3D preview boxes for rails, fire, and the lime **Guard Block** shield, Hold-to-Show filter, customizable colors/width/opacity/through-walls, dotted Flame-bow arc, and Safe-Zone floor ring. |
| **`rudycarthud`** | 4-corner item & readiness HUD (defaults to top-right horizontal) with low-stock warnings and Creative auto-hide. |
| **`rudycartstats`** | Live `C: S: T:` counter anchored to `rudycarthud`, optional `carts/min` pace, and auto-reset on world/server join. |
| **`rudyreticle`** | Crosshair dots for loaded crossbow / Flame bow, Insta-Cart sweet-spot charge bar, and optional angle/height tag. |
| **`rudyseq`** | Live combo step strip (`XBOW → RAIL → CART → FIRE` / `BOW → RAIL → CART`). |

### Loadout, Practice & Polish
| Mod | Description |
| --- | --- |
| **`rudykit`** | Multi-kit hotbar manager (**Kit 1 / 2 / 3**, 1 swap/tick) with missing-item counter. |
| **`rudyrestock`** | 1-click/tick backpack top-up (carts, rails, arrows, Flint & Steel) without rearranging your hotbar. |
| **`rudyslotlock`** | Zero-Mixin anti-drop `Q` guard for key PvP gear. |
| **`rudycheck`** | Pre-duel loadout check (`READY` or single-line missing items). |
| **`rudycartassistant`** | Local session tracker (`config/rudycartassistant_stats.json`) with manual Start/End Session, 20-run history browser, trend deltas, rule-based tips, and clipboard `Copy Card` export. |
| **`rudyalerts`** | Cooldown-gated low-kit and Flint & Steel durability audio pings. |
| **`rudyfeel`** | Optional sequence-complete tick/micro-flash and chain-blast damage tilt dampener. |

---

## Controls & Setup

1. Drop `rudylib` plus any modules you want into your `.minecraft/mods` folder (along with Fabric API `0.165.2+26.3`).
2. Open **Options → Controls → Key Binds** and look under **`Rudra's Cart Essentials`**.
   - Most keybinds default to **Unbound** so nothing conflicts with your existing setup.
   - `xbowcart` defaults to **`Left Alt`** and **`Right Alt`**.
3. Press **Esc → Rudy's Cart Config** in-game to customize everything live.

---

## Building from Source

```bash
./gradlew build

## v1.0.0 — Initial Release (Minecraft 26.3 / Fabric)

- Complete 18-mod client-side Cart PvP utility & QoL suite powered by `rudylib`.
- Includes `xbowcart` & `instacart` sequencers with flat (`dy == 0`) **Guard Block** protection and spawn-corrected bolt clearance.
- Adds 3D `rudycartsight` previews (rail, fire, Guard Block shield, Flame-bow arc, Safe-Zone ring).
- Includes `rudycartconfig` (Esc menu → **Rudy's Cart Config**) with 7 tabs and 3 presets (`Practice`, `Duel`, `Minimal`).
- Adds `rudycarthud`, `rudycartstats`, `rudycartassistant`, `rudyautototem`, `rudykit`, `rudyxloader`, `rudyreticle`, `rudyrestock`, `rudyslotlock`, `rudycheck`, `rudyseq`, `rudyalerts`, and `rudyfeel`.
- Fair-play notice: intended strictly for singleplayer and private/friendly matches with everyone's agreement.
