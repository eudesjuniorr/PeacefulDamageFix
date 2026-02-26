# PeacefulDamageFix

A Minecraft 1.7.10 coremod that enables environmental damage (steam pipes, frost) in Peaceful mode.

## The Problem

GregTech's heat and frost damage sources use `setDifficultyScaled()`, which multiplies damage by a difficulty factor. In Peaceful mode, this factor is **0.0**, completely nullifying environmental damage from hot pipes, steam, and freezing.

This means you can walk through scalding steam pipes at 1000°C on Peaceful with zero consequences.

## How It Works

PeacefulDamageFix uses ASM bytecode manipulation to patch `EntityPlayer.attackEntityFrom()`. When damage is received:

1. Check if the `DamageSource` has `difficultyScaled = true`
2. Check if the world difficulty is **Peaceful** (ordinal 0)
3. If both, temporarily disable the `difficultyScaled` flag so damage isn't zeroed out

The coremod uses **pure reflection** with behavioral field detection — zero imports of Minecraft classes in the helper — making it resilient to obfuscation mapping differences.

## What's Affected

| Damage Type | Before | After |
|---|---|---|
| Hot pipes / steam | ❌ 0 damage | ✅ Normal damage |
| Frost / freezing | ❌ 0 damage | ✅ Normal damage |
| Electricity (IC2) | ✅ Already worked | ✅ No change |
| Radiation (IC2) | ✅ Already worked | ✅ No change |
| Fall, fire, lava | ✅ Already worked | ✅ No change |

## Installation

1. Download `PeacefulDamageFix-1.0.jar` from [Releases](../../releases)
2. Place it in your `.minecraft/mods/` folder
3. Launch the game

### Requirements

- Minecraft **1.7.10**
- Forge
- GregTech (or any mod using `setDifficultyScaled()` damage sources)

## Building from Source

### Prerequisites

- JDK 8+ (compiles with `--release 8`)
- Forge 1.7.10 universal JAR
- ASM 9.x libraries

### Compile

```bash
javac -cp "path/to/asm-9.7.1.jar;path/to/asm-tree-9.7.1.jar;path/to/forge-universal.jar" \
  -d build/classes --release 8 \
  src/main/java/peaceful/*.java

jar cfm PeacefulDamageFix-1.0.jar src/main/resources/META-INF/MANIFEST.MF \
  -C build/classes .
```

## Technical Details

### Field Detection

Since Minecraft's obfuscation means field names are unpredictable at runtime, the coremod uses **behavioral detection**:

1. Creates a test `DamageSource` instance
2. Calls `setDifficultyScaled()` on it
3. Checks which boolean field flipped from `false` to `true`
4. Caches that field reference for all future calls

### Performance

The hot path is minimal — 2 boolean checks + 1 cached reflection field read per `attackEntityFrom` call. For non-scaled damage sources (99% of calls), it exits after a single `getBoolean()` returning `false`.

## License

MIT License — see [LICENSE](LICENSE) for details.
