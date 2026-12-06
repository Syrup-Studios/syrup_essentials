# 0.7.0

- Syrup Essentials now ships as a single universal jar for Fabric, Forge, and NeoForge across Minecraft 1.20 through 26.3, built on the version-free Syrup Library API (`syrup_library` 0.7.0+).
- Fixed `/leaderboard` showing raw UUIDs for offline players who are no longer in the server profile cache by resolving their usernames asynchronously from Mojang.
