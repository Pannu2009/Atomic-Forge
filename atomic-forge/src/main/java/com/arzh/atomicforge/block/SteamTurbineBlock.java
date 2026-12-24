package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.SteamTurbineBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
public class SteamTurbineBlock extends SimpleMachineBlock {
    public static final MapCodec<SteamTurbineBlock> CODEC =
        simpleCodec(SteamTurbineBlock::new);
    public SteamTurbineBlock(Properties props) {
        super(MachineKind.STEAM_TURBINE, props);
        registerFacingDefault();
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,
            BlockState state) {
        return new SteamTurbineBlockEntity(pos, state);
    }
    @Override protected BlockEntityType<? extends SimpleMachineBlockEntity>
            beType() {
        return Phase7Registries.STEAM_TURBINE_BE.get();
    }
}
