# Teleportation

## Homes

Each player can save their own home locations and return to them with `/home`.

| Command | Default access | What it does |
| --- | --- | --- |
| `/home [name]` | Everyone | Teleports to a saved home. Defaults to `home`. |
| `/sethome [name]` | Everyone | Saves your current position as a home. |
| `/delhome [name]` | Everyone | Deletes one of your saved homes. |
| `/listhomes` | Everyone | Lists all of your saved homes. |

### Managing other players' homes

These commands work on both online and offline players:

| Command | Default access | What it does |
| --- | --- | --- |
| `/homefor <player> <name>` | Game Masters | Teleports you to another player's home. |
| `/sethomefor <player> <name>` | Game Masters | Sets a home at your current position for another player. |
| `/delhomefor <player> <name>` | Game Masters | Deletes a saved home from another player. |
| `/listhomesfor <player>` | Game Masters | Lists another player's saved homes. |

## Warps and spawn

| Command | Default access | What it does |
| --- | --- | --- |
| `/warp <name>` | Everyone | Teleports to a server warp. |
| `/listwarps` | Everyone | Lists all server warps. |
| `/setwarp <name>` | Game Masters | Creates or updates a warp at your current position. |
| `/delwarp <name>` | Game Masters | Deletes a warp. |
| `/spawn` | Everyone | Teleports to the primary world spawn. |

## Teleport requests

| Command | Default access | What it does |
| --- | --- | --- |
| `/tpa <player>` | Everyone | Asks to teleport to another online player. |
| `/tpahere <player>` | Everyone | Asks another online player to teleport to you. |
| `/tpaccept [player]` | Everyone | Accepts a pending request. |
| `/tpdeny [player]` | Everyone | Declines a pending request. |

Unanswered requests time out after `teleportation.tpa.request_timeout` seconds (default `30`).

## Back and random teleport

| Command | Default access | What it does |
| --- | --- | --- |
| `/back` | Everyone | Returns to your last saved teleport or death position. |
| `/rtp` | Everyone | Teleports to a safe random spot in the world. |

`/back` keeps up to `teleportation.back.max` positions per player (default `10`). Death locations are recorded by default (`save_deaths: true`). Set `only_on_death: true` if you only want `/back` to return players to death spots.

## Operator teleport commands

| Command | Default access | What it does |
| --- | --- | --- |
| `/jump` | Game Masters | Teleports to the block you are looking at (up to `128` blocks by default). |
| `/tpx <dimension> [x y z]` | Game Masters | Teleports directly to another dimension. |
| `/teleport_last <player>` | Game Masters | Teleports to an online or offline player's latest saved location. |
| `/tp_offline name <player> <x> <y> <z> [dimension]` | Game Masters | Queues a teleport for an offline player by name. |
| `/tp_offline id <uuid> <x> <y> <z> [dimension]` | Game Masters | Queues a teleport for an offline player by UUID. |

Queued offline teleports run automatically the next time that player joins.

## Cooldowns, warmups, and dimension limits

`/home`, `/warp`, `/spawn`, `/back`, `/tpa`, and `/rtp` each have their own cooldown and warmup timers in [Configuration](../configuration.md). Active warmups cancel if the player moves past `max_move_distance` or takes damage. You can also block specific dimensions for general teleports, `/sethome`, `/back`, or `/rtp`.
