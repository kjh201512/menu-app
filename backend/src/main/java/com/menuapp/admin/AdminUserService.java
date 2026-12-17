package com.menuapp.admin;

import com.menuapp.common.ApiException;
import com.menuapp.user.Role;
import com.menuapp.user.User;
import com.menuapp.user.UserRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    public record UserRow(Long userId, String email, String nickname, String role, Instant createdAt, boolean onboardingCompleted) {}

    private final UserRepository users;

    public AdminUserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<UserRow> list() {
        return users.findAllByOrderByIdAsc().stream().map(this::row).toList();
    }

    @Transactional
    public UserRow changeRole(Long adminId, Long targetId, Role role) {
        if (role == null) throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "권한(USER 또는 ADMIN)을 선택해 주세요.");
        if (adminId.equals(targetId))
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_ROLE_CHANGE", "본인 권한은 바꿀 수 없어요. 다른 관리자에게 요청해 주세요.");
        User target = users.lockById(targetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "사용자를 찾을 수 없습니다."));
        if (target.getRole() == Role.ADMIN && role == Role.USER && users.countByRole(Role.ADMIN) <= 1)
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ADMIN", "관리자가 최소 1명은 있어야 해요.");
        target.changeRole(role);
        return row(target);
    }

    private UserRow row(User user) {
        return new UserRow(user.getId(), user.getEmail(), user.getNickname(), user.getRole().name(), user.getCreatedAt(),
                user.isRestrictionsCompleted());
    }
}
