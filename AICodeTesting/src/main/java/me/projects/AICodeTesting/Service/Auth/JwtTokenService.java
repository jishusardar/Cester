package me.projects.AICodeTesting.Service.Auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import me.projects.AICodeTesting.Entity.UserJwtToken;
import me.projects.AICodeTesting.Exception.UnauthorizedException;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import me.projects.AICodeTesting.Repository.UserJwtTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Issues, stores, verifies, and revokes shared HS256 JWT tokens backed by {@code user_jwt_tokens}.
 */
@Service
public class JwtTokenService {

    private static final int MIN_HS256_SECRET_BYTES = 32;

    private final UserJwtTokenRepository userJwtTokenRepository;
    private final byte[] secretBytes;
    private final String issuer;
    private final long expirationSeconds;

    public JwtTokenService(
            UserJwtTokenRepository userJwtTokenRepository,
            @Value("${app.security.jwt.secret}") String secret,
            @Value("${app.security.jwt.issuer:aicodetesting}") String issuer,
            @Value("${app.security.jwt.expiration-seconds:3600}") long expirationSeconds) {
        ValidationSupport.requireNonBlank(secret, "app.security.jwt.secret");
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_HS256_SECRET_BYTES) {
            throw new IllegalArgumentException("app.security.jwt.secret must be at least 32 bytes for HS256");
        }
        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException("app.security.jwt.expiration-seconds must be positive");
        }
        this.userJwtTokenRepository = userJwtTokenRepository;
        this.secretBytes = keyBytes;
        this.issuer = ValidationSupport.requireNonBlank(issuer, "app.security.jwt.issuer");
        this.expirationSeconds = expirationSeconds;
    }

    @Transactional
    public String issueAndStoreToken(String userId, String email, String name) {
        ValidationSupport.requireNonBlank(userId, "userId");

        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);
        String jti = UUID.randomUUID().toString();

        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .subject(userId)
                .issuer(issuer)
                .jwtID(jti)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt));
        if (email != null && !email.isBlank()) {
            claimsBuilder.claim("email", email);
        }
        if (name != null && !name.isBlank()) {
            claimsBuilder.claim("name", name);
        }

        String rawToken = signClaims(claimsBuilder.build());
        String tokenHash = sha256Hex(rawToken);

        userJwtTokenRepository.upsertToken(
                userId,
                jti,
                tokenHash,
                LocalDateTime.ofInstant(now, ZoneOffset.UTC),
                LocalDateTime.ofInstant(expiresAt, ZoneOffset.UTC));

        return rawToken;
    }

    @Transactional(readOnly = true)
    public JWTClaimsSet verifyToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("JWT token must not be blank");
        }

        SignedJWT signedJwt;
        JWTClaimsSet claims;
        try {
            signedJwt = SignedJWT.parse(rawToken);
            if (!JWSAlgorithm.HS256.equals(signedJwt.getHeader().getAlgorithm())) {
                throw new UnauthorizedException("Unsupported JWT algorithm");
            }
            JWSVerifier verifier = new MACVerifier(secretBytes);
            if (!signedJwt.verify(verifier)) {
                throw new UnauthorizedException("Invalid JWT signature");
            }
            claims = signedJwt.getJWTClaimsSet();
        } catch (ParseException | JOSEException ex) {
            throw new UnauthorizedException("Invalid JWT token");
        }

        validateClaims(claims);
        verifyAgainstStore(rawToken, claims);
        return claims;
    }

    @Transactional
    public void revokeUserToken(String userId) {
        ValidationSupport.requireNonBlank(userId, "userId");
        userJwtTokenRepository.revokeByUserId(userId, LocalDateTime.now(ZoneOffset.UTC));
    }

    public OidcUser toOidcUser(String rawToken, JWTClaimsSet claims) {
        Instant issuedAt = claims.getIssueTime() != null ? claims.getIssueTime().toInstant() : Instant.now();
        Instant expiresAt = claims.getExpirationTime().toInstant();
        Map<String, Object> idTokenClaims = new HashMap<>(claims.getClaims());
        idTokenClaims.putIfAbsent("sub", claims.getSubject());
        OidcIdToken idToken = new OidcIdToken(rawToken, issuedAt, expiresAt, idTokenClaims);
        return new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                idToken,
                "sub");
    }

    private String signClaims(JWTClaimsSet claimsSet) {
        try {
            JWSSigner signer = new MACSigner(secretBytes);
            SignedJWT signedJwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
            signedJwt.sign(signer);
            return signedJwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign JWT token", ex);
        }
    }

    private void validateClaims(JWTClaimsSet claims) {
        if (claims == null || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new UnauthorizedException("JWT subject is missing");
        }
        if (claims.getJWTID() == null || claims.getJWTID().isBlank()) {
            throw new UnauthorizedException("JWT ID is missing");
        }
        if (!issuer.equals(claims.getIssuer())) {
            throw new UnauthorizedException("Invalid JWT issuer");
        }
        Date expiration = claims.getExpirationTime();
        if (expiration == null || !expiration.toInstant().isAfter(Instant.now())) {
            throw new UnauthorizedException("JWT token has expired");
        }
    }

    private void verifyAgainstStore(String rawToken, JWTClaimsSet claims) {
        UserJwtToken stored = userJwtTokenRepository.findByJti(claims.getJWTID())
                .orElseThrow(() -> new UnauthorizedException("JWT token is not recognized"));

        if (stored.isRevoked()) {
            throw new UnauthorizedException("JWT token has been revoked");
        }
        if (!claims.getSubject().equals(stored.getUserId())) {
            throw new UnauthorizedException("JWT token subject mismatch");
        }
        if (!sha256Hex(rawToken).equals(stored.getTokenHash())) {
            throw new UnauthorizedException("JWT token hash mismatch");
        }
        if (stored.getExpiresAt() == null || !stored.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new UnauthorizedException("JWT token has expired");
        }
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
