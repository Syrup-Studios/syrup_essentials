# Permissions

Every command checks a permission node through Syrup Library, so you can override default access with a permission manager such as LuckPerms.

## Node format

- Forge, NeoForge, and Fabric 1.20.1 / 1.21.x: `syrup_essentials.command.<command>`
- Fabric 26.2+: `syrup_essentials:command.<command>`

## LuckPerms examples

Grant `/heal` and `/crafting` to a `vip` group:

```text
/lp group vip permission set syrup_essentials.command.heal true
/lp group vip permission set syrup_essentials.command.crafting true
```

On Fabric 26.2+, use a colon after the mod ID:

```text
/lp group vip permission set syrup_essentials:command.heal true
```

## Default access

### Everyone

Allowed for all players by default:

- `home`, `sethome`, `delhome`, `listhomes`
- `warp`, `listwarps`, `spawn`, `back`, `rtp`
- `tpa`, `tpahere`, `tpaccept`, `tpdeny`
- `give_me_kit`
- `trashcan`
- `nickname`, `nick`, `hat`, `recording`, `streaming`, `kickme`, `leaderboard`

### Game Masters (permission level 2+)

Restricted to operators by default:

- `homefor`, `sethomefor`, `delhomefor`, `listhomesfor`
- `setwarp`, `delwarp`, `teleport_last`, `tpx`, `tp_offline`, `jump`
- `kit`
- `crafting`, `anvil`, `smithing`, `stonecutter`, `grindstone`, `loom`, `cartography`, `enderchest`
- `invsee`, `heal`, `feed`, `extinguish`
- `mute`, `unmute`, `mutelist`
- `fly`, `god`, `speed`
- `near`, `nicknamefor`, `reload`

## Per-kit permissions

When `kits.require_per_kit_permission` is `true`, `/give_me_kit <name>` checks:

- `syrup_essentials.give_me_kit.<name>` (Forge, NeoForge, Fabric 1.20.1 / 1.21.x)
- `syrup_essentials:give_me_kit.<name>` (Fabric 26.2+)

Kit names are lowercased and characters outside `a-z`, `0-9`, `_`, and `-` become `_`. For example, to let a `vip` group claim a `vip_tools` kit:

```text
/lp group vip permission set syrup_essentials.give_me_kit.vip_tools true
```
