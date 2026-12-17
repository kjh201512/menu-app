package com.menuapp.admin;

import com.menuapp.profile.Category;
import com.menuapp.profile.UserPreference;
import com.menuapp.profile.UserPreferenceRepository;
import com.menuapp.user.Role;
import com.menuapp.user.User;
import com.menuapp.user.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class AdminDataSeeder implements ApplicationRunner {

    public static final String ADMIN_EMAIL = "admin@menu.com";
    private static final String ADMIN_PASSWORD = "admin1234";

    private final UserRepository users;
    private final UserPreferenceRepository preferences;
    private final PasswordEncoder encoder;

    public AdminDataSeeder(UserRepository users, UserPreferenceRepository preferences, PasswordEncoder encoder) {
        this.users = users;
        this.preferences = preferences;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(ADMIN_EMAIL)) return;
        User admin = new User(ADMIN_EMAIL, encoder.encode(ADMIN_PASSWORD), "관리자");
        admin.changeRole(Role.ADMIN);
        admin.completeRestrictions();
        users.save(admin);
        preferences.save(new UserPreference(admin, Category.KOREAN, 1.0));
    }
}
