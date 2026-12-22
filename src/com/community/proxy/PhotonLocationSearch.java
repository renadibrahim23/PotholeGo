package com.community.proxy;

import com.community.config.EnvConfig;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

public final class PhotonLocationSearch implements LocationSearch {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final HttpClient client = httpClient();
    private final String endpoint;

    public PhotonLocationSearch() {
        this(Objects.requireNonNullElse(EnvConfig.get("PHOTON_URL"), "https://photon.komoot.io/api/"));
    }

    PhotonLocationSearch(String endpoint) {
        this.endpoint = endpoint;
    }

    private static HttpClient httpClient() {
        var builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3));
        // Use the local Windows trust store only for Photon, respecting any explicit JVM configuration.
        if (System.getProperty("os.name").startsWith("Windows") && System.getProperty("javax.net.ssl.trustStore") == null) {
            try {
                var roots = KeyStore.getInstance("Windows-ROOT");
                roots.load(null, null);
                var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                trust.init(roots);
                var tls = SSLContext.getInstance("TLS");
                tls.init(null, trust.getTrustManagers(), null);
                builder.sslContext(tls);
            } catch (GeneralSecurityException | IOException e) {
                // The Windows provider is optional. Fall back to the JVM's default certificate checks.
            }
        }
        return builder.build();
    }

    @Override
    public List<Place> search(String query, double centerLat, double centerLon) throws IOException {
        URI uri = URI.create(endpoint + "?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&lat=" + centerLat + "&lon=" + centerLon + "&countrycode=EG&limit=5");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(6))
                .header("User-Agent", "PotholeGo/1.0").header("Accept", "application/json").build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) throw new IOException("Photon returned " + response.statusCode());
            return places(JSON.readTree(response.body()).path("features"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Location search interrupted", e);
        } catch (JacksonException e) {
            throw new IOException("Invalid Photon response", e);
        }
    }

    private static List<Place> places(JsonNode features) throws IOException {
        if (!features.isArray()) throw new IOException("Missing Photon features");
        var unique = new LinkedHashMap<String, Place>();
        for (JsonNode feature : features) {
            JsonNode geometry = feature.path("geometry");
            JsonNode coords = geometry.path("coordinates");
            if (!"Point".equals(geometry.path("type").asString(""))
                    || !coords.path(0).isNumber() || !coords.path(1).isNumber()) continue;
            // Photon returns GeoJSON in longitude, latitude order.
            double lon = coords.get(0).asDouble(), lat = coords.get(1).asDouble();
            if (!Double.isFinite(lat) || !Double.isFinite(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180) continue;

            JsonNode p = feature.path("properties");
            var parts = new LinkedHashSet<String>();
            parts.add(p.path("name").asString(""));
            parts.add((p.path("housenumber").asString("") + " " + p.path("street").asString("")).strip());
            for (String field : List.of("locality", "district", "city", "state")) {
                parts.add(p.path(field).asString(""));
            }
            parts.removeIf(String::isBlank);
            String address = String.join(", ", parts);
            if (!address.isEmpty()) unique.putIfAbsent(address, new Place(address, lat, lon));
            if (unique.size() == 5) break;
        }
        return List.copyOf(unique.values());
    }
}
