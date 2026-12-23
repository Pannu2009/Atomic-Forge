package com.arzh.atomiccore.api;
/** Pressure in bar. Independent of fluid quantity. */
public final class PressureState {
    private final double min,max; private double target,current;
    public PressureState(double min,double max,double target){this.min=min;this.max=max;this.target=clamp(target);this.current=min;}
    private double clamp(double v){return Math.max(min,Math.min(max,v));}
    public double current(){return current;} public double min(){return min;} public double max(){return max;}
    public double target(){return target;} public void setTarget(double t){target=clamp(t);}
    public void set(double v){current=clamp(v);}
    public double add(double d){current=clamp(current+d);return current;}
    public double remove(double d){return add(-Math.abs(d));}
    /** Move toward target by at most rate. Returns new pressure. */
    public double approachTarget(double rate){double d=target-current;return add(Math.max(-rate,Math.min(rate,d)));}
    public boolean meets(double required){return current>=required;}
    public boolean within(double lo,double hi){return current>=lo&&current<=hi;}
    public double fraction(){return max<=min?0:(current-min)/(max-min);}
}
