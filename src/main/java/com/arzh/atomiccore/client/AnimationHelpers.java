package com.arzh.atomiccore.client;
/** Pure client animation math helpers. No rendering engine. */
public final class AnimationHelpers {
    private AnimationHelpers(){}
    public static double circularX(double radius,double angleRad){return Math.cos(angleRad)*radius;}
    public static double circularZ(double radius,double angleRad){return Math.sin(angleRad)*radius;}
    /** Angle for an object orbiting once per periodTicks. */
    public static double orbitAngle(long gameTime,float partialTick,int periodTicks,double phase){
        return ((gameTime+partialTick)/Math.max(1,periodTicks))*Math.PI*2+phase;}
    public static double lerp(double a,double b,double t){return a+(b-a)*Math.max(0,Math.min(1,t));}
    /** 0..1 pulse intensity scaled by pressure fraction. */
    public static double pressurePulse(long gameTime,float partialTick,double pressureFraction){
        return (0.5+0.5*Math.sin((gameTime+partialTick)*0.3))*Math.max(0,Math.min(1,pressureFraction));}
    /** Heat glow 0..1 from temperature fraction. */
    public static double heatGlow(double tempFraction){double f=Math.max(0,Math.min(1,tempFraction));return f*f;}
    public static double progressAngle(double progressFraction){return progressFraction*Math.PI*2;}
}
