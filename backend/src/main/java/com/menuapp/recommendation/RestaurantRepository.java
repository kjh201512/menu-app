package com.menuapp.recommendation;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RestaurantRepository extends JpaRepository<Restaurant,Long> {
    boolean existsByExternalPlaceId(String id);
    java.util.List<Restaurant> findAllByOrderByIdDesc();
    java.util.List<Restaurant> findByNameContainingIgnoreCaseOrderByIdDesc(String name);
}
