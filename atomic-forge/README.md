# Atomic Forge

Standalone NeoForge 1.21.1 technology mod. Foundation library: Atomic Core
(`com.arzh.atomiccore:atomiccore:1.0.0`, required dependency, not bundled).

Phase 1: project foundation only - placeholder controller block, creative tab,
config, clean packages. Accelerator comes in a later phase.

Build: put `atomiccore-1.0.0.jar` in `libs/`, then `./gradlew build`.
CI (`.github/workflows/atomic-forge.yml`) builds Atomic Core first, then this.
