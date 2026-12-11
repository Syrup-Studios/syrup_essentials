# Syrup Essentials

Syrup Essentials is a server-side mod for Fabric, Forge, and NeoForge. It adds homes, warps, TPA, `/back`, `/rtp`, item kits, portable workstations, formatted nicknames, and moderation commands. Clients do not need to install the mod.

## Requirements

| Minecraft | Loaders | Required mod |
| --- | --- | --- |
| `26.4` | Fabric, NeoForge | Syrup Library `0.7.3` |
| `26.3` | Fabric, NeoForge | Syrup Library `0.7.3` |
| `26.2` | Fabric, NeoForge | Syrup Library `0.7.3` |
| `1.21.11` | Fabric, NeoForge | Syrup Library `0.7.3` |
| `1.21.1` | Fabric, NeoForge | Syrup Library `0.7.3` |
| `1.20.1` | Fabric, Forge | Syrup Library `0.7.3` |

Fabric servers also need Fabric API.

## Command namespacing

If another mod uses the same command name (such as `/home` or `/warp`), set `register_to_namespace: true` in `config/syrup_essentials.json5` and restart the server. All commands then live under `/syrupessentials` (for example `/syrupessentials home`).

Set `register_alias_as_well_as_namespace: true` if you want both `/syrupessentials home` and `/home` registered at the same time.

## Documentation

- [Teleportation](commands/teleportation.md): Homes, warps, spawn, TPA, `/back`, `/rtp`, and operator teleports.
- [Kits](commands/kits.md): Creating, giving, resetting, and auto-granting item kits.
- [Workstations and inventory](commands/workstations-and-inventory.md): Portable workstation menus, `/enderchest`, and `/trashcan`.
- [Admin and moderation](commands/admin-and-moderation.md): `/invsee`, `/heal`, `/feed`, `/fly`, `/god`, `/speed`, and mutes.
- [Utilities and social](commands/utilities-and-social.md): Nicknames, `/hat`, status tags, `/near`, `/kickme`, and `/leaderboard`.
- [Configuration](configuration.md): Every setting in `config/syrup_essentials.json5`.
- [Permissions](permissions.md): Permission nodes, default levels, and LuckPerms examples.

## Data storage

Saved data is written inside your world folder under `syrup_essential_data/`:

- `player_data/<uuid>.snbt`: Homes, nickname, `fly` and `god` states, mute flag, and last logout position.
- `world_data/<level>.snbt`: Server warps.
- `kits.snbt`: Kit definitions, item stacks, cooldowns, and claim records.
- `mutes.snbt`: Active timed and permanent mutes.
- `offline_teleports.snbt`: Queued teleports for offline players.
