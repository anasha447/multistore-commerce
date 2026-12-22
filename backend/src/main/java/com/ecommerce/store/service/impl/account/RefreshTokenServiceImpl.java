package com.ecommerce.store.service.impl.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.keygen.StringKeyGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.AfterCommit;
import com.ecommerce.store.dto.response.account.TokenResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.RefreshToken;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.repository.account.RefreshTokenRepository;
import com.ecommerce.store.security.token.DeniedAccounts;
import com.ecommerce.store.security.token.Hashes;
import com.ecommerce.store.security.token.JwtService;
import com.ecommerce.store.service.interfaces.account.RefreshTokenService;
import com.ecommerce.store.service.interfaces.account.UserService;
import com.ecommerce.store.service.interfaces.audit.AuditService;

/**
 * Every change locks the account's row first, so a token being exchanged cannot slip past a revocation
 * that happens at the same moment.
 */
@Service
@RequiredArgsConstructor
class RefreshTokenServiceImpl implements RefreshTokenService {

	private static final Duration LIFETIME = Duration.ofDays(7);

	/**
	 * A page and what it loads refresh together with the one token they have. That is not a theft, and each needs a pair:
	 * the storefront signs the shopper out when one is refused.
	 */
	private static final Duration GRACE = Duration.ofSeconds(10);

	private static final StringKeyGenerator RANDOM = new Base64StringKeyGenerator(
			Base64.getUrlEncoder().withoutPadding(), 32);

	private final RefreshTokenRepository tokens;

	private final UserService userService;

	private final JwtService jwt;

	private final DeniedAccounts deniedAccounts;

	private final AuditService audit;

	private final Clock clock;

	@Override
	@Transactional
	public TokenResponse open(User user) {
		if (!userService.clearFailedSignIns(user)) {
			throw ApiException.badCredentials();
		}
		audit.recordSignIn(user);
		return issue(user, UUID.randomUUID().toString());
	}

	/** What a refusal revokes stays revoked. */
	@Override
	@Transactional(noRollbackFor = ApiException.class)
	public TokenResponse refresh(String value) {
		ApiException over = ApiException.unauthorized("Refresh token expired or revoked");
		String hash = Hashes.sha256(value);
		Long owner = tokens.findOwner(hash).orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
		User user = userService.lock(owner);
		RefreshToken token = tokens.findByTokenHash(hash).orElseThrow(() -> over);
		Instant now = clock.instant();
		if (token.isRevoked()) {
			boolean justRotated = token.getRotatedAt() != null && !now.isAfter(token.getRotatedAt().plus(GRACE));
			if (!justRotated) {
				end(token);
				throw over;
			}
			if (!tokens.existsByFamilyIdAndRevokedFalse(token.getFamilyId())) {
				throw over;
			}
		}
		if (!token.getExpiresAt().isAfter(now) || !user.isEnabled()) {
			throw over;
		}
		if (!token.isRevoked()) {
			token.setRevoked(true);
			token.setRotatedAt(now);
		}
		return issue(user, token.getFamilyId());
	}

	@Override
	@Transactional
	public void logout(String value) {
		String hash = Hashes.sha256(value);
		tokens.findOwner(hash).ifPresent(owner -> {
			userService.lock(owner);
			tokens.findByTokenHash(hash).ifPresent(this::end);
		});
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void revokeAll(Long userId) {
		tokens.revokeAll(userId);
		AfterCommit.run(() -> deniedAccounts.deny(userId));
	}

	/** One sign-in, with the access tokens it gave. */
	private void end(RefreshToken token) {
		tokens.revokeFamily(token.getFamilyId());
		AfterCommit.run(() -> deniedAccounts.deny(token.getUserId()));
	}

	private TokenResponse issue(User user, String family) {
		String value = RANDOM.generateKey();
		tokens.save(RefreshToken.builder()
			.userId(user.getId())
			.tokenHash(Hashes.sha256(value))
			.familyId(family)
			.expiresAt(clock.instant().plus(LIFETIME))
			.build());
		return new TokenResponse(jwt.issue(user, family), value, "Bearer", JwtService.LIFETIME.toSeconds());
	}

}
