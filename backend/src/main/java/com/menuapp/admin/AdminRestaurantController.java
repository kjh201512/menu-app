package com.menuapp.admin;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminRestaurantController {

    private final AdminRestaurantService service;

    public AdminRestaurantController(AdminRestaurantService service) {
        this.service = service;
    }

    @GetMapping("/restaurants")
    public List<AdminRestaurantService.RestaurantRow> list(@RequestParam(value = "query", required = false) String query) {
        return service.list(query);
    }

    @PostMapping("/restaurants")
    public AdminRestaurantService.RestaurantRow create(@RequestBody AdminRestaurantService.RestaurantInput body) {
        return service.create(body);
    }

    @PutMapping("/restaurants/{id}")
    public AdminRestaurantService.RestaurantRow update(@PathVariable("id") Long id, @RequestBody AdminRestaurantService.RestaurantInput body) {
        return service.update(id, body);
    }

    @DeleteMapping("/restaurants/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/restaurants/{id}/menus")
    public List<AdminRestaurantService.MenuRow> menus(@PathVariable("id") Long id) {
        return service.menus(id);
    }

    @PostMapping("/restaurants/{id}/menus")
    public AdminRestaurantService.MenuRow addMenu(@PathVariable("id") Long id, @RequestBody AdminRestaurantService.MenuInput body) {
        return service.addMenu(id, body);
    }

    @PutMapping("/menus/{menuId}")
    public AdminRestaurantService.MenuRow updateMenu(@PathVariable("menuId") Long menuId, @RequestBody AdminRestaurantService.MenuInput body) {
        return service.updateMenu(menuId, body);
    }

    @DeleteMapping("/menus/{menuId}")
    public ResponseEntity<Void> deleteMenu(@PathVariable("menuId") Long menuId) {
        service.deleteMenu(menuId);
        return ResponseEntity.noContent().build();
    }
}
