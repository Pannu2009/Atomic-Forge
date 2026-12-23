package com.arzh.atomiccore.api;
/** Percentage-based recipe progress. Pausing never loses progress. */
public final class RecipeProgress {
    private final int durationTicks; private int elapsed; private boolean active,paused;
    public RecipeProgress(int durationTicks){this.durationTicks=Math.max(1,durationTicks);}
    public void start(){active=true;paused=false;elapsed=0;}
    public void pause(){if(active)paused=true;}
    public void resume(){paused=false;}
    public void cancel(){active=false;paused=false;elapsed=0;}
    /** Advance one tick if running. Returns true when complete. */
    public boolean tick(){if(!active||paused)return false;elapsed++;if(elapsed>=durationTicks){active=false;return true;}return false;}
    public boolean isActive(){return active;} public boolean isPaused(){return paused;}
    public int elapsed(){return elapsed;} public int duration(){return durationTicks;}
    public void setElapsed(int e){elapsed=Math.max(0,Math.min(durationTicks,e));}
    public void setActive(boolean a){active=a;}
    public double fraction(){return (double)elapsed/durationTicks;}
    public int percent(){return (int)Math.round(fraction()*100);}
}
