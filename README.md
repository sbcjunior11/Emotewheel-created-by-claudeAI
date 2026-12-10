<p align="center"><img src="docs/coconutmc_emblem.png" width="160" alt="CoconutMC emblem"></p>

# CoconutMC Emote Wheel
**Tropical Soul. Futuristic Style. Unlimited Vibes.**

A Paper plugin + resource pack that gives CoconutMC a branded, futuristic emote wheel: 16 emotes, 4 rarities,
persistent unlocks, holograms, particles, cooldowns, combat/world rules and a companion-mod protocol.

* Target: **Paper 26.3** (current stable), **Java 25**. Pure Paper API, no NMS, no ProtocolLib.
* Soft dependency: **Vault** (only for emotes with a `price`).
* Storage: SQLite (bundled with Paper), all I/O off the main thread.

> **Build status – please read.** The code was written against the Paper 26.3 API but **has not been compiled
> or run on a server yet** (the authoring environment had no JDK and no network). The resource pack *was*
> generated, rendered and validated (all JSON parsed, every referenced texture exists). Expect to spend a few
> minutes on first-compile fixes (an import or a renamed API method). Section 9 lists the API calls most likely to need a touch-up.

---------------------------------------------------------------------------------------------------

## 1. What is real, and what vanilla can't do

A server plugin can't read keys or draw a free-form HUD, and it can't play keyframed body animations on players.
This project is honest about that and gives you the best vanilla-compatible version, plus a path to the ideal one.

| Requirement | Vanilla clients (no mod) | With companion mod |
|---|---|---|
| Circular wheel | Chest GUI whose background is a resource-pack font glyph; 8 slots on a ring around the logo | Real radial wheel drawn by the mod (protocol is implemented server-side) |
| Key **G** | Not possible. **Sneak + Swap-Hands (F)**, `/emote`, `/emotes` | Mod binds G (configurable) |
| Mouse-move selection | Not possible. Hover shows the item tooltip (name, description, rarity); **right-click** shows it in the centre | Mod handles it |
| Left-click activates / ESC closes | ✔ (left-click = play, ESC = close) | ✔ |
| Player animations | Procedural: arm swings, hops, camera/body rotation, real backwards movement (Moonwalk), holograms, particles | Same, or swap in a client animation mod |
| Hover glow | Vanilla's white slot highlight; the pack adds animated rarity borders | Mod |

The wheel's chest-GUI fallback is fully functional on its own.

## 2. Features

* **16 emotes** with individual scripts (`anim/Scripts.java`): Coconut Wave, Coconut Dance, Island Vibes, Coconut Flex,
  Tropical Spin, Surf's Up, Coconut Laugh, Island King + Neon Shuffle, Hologram Pose, Coconut Drop, Cyber Wave,
  Paradise Aura, Victory Burst, Moonwalk, Legendary Coconut.
* **Rarities**: Common (cyan), Rare (blue), Epic (purple), Legendary (gold) – animated glowing borders + font glyph badges.
* **Unlock sources** (per emote in `emotes.yml`): free, rank permission, Vault price, advancement, event (`/emote give`), season window.
* **Commands**: `/emote`, `menu`, `equip`, `unequip`, `preview`, `play`, `stop`, `toggle`, `list`, admin `reload`, `give`, `unlock`, `lock`.
* **Rules**: cooldowns (global + per rarity), cancel on move/sneak/damage/interact/teleport, disabled worlds, no emotes in combat,
  per-player visibility toggles for other players' effects and sounds, preview that only you can see.
* **Persistence**: unlocks, equipped wheel, settings (SQLite, async).

## 3. Install

1. Install **Java 25** and a **Paper 26.3** server.
2. Build or download `CoconutEmotes-1.0.0.jar` into `plugins/` (see §4).
3. Host `CoconutMC-ResourcePack.zip` (§5).
4. Start the server, edit `plugins/CoconutEmotes/config.yml`, `/emote reload`.
5. (Optional) Install Vault + an economy plugin for priced emotes; give ranks the permission nodes in §7.

## 4. Build from source

```bash
# JDK 25 + Maven 3.9+
mvn -q package
# -> target/CoconutEmotes-1.0.0.jar
```
`pom.xml` pulls `io.papermc.paper:paper-api:[26.3.build,)` from `repo.papermc.io`. To target another Paper release change the
version range and `api-version` in `plugin.yml`. The generated `resourcepack/` and zip are committed, but you can rebuild them:

```bash
pip install pillow
python3 tools/generate_textures.py    # draws all textures + writes all JSON into resourcepack/
python3 tools/build_pack.py           # CoconutMC-ResourcePack.zip + SHA-1
```

## 5. Resource pack

Upload `CoconutMC-ResourcePack.zip` to any HTTPS host, then either set it in `server.properties`
(`resource-pack=`, `resource-pack-sha1=`) or in the plugin's `config.yml` under `resource-pack:` (`send-on-join: true`).
Current SHA-1 of the bundled zip is printed by `build_pack.py`.

Contents: 16 emote icons, animated rarity frames, locked overlay, animated CoconutMC logo, UI icons, world models
(coconut, crown, surfboard), the wheel + collection backgrounds, rarity glyphs, custom spark particle sprites.
`pack.mcmeta` declares `min_format [75,0]` (1.21.11) with a wide `max_format`; adjust it in `generate_textures.py` if a client complains.

Notes
* The wheel background is a 256×256 font glyph drawn in the inventory title (`\uE0F0\uE000`). If it sits a pixel or two off
  on your client, change `"ascent": 13` in `assets/coconutmc/font/gui.json` (or the `-8` advance).
* The spark particles replace the **end_rod** particle look for everyone with the pack. Delete
  `assets/minecraft/particles/end_rod.json` to keep vanilla.
* No custom `.ogg` files ship; emotes use layered vanilla sounds. Add your own via `start-sound`/`end-sound` in `emotes.yml`.
* Without the pack players still get a working (plain) cocoa-bean menu.

## 6. Commands

| Command | Who | Does |
|---|---|---|
| `/emote` (`/emotes`) | all | open wheel (companion mod wheel if present) |
| `/emote menu` | all | collection: choose a wheel slot (bottom row), click an emote to equip |
| `/emote equip <emote> [1-8]` / `unequip <1-8>` | all | manage the wheel |
| `/emote preview <emote>` | all | play any emote; effects visible only to you, capped to `preview-seconds` |
| `/emote play <emote>` or `/emote <emote>` | all | play an owned emote |
| `/emote stop` · `toggle [effects\|sounds]` · `list` | all | cancel / visibility settings / list |
| `/emote reload` | admin | reload config, emotes, messages |
| `/emote give <player> <emote>` | admin | unlock + equip into a free slot + notify |
| `/emote unlock <player> <emote\|all>` · `lock …` | admin | unlock / remove silently |

**Wheel clicks:** Left = play · Right = details in the centre · Shift+Left = preview · Shift+Right = unequip.
Corner buttons: effects toggle, sounds toggle, collection, stop.

## 7. Permissions

`coconutmc.emote.use` (default true) · `coconutmc.emote.admin` · `coconutmc.emote.all` (own everything) ·
`coconutmc.emote.bypass.cooldown|combat|world` · per-emote `coconutmc.emote.access.<id>` (or the custom `permission:` in `emotes.yml`,
e.g. `coconutmc.rank.vip`, `coconutmc.rank.mvp`).

## 8. Performance design

* **One** repeating task drives *all* emotes and cancels itself when the last emote ends – zero idle cost.
* Particle budget: `max-particles-per-tick-per-emote` and `max-particles-per-tick-global`, plus a density multiplier
  (global and per emote). Scripts can't bypass it; particles are sent only to opted-in viewers within `view-distance`.
* Viewer lists refresh every 10 ticks, not every particle.
* Holograms are non-persistent Display entities (≤ 6 per emote), always removed on stop, quit, death, world change,
  disable and reload. Preview holograms are hidden from everyone but the previewer.
* Database: single connection on a single IO thread, dirty-flag + periodic flush; placeholder data can never overwrite a real row.
* A script exception stops only that emote and logs once.

## 9. Things to check on first compile

APIs used that have moved between Paper releases – if one fails, the fix is local:
`Display#setTeleportDuration`, `ItemMeta#setItemModel`, `ItemMeta#setEnchantmentGlintOverride`,
`Entity#isOnGround` (deprecated, used for the "on ground" check and hops), `Particle.*` constant names
(`HAPPY_VILLAGER`, `FIREWORK`, `CHERRY_LEAVES`, `DUST_COLOR_TRANSITION`…), `ItemStack#editMeta`, `World#getNearbyPlayers`.
Runtime things worth testing: the camera rotation via `teleport` (spin/shuffle – set `rotate-player: false` if another plugin dislikes it),
Moonwalk's `setVelocity` feel (speed constant `0.2` in `Scripts.java`), and the Display interpolation of the surfboard tilt.

## 10. Adding an emote

1. `emotes.yml`: add an entry. 2. `anim/Scripts.java`: `MAP.put("my_id", s -> { … })` (look at any existing script;
`s.t` is the tick, helpers: `swing`, `look`, `hop`, `particle`, `ring`, `dust`, `sound`, `text`, `item`, `pop`, `rel`).
3. `tools/generate_textures.py`: add the id to `EMOTES` and an `ic_*` function. 4. Re-run both tools.

## 11. Companion mod

See [`docs/COMPANION_MOD_PROTOCOL.md`](docs/COMPANION_MOD_PROTOCOL.md). The plugin side is done; the mod itself
(a small Fabric/NeoForge client mod) is not part of this repository.

## 12. Project layout

```
src/main/java/net/coconutmc/emotes/   plugin (anim/, data/, gui/, listener/, command/, net/, hook/)
src/main/resources/                   plugin.yml, config.yml, emotes.yml, messages.yml
resourcepack/                         generated pack sources   ·   CoconutMC-ResourcePack.zip  built pack
tools/                                generate_textures.py, build_pack.py
docs/                                 companion protocol, emblem
```
