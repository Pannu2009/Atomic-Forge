package com.arzh.atomicforge.multiblock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
/** Pure free-size accelerator math (no Minecraft classes, unit-tested).
 *  Square footprint, independent height. Local frame: x,z in [0,width),
 *  y in [0,height), controller on the south wall (z=width-1) at
 *  (left, down). Frame is required on all 12 box edges; coils may sit
 *  anywhere in the shell (walls/floor/roof); glass is optional and shell
 *  cells may be open; the interior volume must stay clear. */
public final class FreeSizeLogic {
    public static final int MIN_WIDTH = 7;
    public static final int DEFAULT_MAX_WIDTH = 64;
    public static final int ABSOLUTE_MAX_WIDTH = 128;
    public static final int MIN_HEIGHT = 5;
    public static final int MAX_HEIGHT = 32;
    /** Formation minimum (configurable). Deliberately below the 19
     *  coil-or-port cells of a classic 7x7 so a classic build with
     *  ports replacing coils still forms; recipe gates are separate. */
    public static final int DEFAULT_MIN_COILS = 12;
    public static final int BASE_COILS = 19;
    public static final int BASE_COOLANT_MB_PER_SEC = 50;

    public enum Stage {
        CHECKING_FRAME("Checking frame"),
        MEASURING("Measuring dimensions"),
        COUNTING_COILS("Counting coils"),
        CHECKING_PORTS("Checking ports"),
        CALCULATING("Calculating operating requirements"),
        FORMED("Structure formed"),
        WAITING_CHUNKS("Waiting for chunks"),
        INVALID("Invalid structure");
        public final String label;
        Stage(String label) { this.label = label; }
        public static Stage byCode(int code) {
            Stage[] v = values();
            return code >= 0 && code < v.length ? v[code] : INVALID;
        }
    }

    /** Candidate box relative to the controller: left/right are the
     *  distances to the two vertical corner pillars in the controller
     *  wall, down/up the distances to the bottom/top frame edges. */
    public record Dims(int left, int right, int down, int up) {
        public int width() { return left + right + 1; }
        public int height() { return down + up + 1; }
        public long volume() { return (long) width() * width() * height(); }
    }

    public enum CellKind { EDGE, SHELL_WALL, SHELL_FLOOR_ROOF, INTERIOR, CONTROLLER }

    private FreeSizeLogic() {}

    public static CellKind kindAt(Dims d, int x, int y, int z) {
        int w = d.width(), h = d.height();
        if (x < 0 || z < 0 || x >= w || z >= w || y < 0 || y >= h)
            throw new IllegalArgumentException("outside box");
        if (x == d.left() && y == d.down() && z == w - 1) return CellKind.CONTROLLER;
        int boundary = 0;
        if (x == 0 || x == w - 1) boundary++;
        if (z == 0 || z == w - 1) boundary++;
        if (y == 0 || y == h - 1) boundary++;
        if (boundary >= 2) return CellKind.EDGE;
        if (boundary == 0) return CellKind.INTERIOR;
        return (y == 0 || y == h - 1) ? CellKind.SHELL_FLOOR_ROOF : CellKind.SHELL_WALL;
    }

    /** All dimension combinations from frame distances found around the
     *  controller, largest first (a smaller box nested in a larger one
     *  must never qualify instead), preferring the previously formed
     *  dimensions on ties so live edits do not flip the box. */
    public static List<Dims> candidates(List<Integer> lefts, List<Integer> rights,
            List<Integer> downs, List<Integer> ups,
            int minWidth, int maxWidth, int minHeight, int maxHeight,
            int prevWidth, int prevHeight) {
        List<Dims> out = new ArrayList<>();
        for (int l : lefts) for (int r : rights) {
            int w = l + r + 1;
            if (w < minWidth || w > maxWidth) continue;
            for (int dn : downs) for (int up : ups) {
                int h = dn + up + 1;
                if (h < minHeight || h > maxHeight) continue;
                out.add(new Dims(l, r, dn, up));
            }
        }
        out.sort(Comparator
            .comparingInt(Dims::width).reversed()
            .thenComparing(Comparator.comparingInt(Dims::height).reversed())
            .thenComparingInt(d -> Math.abs(d.width() - prevWidth)
                + Math.abs(d.height() - prevHeight)));
        return out;
    }

    /** Progress multiplier: sqrt(coils/base), minimum 1x. */
    public static double speed(int coils, int baseCoils) {
        if (coils <= 0) return 1.0;
        int base = Math.max(1, baseCoils);
        return Math.max(1.0, Math.sqrt(coils / (double) base));
    }
    public static double speed(int coils) { return speed(coils, BASE_COILS); }

    /** FE/t = base * speed^1.5, overflow-capped. Total FE per craft
     *  therefore grows as speed^0.5: faster, never cheaper. */
    public static int energyPerTick(int baseEnergyPerTick, double speed) {
        if (baseEnergyPerTick <= 0) return 0;
        double v = baseEnergyPerTick * Math.pow(Math.max(1.0, speed), 1.5);
        return (int) Math.min(Integer.MAX_VALUE / 2L, Math.max(1L, Math.round(v)));
    }

    /** Coolant drain mB/s = base * speed (total per craft grows only
     *  through the shorter run being offset: rate up, time down). */
    public static int coolantRateMbPerSec(int baseRate, double speed) {
        if (baseRate <= 0) return 0;
        return (int) Math.min(1_000_000L,
            Math.max(1L, Math.round(baseRate * Math.max(1.0, speed))));
    }

    /** Idle drain scales gently with speed: 5 FE/t at 1x. */
    public static int idleDrainFePerTick(double speed) {
        return (int) Math.max(1L, Math.round(5.0 * Math.max(1.0, speed)));
    }

    /** Dry heat climb degC/tick: 2.5 at 1x, scaling with speed so a
     *  bigger machine heats (and must be cooled) proportionally. */
    public static double heatGenPerTick(double speed) {
        return 2.5 * Math.max(1.0, speed);
    }

    /** Separate width and coil gates; bigger satisfies smaller. */
    public static boolean gatesMet(int width, int coils, int minWidth, int minCoils) {
        return width >= minWidth && coils >= minCoils && minWidth > 0;
    }

    /** Legacy min_ring -> {minWidth, minCoils}. Starter gate 14 coils
     *  (not 19) so a classic 7x7 with ports still runs starter recipes;
     *  11/48 and 16/80 keep classic 11/16 builds passing with ports,
     *  netherite keeps its premium 16/100 in shipped JSON. */
    public static int[] legacyGates(int minRing) {
        return switch (minRing) {
            case 7 -> new int[]{7, 14};
            case 11 -> new int[]{11, 48};
            case 16 -> new int[]{16, 80};
            default -> new int[]{0, 0};
        };
    }

    /** Clamp config bounds so max >= min and nothing is zero/negative. */
    public static int clampMaxWidth(int configured) {
        return Math.max(MIN_WIDTH, Math.min(ABSOLUTE_MAX_WIDTH, configured));
    }
    public static int clampMaxHeight(int configured) {
        return Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, configured));
    }
}
