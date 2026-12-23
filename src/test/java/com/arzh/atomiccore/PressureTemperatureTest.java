package com.arzh.atomiccore;
import com.arzh.atomiccore.api.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PressureTemperatureTest {
    @Test void pressureClampsAndApproaches(){var p=new PressureState(0,100,60);
        p.add(200);assertEquals(100,p.current());p.remove(30);assertEquals(70,p.current());
        p.approachTarget(5);assertEquals(65,p.current());assertTrue(p.meets(60));assertFalse(p.meets(70));}
    @Test void temperatureHeatsCoolsOverheats(){var t=new TemperatureState(-50,1000,20,900);
        t.heat(100);assertEquals(120,t.current());t.driftToAmbient(10);assertEquals(110,t.current());
        t.set(950);assertTrue(t.isOverheated());t.cool(100);assertFalse(t.isOverheated());}
    @Test void progressPausesWithoutLoss(){var r=new RecipeProgress(200);r.start();
        for(int i=0;i<50;i++)assertFalse(r.tick());assertEquals(25,r.percent());
        r.pause();assertFalse(r.tick());assertEquals(25,r.percent());
        r.resume();boolean done=false;for(int i=0;i<150;i++)done=r.tick();assertTrue(done);assertEquals(100,r.percent());}
}
