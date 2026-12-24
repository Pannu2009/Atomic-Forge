# Atomic Forge 1.0.1 Audit Report
- Jade Invalid bug: detail was never synced to client; now saved + update-tagged + in sync hash.
- Placement bug: GUI opened on any click; now empty-hand only, holding a block places it.
- Pressure gate checked before consuming inputs; compressor costs FE; reaction consumes pressure.
- Temp GUI encoding split (100k overflows short x10); compact number text.
- Known: pressure/temp values are first balance pass; runtime unverified.
