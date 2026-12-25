# Atomic Forge 1.0.4 — Audit Report
- Steam trickle: fixed total pressure*100 mB enforced, debt before progress, pause Pressurizing if share unpaid.
- Speed/tier: FE/t, steam, coolant rates scale with progress speed; totals fixed (FE +5%/speed level).
- Performance/security: recipe cache invalidated on reload/tags/recipes-updated, setChanged throttled 10t (discrete forced), select-recipe packet 5t/player cooldown, isLoaded guards, port handlers gated on formed/linked/not-removed.
- Core 10 + 4 extra fixed recipes preserved; no pipes/turbine/wrench/steam bucket; no orange/arrows; Claude GUI/hologram preserved; no new textures.
- Runtime NOT TESTED by builder.
