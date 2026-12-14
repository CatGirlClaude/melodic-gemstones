# Melodic Gemstones

A client-side **Minecraft 26.2** Fabric mod that alters the pitch of incoming amethyst block break sounds in sequence so breaking amethyst plays out melodies imported from `.midi` / `.mid` files.

## Features

- **Sequential MIDI Pitch Playback**: Every incoming `minecraft:block.amethyst_block.break` sound (or optionally all amethyst cluster/bud break sounds) advances to the next note of the active MIDI melody, limited to at most one note per game tick while playing so simultaneous breaks do not overlap or skip notes.
- **Acoustic Variant Calibration**: Vanilla amethyst block break randomly selects among 4 differently tuned samples (`break1` = G#6, `break2` = E6, `break3` = C#6, `break4` = B6). By default, Melodic Gemstones locks playback to `break1` (cleanest fundamental ring, MIDI 68 = `1.0x`) so melodies stay accurately in tune. You can also switch to `compensated` mode (retains random variants with per-sample pitch compensation) or `vanilla`.
- **Extended 4-Octave Pitch Range**: Uses `0.25x` to `4.0x` (±24 semitones) with automatic octave folding by default, or vanilla `0.5x` to `2.0x` via `/melodicgemstones range vanilla`.
- **Chord & Multi-Track Handling**: Choose `melody` (highest note per chord), `arpeggiate` (all chord notes ascending), or `lowest`, and isolate any track from multi-track MIDIs.
- **TAB-Autocompleted Client Commands**: Works in singleplayer and multiplayer without requiring server-side installation.

## Setup

1. Install **Fabric Loader** (`>=0.20.1`) and **Fabric API** for **Minecraft 26.2** (Java 25).
2. Drop the built mod JAR into `.minecraft/mods/`.
3. Place your `.midi` or `.mid` files inside:
   ```text
   .minecraft/.melodicgemstones/
   ```
   Subdirectories (up to 3 levels deep) are also scanned automatically.
4. In-game, run `/melodicgemstones start <TAB>` to pick a file and start breaking amethyst blocks!

## Commands

| Command | Description |
| --- | --- |
| `/melodicgemstones start [file]` | Load and start a `.midi`/`.mid` file (with TAB autocomplete) or resume/restart the current one |
| `/melodicgemstones list` | List all MIDI files in `.minecraft/.melodicgemstones/` with clickable `[Start]` chat links |
| `/melodicgemstones stop` | Stop playback and rewind to note 1 |
| `/melodicgemstones pause` | Pause playback without losing your position |
| `/melodicgemstones resume` | Resume playback from the current note |
| `/melodicgemstones restart` | Restart the loaded melody from note 1 |
| `/melodicgemstones skip [amount]` | Advance or rewind by `amount` notes (default `1`) |
| `/melodicgemstones seek <note>` | Jump directly to a 1-based note index |
| `/melodicgemstones status` | Show playback state, progress, next note, and active settings |
| `/melodicgemstones reload` | Re-read the active MIDI file from disk |
| `/melodicgemstones tracks` | List melodic tracks in the loaded MIDI with note counts and pitch ranges |
| `/melodicgemstones track <index \| all>` | Filter playback to a specific track or combine all tracks |
| `/melodicgemstones loop [on \| off]` | Toggle or set looping when reaching the end of the melody |
| `/melodicgemstones transpose <semitones \| auto \| reset>` | Shift pitch by `-36..36` semitones or auto-center around the amethyst register |
| `/melodicgemstones mode <melody \| arpeggiate \| lowest>` | Choose how simultaneous chord notes are turned into break sounds |
| `/melodicgemstones scope <block \| all_amethyst>` | Affect only `amethyst_block.break` or also clusters and buds |
| `/melodicgemstones variant <break1 \| break2 \| break3 \| break4 \| compensated \| vanilla>` | Choose sample variant locking or compensation mode |
| `/melodicgemstones range <extended \| vanilla>` | Switch between 4-octave (`0.25x–4.0x`) and vanilla (`0.5x–2.0x`) pitch bounds |
| `/melodicgemstones hud [on \| off]` | Toggle the action-bar now-playing note display |
| `/melodicgemstones test` | Play a local amethyst break sound at your position to audition the next note |
| `/melodicgemstones help` | Print command help |

## Building from Source

Requires **Java 25** (`JAVA_HOME` pointing to JDK 25):

```bash
./gradlew test build
```

The compiled mod JAR is written to `build/libs/melodicgemstones-1.0.0.jar`.

> **Note on Java Package Naming**: Java's `ClassLoader` forbids defining classes under `java.*` (`SecurityException: Prohibited package name: java.dev...`), so the mod uses `dev.catgirlclaude.melodicgemstones` as its Java package namespace.
