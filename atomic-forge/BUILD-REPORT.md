# Atomic Forge 0.3.1 — Claude Audit Fix Build Report

Fix release on Phase 3 (0.3.0). Atomic Core 1.0.0 unchanged, required
separate jar, not bundled. All previous releases preserved; this is a
separate release.

## Audit fixes
- **B1 stale capabilities:** every port/controller handler re-checks the
  formed state on each transfer, so a handler cached by a pipe before the
  structure broke moves nothing afterwards. Formation, unformation,
  membership change, orphan unlink and component removal also call
  `level.invalidateCapabilities` so pipes re-query fresh handlers.
- **B2 controller break drops:** breaking the controller drops its whole
  inventory, the active recipe's already-consumed input items, its
  consumed fluid and stored tank water (as water buckets), then unlinks
  and unlights every component. Guarded to run exactly once; a
  formed-state toggle drops nothing.
- **B4 orphan unlink / membership:** revalidation diffs old vs new
  membership (new pure `Membership` helper, unit-tested); cells no longer
  members are unlinked, unlit and capability-invalidated. A component
  linked to a controller that is unformed or no longer lists it in its
  membership is an orphan link and is cleared so it can be claimed again;
  only a formed controller that actually lists the cell blocks claiming.
- **B5 setChanged on transfers:** every real energy/fluid/item transfer
  through any port or the controller runs the controller's
  `markTransferChanged()` (`setChanged()`), so pipe-fed energy/fluids
  are saved instead of vanishing on unload. Simulations never dirty.
- **B6 controller capability directions:** the controller no longer
  exposes raw energy/tank/inventory. Energy is receive-only, items
  insert valid ingredients into input slots and extract only from output
  slots, fluid fill goes to the input tank and drain comes from the
  output tank — same directions as the ports, formed-only.
- **B8 visuals:** formed visuals are reconciled on every revalidation,
  not only on formed/unformed transitions: a component replaced while
  formed lights up, orphan/stale lit blocks go dark, controller included.
- **B9 packets:** block-entity sync is throttled — immediate only on
  structural change (formed/status/size/ports/recipe), otherwise at most
  one packet per 10 ticks with quantised values. Open GUI still receives
  live values through ContainerData.
- **Input jam:** Item Input Port now allows extraction, so wrong/excess
  stacks can be pulled back out. Controller GUI gained real slots:
  2 input (valid ingredients, take back any time), 2 take-only output,
  player inventory + hotbar, shift-click both ways.
- **GUI:** progress bar is a full 8px tall fully inside the panel
  (was 6px and overflowed the bottom edge); fluid in/out are separate
  compact lines (`64000/64000 mB`) instead of one overflowing line;
  panel resized 248x248 with slot frames and labels.

## Changed files
build.gradle + META-INF/neoforge.mods.toml (0.3.1), AtomicForge.java,
block/AcceleratorControllerBlock.java, block/AcceleratorComponentBlock.java,
blockentity/AcceleratorControllerBlockEntity.java,
machine/PortHandlers.java, machine/Membership.java (new),
machine/GuiEncoding.java, menu/AcceleratorMenu.java,
client/AcceleratorScreen.java, src/test/.../Phase3LogicTest.java,
BUILD-REPORT.md, TESTING-REPORT.md,
.github/workflows/atomic-forge.yml (release notes now use the built
version instead of a hardcoded 0.3.0).

## Known limitations
- Not boot-tested in Minecraft by the builder; Ajay runtime test pending.
- Stored water drops as whole buckets on controller break; a sub-1000 mB
  remainder and stored FE are lost (noted, not hidden).
- 11x11/16x16 processing, boiler/pressure progression, coolant, pump,
  heat generator, waste, JEI category, animations: later phases.
- Fluid system is water-only this phase; pressure display/state only.
