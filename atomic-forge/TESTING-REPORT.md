# Atomic Forge 0.3.1 — Audit Fix Testing Report

Builder has no Minecraft runtime in this environment. Logic/compile
tests run in GitHub Actions CI (./gradlew build incl. JUnit). Runtime
items are honestly marked NOT TESTED until Ajay boots it.

| # | Test | Result |
|---|------|--------|
| B1 | Pipe handler cached, break coil: transfers stop; reform: pipes work again | NOT TESTED runtime; code: active-check per transfer + invalidateCapabilities on formation/membership/removal |
| B2 | Break controller mid-recipe: inventory + consumed inputs drop, components unlight | NOT TESTED runtime; code reviewed, drop-once guard |
| B4 | Replace a port with a coil while formed: old link cleared, counts update | NOT TESTED runtime; PASS logic (Membership orphan diff unit test) |
| B5 | Pipe FE/water in, save+quit, reload: amounts kept | NOT TESTED runtime; code: onChange -> setChanged on every real transfer |
| B6 | Pipe on controller: cannot extract FE, drain input tank, or pull input items | NOT TESTED runtime; code: direction-restricted controller handlers |
| B8 | Replace component while formed: new block lights; break ring: all go dark | NOT TESTED runtime; code: visuals reconciled every revalidation |
| B9 | Idle formed machine: no per-tick block packets | NOT TESTED runtime; code: 10-tick throttle + structural-only immediate |
| Jam | Wrong item in input: extract via port or GUI slot | NOT TESTED runtime; input port extraction + GUI slots added |
| GUI | Slots work, shift-click, progress bar inside panel, fluid lines fit | NOT TESTED runtime; PASS logic (compact text unit test), layout coordinates checked |
| - | Port counts / GUI encoding / recipes / layout | PASS logic (unit tests, CI) |
| - | Clean Gradle build | CI result in release run |

Ajay runtime checklist: form 7x7, feed FE + 8 coal, break a coil
mid-run (pipes stop, progress pauses), reform (resumes), break the
controller mid-recipe (coal drops back), open GUI and shift-click
ingredients in / diamond out.
