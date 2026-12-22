package com.community.proxy;

import java.io.IOException;
import java.util.List;

// Both the real search and its caching proxy offer the same operation.
public interface LocationSearch {
    record Place(String address, double latitude, double longitude) {}

    List<Place> search(String query, double centerLat, double centerLon) throws IOException;
}
