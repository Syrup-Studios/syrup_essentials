package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public abstract class Locations {
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");
    private final Map<String, SyrupLocation> destinations;

    protected Locations(Map<String, SyrupLocation> destinations) {
        this.destinations = new LinkedHashMap<>(destinations);
    }

    public Map<String, SyrupLocation> getDestinations() {
        return destinations;
    }

    public void addLocation(String name, SyrupLocation location) {
        name = name.toLowerCase(Locale.ROOT);
        destinations.put(name, location);
        update();
    }

    public void removeLocation(String name) {
        if (destinations.remove(name) == null) {
            LOGGER.error("Unable to remove location with name: {}", name);
            return;
        }
        update();
    }

    public String listNames() {
        return String.join("\n", destinations.keySet());
    }

    protected abstract void update();
}
