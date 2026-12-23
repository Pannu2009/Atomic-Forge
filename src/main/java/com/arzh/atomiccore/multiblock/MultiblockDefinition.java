package com.arzh.atomiccore.multiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import java.util.function.Predicate;
/**
 * Reusable multiblock definition from a PatternGrid. Char meanings are
 * supplied by the using mod, so any shape works, not only rings.
 * 'C' must appear once and marks the controller origin.
 */
public final class MultiblockDefinition {
    public record Requirement(ComponentRole role, Predicate<BlockState> matcher) {}
    public record Cell(BlockPos offset, char symbol, ComponentRole role) {}
    public record Result(boolean formed, int matched, int total, List<BlockPos> missing) {}
    private final PatternGrid grid; private final Map<Character,Requirement> reqs;
    private final List<Cell> cells; private final int[] origin;
    public MultiblockDefinition(PatternGrid grid, Map<Character,Requirement> reqs){
        this.grid=grid; this.reqs=Map.copyOf(reqs);
        this.origin=grid.find('C');
        if(origin==null)throw new IllegalArgumentException("pattern needs a 'C' controller cell");
        List<Cell> list=new ArrayList<>();
        for(int y=0;y<grid.height();y++)for(int z=0;z<grid.depth();z++)for(int x=0;x<grid.width();x++){
            char c=grid.at(x,y,z); if(c==' ')continue;
            Requirement r=reqs.get(c);
            if(r==null)throw new IllegalArgumentException("no requirement for '"+c+"'");
            list.add(new Cell(new BlockPos(x-origin[0],y-origin[1],z-origin[2]),c,r.role()));
        }
        this.cells=List.copyOf(list);
    }
    public List<Cell> cells(){return cells;}
    public int width(){return grid.width();} public int height(){return grid.height();} public int depth(){return grid.depth();}
    public List<Cell> ports(){return cells.stream().filter(c->c.role()!=ComponentRole.COMPONENT&&c.role()!=ComponentRole.CONTROLLER).toList();}
    /** Validate structure around controller position. Server or client read-only. */
    public Result validate(Level level, BlockPos controllerPos){
        int matched=0; List<BlockPos> missing=new ArrayList<>();
        for(Cell cell:cells){
            BlockPos pos=controllerPos.offset(cell.offset());
            if(reqs.get(cell.symbol()).matcher().test(level.getBlockState(pos)))matched++;
            else missing.add(pos);
        }
        return new Result(missing.isEmpty(),matched,cells.size(),List.copyOf(missing));
    }
}
