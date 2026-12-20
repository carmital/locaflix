package com.locaflix.server.security;

import com.locaflix.server.config.LocaflixSecurityProperties;
import com.locaflix.server.domain.User;
import com.locaflix.server.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminUserBootstrapper implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LocaflixSecurityProperties securityProperties;

    @Override
    @Transactional
    public void run(final ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        final String username = securityProperties.bootstrapAdminUsername();
        final String passwordHash = passwordEncoder.encode(securityProperties.bootstrapAdminPassword());
        final User admin = new User(
                username,
                passwordHash,
                securityProperties.bootstrapAdminDisplayName(),
                User.ROLE_ADMIN);
        userRepository.save(admin);
        log.info("Bootstrapped initial admin user username={}", username);
    }
}
