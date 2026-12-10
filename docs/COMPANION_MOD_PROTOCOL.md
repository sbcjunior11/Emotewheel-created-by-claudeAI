# CoconutMC companion-mod protocol (v1)

Plugin-message channel: **`coconutmc:emotes`**. The server only talks to a client after that client has
registered the channel (`minecraft:register`), so vanilla players are never affected. All data uses
Java `DataInputStream`/`DataOutputStream` (big-endian, `writeUTF` strings).

## Server → client

### `0x01 SYNC`
```
byte    0x01
byte    protocol version (1)
UTF     suggested key (config companion.suggested-key, default "G")  → use as the default keybind
boolean open   true = show the wheel now (reply to REQUEST_WHEEL or to /emote)
byte    slotCount (8)
repeat slotCount:
    boolean present
    if present:
        UTF     id             (also the texture name: coconutmc:item/emote/<id>)
        UTF     name           (plain text)
        UTF     description    (first line)
        byte    rarity         (0 common, 1 rare, 2 epic, 3 legendary)
        int     rarityColor    (0xRRGGBB)
        boolean owned
```
Sent after registration, on every equip/unequip/unlock/lock, on `/emote reload`, and on request.

## Client → server  (rate limited to 10 packets/s)

| op | payload | server action |
|---|---|---|
| `0x10 REQUEST_WHEEL` | – | replies `SYNC` with `open=true` |
| `0x11 PLAY` | `ubyte slot` (0-7) | plays the emote in that slot (all normal checks apply) |
| `0x13 PREVIEW` | `ubyte slot` | preview (only the player sees effects) |
| `0x12 CANCEL` | – | stops the current emote |

## Recommended mod behaviour
1. On join, register the channel; wait for `SYNC`.
2. Key press (default from `SYNC`, rebindable) → send `REQUEST_WHEEL`.
3. On `SYNC` with `open=true`, draw 8 radial segments: icon from the pack, rarity-coloured glow, name/description in the centre.
   Select by mouse angle, **left-click** sends `PLAY slot`, **ESC** closes, locked/empty segments are inert.
4. Never trust the client: the server re-validates ownership, cooldown, combat and world rules.

If the server disables `companion.enabled`, the channel is not registered and `/emote` opens the chest-GUI wheel.
