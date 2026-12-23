package com.arzh.atomiccore.client;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
/** Reusable machine GUI drawing helpers. Layout stays with the using mod. */
public final class GuiHelpers {
    private GuiHelpers(){}
    public static void panel(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xFF1B2A30); g.fill(x,y,x+w,y+1,0xFF3FA7C4);
        g.fill(x,y+h-1,x+w,y+h,0xFF0D161A); g.fill(x,y,x+1,y+h,0xFF3FA7C4); g.fill(x+w-1,y,x+w,y+h,0xFF0D161A);}
    /** Vertical gauge filled from bottom. fraction 0..1. */
    public static void gauge(GuiGraphics g,int x,int y,int w,int h,double fraction,int color){
        g.fill(x,y,x+w,y+h,0xFF0D161A);
        int fh=(int)(h*Math.max(0,Math.min(1,fraction)));
        g.fill(x+1,y+h-fh,x+w-1,y+h-1,color);}
    public static void progressBar(GuiGraphics g,int x,int y,int w,int h,double fraction,int color){
        g.fill(x,y,x+w,y+h,0xFF0D161A);
        int fw=(int)((w-2)*Math.max(0,Math.min(1,fraction)));
        g.fill(x+1,y+1,x+1+fw,y+h-1,color);}
    public static Component energyText(int stored,int cap){return Component.literal(stored+" / "+cap+" FE");}
    public static Component pressureText(double bar){return Component.literal(String.format("%.1f bar",bar));}
    public static Component temperatureText(double c){return Component.literal(String.format("%.0f \u00B0C",c));}
    public static Component fluidText(int mb,int cap){return Component.literal(mb+" / "+cap+" mB");}
}
