package com.arzh.atomiccore.client;
import com.arzh.atomiccore.api.MachineStatus;
import com.arzh.atomiccore.example.ExampleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
public class ExampleScreen extends AbstractContainerScreen<ExampleMenu> {
    public ExampleScreen(ExampleMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=176;imageHeight=166;}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        GuiHelpers.panel(g,leftPos,topPos,imageWidth,imageHeight);
        var d=menu.data;
        GuiHelpers.gauge(g,leftPos+8,topPos+20,10,44,d.get(1)==0?0:(double)d.get(0)/d.get(1),0xFFFFC233);
        GuiHelpers.gauge(g,leftPos+158,topPos+20,10,44,d.get(6)==0?0:(double)d.get(5)/d.get(6),0xFF3388FF);
        GuiHelpers.progressBar(g,leftPos+76,topPos+42,24,8,d.get(4)/100.0,0xFF3FA7C4);
        g.drawString(font,GuiHelpers.energyText(d.get(0),d.get(1)),leftPos+24,topPos+20,0xFFFFFF);
        g.drawString(font,GuiHelpers.pressureText(d.get(2)/10.0),leftPos+24,topPos+32,0xFFFFFF);
        g.drawString(font,GuiHelpers.temperatureText(d.get(3)/10.0),leftPos+24,topPos+44,0xFFFFFF);
        g.drawString(font,GuiHelpers.fluidText(d.get(5),d.get(6)),leftPos+100,topPos+20,0xFFFFFF);
        g.drawString(font,Component.literal((d.get(7)==1?"Formed ":"Unformed ")
            +MachineStatus.values()[Math.min(d.get(8),MachineStatus.values().length-1)]+" "+d.get(4)+"%"),
            leftPos+24,topPos+58,0xFFFFFF);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);renderTooltip(g,mx,my);}
}
