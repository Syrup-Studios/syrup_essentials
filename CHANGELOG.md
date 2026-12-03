# 0.6.0

- Added `/near [radius]` to list nearby players and their distances, with configurable default and maximum radius under `miscellaneous.near`.
- Added `/homefor`, `/sethomefor`, `/delhomefor`, and `/listhomesfor` for operators to manage online and offline player homes.
- Added `/nick` alias and `&` color/style plus `&#RRGGBB` hex formatting support for nicknames, with `nickname_allow_formatting` and `nickname_allow_obfuscated` config options.
- Added `teleportation.back.save_deaths` and `teleportation.back.only_on_death` options, and updated `/teleport_last` to support offline players using saved logout locations.
- Added `/kit` (`list`, `show`, `create_from_player_inv`, `create_from_player_hotbar`, `delete`, `give`, `cooldown`, `reset`, `reset_cooldown`, `autogrant`) and `/give_me_kit` with persistent item kits, one-time or timed cooldown claims, optional per-kit permissions (`syrup_essentials.give_me_kit.<name>`), starter kit auto-grant on join, and `kits` config options.
- Replaced `/open <workstation>` with standalone `/crafting`, `/anvil`, `/smithing`, `/stonecutter`, `/grindstone`, `/loom`, and `/cartography` commands and per-command toggles under `inventory`.
