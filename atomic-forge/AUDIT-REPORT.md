# Atomic Forge 0.3.1 — Claude Audit, Bug by Bug

Each finding was checked against the 0.3.0 source before fixing.
"Confirmed" = the faulty code path was present in 0.3.0 (code
inspection; builder has no Minecraft runtime, so no runtime repro).
Test result is PASS only for logic/unit/CI checks; everything needing
in-game verification is NOT TESTED until Ajay boots 0.3.1.

## B1 — Stale capabilities after structure breaks
- Finding: pipes cache capability handlers; when the ring unformed,
  nothing invalidated them, so a cached handler could keep moving
  energy/items/fluids into an unformed machine.
- Confirmed: YES. 0.3.0 returned handlers gated only at query time
  (`formed(be)` check in the provider); transfers never re-checked,
  and `invalidateCapabilities` was never called anywhere.
- Files changed: `machine/PortHandlers.java`, `AtomicForge.java`,
  `blockentity/AcceleratorControllerBlockEntity.java`,
  `block/AcceleratorComponentBlock.java`
- Fix: every handler view takes an `active` supplier and re-checks
  `state.formed` on each transfer (simulate included for validity
  checks); formation, unformation, membership change, orphan unlink
  and component removal call `level.invalidateCapabilities(pos)` for
  the controller and affected cells so pipes re-query.
- Test: NOT TESTED runtime. CI build PASS.

## B2 — Controller break loses items / active inputs
- Finding: breaking the controller deleted its inventory and the
  active recipe's already-consumed inputs; components stayed linked
  and lit.
- Confirmed: YES. 0.3.0 controller block had no `onRemove` handling
  at all; inventory/active recipe lived only in the block entity.
- Files changed: `block/AcceleratorControllerBlock.java`,
  `blockentity/AcceleratorControllerBlockEntity.java`
- Fix: `onControllerRemoved()` (once-only guard, ignores formed-state
  toggles) drops all inventory stacks, refunds the active recipe's
  consumed input items, drops consumed + stored tank water as water
  buckets, then unlights/unlinks/invalidates every component and
  clears counts/state.
- Known remainder: sub-1000 mB water remainder and stored FE are lost.
- Test: NOT TESTED runtime. CI build PASS.

## B4 — Orphan links / membership never cleaned
- Finding: components kept `controllerPos` links after leaving the
  structure; a stale link could block another controller from
  claiming the component (`claimedByOther` only checked the other
  controller was formed, not that the cell was still its member).
- Confirmed: YES. 0.3.0 unlinked only the full old list on unform;
  membership changes while staying formed never unlinked leavers.
- Files changed: `blockentity/AcceleratorControllerBlockEntity.java`,
  `machine/Membership.java` (new), `Phase3LogicTest.java`
- Fix: revalidation diffs old vs new membership (`Membership.orphans`,
  unit-tested); leavers are unlinked, unlit, invalidated. A link whose
  controller is unformed or no longer lists the cell is treated as an
  orphan and cleared during claiming; only a formed controller that
  actually lists the cell blocks the claim.
- Test: PASS logic (Membership unit tests in CI). Runtime NOT TESTED.

## B5 — Transfers never mark the controller dirty
- Finding: energy/fluid/item transfers through ports changed shared
  state without `setChanged()`, so pipe-fed resources could vanish
  on save/unload.
- Confirmed: YES for energy/fluid (Core tanks/energy have no dirty
  callback). Item inventory had `onContentsChanged -> setChanged`
  from Atomic Core, but direct stack shrink/grow paths relied on
  callers.
- Files changed: `machine/PortHandlers.java`, `AtomicForge.java`,
  `blockentity/AcceleratorControllerBlockEntity.java`
- Fix: every handler view takes an `onChange` callback
  (`markTransferChanged()` -> `setChanged()`) fired only on real
  (non-simulated, non-zero) transfers.
- Test: NOT TESTED runtime (needs pipe + save/reload). CI build PASS.

## B6 — Controller capabilities unrestricted
- Finding: pipes on the controller itself got the raw energy storage
  (extractable), the raw input tank (drainable) and the raw inventory
  (insert anywhere, extract anything), bypassing all port directions.
- Confirmed: YES. 0.3.0 registered `be.state.energy`,
  `be.state.inputTank`, `be.inventory` directly.
- Files changed: `AtomicForge.java`, `machine/PortHandlers.java`
- Fix: controller uses the same direction-restricted views as ports:
  energy receive-only; items insert valid ingredients to slots 0-1,
  extract only slots 2-3; fluid fill to input tank, drain from output
  tank; all formed-only (see B1).
- Test: NOT TESTED runtime. CI build PASS.

## B8 — Formed visuals go stale
- Finding: energised (`formed`) block models only updated on
  formed/unformed transitions; a component replaced while formed
  stayed dark, and stale lit blocks could remain after membership
  changes.
- Confirmed: YES. 0.3.0 called `setFormedVisuals` only when
  `wasFormed` flipped.
- Files changed: `blockentity/AcceleratorControllerBlockEntity.java`
- Fix: visuals reconciled on every revalidation (complete: members
  lit, orphans dark; incomplete: all previous members dark, controller
  included). `setBlock` only fires where the state actually differs.
- Test: NOT TESTED runtime. CI build PASS.

## B9 — Sync packet spam
- Finding: `syncIfChanged` ran every tick and the hash included
  unquantised energy/temperature, so a running (or merely warm)
  machine sent a block-entity packet nearly every tick.
- Confirmed: YES. Core hash uses raw energy + temp x10; Forge
  override called `super` unconditionally each tick.
- Files changed: `blockentity/AcceleratorControllerBlockEntity.java`
- Fix: structural changes (formed/status/size/ports/recipe) sync
  immediately; everything else is quantised (FE/1000, mB/100, whole
  degrees) and throttled to at most one packet per 10 ticks. Open GUI
  still gets live values via ContainerData.
- Test: NOT TESTED runtime. CI build PASS.

## Input jam — no way to extract from input
- Finding: Item Input Port was insert-only and the GUI had no slots,
  so a wrong/excess stack jammed the machine with no recovery.
- Confirmed: YES. 0.3.0 `insertOnly` extract returned EMPTY; menu
  was info-only with zero slots.
- Files changed: `machine/PortHandlers.java`, `menu/AcceleratorMenu.java`,
  `client/AcceleratorScreen.java`, `AtomicForge.java`
- Fix: input port allows extraction; GUI gained 2 input slots (valid
  ingredients, take back any time), 2 take-only output slots, player
  inventory + hotbar, shift-click both directions.
- Test: NOT TESTED runtime. CI build PASS.

## GUI progress bar height / overflow
- Finding: progress bar was 6px tall at y+146 in a 170px panel with
  content starting at y+22 — it overflowed the panel bottom edge.
- Confirmed: YES (22 + 152 = 174 > 170).
- Files changed: `client/AcceleratorScreen.java`, `menu/AcceleratorMenu.java`
- Fix: panel 248x248, compact info column, progress bar 160x8 fully
  inside the panel (ends 1px above player inventory rows), slot
  frames/labels added.
- Test: PASS layout arithmetic (bar bottom = top+169, player rows
  start top+170, hotbar ends top+246 of 248). Runtime NOT TESTED.

## GUI fluid text overflow
- Finding: fluid in + out on one line
  (`Fluid in: 64000 / 64000 mB  out: 64000 / 64000 mB`) overflowed
  the 220px panel.
- Confirmed: YES.
- Files changed: `client/AcceleratorScreen.java`,
  `machine/GuiEncoding.java`, `Phase3LogicTest.java`
- Fix: separate compact lines `Fluid in: 64000/64000 mB` /
  `Fluid out: 64000/64000 mB` via `GuiEncoding.fluidText`
  (unit-tested length fits the info column).
- Test: PASS logic (unit test). Runtime NOT TESTED.

## Build / release
- Version 0.3.1 (`build.gradle`, `neoforge.mods.toml`).
- Commit `4626c8e`, Actions run 51470943508: success (clean build +
  JUnit). Release `atomicforge-4`, separate; `atomicforge-1/2/3` and
  `atomiccore-3` preserved, Atomic Core untouched.
- Jar verified: `atomicforge-0.3.1.jar`, 99,354 bytes, 145 entries,
  sha256 `6e321c1a2d8d1f644e8a31bcb466fd2dfdf245089a177ce516a880c4ebf9bbf8`,
  modId `atomicforge` version `0.3.1`, zero `com/arzh/atomiccore/`
  classes (Core is a separate required jar).
- Release assets: jar, sources jar, source zip, BUILD-REPORT.md,
  TESTING-REPORT.md, AUDIT-REPORT.md (this file).
