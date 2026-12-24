package com.arzh.atomicforge.multiblock;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.multiblock.ComponentRole;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import com.arzh.atomiccore.multiblock.PatternGrid;
import java.util.EnumMap;
import java.util.Map;
/**
 * Atomic Core multiblock definitions per accelerator size (south-facing
 * reference orientation). The controller validates all four rotations and
 * explicit component linking itself; these definitions describe the shape
 * through the shared Core API. F=frame corner, X=coil-or-port, C=controller.
 */
public final class AcceleratorMultiblock {
    private static final Map<AcceleratorSize, MultiblockDefinition> DEFS =
        new EnumMap<>(AcceleratorSize.class);
    static {
        for (AcceleratorSize s : AcceleratorSize.values()) DEFS.put(s, build(s));
    }
    private static MultiblockDefinition build(AcceleratorSize s) {
        int n = s.size(), cx = s.controllerOffsets()[0];
        String[] rows = new String[n];
        for (int z = 0; z < n; z++) {
            StringBuilder row = new StringBuilder(n);
            for (int x = 0; x < n; x++) {
                row.append(switch (AcceleratorLayout.kindAt(n, cx, x, z)) {
                    case CONTROLLER -> 'C';
                    case FRAME -> 'F';
                    case COIL_OR_PORT -> 'X';
                    case GLASS -> 'G';
                    case INTERIOR -> ' ';
                });
            }
            rows[z] = row.toString();
        }
        return new MultiblockDefinition(new PatternGrid(rows), Map.of(
            'C', new MultiblockDefinition.Requirement(ComponentRole.CONTROLLER,
                st -> st.is(ModRegistries.CONTROLLER.get())),
            'F', new MultiblockDefinition.Requirement(ComponentRole.COMPONENT,
                st -> st.is(ModRegistries.STRUCTURAL_FRAME.get())),
            'X', new MultiblockDefinition.Requirement(ComponentRole.PORT_IN,
                st -> ModRegistries.isCoilOrPort(st))));
    }
    public static MultiblockDefinition definition(AcceleratorSize size) {
        return DEFS.get(size);
    }
    private AcceleratorMultiblock() {}
}
