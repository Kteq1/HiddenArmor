This plugin requires **[ProtocolLib](https://github.com/dmulloy2/ProtocolLib)** (at least 5.3.0, for the latest version)
or **[packetevents](https://github.com/retrooper/packetevents)** (at least 2.12.0, for the latest version) to work!

# Hidden Armor
### Download:
[Modrinth](https://modrinth.com/plugin/hidden-armor) or [Spigot](https://www.spigotmc.org/resources/hidden-armor.100374).

### Features:
- Toggle armor visibility by using the /togglearmor command
- Armor can always be invisible when drinking an invisibility potion (Disabled by default, enable it in the config.yml)
- Some armor pieces can be ignored and not hidden by the plugin (Only leather armor is ignored by default, configurable)


### Commands and Permissions:
- /hiddenarmor <hide/show/toggle> - Changes the player's own armor visibility (hiddenarmor.toggle - Allowed to all players by default, you can change this in the config file)
- /hiddenarmor <hide/show/toggle> <player> - Changes other player's armor visibility (hiddenarmor.toggle.other)
- /hiddenarmor reload - Reloads the configuration (hiddenarmor.reload)
- /hiddenarmor help - Shows all available commands for the player
- /ha and /armor - Aliases for /hiddenarmor

### Player preferences

Both commands accept an exact online name when the sender can change other
players' armor. Targeting someone requires the base toggle permission and
`hiddenarmor.toggle.other`, or the corresponding defaults in `config.yml`.
Invalid arguments leave the sender's preference alone. The two commands
share tab completion and respect the sender's list of visible players.

The plugin saves hidden player UUIDs to `enabled-players.yml`. It batches
changes for 250 ms, retries failed writes, and flushes remaining changes on
shutdown. A hard stop can lose edits that have yet to reach disk. A malformed
ID is preserved for repair. If the YAML itself cannot be read or the list
has the wrong type, correct it before enabling the plugin again.

Creative mode, invisibility and worlds listed in `ignore.worlds` affect the
current display without changing the saved choice. Only the four worn armor
slots are hidden. Holding a helmet in either hand keeps it visible.

Joining, respawning and enabling the plugin with players already online
refresh the display on the player's scheduler. Queued refreshes skip players
who disconnected or rejoined in the meantime. A world change while reloading
the ignored world list uses the last known display for that session.

Both packet libraries read the wearer's last visibility and gliding state
without looking up live entities on the packet thread. The indexes are
updated when players respawn and cleared on quit. On servers with the entity
tracking API, armor refreshes go only to players tracking the wearer.
Once every 20 ticks, each player's scheduler also checks for changes that
produce no event, such as another plugin setting invisibility directly.
Unchanged display state sends no extra packets.
An administrator's edit saves the preference immediately and applies the
visual update on the wearer's region.

### Folia and plugin reloads

This fork declares Folia support. Use a packet library that also supports
Folia. The build targets PacketEvents 2.12.0 and ProtocolLib 5.4.0. On a live
unload, HiddenArmor restores equipment for players owned by the stopping
thread. A disabled plugin cannot schedule work on other regions, so players
there may need to rejoin or wait for the next equipment update. Use
`/hiddenarmor reload` for settings changes.

If `config.yml` is malformed or a known setting has the wrong type, the
reload command keeps the current settings and reports the error. Check the
server log, repair the file and run the command again. At startup the plugin
stops until the invalid file is fixed. Omitted settings still use their
bundled defaults. Use booleans for the permission and equipment switches
and a YAML list of names for `ignore.worlds`.

### Building and tests

Use JDK 21 and Maven to run `mvn clean verify`. The checks cover the two
packet adapters, commands, localization, preference recovery and concurrent
updates. PacketEvents and ProtocolLib are provided by the server.

### Metrics:
On Bukkit and Paper, this plugin sends anonymous usage data to bStats. You
can disable this in the bStats configuration inside your plugins folder.
The bundled metrics client uses the Bukkit scheduler and stays off on Folia.

### Dependencies:
- [ProtocolLib](https://github.com/dmulloy2/ProtocolLib) or [packetevents](https://github.com/retrooper/packetevents)

### Additional Info:
This is my first finished plugin, I initially made it for my private server with friends, and then decided to share it. 
