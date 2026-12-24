# Atomic Forge 0.7.1 Build Report
Fix build from Ajay's 0.7.0 in-game screenshots (boot OK, structure formed, orb present).
- GUI: coolant/ports text overlap removed; single-column vanilla layout, every line on its own row, truncated to column width; vanilla slot frames; recipe-select popup now light vanilla panel with dark text (was dark-on-dark).
- Orb: both orbit rings now tumble a full 360 degrees around the orb in opposite directions, with 4 marker nodes per ring so rotation is visible.
- Blueprint item removed completely (item, preview renderer/state, recipe, model, texture, lang, creative tab entry, data component).
- Patchouli guide book removed completely (book data, entries, guide_book recipe, optional dependency) — no more "Loading error!".
- 10 recipes, 3D structures, thermal systems, Atomic Core unchanged; Core not bundled.
