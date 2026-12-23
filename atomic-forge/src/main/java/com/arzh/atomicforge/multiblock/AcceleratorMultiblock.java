package com.arzh.atomicforge.multiblock;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.multiblock.ComponentRole;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import com.arzh.atomiccore.multiblock.PatternGrid;
import java.util.Map;
/** Placeholder structure: controller alone. Ring pattern replaces this later. */
public final class AcceleratorMultiblock {
    public static final MultiblockDefinition PLACEHOLDER = new MultiblockDefinition(
        new PatternGrid(new String[]{"C"}),
        Map.of('C', new MultiblockDefinition.Requirement(ComponentRole.CONTROLLER,
            s -> s.is(ModRegistries.CONTROLLER.get()))));
    private AcceleratorMultiblock() {}
}
