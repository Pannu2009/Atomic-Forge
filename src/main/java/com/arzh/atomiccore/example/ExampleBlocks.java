package com.arzh.atomiccore.example;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
public final class ExampleBlocks {
    private ExampleBlocks(){}
    public static class Controller extends BaseEntityBlock {
        public static final MapCodec<Controller> CODEC=simpleCodec(Controller::new);
        public Controller(Properties p){super(p);}
        @Override protected MapCodec<? extends BaseEntityBlock> codec(){return CODEC;}
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState bs){
            return new ExampleControllerBlockEntity(pos,bs);}
        @Override public RenderShape getRenderShape(BlockState bs){return RenderShape.MODEL;}
        @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
                Level level,BlockState bs,BlockEntityType<T> type){
            return level.isClientSide?null:createTickerHelper(type,
                com.arzh.atomiccore.AtomicCore.EXAMPLE_CONTROLLER_BE.get(),
                AbstractMachineBlockEntity::serverTick);}
        @Override protected InteractionResult useWithoutItem(BlockState bs,Level level,BlockPos pos,
                Player player,BlockHitResult hit){
            if(!level.isClientSide&&level.getBlockEntity(pos) instanceof ExampleControllerBlockEntity be){
                ItemStack held=player.getMainHandItem();
                if(player.isShiftKeyDown()){be.state.energy.receiveEnergy(10000,false);
                    player.displayClientMessage(Component.literal("+10000 FE (example)"),true);}
                else if(held.is(Items.WATER_BUCKET)){
                    be.state.inputTank.fill(new FluidStack(Fluids.WATER,1000),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    if(!player.isCreative())player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.BUCKET));
                }else player.openMenu(be,pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
    public static class Component extends BaseEntityBlock {
        public static final MapCodec<Component> CODEC=simpleCodec(Component::new);
        public Component(Properties p){super(p);}
        @Override protected MapCodec<? extends BaseEntityBlock> codec(){return CODEC;}
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState bs){
            return new ExampleComponentBlockEntity(pos,bs);}
        @Override public RenderShape getRenderShape(BlockState bs){return RenderShape.MODEL;}
        @Override protected InteractionResult useWithoutItem(BlockState bs,Level level,BlockPos pos,
                Player player,BlockHitResult hit){
            if(!level.isClientSide&&level.getBlockEntity(pos) instanceof ExampleComponentBlockEntity be){
                var c=be.controller();
                player.displayClientMessage(Component.literal(c==null?"No controller found":
                    "Shared state: "+c.state.status+" "+(int)c.state.pressure.current()+" bar"),true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}
