package com.arzh.atomiccore.example;
import com.arzh.atomiccore.AtomicCore;
import com.arzh.atomiccore.machine.AbstractComponentBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
public class ExampleComponentBlockEntity extends AbstractComponentBlockEntity {
    public ExampleComponentBlockEntity(BlockPos pos,BlockState bs){
        super(AtomicCore.EXAMPLE_COMPONENT_BE.get(),pos,bs);}
}
