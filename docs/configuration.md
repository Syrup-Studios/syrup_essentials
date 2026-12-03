# Configuration

The config file is generated at `config/syrup_essentials.json5`. Most changes apply immediately after running `/syrupessentials:reload`. Options marked **Restart required** only take effect after restarting the server.

## Command registration

| Key | Default | Notes |
| --- | --- | --- |
| `register_to_namespace` | `false` | **Restart required.** Puts all commands under `/syrupessentials` to avoid conflicts with other mods. |
| `register_alias_as_well_as_namespace` | `false` | **Restart required.** Keeps short root commands active while `register_to_namespace` is `true`. |

## Teleportation

All keys below sit under `teleportation`.

| Key | Default | What it controls |
| --- | --- | --- |
| `back.enabled` | `true` | Enables `/back`. |
| `back.max` | `10` | Saved positions kept per player (`0` disables history). |
| `back.cooldown` / `back.warmup` | `0` / `0` | Cooldown and warmup in seconds. |
| `back.save_deaths` | `true` | Saves death locations into `/back` history. |
| `back.only_on_death` | `false` | Records only death locations and skips normal teleports. |
| `home.enabled` | `true` | Enables home commands. |
| `home.max` | `-1` | Max homes per player (`-1` for no limit). |
| `home.cooldown` / `home.warmup` | `0` / `0` | Cooldown and warmup in seconds. |
| `warp.enabled` | `true` | Enables warp commands. |
| `warp.cooldown` / `warp.warmup` | `0` / `0` | Cooldown and warmup in seconds. |
| `spawn.enabled` | `true` | Enables `/spawn`. |
| `spawn.cooldown` / `spawn.warmup` | `0` / `0` | Cooldown and warmup in seconds. |
| `tpa.enabled` | `true` | Enables `/tpa`, `/tpahere`, `/tpaccept`, and `/tpdeny`. |
| `tpa.request_timeout` | `30` | Seconds before an unanswered request expires. |
| `tpa.cooldown` / `tpa.warmup` | `0` / `0` | Cooldown and warmup in seconds. |
| `rtp.enabled` | `true` | Enables `/rtp`. |
| `rtp.cooldown` / `rtp.warmup` | `60` / `0` | Cooldown and warmup in seconds. |
| `rtp.min_distance` / `rtp.max_distance` | `250` / `5000` | Min and max radius in blocks. |
| `rtp.max_attempts` | `25` | Max coordinate checks before giving up. |
| `rtp.center_on_player` | `false` | Searches around the player instead of world spawn. |
| `rtp.avoid_oceans` | `true` | Skips ocean and deep ocean biomes. |
| `rtp.allowed_dimensions` | `["minecraft:overworld"]` | Allowed dimensions for `/rtp` (empty allows any non-blocked dimension). |
| `rtp.blocked_dimensions` | `[]` | Blocked dimensions for `/rtp`. |
| `jump.enabled` | `true` | Enables `/jump`. |
| `jump.max_distance` | `128` | Max block distance for `/jump`. |
| `tpl.enabled` | `true` | Enables `/teleport_last`. |
| `tpx.enabled` | `true` | Enables `/tpx`. |
| `tp_offline.enabled` | `true` | Enables `/tp_offline`. |
| `warmup.cancel_on_move` | `true` | Cancels warmup if the player moves. |
| `warmup.cancel_on_damage` | `true` | Cancels warmup if the player takes damage. |
| `warmup.max_move_distance` | `0.5` | Max drift in blocks before warmup cancels. |
| `restrictions.blocked_dimensions` | `[]` | Dimensions blocked for player teleport commands. |
| `restrictions.sethome_blocked_dimensions` | `[]` | Dimensions where `/sethome` cannot be used. |
| `restrictions.back_blocked_dimensions` | `[]` | Dimensions where `/back` cannot be used. |

## Kits

All keys below sit under `kits`.

| Key | Default | What it controls |
| --- | --- | --- |
| `enabled` | `true` | Enables `/kit` and `/give_me_kit`. |
| `drop_excess_items` | `true` | Drops overflow stacks at the player's feet when inventory is full. |
| `require_per_kit_permission` | `false` | Requires `syrup_essentials.give_me_kit.<name>` to claim a kit with `/give_me_kit`. |

## Workstations and inventory

All keys below sit under `inventory`.

| Key | Default | What it controls |
| --- | --- | --- |
| `crafting.enabled` | `true` | Enables `/crafting`. |
| `anvil.enabled` | `true` | Enables `/anvil`. |
| `smithing.enabled` | `true` | Enables `/smithing`. |
| `stonecutter.enabled` | `true` | Enables `/stonecutter`. |
| `grindstone.enabled` | `true` | Enables `/grindstone`. |
| `loom.enabled` | `true` | Enables `/loom`. |
| `cartography.enabled` | `true` | Enables `/cartography`. |
| `enderchest.enabled` | `true` | Enables `/enderchest`. |
| `trashcan.enabled` | `true` | Enables `/trashcan`. |

## Admin and abilities

| Key | Default | What it controls |
| --- | --- | --- |
| `admin.invsee.enabled` | `true` | Enables `/invsee`. |
| `admin.heal.enabled` | `true` | Enables `/heal`. |
| `admin.feed.enabled` | `true` | Enables `/feed`. |
| `admin.extinguish.enabled` | `true` | Enables `/extinguish`. |
| `admin.mute.enabled` | `true` | Enables `/mute`, `/unmute`, and `/mutelist`. |
| `admin.mute.blocked_commands` | `["me", "say", "msg", "tell", "w", "teammsg", "tm"]` | Commands blocked while muted. |
| `abilities.fly.enabled` | `true` | Enables `/fly`. |
| `abilities.god.enabled` | `true` | Enables `/god`. |
| `abilities.speed.enabled` | `true` | Enables `/speed`. |
| `abilities.speed.min_boost_percent` | `-100` | Lowest allowed speed boost percentage. |
| `abilities.speed.max_boost_percent` | `2000` | Highest allowed speed boost percentage. |

## Miscellaneous and persistence

| Key | Default | What it controls |
| --- | --- | --- |
| `miscellaneous.leaderboard_enabled` | `true` | Enables `/leaderboard`. |
| `miscellaneous.nickname_enabled` | `true` | Enables `/nickname` and `/nick`. |
| `miscellaneous.nickname_max_length` | `32` | Max visible character length for nicknames. |
| `miscellaneous.nickname_allow_formatting` | `true` | Parses `&` color, `&#RRGGBB` hex, and style codes in nicknames. |
| `miscellaneous.nickname_allow_obfuscated` | `false` | Allows `&k` obfuscated text in nicknames. |
| `miscellaneous.nicknamefor_enabled` | `true` | Enables `/nicknamefor`. |
| `miscellaneous.hat_enabled` | `true` | Enables `/hat`. |
| `miscellaneous.recording_enabled` | `true` | Enables `/recording`. |
| `miscellaneous.streaming_enabled` | `true` | Enables `/streaming`. |
| `miscellaneous.kickme_enabled` | `true` | Enables `/kickme`. |
| `miscellaneous.near.enabled` | `true` | Enables `/near`. |
| `miscellaneous.near.default_radius` | `200` | Default radius in blocks for `/near`. |
| `miscellaneous.near.max_radius` | `1000` | Max allowed radius in blocks for `/near`. |
| `persistence.autosave_interval` | `180` | Seconds between background saves of changed data. |
