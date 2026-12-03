# Admin and moderation

## Player status and inventory

| Command | Default access | What it does |
| --- | --- | --- |
| `/invsee <player>` | Game Masters | Opens and edits another online player's inventory. |
| `/heal [player]` | Game Masters | Restores health and hunger and puts out fire. |
| `/feed [player]` | Game Masters | Restores hunger and saturation. |
| `/extinguish [player]` | Game Masters | Puts out fire on a player. |

## Abilities

| Command | Default access | What it does |
| --- | --- | --- |
| `/fly [player]` | Game Masters | Toggles flight. Saved across relogs. |
| `/god [player]` | Game Masters | Toggles invulnerability. Saved across relogs. |
| `/speed <percent> [player]` | Game Masters | Changes walk and fly speed within the configured boost limits (defaults `-100` to `2000`). |

## Mutes

Mutes work on both online and offline players and persist across restarts in `mutes.snbt`.

| Command | Default access | What it does |
| --- | --- | --- |
| `/mute <player> [duration] [reason]` | Game Masters | Mutes a player permanently or for a set duration (like `10m`, `2h`, `7d`). |
| `/unmute <player>` | Game Masters | Removes an active mute. |
| `/mutelist` | Game Masters | Lists active mutes with remaining time and reasons. |

Muted players cannot send chat messages or use any command listed in `admin.mute.blocked_commands` (defaults: `me`, `say`, `msg`, `tell`, `w`, `teammsg`, `tm`).

## Reloading config

| Command | Default access | What it does |
| --- | --- | --- |
| `/reload` (or `/syrupessentials:reload`) | Game Masters | Reloads `config/syrup_essentials.json5` for settings that do not require a restart. |
