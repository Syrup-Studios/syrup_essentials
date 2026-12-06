package net.syrupstudios.syrupessentials.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Resolves offline player UUIDs to Mojang usernames asynchronously with in-memory caching. */
public final class PlayerNameLookup {
    private static final String PROFILE_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(4);
    private static final long FAILURE_COOLDOWN_NANOS = TimeUnit.MINUTES.toNanos(10);

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
    private static final Map<UUID, String> RESOLVED_NAMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FAILED_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, CompletableFuture<Void>> IN_FLIGHT = new ConcurrentHashMap<>();

    private PlayerNameLookup() {
    }

    /** Returns a previously resolved username for the given UUID, if cached. */
    public static Optional<String> getCachedName(UUID playerId) {
        return Optional.ofNullable(RESOLVED_NAMES.get(playerId));
    }

    /** Returns whether the UUID is eligible for a remote Mojang profile lookup. */
    public static boolean shouldLookup(UUID playerId) {
        return playerId.version() == 4
                && !RESOLVED_NAMES.containsKey(playerId)
                && !isCoolingDown(playerId);
    }

    /** Looks up all eligible UUIDs asynchronously and completes when all requests finish. */
    public static CompletableFuture<Void> resolveAllAsync(Collection<UUID> playerIds) {
        Set<UUID> targets = new LinkedHashSet<>();
        for (UUID playerId : playerIds) {
            if (shouldLookup(playerId)) {
                targets.add(playerId);
            }
        }
        if (targets.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<?>[] futures = new CompletableFuture<?>[targets.size()];
        int index = 0;
        for (UUID playerId : targets) {
            futures[index++] = IN_FLIGHT.computeIfAbsent(playerId, PlayerNameLookup::fetchFromMojang);
        }
        return CompletableFuture.allOf(futures);
    }

    private static CompletableFuture<Void> fetchFromMojang(UUID playerId) {
        String undashed = playerId.toString().replace("-", "");
        HttpRequest request = HttpRequest.newBuilder(URI.create(PROFILE_URL + undashed))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .handle((response, error) -> {
                    String name = error == null ? parseName(response) : null;
                    if (name != null) {
                        RESOLVED_NAMES.put(playerId, name);
                        FAILED_UNTIL.remove(playerId);
                    } else {
                        FAILED_UNTIL.put(playerId, System.nanoTime() + FAILURE_COOLDOWN_NANOS);
                    }
                    return (Void) null;
                })
                .whenComplete((ignored, error) -> IN_FLIGHT.remove(playerId));
    }

    private static String parseName(HttpResponse<String> response) {
        if (response == null || response.statusCode() != 200) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonElement nameElement = parsed.getAsJsonObject().get("name");
            if (nameElement == null || !nameElement.isJsonPrimitive() || !nameElement.getAsJsonPrimitive().isString()) {
                return null;
            }
            String name = nameElement.getAsString();
            return name.isBlank() ? null : name;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean isCoolingDown(UUID playerId) {
        Long until = FAILED_UNTIL.get(playerId);
        if (until == null) {
            return false;
        }
        if (System.nanoTime() - until < 0) {
            return true;
        }
        FAILED_UNTIL.remove(playerId, until);
        return false;
    }
}
