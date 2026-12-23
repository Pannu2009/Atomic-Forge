package com.arzh.atomiccore.example;
import com.arzh.atomiccore.AtomicCore;
import com.arzh.atomiccore.api.*;
import com.arzh.atomiccore.machine.*;
import com.arzh.atomiccore.multiblock.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Map;
/**
 * Example machine proving the library: cross-shaped multiblock,
 * shared state, pressure + temperature, FE, fluid, %-recipe
 * (1 iron + 100mB water -> 1 gold, pauses if conditions drop,
 * inputs consumed once at start).
 */
public class ExampleControllerBlockEntity extends AbstractMachineBlockEntity implements MenuProvider {
    public static final MachineRecipe RECIPE=new MachineRecipe("example_iron_to_gold",
        List.of(new ItemStack(Items.IRON_INGOT)),List.of(new ItemStack(Items.GOLD_INGOT)),
        new FluidStack(Fluids.WATER,100),FluidStack.EMPTY,10,20,0,800,200);
    private final RecipeProgress progress=new RecipeProgress(RECIPE.durationTicks());
    private boolean processing=false;
    public static final MultiblockDefinition DEFINITION=new MultiblockDefinition(
        new PatternGrid(new String[]{" X ","XCX"," X "},new String[]{"   "," X ","   "}),
        Map.of('C',new MultiblockDefinition.Requirement(ComponentRole.CONTROLLER,
                   s->s.is(AtomicCore.EXAMPLE_CONTROLLER.get())),
               'X',new MultiblockDefinition.Requirement(ComponentRole.COMPONENT,
                   s->s.is(AtomicCore.EXAMPLE_COMPONENT.get()))));
    public ExampleControllerBlockEntity(BlockPos pos,BlockState bs){
        super(AtomicCore.EXAMPLE_CONTROLLER_BE.get(),pos,bs,
              new MachineState(100000,10000,100,1000),2);}
    @Override public MultiblockDefinition definition(){return DEFINITION;}
    @Override protected int progressPercent(){return progress.percent();}
    @Override protected void machineTick(){
        if(!state.formed){state.status=MachineStatus.UNFORMED;
            state.pressure.remove(0.5);state.temperature.driftToAmbient(0.5);
            if(processing){progress.pause();} return;}
        // Pressure pump: burns FE to build pressure toward target.
        if(state.pressure.current()<state.pressure.target()&&state.energy.consume(5))
            state.pressure.add(1);
        else state.pressure.remove(0.05);
        if(state.temperature.isOverheated()){state.status=MachineStatus.OVERHEATED;
            progress.pause();state.temperature.cool(2);return;}
        if(!processing)tryStart();
        if(processing){
            if(RECIPE.conditionsMet(state)&&state.energy.consume(RECIPE.energyPerTick())){
                progress.resume();state.status=MachineStatus.RUNNING;
                state.temperature.heat(0.4);
                if(progress.tick())finish();
            }else{progress.pause();state.status=MachineStatus.PAUSED;}
        }else{state.status=MachineStatus.IDLE;state.temperature.driftToAmbient(0.5);}
    }
    private void tryStart(){
        ItemStack in=inventory.getStackInSlot(0),out=inventory.getStackInSlot(1);
        if(in.is(Items.IRON_INGOT)&&state.inputTank.getFluidAmount()>=100
           &&(out.isEmpty()||(out.is(Items.GOLD_INGOT)&&out.getCount()<64))){
            in.shrink(1);
            state.inputTank.drain(100,net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            processing=true;progress.start();setChanged();
        }
    }
    private void finish(){
        processing=false;
        ItemStack out=inventory.getStackInSlot(1);
        if(out.isEmpty())inventory.setStackInSlot(1,new ItemStack(Items.GOLD_INGOT));
        else out.grow(1);
        setChanged();
    }
    @Override public Component getDisplayName(){return Component.translatable("block.atomiccore.example_controller");}
    @Nullable @Override public AbstractContainerMenu createMenu(int id,Inventory inv,Player p){
        return new ExampleMenu(id,inv,this);}
}
