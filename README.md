# Atomic Core

Reusable NeoForge 1.21.1 machine/multiblock library (Java 21).
Mod ID `atomiccore`, group `com.arzh.atomiccore`, version 1.0.0.

Systems: multiblock framework (any pattern shape), shared machine
state owned by the controller, pressure, temperature, NeoForge fluid
+ FE capabilities, percentage recipes that pause without re-consuming
inputs, change-only server->client sync, GUI helpers, animation math
helpers, and a working example machine.

## Use as a dependency

Players/server install `atomiccore-1.0.0.jar` alongside your mod.
In your `neoforge.mods.toml` add a required dependency on
`atomiccore` version `[1.0.0,)`. For compiling, put the jar (or the
sources jar) on your compile classpath, e.g. a flat-file dependency:

```gradle
dependencies { compileOnly files('libs/atomiccore-1.0.0.jar') }
```

See `docs/API.md` for the API and example usage.

## Example machine

Place an Example Controller, Example Components on its 4 sides and
one on top. Shift-right-click controller: +10000 FE (example only).
Water bucket on controller fills its tank. Put iron in the input
slot: pressure builds, then 1 iron + 100 mB water -> 1 gold over
10 s, pausing if pressure/temperature/energy conditions drop.

## Build

`./gradlew build` (Java 21). Produces `build/libs/atomiccore-1.0.0.jar`
and a sources jar. `./gradlew test` runs the logic tests.

## Atomic Forge design vision

Target look for Atomic Forge (built on Atomic Core): graphite/cyan/orange
industrial identity, connected accelerator ring, hologram energy orb,
controller GUI. Design reference, not in-game screenshots.

![Atomic Forge design vision](docs/design/atomic-forge-vision.png)
