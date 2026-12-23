package com.arzh.atomiccore;
import com.arzh.atomiccore.multiblock.PatternGrid;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PatternGridTest {
    @Test void countsAndFindsController(){
        var g=new PatternGrid(new String[]{" X ","XCX"," X "},new String[]{"   "," X ","   "});
        assertEquals(3,g.width());assertEquals(2,g.height());assertEquals(6,g.requiredCells());
        assertArrayEquals(new int[]{1,0,1},g.find('C'));assertEquals(5,g.counts().get('X'));}
    @Test void raggedRejected(){assertThrows(IllegalArgumentException.class,
        ()->new PatternGrid(new String[]{"XX","X"}));}
}
