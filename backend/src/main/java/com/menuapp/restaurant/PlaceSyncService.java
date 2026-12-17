package com.menuapp.restaurant;

import com.menuapp.recommendation.Restaurant;
import com.menuapp.recommendation.RestaurantRepository;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PlaceSyncService {

    private static final Logger log = LoggerFactory.getLogger(PlaceSyncService.class);
    private static final long REFRESH_MILLIS = 10 * 60 * 1000L;
    private static final double CELLS_PER_DEGREE = 200.0;

    private final KakaoPlaceClient kakao;
    private final RestaurantRepository restaurants;
    private final Map<String, Long> syncedCells = new ConcurrentHashMap<>();

    public PlaceSyncService(KakaoPlaceClient kakao, RestaurantRepository restaurants) {
        this.kakao = kakao;
        this.restaurants = restaurants;
    }

    public boolean enabled() {
        return kakao.enabled();
    }

    public synchronized int sync(double lat, double lng, int radiusMeters) {
        if (!kakao.enabled()) return 0;
        String cell = Math.round(lat * CELLS_PER_DEGREE) + ":" + Math.round(lng * CELLS_PER_DEGREE) + ":" + radiusMeters;
        long now = System.currentTimeMillis();
        Long last = syncedCells.get(cell);
        if (last != null && now - last < REFRESH_MILLIS) return 0;
        KakaoPlaceClient.SearchResult result = kakao.searchRestaurants(lat, lng, radiusMeters);
        int imported = 0;
        for (KakaoPlaceClient.Place place : result.places()) {
            String externalId = "kakao-" + place.id();
            if (restaurants.existsByExternalPlaceId(externalId)) continue;
            String name = place.name().length() > 100 ? place.name().substring(0, 100) : place.name();
            restaurants.save(new Restaurant(externalId, name, place.latitude(), place.longitude(),
                    KakaoCategoryMapper.map(place.categoryName()), null, null));
            imported++;
        }
        if (result.ok()) syncedCells.put(cell, now);
        if (imported > 0) log.info("Imported {} restaurants from Kakao Local API", imported);
        return imported;
    }
}
