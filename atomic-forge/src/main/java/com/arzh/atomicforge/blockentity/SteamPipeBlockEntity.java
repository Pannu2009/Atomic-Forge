package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/**
 * 1000 mB buffer, any fluid. Each tick it equalises with
 * neighbouring pipes (so a line of pipes behaves like one
 * volume instead of a bucket brigade) and pushes into
 * neighbouring non-pipe fluid capabilities. Draft transfer
 * model: simple and loop-safe because equalisation only moves
 * fluid toward the lower fill fraction.
 * TODO(integration): pressure/throughput tiers, per-side
 * extract/insert config, and not pushing back into the tank
 * that just filled it (needs side memory).
 */
public class SteamPipeBlockEntity extends SimpleMachineBlockEntity {
    public SteamPipeBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.STEAM_PIPE_BE.get(), pos, state,
            MachineKind.STEAM_PIPE);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        rateDisplay = Phase7Logic.PIPE_MB_PER_TICK;
        status = tankIn.isEmpty() ? Phase7Logic.Status.IDLE
            : Phase7Logic.Status.RUNNING;
        // Pull from neighbouring drainable outputs so boiler/chiller/etc feed pipes.
        if(tankIn.getFluidAmount()<tankIn.getCapacity()){
          for(Direction dir:Direction.values()){
            BlockPos near=pos.relative(dir);
            if(level.getBlockEntity(near) instanceof SteamPipeBlockEntity) continue;
            IFluidHandler src=level.getCapability(Capabilities.FluidHandler.BLOCK,near,dir.getOpposite());
            if(src==null)continue;
            int space=tankIn.getCapacity()-tankIn.getFluidAmount();
            FluidStack sim=src.drain(space,IFluidHandler.FluidAction.SIMULATE);
            if(sim.isEmpty())continue;
            int filled=tankIn.fill(sim,IFluidHandler.FluidAction.SIMULATE);
            if(filled<=0)continue;
            FluidStack drained=src.drain(filled,IFluidHandler.FluidAction.EXECUTE);
            if(!drained.isEmpty()){tankIn.fill(drained,IFluidHandler.FluidAction.EXECUTE);setChanged();break;}
          }
        }
        if (tankIn.isEmpty()) return;
        int budget = Phase7Logic.PIPE_MB_PER_TICK;
        for (Direction dir : Direction.values()) {
            if (budget <= 0 || tankIn.isEmpty()) break;
            BlockPos near = pos.relative(dir);
            if (level.getBlockEntity(near)
                    instanceof SteamPipeBlockEntity pipe) {
                budget -= equalise(pipe, budget);
                continue;
            }
            IFluidHandler target = level.getCapability(
                Capabilities.FluidHandler.BLOCK, near, dir.getOpposite());
            if (target == null) continue;
            FluidStack offer = tankIn.drain(budget,
                IFluidHandler.FluidAction.SIMULATE);
            int filled = target.fill(offer,
                IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                tankIn.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                budget -= filled;
            }
        }
        if (budget < Phase7Logic.PIPE_MB_PER_TICK) setChanged();
    }
    /** Move fluid toward the emptier pipe; returns mB moved. */
    private int equalise(SteamPipeBlockEntity other, int budget) {
        if (!other.tankIn.isEmpty()
                && other.tankIn.getFluid().getFluid()
                    != tankIn.getFluid().getFluid())
            return 0; // different fluids never mix in a pipe
        int mine = tankIn.getFluidAmount();
        int theirs = other.tankIn.getFluidAmount();
        if (mine <= theirs) return 0;
        int move = Math.min(budget, (mine - theirs) / 2); if(move<=0)return 0;
        FluidStack stack = tankIn.drain(move,
            IFluidHandler.FluidAction.SIMULATE);
        int filled = other.tankIn.fill(stack,
            IFluidHandler.FluidAction.EXECUTE);
        if (filled > 0)
            tankIn.drain(filled, IFluidHandler.FluidAction.EXECUTE);
        return filled;
    }
}
