package com.arzh.atomicforge.multiblock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeSet;
/** Pure free-size accelerator math (no Minecraft classes, unit-tested).
 *  Square footprint, independent height. Local frame: x,z in [0,width),
 *  y in [0,height), controller on the south wall (z=width-1) at
 *  (left, down). Frame is required on all 12 box edges. The shell must
 *  be complete with no air holes: every shell cell is frame, coil,
 *  port (walls), glass or the controller. Glass is optional only in
 *  that another valid shell block may fill the cell instead of glass;
 *  an open/air shell cell is invalid. The interior must be strict air. */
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

    /** Hard cap for the materialising {@link #candidates} helper.
     *  Validation itself must use {@link #candidateIterator}: with
     *  frame blocks at every scanned distance the full combination
     *  count reaches millions (audit item 1), so it is generated
     *  lazily, one candidate at a time, in priority order. */
    public static final int MAX_MATERIALIZED_CANDIDATES = 4096;

    /** Lazy candidate boxes from frame distances found around the
     *  controller, largest first (a smaller box nested in a larger one
     *  must never qualify instead), then tallest, then left/down
     *  ascending -- exactly the old materialised sort order (its
     *  prev-size tiebreak could never distinguish boxes of equal
     *  width and height, so prevWidth/prevHeight are retained only
     *  for call-site compatibility). Memory is bounded by the
     *  distance lists themselves (at most one entry per scanned
     *  block) plus one width's left/right pairs and the height
     *  pairs (height range is at most 5..32); the Cartesian product
     *  is never built. */
    public static CandidateIterator candidateIterator(
            List<Integer> lefts, List<Integer> rights,
            List<Integer> downs, List<Integer> ups,
            int minWidth, int maxWidth, int minHeight, int maxHeight,
            int prevWidth, int prevHeight) {
        return new CandidateIterator(lefts, rights, downs, ups,
            minWidth, maxWidth, minHeight, maxHeight);
    }

    /** Materialised candidates, truncated at
     *  {@link #MAX_MATERIALIZED_CANDIDATES}. Kept for tests/tools;
     *  structure validation uses the lazy iterator so a frame-dense
     *  scan can never allocate the full combination list. */
    public static List<Dims> candidates(List<Integer> lefts, List<Integer> rights,
            List<Integer> downs, List<Integer> ups,
            int minWidth, int maxWidth, int minHeight, int maxHeight,
            int prevWidth, int prevHeight) {
        List<Dims> out = new ArrayList<>();
        CandidateIterator it = candidateIterator(lefts, rights, downs, ups,
            minWidth, maxWidth, minHeight, maxHeight, prevWidth, prevHeight);
        while (it.hasNext() && out.size() < MAX_MATERIALIZED_CANDIDATES)
            out.add(it.next());
        return out;
    }

    /** One-at-a-time candidate generator; see
     *  {@link #candidateIterator} for ordering and bounds. */
    public static final class CandidateIterator implements Iterator<Dims> {
        private final int[] lefts;
        private final Set<Integer> rights;
        private final int minWidth;
        // Height groups, tallest first: each entry is
        // {height, down0, up0, down1, up1, ...}, downs ascending.
        private final List<int[]> heightGroups = new ArrayList<>();
        private int width;
        private List<int[]> widthPairs = List.of(); // {left, right}, left asc
        private int widthPairIndex;
        private int heightGroupIndex;
        private int heightPairIndex;
        private Dims lookahead;

        private CandidateIterator(List<Integer> leftsIn, List<Integer> rightsIn,
                List<Integer> downsIn, List<Integer> upsIn,
                int minWidth, int maxWidth, int minHeight, int maxHeight) {
            this.minWidth = minWidth;
            this.lefts = normalized(leftsIn, maxWidth);
            this.rights = new HashSet<>();
            for (int r : normalized(rightsIn, maxWidth)) rights.add(r);
            int[] downs = normalized(downsIn, maxHeight);
            Set<Integer> ups = new HashSet<>();
            for (int u : normalized(upsIn, maxHeight)) ups.add(u);
            for (int h = maxHeight; h >= minHeight; h--) {
                List<Integer> group = new ArrayList<>();
                group.add(h);
                for (int dn : downs) {
                    int up = h - 1 - dn;
                    if (up >= 1 && ups.contains(up)) {
                        group.add(dn);
                        group.add(up);
                    }
                }
                if (group.size() > 1)
                    heightGroups.add(group.stream()
                        .mapToInt(Integer::intValue).toArray());
            }
            width = maxWidth + 1;
            advanceWidth();
            lookahead = computeNext();
        }

        /** Sorted unique distances in [1, max], so duplicate or
         *  out-of-range scan entries cannot grow the state. */
        private static int[] normalized(List<Integer> in, int max) {
            TreeSet<Integer> set = new TreeSet<>();
            if (in != null)
                for (Integer v : in)
                    if (v != null && v >= 1 && v <= max) set.add(v);
            return set.stream().mapToInt(Integer::intValue).toArray();
        }

        /** Move to the next smaller width that has at least one
         *  left/right pair; pairs for one width only are held. */
        private void advanceWidth() {
            widthPairs = List.of();
            widthPairIndex = 0;
            heightGroupIndex = 0;
            heightPairIndex = 0;
            while (--width >= minWidth) {
                List<int[]> pairs = new ArrayList<>();
                for (int l : lefts) {
                    int r = width - 1 - l;
                    if (r >= 1 && rights.contains(r))
                        pairs.add(new int[]{l, r});
                }
                if (!pairs.isEmpty() && !heightGroups.isEmpty()) {
                    widthPairs = pairs;
                    return;
                }
            }
        }

        private Dims computeNext() {
            // Order: width desc, height desc, left asc, down asc.
            while (width >= minWidth) {
                if (heightGroupIndex >= heightGroups.size()) {
                    advanceWidth();
                    continue;
                }
                if (widthPairIndex >= widthPairs.size()) {
                    heightGroupIndex++;
                    widthPairIndex = 0;
                    heightPairIndex = 0;
                    continue;
                }
                int[] group = heightGroups.get(heightGroupIndex);
                int pairCount = (group.length - 1) / 2;
                if (heightPairIndex >= pairCount) {
                    widthPairIndex++;
                    heightPairIndex = 0;
                    continue;
                }
                int[] wp = widthPairs.get(widthPairIndex);
                int dn = group[1 + heightPairIndex * 2];
                int up = group[2 + heightPairIndex * 2];
                heightPairIndex++;
                return new Dims(wp[0], wp[1], dn, up);
            }
            return null;
        }

        @Override public boolean hasNext() { return lookahead != null; }

        @Override public Dims next() {
            if (lookahead == null) throw new NoSuchElementException();
            Dims out = lookahead;
            lookahead = computeNext();
            return out;
        }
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
