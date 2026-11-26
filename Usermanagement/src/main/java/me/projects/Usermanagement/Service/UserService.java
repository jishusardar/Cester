package me.projects.Usermanagement.Service;

import me.projects.Usermanagement.DTo.UserAuditEventDTO;
import me.projects.Usermanagement.DTo.UserCredituseDTO;
import me.projects.Usermanagement.DTo.UserRequestDTo;
import me.projects.Usermanagement.DTo.UserResponseDTO;
import me.projects.Usermanagement.Entity.User;
import me.projects.Usermanagement.Kafka.AuditEventPublisher;
import me.projects.Usermanagement.Repository.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final AuditEventPublisher auditEventPublisher;

    public UserService(UserRepository userRepository, AuditEventPublisher auditEventPublisher) {
        this.userRepository = userRepository;
        this.auditEventPublisher = auditEventPublisher;
    }

    @Transactional
    public UserResponseDTO RegisterAndUpdateUser(String subject, UserRequestDTo userRequestDTo) {
        Optional<User> userExist = userRepository.findByProviderSubjectAndIsDeletedIsFalse(subject);
        boolean userExists = userExist.isPresent();
        User user;
        if (userExists) {
            user = userExist.get();
        } else {
            user = new User();
            user.setUserEmail(userRequestDTo.getUserEmail());
            user.setCredits(BigDecimal.valueOf(10));
        }
        user.setName(userRequestDTo.getName());
        user.setLastOnline(LocalDateTime.now());
        user.setRole("USER");
        user.setIsDeleted(false);
        user.setProviderSubject(subject);
        userRepository.save(user);

        publishCreditAudit(
                null,
                subject,
                userExists ? "USER_LOGIN" : "USER_REGISTERED",
                BigDecimal.ZERO,
                user.getCredits()
        );
        return new UserResponseDTO(user.getName(), "Welcome to Cester");
    }

    @CacheEvict(value = "User", key = "#Subject")
    public boolean findUserBySubject(String Subject) {
        Optional<User> user = userRepository.findByProviderSubjectAndIsDeletedIsFalse(Subject);
        return user.isPresent();
    }

    @Transactional
    public UserResponseDTO SoftDeleteUsers(Long id) {
        User user = userRepository.findByIdAndIsDeletedIsFalse(id)
                .orElseThrow(() -> new RuntimeException("User Not Found"));
        user.setIsDeleted(true);
        userRepository.save(user);

        publishCreditAudit(
                null,
                user.getProviderSubject(),
                "USER_DELETED",
                BigDecimal.ZERO,
                user.getCredits()
        );
        return new UserResponseDTO(user.getName(), "User Deleted Successfully");
    }

    @CachePut(value = "UserCredit", key = "#Userid")
    public BigDecimal getUserCredits(String Userid) {
        User user = userRepository.findByProviderSubjectAndIsDeletedIsFalse(Userid)
                .orElseThrow(() -> new RuntimeException("User Not Found"));
        return user.getCredits();
    }

    @Transactional
    public void subtractUserCredit(UserCredituseDTO userCredituseDTO) {
        String Userid = userCredituseDTO.getUserid();
        BigDecimal credits = userCredituseDTO.getCredit();
        User user = userRepository.findByProviderSubjectAndIsDeletedIsFalse(Userid)
                .orElseThrow(() -> new RuntimeException("User not Found"));
        user.setCredits(user.getCredits().subtract(credits));
        userRepository.save(user);

        publishCreditAudit(
                userCredituseDTO.getActivityId(),
                Userid,
                "CREDIT_DEDUCTION",
                credits,
                user.getCredits()
        );
    }

    @Transactional
    public void AddUserCredits(UserCredituseDTO userCredituseDTO) {
        String Userid = userCredituseDTO.getUserid();
        BigDecimal credits = userCredituseDTO.getCredit();
        User user = userRepository.findByProviderSubjectAndIsDeletedIsFalse(Userid)
                .orElseThrow(() -> new RuntimeException("User not Found"));
        user.setCredits(user.getCredits().add(credits));
        userRepository.save(user);

        publishCreditAudit(
                userCredituseDTO.getActivityId(),
                Userid,
                "CREDIT_ADDED",
                BigDecimal.ZERO,
                user.getCredits()
        );
    }

    private void publishCreditAudit(
            String activityId,
            String userId,
            String activityType,
            BigDecimal tokenUsedNow,
            BigDecimal tokenLeft
    ) {
        UserAuditEventDTO auditEvent = new UserAuditEventDTO();
        auditEvent.setActivityId(StringUtils.hasText(activityId) ? activityId : UUID.randomUUID().toString());
        auditEvent.setUserId(userId);
        auditEvent.setActivityType(activityType);
        auditEvent.setTokenUsedNow(tokenUsedNow);
        auditEvent.setTokenLeft(tokenLeft);
        auditEvent.setTimestamp(LocalDateTime.now());
        auditEventPublisher.publishAuditEvent(auditEvent);
    }
}
