package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.User;
import com.locaflix.server.dto.AdminUserDto;
import com.locaflix.server.dto.UpdateUserAccessRequest;
import com.locaflix.server.repository.UserIdentityRepository;
import com.locaflix.server.repository.UserRepository;
import com.locaflix.server.service.AdminUserService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserIdentityRepository userIdentityRepository;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, userIdentityRepository);
    }

    @Test
    void shouldPreventDemotingSuspendingOrDeletingLastActiveAdmin() {
        // Given
        final User soleAdmin = new User("admin", "hash", "Admin", User.ROLE_ADMIN);
        soleAdmin.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(soleAdmin));
        when(userRepository.countByRoleAndStatus(User.ROLE_ADMIN, User.STATUS_ACTIVE)).thenReturn(1L);

        // When & Then
        assertThatThrownBy(() -> service.updateUserAccess(
                1L, new UpdateUserAccessRequest("MEMBER", List.of("MOVIES"), "ALL")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last active administrator");

        assertThatThrownBy(() -> service.suspendUser(1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last active administrator");

        assertThatThrownBy(() -> service.deleteUser(1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last active administrator");
    }

    @Test
    void shouldUpdateRoleAndContentScopes_forRegularMember() {
        // Given
        final User member = new User("alex", "hash", "Alex", User.ROLE_MEMBER);
        member.setId(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(member));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userIdentityRepository.findByUserId(2L)).thenReturn(List.of());

        // When
        final AdminUserDto updated = service.updateUserAccess(
                2L, new UpdateUserAccessRequest("KID", List.of("KIDS"), "PG"));

        // Then
        assertThat(updated.role()).isEqualTo("KID");
        assertThat(updated.allowedContentScopes()).containsExactly("KIDS");
        assertThat(updated.maxAgeRating()).isEqualTo("PG");
    }
}
