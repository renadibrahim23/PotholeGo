package com.community.proxy;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

public final class LocationSearchProxy implements LocationSearch {
    private static final int MAX_SEARCHES = 100;
    private static final Duration LIFETIME = Duration.ofMinutes(10);

    private record Key(String query, double centerLat, double centerLon) {}

    private static class Entry {
        List<Place> places;
        Instant expiresAt;
    }

    private final LocationSearch realSearch;
    private final Clock clock;
    // Access order keeps the least recently used search at the front.
    private final LinkedHashMap<Key, Entry> cache = new LinkedHashMap<>(16, 0.75f, true);

    public LocationSearchProxy(LocationSearch realSearch) {
        this(realSearch, Clock.systemUTC());
    }

    LocationSearchProxy(LocationSearch realSearch, Clock clock) {
        this.realSearch = realSearch;
        this.clock = clock;
    }

    @Override
    public List<Place> search(String query, double centerLat, double centerLon) throws IOException {
        String text = query.strip().replaceAll("\\s+", " ");
        Key key = new Key(text.toLowerCase(Locale.ROOT), centerLat, centerLon);
        Entry entry;
        synchronized (cache) {
            entry = cache.computeIfAbsent(key, ignored -> new Entry());
            if (cache.size() > MAX_SEARCHES) cache.remove(cache.keySet().iterator().next());
        }

        // Identical requests share one lookup while unrelated addresses can load in parallel.
        synchronized (entry) {
            if (entry.places == null || !clock.instant().isBefore(entry.expiresAt)) {
                entry.places = List.copyOf(realSearch.search(text, centerLat, centerLon));
                entry.expiresAt = clock.instant().plus(LIFETIME);
            }
            return entry.places;
        }
    }
}
