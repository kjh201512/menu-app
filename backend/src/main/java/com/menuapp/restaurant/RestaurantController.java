package com.menuapp.restaurant;

import com.menuapp.profile.Category;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RestaurantController {

    private static final Logger log = LoggerFactory.getLogger(RestaurantController.class);

    private final RestaurantService restaurants;
    private final PlaceSyncService placeSync;

    public RestaurantController(RestaurantService restaurants, PlaceSyncService placeSync) {
        this.restaurants = restaurants;
        this.placeSync = placeSync;
    }

    @GetMapping("/api/restaurants/nearby")
    public RestaurantService.Nearby nearby(@AuthenticationPrincipal Long userId,
                                           @RequestParam("lat") double lat,
                                           @RequestParam("lng") double lng,
                                           @RequestParam(value = "radius", defaultValue = "1000") int radius,
                                           @RequestParam(value = "category", required = false) Category category) {
        int imported = 0;
        boolean validPoint = Double.isFinite(lat) && Double.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
        if (validPoint) {
            try {
                imported = placeSync.sync(lat, lng, Math.max(100, Math.min(3000, radius)));
            } catch (RuntimeException e) {
                log.warn("Place sync skipped: {}", e.getClass().getSimpleName());
            }
        }
        return restaurants.nearby(userId, lat, lng, radius, category, placeSync.enabled(), imported);
    }

    @GetMapping("/api/restaurants/{id}")
    public RestaurantService.Detail detail(@PathVariable("id") Long id,
                                           @RequestParam(value = "lat", required = false) Double lat,
                                           @RequestParam(value = "lng", required = false) Double lng) {
        return restaurants.detail(id, lat, lng);
    }
}
