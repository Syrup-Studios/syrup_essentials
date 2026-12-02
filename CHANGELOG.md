# 0.5.0

- Added `/invsee` to view and edit another player's inventory, armor, and offhand.
- Added `/heal`, `/feed`, and `/extinguish` for yourself or another player.
- Added `/mute`, `/unmute`, and `/mutelist` with timed or permanent persistence, reasons, and configurable blocked chat commands under `admin.mute`.
- Added `/open` (`crafting`, `anvil`, `smithing`, `stonecutter`), `/enderchest`, and `/trashcan`.
- Added `/fly`, `/god`, and `/speed`, with `/fly` and `/god` persisting across logins, gamemode changes, and respawns.
- Added `/hat`, `/nicknamefor`, `/recording`, `/streaming`, and `/kickme`.
- Added `/tp_offline` to queue teleports for offline players by name or UUID.
- Added `/rtp` for safe random wilderness teleportation, configurable teleport warmups and cooldowns, and dimension restrictions under `teleportation`.
- Added configuration toggles in `syrup_essentials.json5` for all new commands (and `/open` subcommands), plus configurable `/speed` limits and nickname length limit.
- Fixed `/tpa` and `/tpahere` lookups for nicknamed or status-tagged players, Fabric player-join data loading, and a Forge/NeoForge startup initialization race.
