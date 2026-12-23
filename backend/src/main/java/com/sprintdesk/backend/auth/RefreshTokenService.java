package com.sprintdesk.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.InvalidTokenException;
import com.sprintdesk.backend.user.User;

@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final long refreshTokenDays;

    public RefreshTokenService(RefreshTokenRepository repository,
                               @Value("${app.jwt.refresh-token-days}") long refreshTokenDays) {
        this.repository = repository;
        this.refreshTokenDays = refreshTokenDays;
    }

    public record Rotation(User user, String newRawToken) {
    }

    /** Creates a token, stores only its hash, and returns the raw value to send to the client. */
     @Transactional
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllByUserId(userId);
    }
    @Transactional
    public String create(User user) {
        String raw = generateRawToken();
        Instant expiresAt = Instant.now().plus(refreshTokenDays, ChronoUnit.DAYS);
        repository.save(new RefreshToken(user, hash(raw), expiresAt));
        return raw;
    }

    /**
     * Validates a refresh token, revokes it, and issues a replacement (rotation).
     * noRollbackFor: when we detect reuse we must KEEP the "revoke all" update,
     * even though we then throw an exception.
     */
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public Rotation rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidTokenException();
        }

        RefreshToken existing = repository.findWithUserByTokenHash(hash(rawToken))
                .orElseThrow(InvalidTokenException::new);

        if (existing.isRevoked()) {
            // An already-used token came back: possible theft. Kill every session of this user.
            repository.revokeAllByUserId(existing.getUser().getId());
            throw new InvalidTokenException();
        }

        if (existing.getExpiresAt().isBefore(Instant.now()) || !existing.getUser().isEnabled()) {
            throw new InvalidTokenException();
        }

        existing.revoke();
        String newRaw = create(existing.getUser());
        return new Rotation(existing.getUser(), newRaw);
    }

    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }
}