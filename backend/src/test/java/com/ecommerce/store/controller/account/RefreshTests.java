package com.ecommerce.store.controller.account;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.TestClock;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class RefreshTests {

	private static final String UNKNOWN = "Invalid refresh token";

	private static final String OVER = "Refresh token expired or revoked";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void exchangesATokenForANewPair() throws Exception {
		Person person = people.manager();
		Answer answer = refresh(person.refreshToken());
		assertThat(answer.status()).isEqualTo(200);
		assertShape(answer.json(), "TokenResponse");
		String next = answer.json().get("refreshToken").asString();
		assertThat(next).isNotEqualTo(person.refreshToken());
		SignedJWT access = SignedJWT.parse(answer.json().get("accessToken").asString());
		assertThat(access.getJWTClaimsSet().getSubject()).isEqualTo(Long.toString(person.id()));
		assertThat(access.getJWTClaimsSet().getStringListClaim("roles")).containsExactly("MANAGER");
		assertThat(refresh(next).status()).isEqualTo(200);
	}

	@Test
	void staffWhoMustChangeThePasswordStayWithoutRoles() throws Exception {
		Person person = people.newManager();
		String access = refresh(person.refreshToken()).json().get("accessToken").asString();
		assertThat(SignedJWT.parse(access).getJWTClaimsSet().getStringListClaim("roles")).isEmpty();
	}

	@Test
	void anUnknownTokenIsRefused() {
		refused(refresh("no-such-token"), UNKNOWN);
		assertThat(refresh(" ").status()).isEqualTo(400);
	}

	/** The storefront deletes its cookies on a 401, so the slower of two tabs must get a pair too. */
	@Test
	void twoTabsBothStaySignedIn() {
		Person person = people.customer();
		String first = next(refresh(person.refreshToken()));
		String second = next(refresh(person.refreshToken()));
		clock.advance(Duration.ofSeconds(8));
		String third = next(refresh(person.refreshToken()));
		assertThat(List.of(first, second, third)).doesNotHaveDuplicates();
		for (String token : List.of(first, second, third)) {
			next(refresh(token));
		}
	}

	@Test
	void theTenSecondsCountFromTheFirstExchange() {
		Person person = people.customer();
		refresh(person.refreshToken());
		clock.advance(Duration.ofSeconds(8));
		String late = next(refresh(person.refreshToken()));
		clock.advance(Duration.ofSeconds(3));
		refused(refresh(person.refreshToken()), OVER);
		refused(refresh(late), OVER);
	}

	@Test
	void aUsedTokenCannotReopenASignInThatWasEnded() {
		Person signedOut = people.customer();
		logout(next(refresh(signedOut.refreshToken())));
		refused(refresh(signedOut.refreshToken()), OVER);

		Person newPassword = people.customer();
		String access = refresh(newPassword.refreshToken()).json().get("accessToken").asString();
		assertThat(api
			.put("/api/users/me/password",
					Map.of("currentPassword", newPassword.password(), "newPassword", "Another-" + newPassword.password()),
					access)
			.status()).isLessThan(300);
		refused(refresh(newPassword.refreshToken()), OVER);

		Person disabled = people.customer();
		refresh(disabled.refreshToken());
		jdbc.sql("update users set enabled = false where id = ?").param(disabled.id()).update();
		refused(refresh(disabled.refreshToken()), OVER);
	}

	@Test
	void aTokenShownAgainLaterEndsTheWholeSignIn() {
		Person person = people.customer();
		String next = refresh(person.refreshToken()).json().get("refreshToken").asString();
		clock.advance(Duration.ofSeconds(11));
		refused(refresh(person.refreshToken()), OVER);
		refused(refresh(next), OVER);
	}

	@Test
	void otherSignInsOfTheAccountGoOn() {
		Person phone = people.customer();
		Person laptop = people.signIn(phone.email(), phone.password());
		refresh(phone.refreshToken());
		clock.advance(Duration.ofSeconds(11));
		refresh(phone.refreshToken());
		assertThat(refresh(laptop.refreshToken()).status()).isEqualTo(200);
	}

	@Test
	void livesSevenDaysFromItsOwnStart() {
		Person person = people.customer();
		clock.advance(Duration.ofDays(6));
		String next = refresh(person.refreshToken()).json().get("refreshToken").asString();
		clock.advance(Duration.ofDays(6));
		String last = refresh(next).json().get("refreshToken").asString();
		clock.advance(Duration.ofDays(7));
		refused(refresh(last), OVER);
	}

	@Test
	void aDisabledAccountCannotRefresh() {
		Person person = people.customer();
		jdbc.sql("update users set enabled = false where id = ?").param(person.id()).update();
		refused(refresh(person.refreshToken()), OVER);
	}

	@Test
	void logoutEndsTheSignInAndNothingElse() {
		Person phone = people.customer();
		Person laptop = people.signIn(phone.email(), phone.password());
		String next = refresh(phone.refreshToken()).json().get("refreshToken").asString();
		// any token of the sign-in will do, also an old one
		Answer answer = logout(phone.refreshToken());
		assertThat(answer.status()).isEqualTo(204);
		assertThat(answer.text()).isEmpty();
		refused(refresh(next), OVER);
		assertThat(refresh(laptop.refreshToken()).status()).isEqualTo(200);
	}

	/** For shoppers and for staff: their tokens are checked in different ways. */
	@Test
	void theAccessTokenEndsWithItsSignIn() {
		for (Person phone : List.of(people.customer(), people.manager())) {
			Person laptop = people.signIn(phone.email(), phone.password());
			assertThat(me(phone)).isEqualTo(200);
			logout(phone.refreshToken());
			assertThat(me(phone)).as("signed out").isEqualTo(401);
			assertThat(me(laptop)).as("another sign-in").isEqualTo(200);
			assertThat(me(people.signIn(phone.email(), phone.password()))).as("signed in again").isEqualTo(200);
		}
	}

	@Test
	void aStolenSignInEndsWithItsAccessToken() {
		Person person = people.customer();
		refresh(person.refreshToken());
		assertThat(me(person)).as("an exchange ends nothing").isEqualTo(200);
		clock.advance(Duration.ofSeconds(11));
		refresh(person.refreshToken());
		assertThat(me(person)).isEqualTo(401);
	}

	@Test
	void logoutAcceptsUnknownTokens() {
		assertThat(logout("no-such-token").status()).isEqualTo(204);
	}

	/** A page and what it loads, all asking with the one token they have. Ten a minute is the limit of a token. */
	@Test
	void exchangesAtOnceAllGetAPair() throws Exception {
		Person person = people.customer();
		List<Answer> answers = together(Collections.nCopies(8, () -> refresh(person.refreshToken())));
		List<String> tokens = answers.stream().map(RefreshTests::next).toList();
		assertThat(tokens).doesNotHaveDuplicates();
		for (String token : tokens) {
			next(refresh(token));
		}
	}

	/** Whatever the order, no token of the sign-in may work after the logout has answered. */
	@Test
	void anExchangeCannotSlipPastALogout() throws Exception {
		for (int i = 0; i < 20; i++) {
			Person person = people.customer();
			List<Answer> answers = together(
					List.of(() -> refresh(person.refreshToken()), () -> logout(person.refreshToken())));
			if (answers.getFirst().status() == 200) {
				refused(refresh(answers.getFirst().json().get("refreshToken").asString()), OVER);
			}
			assertThat(jdbc.sql("select count(*) from refresh_tokens where user_id = ? and not revoked")
				.param(person.id())
				.query(Integer.class)
				.single()).isZero();
		}
	}

	private int me(Person person) {
		return api.get("/api/users/me", person.accessToken()).status();
	}

	private Answer refresh(String token) {
		return api.post("/api/auth/refresh", Map.of("refreshToken", token), null);
	}

	private Answer logout(String token) {
		return api.post("/api/auth/logout", Map.of("refreshToken", token), null);
	}

	private static String next(Answer answer) {
		assertThat(answer.status()).isEqualTo(200);
		return answer.json().get("refreshToken").asString();
	}

	private static void refused(Answer answer, String message) {
		assertThat(answer.status()).isEqualTo(401);
		assertThat(answer.message()).isEqualTo(message);
	}

	private static List<Answer> together(List<Callable<Answer>> calls) throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
			List<Answer> answers = new ArrayList<>();
			for (Future<Answer> future : pool.invokeAll(calls)) {
				answers.add(future.get());
			}
			return answers;
		}
	}

}
