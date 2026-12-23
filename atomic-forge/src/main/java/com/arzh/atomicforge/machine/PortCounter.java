package com.arzh.atomicforge.machine;
import com.arzh.atomicforge.multiblock.ComponentKind;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
/** Counts actual registered port components (one entry per linked cell). */
public final class PortCounter {
    private PortCounter() {}
    public static Map<ComponentKind, Integer> count(List<ComponentKind> kinds) {
        Map<ComponentKind, Integer> out = new EnumMap<>(ComponentKind.class);
        for (ComponentKind k : kinds) if (k.isPort()) out.merge(k, 1, Integer::sum);
        return out;
    }
}
