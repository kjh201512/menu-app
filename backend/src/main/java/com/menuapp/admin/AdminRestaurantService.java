package com.menuapp.admin;

import com.menuapp.common.ApiException;
import com.menuapp.profile.Category;
import com.menuapp.profile.IngredientNormalizer;
import com.menuapp.recommendation.Menu;
import com.menuapp.recommendation.MenuRepository;
import com.menuapp.recommendation.Restaurant;
import com.menuapp.recommendation.RestaurantRepository;
import com.menuapp.restaurant.BusinessHours;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminRestaurantService {

    public record RestaurantInput(String name, Category category, Double latitude, Double longitude,
                                  String businessHours, String imageUrl) {}

    public record MenuInput(String name, Integer price, List<String> ingredients) {}

    public record RestaurantRow(Long restaurantId, String name, String category, double latitude, double longitude,
                                String businessHours, String imageUrl, String source, long menuCount) {}

    public record MenuRow(Long menuId, String name, int price, List<String> ingredients, boolean ingredientsComplete) {}

    private final RestaurantRepository restaurants;
    private final MenuRepository menus;

    public AdminRestaurantService(RestaurantRepository restaurants, MenuRepository menus) {
        this.restaurants = restaurants;
        this.menus = menus;
    }

    @Transactional(readOnly = true)
    public List<RestaurantRow> list(String query) {
        String q = query == null ? "" : query.strip();
        List<Restaurant> found = q.isEmpty() ? restaurants.findAllByOrderByIdDesc()
                : restaurants.findByNameContainingIgnoreCaseOrderByIdDesc(q);
        return found.stream().map(this::row).toList();
    }

    @Transactional
    public RestaurantRow create(RestaurantInput input) {
        Clean c = clean(input);
        Restaurant saved = restaurants.save(new Restaurant("admin-" + UUID.randomUUID(), c.name, c.latitude, c.longitude,
                c.category, c.hours, c.imageUrl));
        return row(saved);
    }

    @Transactional
    public RestaurantRow update(Long id, RestaurantInput input) {
        Restaurant restaurant = requireRestaurant(id);
        Clean c = clean(input);
        boolean categoryChanged = restaurant.getCategory() != c.category;
        restaurant.update(c.name, c.category, c.latitude, c.longitude, c.hours, c.imageUrl);
        if (categoryChanged) menus.findByRestaurant_IdOrderByIdAsc(id).forEach(m -> m.changeCategory(c.category));
        return row(restaurant);
    }

    @Transactional
    public void delete(Long id) {
        restaurants.delete(requireRestaurant(id));
    }

    @Transactional(readOnly = true)
    public List<MenuRow> menus(Long restaurantId) {
        requireRestaurant(restaurantId);
        return menus.findByRestaurant_IdOrderByIdAsc(restaurantId).stream().map(this::menuRow).toList();
    }

    @Transactional
    public MenuRow addMenu(Long restaurantId, MenuInput input) {
        Restaurant restaurant = requireRestaurant(restaurantId);
        MenuClean c = cleanMenu(input);
        Menu saved = menus.save(new Menu(restaurant, c.name, restaurant.getCategory(), c.price, !c.ingredients.isEmpty(), c.ingredients));
        return menuRow(saved);
    }

    @Transactional
    public MenuRow updateMenu(Long menuId, MenuInput input) {
        Menu menu = requireMenu(menuId);
        MenuClean c = cleanMenu(input);
        menu.update(c.name, c.price, c.ingredients);
        return menuRow(menu);
    }

    @Transactional
    public void deleteMenu(Long menuId) {
        menus.delete(requireMenu(menuId));
    }

    private record Clean(String name, Category category, double latitude, double longitude, String hours, String imageUrl) {}

    private record MenuClean(String name, int price, List<String> ingredients) {}

    private Clean clean(RestaurantInput input) {
        if (input == null) throw invalid("VALIDATION_ERROR", "식당 정보를 입력해 주세요.");
        String name = text(input.name());
        if (name.isEmpty() || name.length() > 100) throw invalid("VALIDATION_ERROR", "식당 이름은 1~100자로 입력해 주세요.");
        if (input.category() == null) throw invalid("VALIDATION_ERROR", "카테고리를 선택해 주세요.");
        Double lat = input.latitude();
        Double lng = input.longitude();
        if (lat == null || lng == null || !Double.isFinite(lat) || !Double.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180)
            throw invalid("INVALID_COORDINATES", "위도는 -90~90, 경도는 -180~180 사이의 숫자로 입력해 주세요.");
        String hours = text(input.businessHours());
        if (!hours.isEmpty() && !BusinessHours.isValid(hours))
            throw invalid("INVALID_BUSINESS_HOURS", "영업시간은 10:30-21:00처럼 입력하거나 비워 두세요.");
        String image = text(input.imageUrl());
        if (!image.isEmpty() && (image.length() > 200 || !(image.startsWith("/images/") || image.startsWith("https://") || image.startsWith("http://"))))
            throw invalid("INVALID_IMAGE_URL", "사진 주소는 /images/로 시작하거나 http(s) 주소여야 해요.");
        return new Clean(name, input.category(), lat, lng, hours.isEmpty() ? null : hours, image.isEmpty() ? null : image);
    }

    private MenuClean cleanMenu(MenuInput input) {
        if (input == null) throw invalid("VALIDATION_ERROR", "메뉴 정보를 입력해 주세요.");
        String name = text(input.name());
        if (name.isEmpty() || name.length() > 100) throw invalid("VALIDATION_ERROR", "메뉴 이름은 1~100자로 입력해 주세요.");
        if (input.price() == null || input.price() < 0 || input.price() > 1_000_000)
            throw invalid("VALIDATION_ERROR", "가격은 0~1,000,000원 사이로 입력해 주세요.");
        if (input.ingredients() == null || input.ingredients().size() > 30)
            throw invalid("VALIDATION_ERROR", "식재료는 최대 30개까지 입력할 수 있어요.");
        Set<String> names = new LinkedHashSet<>();
        for (String raw : input.ingredients()) {
            String normalized = raw == null ? "" : IngredientNormalizer.normalize(raw);
            if (normalized.isBlank() || normalized.codePointCount(0, normalized.length()) > 50)
                throw invalid("VALIDATION_ERROR", "식재료 이름은 1~50자로 입력해 주세요.");
            names.add(normalized);
        }
        return new MenuClean(name, input.price(), new ArrayList<>(names));
    }

    private Restaurant requireRestaurant(Long id) {
        return restaurants.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESTAURANT_NOT_FOUND", "식당 정보를 찾을 수 없습니다."));
    }

    private Menu requireMenu(Long id) {
        return menus.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MENU_NOT_FOUND", "메뉴 정보를 찾을 수 없습니다."));
    }

    private RestaurantRow row(Restaurant r) {
        String external = r.getExternalPlaceId();
        String source = external.startsWith("admin-") ? "ADMIN" : external.startsWith("kakao-") ? "KAKAO" : "SEED";
        return new RestaurantRow(r.getId(), r.getName(), r.getCategory().name(), r.getLatitude(), r.getLongitude(),
                r.getBusinessHours(), r.getImageUrl(), source, menus.countByRestaurant_Id(r.getId()));
    }

    private MenuRow menuRow(Menu m) {
        return new MenuRow(m.getId(), m.getName(), m.getPrice(), m.ingredientNames(), m.isIngredientsComplete());
    }

    private static String text(String value) {
        return value == null ? "" : value.strip();
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
