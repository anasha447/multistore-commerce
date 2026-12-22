package com.ecommerce.store.repository.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.ecommerce.store.model.account.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Query("select t.userId from RefreshToken t where t.tokenHash = :tokenHash")
	Optional<Long> findOwner(String tokenHash);

	/** An exchange leaves a newer token behind; a sign-out, a new password or a disabled account leaves none. */
	boolean existsByFamilyIdAndRevokedFalse(String familyId);

	@Modifying
	@Query("update RefreshToken t set t.revoked = true where t.familyId = :familyId")
	void revokeFamily(String familyId);

	@Modifying
	@Query("update RefreshToken t set t.revoked = true where t.userId = :userId")
	void revokeAll(Long userId);

}
