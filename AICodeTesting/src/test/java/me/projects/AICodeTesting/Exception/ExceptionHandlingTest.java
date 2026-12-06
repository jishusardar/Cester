package me.projects.AICodeTesting.Exception;

import me.projects.AICodeTesting.Controller.TestingController;
import me.projects.AICodeTesting.Dto.RequestDTO.UserChatRequest;
import me.projects.AICodeTesting.Dto.RequestDTO.UserRequestDTO;
import me.projects.AICodeTesting.Entity.ErrorLog;
import me.projects.AICodeTesting.Entity.UserError;
import me.projects.AICodeTesting.Intercepter.PublicLimitingInterceptor;
import me.projects.AICodeTesting.Intercepter.RateLimitingInterceptor;
import me.projects.AICodeTesting.Intercepter.TokenIntercepter;
import me.projects.AICodeTesting.Models.RateLimitingResult;
import me.projects.AICodeTesting.Repository.ErrorLogRepository;
import me.projects.AICodeTesting.Repository.PublicEndpointLimitRepository;
import me.projects.AICodeTesting.Repository.UserErrorRepository;
import me.projects.AICodeTesting.Service.External.AiModelService;
import me.projects.AICodeTesting.Service.External.AuditService;
import me.projects.AICodeTesting.Service.External.UserService;
import me.projects.AICodeTesting.Service.OidcService.CustomOidcUserService;
import me.projects.AICodeTesting.Service.Testing.ErrorLoggingService;
import me.projects.AICodeTesting.Service.Testing.PublicEndpointService;
import me.projects.AICodeTesting.Service.Testing.RateLimitingService;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadGateway;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExceptionHandlingTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private TestingService stubTestingService(boolean hasCredits) {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        return new TestingService(
                new UserService(builder, "http://localhost:9090"),
                new AiModelService(builder, "http://localhost:8170"),
                new AuditService(builder, "http://localhost:8236")) {
            @Override
            public boolean hasEnoughCredits(String id, BigDecimal requiredCredits) {
                return hasCredits;
            }
        };
    }

    private PublicEndpointLimitRepository stubRepo() {
        return (PublicEndpointLimitRepository) Proxy.newProxyInstance(
                PublicEndpointLimitRepository.class.getClassLoader(),
                new Class<?>[]{PublicEndpointLimitRepository.class},
                (proxy, method, args) -> null);
    }

    @Test
    void testingControllerReturnsJsonErrorsWithoutPathForInvalidAndUnauthorizedRequests() throws Exception {
        TestingController controller = new TestingController(stubTestingService(true), "http://localhost:3000");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        // Streaming endpoint with blank payload should return 400 JSON despite produces=text/event-stream
        mockMvc.perform(post("/api/testing/public/codetalk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.reason").value("Either code or userInput must be provided"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").doesNotExist());

        // Authenticated endpoint without OidcUser principal should return 401 JSON
        mockMvc.perform(get("/api/testing/audit/activities"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTH_REQUIRED"))
                .andExpect(jsonPath("$.reason").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").doesNotExist());

        // Missing required query param should return 400 JSON
        mockMvc.perform(get("/api/testing/code/talk"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.reason").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").doesNotExist());
    }

    @Test
    void interceptorsThrowHandledExceptionsWithExpectedStatuses() throws Exception {
        TestingService insufficientCreditsService = stubTestingService(false);
        TestingController controller = new TestingController(insufficientCreditsService, "http://localhost:3000");

        MockMvc tokenMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new TokenIntercepter(insufficientCreditsService))
                .build();

        // Missing authentication in SecurityContext -> 401
        tokenMvc.perform(get("/api/testing/code/talk").param("input", "hello"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTH_REQUIRED"))
                .andExpect(jsonPath("$.reason").value("Authentication required"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").doesNotExist());

        // Authenticated user with insufficient credits -> 402
        OidcUser oidcUser = new DefaultOidcUser(
                List.of(new OAuth2UserAuthority(Map.of("sub", "user-1"))),
                OidcIdToken.withTokenValue("tok")
                        .claim("sub", "user-1")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(60))
                        .build());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(oidcUser, null));

        tokenMvc.perform(get("/api/testing/code/talk").param("input", "hello"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_CREDITS"))
                .andExpect(jsonPath("$.reason").value("Insufficient Credits"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        // Rate limit exceeded -> 429 + Retry-After header
        RateLimitingService deniedRateService = new RateLimitingService(new StringRedisTemplate(), "8") {
            @Override
            public RateLimitingResult check(String endpoint, String clientIp) {
                return RateLimitingResult.from(false, 8, 0, 12);
            }
        };
        MockMvc rateMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new RateLimitingInterceptor(deniedRateService))
                .build();

        rateMvc.perform(get("/api/testing/audit/summary"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "12"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.reason").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        // Public limit exceeded -> 429
        PublicEndpointService deniedPublicService = new PublicEndpointService(stubRepo(), 3) {
            @Override
            public boolean check(String ipAddress, String endpoint) {
                return false;
            }
        };
        MockMvc publicMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new PublicLimitingInterceptor(deniedPublicService))
                .build();

        publicMvc.perform(post("/api/testing/public/codetalk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"int x=1;\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("PUBLIC_LIMIT_REACHED"))
                .andExpect(jsonPath("$.reason").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void externalServicesTranslateNotFoundAndUpstreamErrorsAndValidateArguments() {
        RestClient.Builder userBuilder = RestClient.builder();
        MockRestServiceServer userServer = MockRestServiceServer.bindTo(userBuilder).build();
        UserService userService = new UserService(userBuilder, "http://localhost:9090");

        RestClient.Builder auditBuilder = RestClient.builder();
        MockRestServiceServer auditServer = MockRestServiceServer.bindTo(auditBuilder).build();
        AuditService auditService = new AuditService(auditBuilder, "http://localhost:8236");

        AiModelService aiModelService = new AiModelService(
                RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory()),
                "http://localhost:8170");

        assertThatThrownBy(() -> userService.getUserCredits(" ", "sub-1"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> userService.SaveUser("AICODETESTING", new UserRequestDTO()))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> auditService.getUserActivities(""))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> aiModelService.guestCodeChat(new UserChatRequest()))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> aiModelService.chat(" ", "user-1"))
                .isInstanceOf(InvalidRequestException.class);

        userServer.expect(requestTo("http://localhost:9090/api/users/missing"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withResourceNotFound());

        assertThatThrownBy(() -> userService.getUserBySubject("AICODETESTING", "auth", "missing"))
                .isInstanceOf(ResourceNotFoundException.class);

        auditServer.expect(requestTo("http://localhost:8236/api/audit/activities/user/user-1/summary"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadGateway());

        assertThatThrownBy(() -> auditService.getUserAuditSummary("user-1"))
                .isInstanceOf(ExternalServiceException.class)
                .satisfies(ex -> assertThat(((ExternalServiceException) ex).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));

        userServer.verify();
        auditServer.verify();
    }

    @Test
    void testingLimitingAndOidcServicesThrowDomainExceptionsOnInvalidInputsOrFailures() {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        TestingService testingService = new TestingService(
                new UserService(builder, "http://localhost:9090"),
                new AiModelService(builder, "http://localhost:8170"),
                new AuditService(builder, "http://localhost:8236"));

        assertThatThrownBy(() -> testingService.RegisterAndUpdateUser(null))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> testingService.hasEnoughCredits("user-1", new BigDecimal("-1")))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> testingService.getUserResponse(" ", "user-1"))
                .isInstanceOf(InvalidRequestException.class);

        StringRedisTemplate failingRedisTemplate = new StringRedisTemplate() {
            @Override
            public <T> T execute(RedisScript<T> script, List<String> keys, Object... args) {
                throw new DataAccessResourceFailureException("Redis down");
            }
        };
        RateLimitingService rateLimitingService = new RateLimitingService(failingRedisTemplate, "8");

        assertThatThrownBy(() -> rateLimitingService.check("", "127.0.0.1"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> rateLimitingService.check("/api/testing/code/talk", "127.0.0.1"))
                .isInstanceOf(ExternalServiceException.class)
                .satisfies(ex -> assertThat(((ExternalServiceException) ex).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));

        PublicEndpointLimitRepository repo = stubRepo();
        assertThatThrownBy(() -> new PublicEndpointService(repo, 0))
                .isInstanceOf(IllegalArgumentException.class);
        PublicEndpointService publicEndpointService = new PublicEndpointService(repo, 3);
        assertThatThrownBy(() -> publicEndpointService.check("", "/api/testing/public/codetalk"))
                .isInstanceOf(InvalidRequestException.class);

        CustomOidcUserService customOidcUserService = new CustomOidcUserService(testingService);
        assertThatThrownBy(() -> customOidcUserService.loadUser(null))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void errorLoggingServiceUpsertsUserErrorAndSavesErrorLog() {
        AtomicReference<Object[]> upsertedArgs = new AtomicReference<>();
        List<ErrorLog> savedLogs = new ArrayList<>();

        UserErrorRepository userErrorRepo = (UserErrorRepository) Proxy.newProxyInstance(
                UserErrorRepository.class.getClassLoader(),
                new Class<?>[]{UserErrorRepository.class},
                (proxy, method, args) -> {
                    if ("upsertUserError".equals(method.getName())) {
                        upsertedArgs.set(args);
                        return null;
                    }
                    if ("getReferenceById".equals(method.getName())) {
                        UserError ref = new UserError();
                        ref.setUserId((String) args[0]);
                        return ref;
                    }
                    return null;
                });

        ErrorLogRepository errorLogRepo = (ErrorLogRepository) Proxy.newProxyInstance(
                ErrorLogRepository.class.getClassLoader(),
                new Class<?>[]{ErrorLogRepository.class},
                (proxy, method, args) -> {
                    if ("save".equals(method.getName())) {
                        ErrorLog logEntry = (ErrorLog) args[0];
                        savedLogs.add(logEntry);
                        return logEntry;
                    }
                    return null;
                });

        ErrorLoggingService service = new ErrorLoggingService(userErrorRepo, errorLogRepo);
        service.recordError(null, "10.0.0.5", "/api/testing/public/codetalk", "INVALID_REQUEST", 400, "Missing input");

        assertThat(upsertedArgs.get()).isNotNull();
        assertThat(upsertedArgs.get()[0]).isEqualTo("GUEST:10.0.0.5");
        assertThat(upsertedArgs.get()[1]).isEqualTo("10.0.0.5");
        assertThat(upsertedArgs.get()[2]).isEqualTo("/api/testing/public/codetalk");
        assertThat(upsertedArgs.get()[3]).isEqualTo("INVALID_REQUEST");
        assertThat(upsertedArgs.get()[4]).isEqualTo(400);
        assertThat(upsertedArgs.get()[5]).isEqualTo("Missing input");

        assertThat(savedLogs).hasSize(1);
        assertThat(savedLogs.get(0).getUserError().getUserId()).isEqualTo("GUEST:10.0.0.5");
        assertThat(savedLogs.get(0).getStatusCode()).isEqualTo(400);
        assertThat(savedLogs.get(0).getErrorType()).isEqualTo("INVALID_REQUEST");
        assertThat(savedLogs.get(0).getCreatedAt()).isNotNull();
    }

    @Test
    void globalExceptionHandlerPersistsErrorsAndResistsLoggingFailures() throws Exception {
        List<String> recordedCalls = new ArrayList<>();
        ErrorLoggingService recordingService = new ErrorLoggingService(null, null) {
            @Override
            public void recordError(String userId, String ip, String endpoint, String errorType, int statusCode, String reason) {
                recordedCalls.add(userId + "|" + ip + "|" + endpoint + "|" + errorType + "|" + statusCode + "|" + reason);
            }
        };

        TestingController controller = new TestingController(stubTestingService(true), "http://localhost:3000");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler(recordingService))
                .build();

        OidcUser oidcUser = new DefaultOidcUser(
                List.of(new OAuth2UserAuthority(Map.of("sub", "sub-42"))),
                OidcIdToken.withTokenValue("tok")
                        .claim("sub", "sub-42")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(60))
                        .build());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(oidcUser, null));

        mockMvc.perform(get("/api/testing/code/talk")
                        .param("input", " ")
                        .header("X-Forwarded-For", "203.0.113.9, 10.0.0.1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"));

        assertThat(recordedCalls).containsExactly(
                "sub-42|203.0.113.9|/api/testing/code/talk|INVALID_REQUEST|400|input must not be blank");

        // Persistence exception must not break JSON error response
        ErrorLoggingService failingService = new ErrorLoggingService(null, null) {
            @Override
            public void recordError(String userId, String ip, String endpoint, String errorType, int statusCode, String reason) {
                throw new DataAccessResourceFailureException("DB unavailable");
            }
        };
        MockMvc resilientMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler(failingService))
                .build();

        resilientMvc.perform(post("/api/testing/public/codetalk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"));
    }
}
