package com.arzh.atomiccore.machine;
import net.neoforged.neoforge.energy.EnergyStorage;
/** NeoForge FE storage with a setter for sync/NBT. */
public class AtomicEnergyStorage extends EnergyStorage {
    public AtomicEnergyStorage(int capacity,int maxReceive,int maxExtract){super(capacity,maxReceive,maxExtract);}
    public void set(int v){energy=Math.max(0,Math.min(capacity,v));}
    public boolean consume(int amount){if(energy<amount)return false;energy-=amount;return true;}
}
