# Atomic Forge 1.0.0 Testing Report
PASS: CI compile + JUnit logic tests (layout, recipes, cooling, thermal rates, GUI encoding).
NOT TESTED runtime checklist for Ajay:
1. Boot client + dedicated server (Core 1.0.0 + Forge 1.0.0, with/without JEI/Patchouli/Jade).
2. Blueprint hologram + Patchouli book entries/Visualize all tiers; no loading error.
3. Form 7x7x5/11x11x7/16x16x9; red particles 1.5s; orb rings rotate; wrench revalidate/rotate.
4. Copper "+" select Redstone/Prismarine; run; power off pause/resume; redstone pause; upgrades install.
5. Pump -> Chiller cold -> coolant in -> copper recipe -> scalding out -> Boiler -> Steam Pipe -> Turbine FE.
6. Overheat pause/resume; output full; break component/controller no dupe/loss beyond fluids.
7. Save/reload mid-process; JEI transfer; Jade tooltip; netherite off default/on config.
