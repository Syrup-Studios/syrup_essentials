# Kits

Kits are saved sets of items with an optional cooldown. By default, `/kit` is restricted to operators and `/give_me_kit` is available to all players.

## Creating a starter kit

Put the items you want in your hotbar (or anywhere in your inventory), then save the kit and turn on auto-grant:

```text
/kit create_from_player_hotbar starter once
/kit autogrant starter true
```

Players who have not claimed `starter` receive it automatically the next time they join.

## Commands

| Command | Default access | What it does |
| --- | --- | --- |
| `/give_me_kit <name>` | Everyone | Claims a kit for yourself. Checks cooldowns, one-time limits, and per-kit permissions. |
| `/kit list` | Game Masters | Lists all kits with item counts, cooldowns, and `[auto]` tags. |
| `/kit show <name>` | Game Masters | Prints the items and settings stored in a kit. |
| `/kit create_from_player_inv <name> [cooldown]` | Game Masters | Saves every non-empty slot in your inventory as a kit. |
| `/kit create_from_player_hotbar <name> [cooldown]` | Game Masters | Saves only your 9 hotbar slots as a kit. |
| `/kit delete <name>` | Game Masters | Deletes a kit. |
| `/kit give <player> <name>` | Game Masters | Gives a kit to a player. Still respects their cooldown and one-time claim state. |
| `/kit cooldown <name> <cooldown>` | Game Masters | Updates the cooldown on an existing kit. |
| `/kit reset <name> [player]` | Game Masters | Resets claim history for one player (online or offline), or for everyone if no player is given. |
| `/kit reset_cooldown <name> [player]` | Game Masters | Alias for `/kit reset`. |
| `/kit autogrant <name> <true\|false>` | Game Masters | Toggles automatic delivery when players join. |

## Cooldown values

Pass any of these to `create_from_player_inv`, `create_from_player_hotbar`, or `/kit cooldown`:

- `once`, `one_time`, `onetime`, or `-1`: Claimable once per player (default when omitted).
- `0` or `none`: No cooldown.
- Seconds as a number, such as `300`.
- Duration tokens, such as `30s`, `10m`, `1h`, or `7d`.

Example:

```text
/kit create_from_player_inv daily 24h
/kit cooldown daily 12h
/kit reset_cooldown daily Alex
```

## Full inventories

If a player does not have enough empty slots when receiving a kit, extra stacks drop at their feet while `kits.drop_excess_items` is `true` (default).

## Per-kit permissions

By default, any player can run `/give_me_kit <name>` for any kit. To restrict individual kits by permission, set `kits.require_per_kit_permission: true` in `config/syrup_essentials.json5` and run `/syrupessentials:reload`.

Players then need `syrup_essentials.give_me_kit.<name>` (or `syrup_essentials:give_me_kit.<name>` on Fabric 26.2+). Kit names are lowercased and normalized when checked. See [Permissions](../permissions.md) for LuckPerms examples.
