package com.arzh.atomicforge.machine;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
/** Pure multiblock membership diff (audit B4), unit-testable. */
public final class Membership {
    private Membership() {}
    /** Cells linked before that are no longer members: orphans to unlink. */
    public static <T> List<T> orphans(List<T> before, List<T> now) {
        Set<T> keep = new HashSet<>(now);
        List<T> out = new ArrayList<>();
        for (T cell : before) if (!keep.contains(cell)) out.add(cell);
        return out;
    }
    public static <T> boolean changed(List<T> before, List<T> now) {
        return before.size() != now.size() || !new HashSet<>(before).equals(new HashSet<>(now));
    }
}
