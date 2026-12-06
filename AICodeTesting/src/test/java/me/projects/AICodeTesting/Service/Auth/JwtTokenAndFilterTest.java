package me.projects.AICodeTesting.Service.Auth;

import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.Cookie;
import me.projects.AICodeTesting.Config.JwtAuthenticationFilter;
import me.projects.AICodeTesting.Config.RestClientConfig;
import me.projects.AICodeTesting.Config.SecurityConfig;
import me.projects.AICodeTesting.Controller.TestingController;
import me.projects.AICodeTesting.Dto.ResponseDTO.UserAuditSummaryDTO;
import me.projects.AICodeTesting.Entity.UserJwtToken;
import me.projects.AICodeTesting.Exception.GlobalExceptionHandler;
import me.projects.AICodeTesting.Exception.UnauthorizedException;
import me.projects.AICodeTesting.Repository.UserJwtTokenRepository;
import me.projects.AICodeTesting.Service.External.AiModelService;
import me.projects.AICodeTesting.Service.External.AuditService;
import me.projects.AICodeTesting.Service.External.UserService;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class JwtTokenAndFilterTest {

    private static final String TEST_SECRET = "test-shared-hs256-secret-key-at-least-32-bytes";

    @AfterEach
    void cleanupContexts() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private UserJwtTokenRepository inMemoryTokenRepo(Map<String, UserJwtToken> store) {
        return (UserJwtTokenRepository) Proxy.newProxyInstance(
                UserJwtTokenRepository.class.getClassLoader(),
                new Class<?>[]{UserJwtTokenRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "upsertToken" -> {
                        UserJwtToken entity = new UserJwtToken();
                        entity.setUserId((String) args[0]);
                        entity.setJti((String) args[1]);
                        entity.setTokenHash((String) args[2]);
                        entity.setIssuedAt((LocalDateTime) args[3]);
                        entity.setExpiresAt((LocalDateTime) args[4]);
                        entity.setRevoked(false);
                        entity.setRevokedAt(null);
                        store.put(entity.getUserId(), entity);
                        yield null;
                    }
                    case "findByJti" -> {
                        String jti = (String) args[0];
                        yield store.values().stream().filter(t -> jti.equals(t.getJti())).findFirst();
                    }
                    case "findByTokenHash" -> {
                        String hash = (String) args[0];
                        yield store.values().stream().filter(t -> hash.equals(t.getTokenHash())).findFirst();
                    }
                    case "revokeByUserId" -> {
                        String userId = (String) args[0];
                        UserJwtToken existing = store.get(userId);
                        if (existing != null) {
                            existing.setRevoked(true);
                            existing.setRevokedAt((LocalDateTime) args[1]);
                        }
                        yield null;
                    }
                    default -> null;
                });
    }

    @Test
    void jwtTokenServiceIssuesVerifiesRotatesAndRevokesTokens() {
        Map<String, UserJwtToken> store = new ConcurrentHashMap<>();
        JwtTokenService service = new JwtTokenService(inMemoryTokenRepo(store), TEST_SECRET, "aicodetesting", 3600);

        String token1 = service.issueAndStoreToken("user-1", "ada@example.com", "Ada");
        JWTClaimsSet claims = service.verifyToken(token1);
        assertThat(claims.getSubject()).isEqualTo("user-1");
        assertThat(store).containsKey("user-1");
        assertThat(store.get("user-1").getTokenHash()).isEqualTo(JwtTokenService.sha256Hex(token1));

        // Tampered token fails verification
        String tampered = token1.substring(0, token1.length() - 4) + "abcd";
        assertThatThrownBy(() -> service.verifyToken(tampered))
                .isInstanceOf(UnauthorizedException.class);

        // Re-issuing rotates the single per-user token row, invalidating token1
        String token2 = service.issueAndStoreToken("user-1", "ada@example.com", "Ada");
        assertThat(service.verifyToken(token2).getSubject()).isEqualTo("user-1");
        assertThatThrownBy(() -> service.verifyToken(token1))
                .isInstanceOf(UnauthorizedException.class);

        // Revoking prevents further verification
        service.revokeUserToken("user-1");
        assertThatThrownBy(() -> service.verifyToken(token2))
                .isInstanceOf(UnauthorizedException.class);

        // Short secret rejected
        assertThatThrownBy(() -> new JwtTokenService(inMemoryTokenRepo(store), "too-short", "aicodetesting", 60))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void jwtAuthenticationFilterAuthenticatesAndForwardsSharedJwtAcrossRestClient() throws Exception {
        Map<String, UserJwtToken> store = new ConcurrentHashMap<>();
        JwtTokenService jwtTokenService = new JwtTokenService(inMemoryTokenRepo(store), TEST_SECRET, "aicodetesting", 3600);
        String jwt = jwtTokenService.issueAndStoreToken("user-99", "dev@example.com", "Dev");

        RestClient.Builder auditBuilder = RestClient.builder();
        new RestClientConfig().jwtForwardingRestClientCustomizer().customize(auditBuilder);
        MockRestServiceServer auditServer = MockRestServiceServer.bindTo(auditBuilder).build();
        auditServer.expect(requestTo("http://localhost:8236/api/audit/activities/user/user-99/summary"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andRespond(withSuccess("{\"userId\":\"user-99\",\"tokenLeft\":9.5,\"totalActivities\":1}", MediaType.APPLICATION_JSON));

        RestClient.Builder unusedBuilder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        TestingService testingService = new TestingService(
                new UserService(unusedBuilder, "http://localhost:9090"),
                new AiModelService(unusedBuilder, "http://localhost:8170"),
                new AuditService(auditBuilder, "http://localhost:8236"));

        TestingController controller = new TestingController(testingService, "http://localhost:3000");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new JwtAuthenticationFilter(jwtTokenService))
                .build();

        // Valid Bearer token authenticates controller and forwards same Bearer JWT to AuditService
        mockMvc.perform(get("/api/testing/audit/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("user-99"))
                .andExpect(jsonPath("$.tokenLeft").value(9.5));

        auditServer.verify();

        // Valid CESTER_JWT cookie also authenticates
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/testing/home")
                        .cookie(new Cookie(SecurityConfig.JWT_COOKIE_NAME, jwt)))
                .andExpect(status().isOk());

        // Revoked token returns 401 JSON without reaching controller
        jwtTokenService.revokeUserToken("user-99");
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/testing/home")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("AUTH_REQUIRED"));
    }

    @Test
    void restClientConfigFallsBackToSessionJwtDuringOidcLogin() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SecurityConfig.JWT_SESSION_ATTRIBUTE, "session-jwt-123");
        request.setSession(session);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        RestClient.Builder builder = RestClient.builder();
        new RestClientConfig().jwtForwardingRestClientCustomizer().customize(builder);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://localhost:9090/api/users/credits"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer session-jwt-123"))
                .andRespond(withSuccess("5.0", MediaType.APPLICATION_JSON));

        UserService userService = new UserService(builder, "http://localhost:9090");
        assertThat(userService.getUserCredits("AICODETESTING", "sub-1")).isEqualByComparingTo(new BigDecimal("5.0"));
        server.verify();
    }
}
