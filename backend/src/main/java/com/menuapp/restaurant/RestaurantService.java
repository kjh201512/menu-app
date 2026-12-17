package com.menuapp.restaurant;

import com.menuapp.common.ApiException;
import com.menuapp.profile.Category;
import com.menuapp.profile.UserPreference;
import com.menuapp.profile.UserPreferenceRepository;
import com.menuapp.profile.UserRestriction;
import com.menuapp.profile.UserRestrictionRepository;
import com.menuapp.recommendation.FilterPolicy;
import com.menuapp.recommendation.GeoDistance;
import com.menuapp.recommendation.Menu;
import com.menuapp.recommendation.MenuRepository;
import com.menuapp.recommendation.Restaurant;
import com.menuapp.recommendation.RestaurantRepository;
import com.menuapp.recommendation.TravelTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RestaurantService {

    public record Detail(Long restaurantId, String name, String category, Long distanceMeters,
                         String businessHours, String openStatus, String openStatusLabel,
                         List<String> signatureMenus, String mapUrl,
                         String imageUrl, double latitude, double longitude,
                         Integer walkMinutes, Integer driveMinutes) {}

    public record MenuView(Long menuId, String name, int price) {}

    public record NearbyItem(Long restaurantId, String name, String category, double latitude, double longitude,
                             long distanceMeters, String businessHours, String openStatus, String openStatusLabel,
                             String imageUrl, List<MenuView> menus, int hiddenMenuCount,
                             int walkMinutes, int driveMinutes, boolean menuReady, String source) {}

    public record Nearby(double lat, double lng, int radiusMeters, String category, int count, List<NearbyItem> items,
                         boolean placeSyncEnabled, int importedCount, List<String> fallbackCategories) {}

    static final List<Category> DEFAULT_CATEGORIES = List.of(Category.KOREAN, Category.SNACK, Category.CHINESE);

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final RestaurantRepository restaurants;
    private final MenuRepository menus;
    private final UserRestrictionRepository restrictions;
    private final UserPreferenceRepository preferences;
    private final FilterPolicy filter;
    private final MapLinkBuilder maps;

    public RestaurantService(RestaurantRepository restaurants, MenuRepository menus,
                             UserRestrictionRepository restrictions, UserPreferenceRepository preferences,
                             FilterPolicy filter, MapLinkBuilder maps) {
        this.restaurants = restaurants;
        this.menus = menus;
        this.restrictions = restrictions;
        this.preferences = preferences;
        this.filter = filter;
        this.maps = maps;
    }

    @Transactional(readOnly = true)
    public Detail detail(Long restaurantId, Double lat, Double lng) {
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESTAURANT_NOT_FOUND", "식당 정보를 찾을 수 없습니다."));
        boolean hasLocation = lat != null && lng != null && validCoordinates(lat, lng);
        Double meters = hasLocation ? GeoDistance.meters(lat, lng, restaurant.getLatitude(), restaurant.getLongitude()) : null;
        Long distance = meters == null ? null : Math.round(meters);
        TravelTime.Estimate travel = meters == null ? null : TravelTime.estimate(meters);
        BusinessHours.Status status = BusinessHours.statusAt(restaurant.getBusinessHours(), LocalTime.now(SEOUL));
        List<String> signature = menus.findByRestaurant_IdOrderByIdAsc(restaurant.getId()).stream()
                .filter(Menu::isIngredientsComplete)
                .map(Menu::getName)
                .limit(3)
                .toList();
        return new Detail(restaurant.getId(), restaurant.getName(), restaurant.getCategory().name(), distance,
                hours(restaurant), status.name(), status.label(), signature,
                maps.googleMapUrl(restaurant.getLatitude(), restaurant.getLongitude()),
                restaurant.getImageUrl(), restaurant.getLatitude(), restaurant.getLongitude(),
                travel == null ? null : travel.walkMinutes(), travel == null ? null : travel.driveMinutes());
    }

    @Transactional(readOnly = true)
    public Nearby nearby(Long userId, double lat, double lng, int radius, Category category, boolean placeSyncEnabled, int importedCount) {
        if (!validCoordinates(lat, lng))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "위도는 -90~90, 경도는 -180~180의 유한한 숫자여야 합니다.");
        int radiusMeters = Math.max(100, Math.min(3000, radius));
        List<String> blocked = restrictions.findForUser(userId).stream().map(UserRestriction::getIngredientName).toList();
        double latDelta = Math.toDegrees(radiusMeters / GeoDistance.EARTH_RADIUS_METERS);
        double minLat = Math.max(-90, lat - latDelta);
        double maxLat = Math.min(90, lat + latDelta);
        Map<Long, List<Menu>> grouped = new LinkedHashMap<>();
        menus.findCandidates(minLat, maxLat).stream()
                .sorted(Comparator.comparing(Menu::getId))
                .forEach(m -> grouped.computeIfAbsent(m.getRestaurant().getId(), k -> new ArrayList<>()).add(m));
        LocalTime now = LocalTime.now(SEOUL);
        List<NearbyItem> items = new ArrayList<>();
        for (Restaurant r : restaurants.findByLatitudeBetween(minLat, maxLat)) {
            if (category != null && r.getCategory() != category) continue;
            double distance = GeoDistance.meters(lat, lng, r.getLatitude(), r.getLongitude());
            if (distance > radiusMeters) continue;
            List<Menu> list = grouped.getOrDefault(r.getId(), List.of());
            List<MenuView> allowed = list.stream()
                    .filter(m -> filter.allowed(m, blocked))
                    .map(m -> new MenuView(m.getId(), m.getName(), m.getPrice()))
                    .toList();
            if (!list.isEmpty() && allowed.isEmpty()) continue;
            BusinessHours.Status status = BusinessHours.statusAt(r.getBusinessHours(), now);
            TravelTime.Estimate travel = TravelTime.estimate(distance);
            items.add(new NearbyItem(r.getId(), r.getName(), r.getCategory().name(), r.getLatitude(), r.getLongitude(),
                    Math.round(distance), hours(r), status.name(), status.label(), r.getImageUrl(),
                    allowed, list.size() - allowed.size(), travel.walkMinutes(), travel.driveMinutes(),
                    !list.isEmpty(), source(r)));
        }
        items.sort(Comparator.comparingLong(NearbyItem::distanceMeters).thenComparing(NearbyItem::restaurantId));
        List<String> fallback = category == null && items.stream().noneMatch(NearbyItem::menuReady) ? fallbackCategories(userId) : List.of();
        return new Nearby(lat, lng, radiusMeters, category == null ? null : category.name(), items.size(), items,
                placeSyncEnabled, importedCount, fallback);
    }

    List<String> fallbackCategories(Long userId) {
        List<Category> preferred = preferences.findForUser(userId).stream()
                .sorted(Comparator.comparingDouble(UserPreference::getWeight).reversed())
                .map(UserPreference::getCategory)
                .toList();
        List<Category> source = preferred.isEmpty() ? DEFAULT_CATEGORIES : preferred;
        return source.stream().limit(3).map(Category::name).toList();
    }

    private String source(Restaurant restaurant) {
        String external = restaurant.getExternalPlaceId();
        return external.startsWith("admin-") ? "ADMIN" : external.startsWith("kakao-") ? "KAKAO" : "SEED";
    }

    private String hours(Restaurant restaurant) {
        return BusinessHours.isValid(restaurant.getBusinessHours()) ? restaurant.getBusinessHours().strip() : null;
    }

    private boolean validCoordinates(double lat, double lng) {
        return Double.isFinite(lat) && Double.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
    }
}
