# Atomic Forge 1.0.3 — Audit Report
- Full-mod review: hologram loop reset traced to time*speed discontinuity + scan modulo + controller texture frame reset; all fixed (accumulated phase, ping-pong).
- Connected textures were wrong-axis (full frame per exposed face; coil link hidden on shared interface; framed panel coil texture). Fixed: per-edge glass strips conditioned on in-plane neighbours, skipRendering between panes, tileable formed coil side/top/bottom, coil_link removed.
- Orange accents removed from hologram progress ring/comets/particles (cyan/violet).
- Recipes: approved core 10 unchanged (test-enforced); 4 additions fixed-output, pressure 35/60/55/90 bar, no exploitable loop (outputs are sinks).
- Known limits: runtime not boot-tested by builder; glass roof edge-strip rotation should be eyeballed in game; repo visibility is owner's call.
- Follow-up review fixes in same 1.0.3: pickaxe tag for machines/glass, upgrade refund, fluid-jam guard, Jade steam sync, Patchouli stale text, sound spam, swarm pop.
