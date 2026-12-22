package com.community.proxy;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class PhotonLocationSearchTest {
    @Test
    void repeatedSearchSendsOneEncodedRequestAndReturnsValidMapPins() throws IOException {
        byte[] response = """
                {"features":[
                  {"properties":{"name":"شارع النصر","street":"شارع النصر","district":"Maadi","city":"Cairo"},
                   "geometry":{"type":"Point","coordinates":[31.275,29.968]}},
                  {"properties":{"name":"شارع النصر","district":"Maadi","city":"Cairo"},
                   "geometry":{"type":"Point","coordinates":[31.275,29.968]}},
                  {"properties":{"name":"No pin"},"geometry":{"type":"Point","coordinates":[]}},
                  {"properties":{"name":"Bad pin"},"geometry":{"type":"Point","coordinates":[31,91]}}
                ]}
                """.getBytes(UTF_8);
        var calls = new AtomicInteger();
        var query = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", exchange -> {
            try (exchange) {
                calls.incrementAndGet();
                query.set(exchange.getRequestURI().getRawQuery());
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        try {
            var photon = new PhotonLocationSearch("http://127.0.0.1:" + server.getAddress().getPort() + "/api/");
            var search = new LocationSearchProxy(photon);
            var places = search.search("شارع النصر", 29.96, 31.26);
            assertEquals(List.of(new LocationSearch.Place("شارع النصر, Maadi, Cairo", 29.968, 31.275)), places);
            assertEquals(places, search.search("  شارع   النصر ", 29.96, 31.26));
            assertEquals(1, calls.get());
            assertEquals("q=شارع النصر&lat=29.96&lon=31.26&countrycode=EG&limit=5", URLDecoder.decode(query.get(), UTF_8));
        } finally {
            server.stop(0);
        }
    }
}
