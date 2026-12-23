package com.arzh.atomiccore.multiblock;
import java.util.*;
/** Pure structure pattern: layers of rows of chars. ' ' = any/air, 'C' = controller. */
public final class PatternGrid {
    private final List<String[]> layers; private final int width,height,depth;
    public PatternGrid(String[]... layers){
        this.layers=List.of(layers); this.height=layers.length;
        this.depth=layers.length==0?0:layers[0].length;
        this.width=depth==0?0:layers[0][0].length();
        for(String[] layer:layers){if(layer.length!=depth)throw new IllegalArgumentException("ragged layer");
            for(String row:layer)if(row.length()!=width)throw new IllegalArgumentException("ragged row");}
    }
    public int width(){return width;} public int height(){return height;} public int depth(){return depth;}
    public char at(int x,int y,int z){return layers.get(y)[z].charAt(x);}
    public Map<Character,Integer> counts(){Map<Character,Integer>m=new HashMap<>();
        for(String[]l:layers)for(String r:l)for(char c:r.toCharArray())if(c!=' ')m.merge(c,1,Integer::sum);return m;}
    /** [x,y,z] of first occurrence, or null. */
    public int[] find(char c){for(int y=0;y<height;y++)for(int z=0;z<depth;z++)for(int x=0;x<width;x++)
        if(at(x,y,z)==c)return new int[]{x,y,z};return null;}
    public int requiredCells(){return counts().values().stream().mapToInt(Integer::intValue).sum();}
}
