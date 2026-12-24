# Atomic Forge 0.7.1 Testing Report
PASS (CI compile + JUnit, see Actions run): build, recipe catalogue regression, layout/cooling logic tests.
PASS (source scan): zero blueprint/patchouli references in src; version 0.7.1 in build.gradle + mods.toml.
NOT TESTED runtime (builder did not boot Minecraft): GUI spacing in game, orb ring rotation, creative tab without blueprint, boot without Patchouli, machines/fluids, multiplayer, save/reload.
Ajay checklist: boot Core + 0.7.1; open controller GUI (no overlapping text, recipe + list readable); watch orb rings rotate full circle; creative tab has no Blueprint; no guide book / loading error.
