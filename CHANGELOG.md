# 0.6.0

- Added `/near [radius]` to list nearby players and their distances, with configurable default and maximum radius under `miscellaneous.near`.
- Added `/homefor`, `/sethomefor`, `/delhomefor`, and `/listhomesfor` for operators to manage online and offline player homes.
- Added `/nick` alias and `&` color/style plus `&#RRGGBB` hex formatting support for nicknames, with `nickname_allow_formatting` and `nickname_allow_obfuscated` config options.
- Added `teleportation.back.save_deaths` and `teleportation.back.only_on_death` options, and updated `/teleport_last` to support offline players using saved logout locations.
- Replaced `/open <workstation>` with standalone `/crafting`, `/anvil`, `/smithing`, `/stonecutter`, and `/grindstone` commands and per-command toggles under `inventory`.
