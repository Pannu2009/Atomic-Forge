# Atomic Core

Reusable NeoForge 1.21.1 machine/multiblock library (Java 21).
Mod ID `atomiccore`, group `com.arzh.atomiccore`, version 1.0.1.

Systems: multiblock framework (any pattern shape), shared machine
state owned by the controller, pressure, temperature, NeoForge fluid
+ FE capabilities, percentage recipes that pause without re-consuming
inputs, change-only server->client sync, GUI helpers, animation math
helpers.

Library only: Atomic Core adds no blocks, items or creative tab
to the game. It is a required dependency for mods built on it,
such as Atomic Forge.

## Use as a dependency

Players/server install `atomiccore-1.0.1.jar` alongside your mod.
In your `neoforge.mods.toml` add a required dependency on
`atomiccore` version `[1.0.0,)`. For compiling, put the jar (or the
sources jar) on your compile classpath, e.g. a flat-file dependency:

```gradle
dependencies { compileOnly files('libs/atomiccore-1.0.1.jar') }
```

See `docs/API.md` for the API.

## Build

`./gradlew build` (Java 21). Produces `build/libs/atomiccore-1.0.1.jar`
and a sources jar. `./gradlew test` runs the logic tests.
