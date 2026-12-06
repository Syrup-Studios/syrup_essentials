package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.world.SyrupLocation;

import java.util.Map;

public class Warps extends Locations {
    private boolean requireUpdate = false;

    public Warps() {
        super(Map.of());
    }

    public Warps(Map<String, SyrupLocation> destinations) {
        super(destinations);
    }

    @Override
    protected void update() {
        this.requireUpdate = true;
    }

    public void clearUpdate() {
        this.requireUpdate = false;
    }
}
