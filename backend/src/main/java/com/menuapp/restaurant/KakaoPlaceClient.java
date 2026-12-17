package com.menuapp.restaurant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class KakaoPlaceClient {

    public record Place(String id, String name, String categoryName, double latitude, double longitude) {}

    public record SearchResult(boolean ok, List<Place> places) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Response(List<Document> documents, Meta meta) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Document(String id, @JsonProperty("place_name") String placeName,
                           @JsonProperty("category_name") String categoryName, String x, String y) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(@JsonProperty("is_end") boolean isEnd) {}

    private static final Logger log = LoggerFactory.getLogger(KakaoPlaceClient.class);
    private static final String ENDPOINT = "https://dapi.kakao.com/v2/local/search/category.json";
    private static final int MAX_PAGES = 3;

    private final String restKey;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public KakaoPlaceClient(@Value("${app.kakao.rest-key:}") String restKey, ObjectMapper mapper) {
        this.restKey = restKey == null ? "" : restKey.strip();
        this.mapper = mapper;
    }

    public boolean enabled() {
        return !restKey.isEmpty();
    }

    public SearchResult searchRestaurants(double lat, double lng, int radiusMeters) {
        if (!enabled()) return new SearchResult(false, List.of());
        List<Place> places = new ArrayList<>();
        try {
            for (int page = 1; page <= MAX_PAGES; page++) {
                String url = String.format(Locale.ROOT, "%s?category_group_code=FD6&x=%.7f&y=%.7f&radius=%d&sort=distance&page=%d&size=15",
                        ENDPOINT, lng, lat, Math.min(20000, Math.max(1, radiusMeters)), page);
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(4))
                        .header("Authorization", "KakaoAK " + restKey)
                        .GET().build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() != 200) {
                    log.warn("Kakao Local API responded with status {}", response.statusCode());
                    return new SearchResult(false, places);
                }
                Response body = mapper.readValue(response.body(), Response.class);
                if (body.documents() != null) {
                    for (Document d : body.documents()) {
                        Place place = toPlace(d);
                        if (place != null) places.add(place);
                    }
                }
                if (body.meta() == null || body.meta().isEnd()) break;
            }
            return new SearchResult(true, places);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SearchResult(false, places);
        } catch (Exception e) {
            log.warn("Kakao Local API request failed: {}", e.getClass().getSimpleName());
            return new SearchResult(false, places);
        }
    }

    private Place toPlace(Document d) {
        if (d.id() == null || d.placeName() == null || d.x() == null || d.y() == null) return null;
        try {
            double x = Double.parseDouble(d.x());
            double y = Double.parseDouble(d.y());
            if (!Double.isFinite(x) || !Double.isFinite(y) || Math.abs(y) > 90 || Math.abs(x) > 180) return null;
            return new Place(d.id(), d.placeName(), d.categoryName(), y, x);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
