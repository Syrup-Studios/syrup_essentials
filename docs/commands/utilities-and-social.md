# Utilities and social

## Nicknames

| Command | Default access | What it does |
| --- | --- | --- |
| `/nickname [name]` | Everyone | Sets your display name, or clears it when run with no arguments. |
| `/nick [name]` | Everyone | Short alias for `/nickname`. |
| `/nicknamefor <player> [name]` | Game Masters | Sets or clears another player's nickname. |

When `miscellaneous.nickname_allow_formatting` is `true` (default), nicknames accept `&` formatting codes and `&#RRGGBB` hex colors:

- Colors: `&0` through `&f`
- Hex colors: `&#RRGGBB`
- Styles: `&l` (bold), `&o` (italic), `&n` (underline), `&m` (strikethrough), `&r` (reset)
- Literal `&`: `&&`
- Obfuscated text (`&k`): off by default (`miscellaneous.nickname_allow_obfuscated: false`)

Examples:

```text
/nick &6&lHero
/nick &#FF8800Sun
/nick
```

The length limit (`miscellaneous.nickname_max_length`, default `32`) counts visible characters only, not formatting codes.

## General utilities

| Command | Default access | What it does |
| --- | --- | --- |
| `/hat` | Everyone | Places the item in your main hand onto your head slot. |
| `/recording` | Everyone | Toggles a red `[REC]` prefix on your display name. |
| `/streaming` | Everyone | Toggles a purple `[LIVE]` prefix on your display name. |
| `/near [radius]` | Game Masters | Lists nearby players and their distance in blocks (default `200`, max `1000`). |
| `/kickme` | Everyone | Disconnects you from the server. |
| `/leaderboard <stat>` | Everyone | Prints the top 20 players for a vanilla statistic, including offline players from world `stats`. |

### Leaderboard statistics

`/leaderboard` accepts: `deaths`, `time_played`, `deaths_per_hour`, `player_kills`, `mob_kills`, `damage_dealt`, `jumps`, `distance_walked`, and `time_since_death`.
