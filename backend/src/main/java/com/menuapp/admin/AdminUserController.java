package com.menuapp.admin;

import com.menuapp.user.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    public record RoleRequest(@NotNull(message = "권한을 선택해 주세요.") Role role) {}

    private final AdminUserService users;

    public AdminUserController(AdminUserService users) {
        this.users = users;
    }

    @GetMapping
    public List<AdminUserService.UserRow> list() {
        return users.list();
    }

    @PatchMapping("/{id}/role")
    public AdminUserService.UserRow changeRole(@AuthenticationPrincipal Long adminId, @PathVariable("id") Long id,
                                               @Valid @RequestBody RoleRequest body) {
        return users.changeRole(adminId, id, body.role());
    }
}
