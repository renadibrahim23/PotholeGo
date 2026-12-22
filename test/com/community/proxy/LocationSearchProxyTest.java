package com.community.proxy;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocationSearchProxyTest {
    @Test
    void sameAddressUsesSeparateResultsForEachMapCenter() throws IOException {
        var search = new LocationSearchProxy((q, lat, lon) -> List.of(new LocationSearch.Place(q, lat, lon)));
        var maadi = search.search("Station", 29.96, 31.26);
        var nasrCity = search.search("Station", 30.056, 31.34);
        assertEquals(29.96, maadi.get(0).latitude());
        assertEquals(30.056, nasrCity.get(0).latitude());
        assertThrows(UnsupportedOperationException.class, maadi::clear);
    }

    @Test
    void resultsExpireTenMinutesAfterLookupEvenIfRecentlyUsed() throws IOException {
        Clock clock = mock(Clock.class);
        var calls = new AtomicInteger();
        var search = new LocationSearchProxy((q, lat, lon) ->
                List.of(new LocationSearch.Place("Match " + calls.incrementAndGet(), lat, lon)), clock);

        when(clock.instant()).thenReturn(Instant.EPOCH);
        var result = search.search("Station", 30, 31);
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(599));
        assertEquals(result, search.search("station", 30, 31));
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(600));
        assertNotEquals(result, search.search("Station", 30, 31));
        assertEquals(2, calls.get());
    }

    @Test
    void evictsLeastRecentlyUsedSearchWhenFull() throws IOException {
        var provider = mock(LocationSearch.class);
        var search = new LocationSearchProxy(provider);
        for (int i = 0; i < 100; i++) search.search("Street " + i, 30, 31);
        search.search("Street 0", 30, 31);
        search.search("Street 100", 30, 31);
        search.search("Street 0", 30, 31);
        search.search("Street 1", 30, 31);
        verify(provider).search("Street 0", 30, 31);
        verify(provider, times(2)).search("Street 1", 30, 31);
    }
}
