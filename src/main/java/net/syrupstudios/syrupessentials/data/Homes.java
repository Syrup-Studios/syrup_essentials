package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.world.SyrupLocation;

import java.util.Map;

public class Homes extends Locations {
    private boolean requireUpdate = false;

    public Homes() {
        super(Map.of());
    }

    public Homes(Map<String, SyrupLocation> destinations) {
        super(destinations);
    }

    @Override
    protected void update() {
        this.requireUpdate = true;
    }

    public boolean requiresUpdate() {
        return this.requireUpdate;
    }

    public void clearUpdate() {
        this.requireUpdate = false;
    }
}
