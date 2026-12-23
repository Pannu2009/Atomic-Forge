package com.arzh.atomiccore.api;
/** Temperature in degrees Celsius, configurable limits. */
public final class TemperatureState {
    private final double min,max,ambient,overheatAt; private double current;
    public TemperatureState(double min,double max,double ambient,double overheatAt){
        this.min=min;this.max=max;this.ambient=ambient;this.overheatAt=overheatAt;this.current=ambient;}
    private double clamp(double v){return Math.max(min,Math.min(max,v));}
    public double current(){return current;} public double min(){return min;} public double max(){return max;}
    public double ambient(){return ambient;} public void set(double v){current=clamp(v);}
    public double heat(double d){current=clamp(current+Math.abs(d));return current;}
    public double cool(double d){current=clamp(current-Math.abs(d));return current;}
    /** Passive cooling/heating toward ambient. */
    public double driftToAmbient(double rate){double d=ambient-current;current=clamp(current+Math.max(-rate,Math.min(rate,d)));return current;}
    public boolean isOverheated(){return current>=overheatAt;}
    public boolean within(double lo,double hi){return current>=lo&&current<=hi;}
    public double fraction(){return max<=min?0:(current-min)/(max-min);}
}
