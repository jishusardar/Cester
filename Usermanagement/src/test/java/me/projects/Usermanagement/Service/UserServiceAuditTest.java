package me.projects.Usermanagement.Service;

import me.projects.Usermanagement.DTo.UserAuditEventDTO;
import me.projects.Usermanagement.DTo.UserCredituseDTO;
import me.projects.Usermanagement.Entity.User;
import me.projects.Usermanagement.Kafka.AuditEventPublisher;
import me.projects.Usermanagement.Repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceAuditTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditEventPublisher auditEventPublisher;

    @Test
    void subtractUserCreditPublishesTokenUsedAndTokenLeftWithActivityId() {
        UserService userService = new UserService(userRepository, auditEventPublisher);
        User user = new User();
        user.setId(1L);
        user.setProviderSubject("user-42");
        user.setUserEmail("u@example.com");
        user.setRole("USER");
        user.setLastOnline(LocalDateTime.now());
        user.setIsDeleted(false);
        user.setCredits(new BigDecimal("10.0"));

        when(userRepository.findByProviderSubjectAndIsDeletedIsFalse("user-42"))
                .thenReturn(Optional.of(user));

        userService.subtractUserCredit(new UserCredituseDTO("user-42", new BigDecimal("0.5"), "act-999"));

        ArgumentCaptor<UserAuditEventDTO> captor = ArgumentCaptor.forClass(UserAuditEventDTO.class);
        verify(auditEventPublisher).publishAuditEvent(captor.capture());

        UserAuditEventDTO event = captor.getValue();
        assertThat(event.getActivityId()).isEqualTo("act-999");
        assertThat(event.getUserId()).isEqualTo("user-42");
        assertThat(event.getTokenUsedNow()).isEqualByComparingTo("0.5");
        assertThat(event.getTokenLeft()).isEqualByComparingTo("9.5");
    }
}
