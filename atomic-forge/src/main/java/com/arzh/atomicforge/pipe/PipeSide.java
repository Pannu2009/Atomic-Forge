package com.arzh.atomicforge.pipe;

import net.minecraft.util.StringRepresentable;

/** One face of a pipe. Stored in the block state, so it saves and syncs by itself. */
public enum PipeSide implements StringRepresentable {
    NONE("none"), LINK("link"), EXTRACT("extract"), OFF("off");

    private final String id;
    PipeSide(String id) { this.id = id; }
    @Override public String getSerializedName() { return id; }
    public boolean visible() { return this == LINK || this == EXTRACT; }
}
