package com.menuapp.recommendation;

import com.menuapp.profile.Category;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class WeightPolicy {

    public record Penalties(Map<Category, Long> categoryRejects, Map<Long, Long> menuRejects) {
        public static final Penalties NONE = new Penalties(Map.of(), Map.of());

        public Penalties plus(Collection<Menu> rejected) {
            if (rejected.isEmpty()) return this;
            Map<Category, Long> categories = new HashMap<>(categoryRejects);
            Map<Long, Long> menus = new HashMap<>(menuRejects);
            for (Menu menu : rejected) {
                categories.merge(menu.getCategory(), 1L, Long::sum);
                menus.merge(menu.getId(), 1L, Long::sum);
            }
            return new Penalties(categories, menus);
        }

        public boolean lowered(Menu menu) {
            return categoryRejects.getOrDefault(menu.getCategory(), 0L) > 0 || menuRejects.getOrDefault(menu.getId(), 0L) > 0;
        }
    }

    static final Duration WINDOW = Duration.ofDays(14);
    static final double CATEGORY_STEP = 0.25;
    static final long CATEGORY_CAP = 4;
    static final double MENU_STEP = 0.5;
    static final long MENU_CAP = 2;

    private final RecommendationLogRepository logs;

    public WeightPolicy(RecommendationLogRepository logs) {
        this.logs = logs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Penalties load(Long userId) {
        List<Object[]> rows = logs.countRejected(userId, RecommendationLog.Status.REJECTED, Instant.now().minus(WINDOW));
        Map<Category, Long> categories = new HashMap<>();
        Map<Long, Long> menus = new HashMap<>();
        for (Object[] row : rows) {
            Long menuId = (Long) row[0];
            Category category = (Category) row[1];
            long count = ((Number) row[2]).longValue();
            menus.merge(menuId, count, Long::sum);
            categories.merge(category, count, Long::sum);
        }
        return new Penalties(categories, menus);
    }

    public double score(double base, Menu menu, Penalties penalties) {
        long categoryCount = Math.min(CATEGORY_CAP, penalties.categoryRejects().getOrDefault(menu.getCategory(), 0L));
        long menuCount = Math.min(MENU_CAP, penalties.menuRejects().getOrDefault(menu.getId(), 0L));
        double score = base - CATEGORY_STEP * categoryCount - MENU_STEP * menuCount;
        if (!Double.isFinite(score)) throw new IllegalStateException("weight is not finite");
        return score;
    }
}
