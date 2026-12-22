package com.ecommerce.store.repository.account;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.Role;

public interface UserRepository extends JpaRepository<User, Long> {

	/** The email must be normalised. */
	@EntityGraph(attributePaths = "roles")
	@Query("select u from User u where lower(u.email) = :email")
	Optional<User> findByEmail(String email);

	@Query("select count(u) > 0 from User u where lower(u.email) = :email")
	boolean existsByEmail(String email);

	boolean existsByRolesContains(Role role);

	/** Both filters are optional; an account with several roles appears once. */
	@Query("""
			select u from User u
			where (:role is null or exists (select 1 from User x join x.roles r where x = u and r = :role))
			and (:enabled is null or u.enabled = :enabled)""")
	Page<User> search(Role role, Boolean enabled, Pageable pageable);

	/** The account is enabled and this sign-in of it was not ended. An exchanged token leaves a newer one behind. */
	@Query("""
			select count(t) > 0 from RefreshToken t, User u
			where t.familyId = :signIn and t.revoked = false and t.userId = u.id and u.id = :id and u.enabled = true""")
	boolean existsOpenSignIn(Long id, String signIn);

	@Query("select u.id from User u where u.enabled = false and u.updatedAt > :since")
	List<Long> findDisabledSince(Instant since);

	/** Everything that ends or continues sign-ins starts with this. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findAndLock(Long id);

}
