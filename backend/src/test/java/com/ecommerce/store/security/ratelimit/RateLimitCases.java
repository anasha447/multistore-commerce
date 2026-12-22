package com.ecommerce.store.security.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.TestClock;
import com.ecommerce.store.model.BaseEntity;

/** The same expectations with Redis and without it. */
abstract class RateLimitCases {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private TestClock clock;

	/** Starts every test at the beginning of a minute and of a quarter of an hour, so windows do not move under it. */
	@BeforeEach
	void startOfAWindow() {
		clock.reset();
		clock.advance(Duration.ofMillis(900_000 - clock.millis() % 900_000 + 1000));
	}

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void loginsAreCountedByAddress() {
		String here = Api.address();
		assertThat(times(20, () -> login(here, People.email()))).containsOnly(401);
		Answer answer = login(here, People.email());
		assertThat(answer.status()).isEqualTo(429);
		assertThat(answer.message()).isEqualTo("Too many requests. Please try again in a moment.");
		assertThat(answer.headers().firstValueAsLong("Retry-After").orElseThrow()).isBetween(1L, 60L);
		assertThat(login(Api.address(), People.email()).status()).as("elsewhere").isEqualTo(401);
		clock.advance(Duration.ofMinutes(2));
		assertThat(login(here, People.email()).status()).as("later").isEqualTo(401);
	}

	@Test
	void theWindowSlides() {
		String here = Api.address();
		clock.advance(Duration.ofSeconds(50));
		times(20, () -> login(here, People.email()));
		clock.advance(Duration.ofSeconds(15));
		int allowed = 0;
		while (login(here, People.email()).status() == 401) {
			allowed++;
		}
		assertThat(allowed).as("a new minute is no new allowance").isBetween(1, 5);
	}

	/** #157: what was left of the old minute was 4.9 of 5, and a sixth sign-up got in. */
	@Test
	void aNewMinuteGivesNoExtraSignUp() {
		String here = Api.address();
		clock.advance(Duration.ofSeconds(50));
		assertThat(times(5, () -> register(here))).containsOnly(201);
		clock.advance(Duration.ofMillis(60_000 - clock.millis() % 60_000));
		assertThat(register(here).status()).isEqualTo(429);
	}

	/** Caddy fetches the pictures for everybody, so missing ones must not count against an address. */
	@Test
	void missingPicturesBlockNobody() {
		Map<String, String> caddy = Map.of("X-Forwarded-For", Api.address());
		assertThat(times(130, () -> api.send("GET", "/media/matessa/" + "0".repeat(32) + ".webp", null, null, caddy)))
			.containsOnly(404);
		assertThat(api.send("GET", "/api/products", null, null, caddy).status()).isEqualTo(200);
	}

	@Test
	void loginsAreCountedByAccountAndNetwork() {
		String email = People.email();
		String here = Api.address();
		assertThat(times(10, () -> login(here, email))).containsOnly(401);
		assertThat(login(here, email.toUpperCase()).status()).isEqualTo(429);
		assertThat(login(Api.address(), email).status()).as("the owner, elsewhere").isEqualTo(401);
	}

	/** Guessing from many networks at once still ends. */
	@Test
	void loginsAreCountedByAccountFromAnywhere() {
		String email = People.email();
		assertThat(times(100, () -> login(Api.address(), email))).containsOnly(401);
		assertThat(login(Api.address(), email.toUpperCase()).status()).isEqualTo(429);
	}

	@Test
	void pagesRenderedByTheStorefrontAreNotCountedByAddress() {
		assertThat(times(30, () -> login("", People.email()))).containsOnly(401);
	}

	@Test
	void registeringIsCountedByTheMinuteAndByTheDay() {
		String here = Api.address();
		for (int minute = 0; minute < 6; minute++) {
			assertThat(times(5, () -> register(here))).containsOnly(201);
			assertThat(register(here).status()).isEqualTo(429);
			clock.advance(Duration.ofMinutes(2));
		}
		assertThat(register(here).status()).as("thirty a day").isEqualTo(429);
	}

	/** They all come from the storefront. In the old system one shopper could sign everybody out. */
	@Test
	void refreshingIsCountedByTokenOnly() {
		for (int i = 0; i < 40; i++) {
			assertThat(refresh(people.customer().refreshToken())).isEqualTo(200);
		}
		String token = People.password();
		assertThat(times(10, () -> refresh(token))).containsOnly(401);
		assertThat(refresh(token)).isEqualTo(429);
	}

	/** Made-up tokens each have a count of their own, so failures are counted by network too. */
	@Test
	void failedRefreshesAreCountedByNetwork() {
		String here = Api.address();
		String good = people.customer().refreshToken();
		assertThat(times(60, () -> refresh(People.password(), here))).containsOnly(401);
		assertThat(refresh(People.password(), here)).isEqualTo(429);
		assertThat(refresh(good, here)).as("not exchanged, so it still works later").isEqualTo(429);
		assertThat(refresh(good, Api.address())).as("elsewhere").isEqualTo(200);
	}

	@Test
	void refreshesThatWorkAreNotCountedByNetwork() {
		String here = Api.address();
		for (int i = 0; i < 70; i++) {
			assertThat(refresh(people.customer().refreshToken(), here)).isEqualTo(200);
		}
	}

	@Test
	void passwordChangesAreCountedByAccount() {
		Person person = people.customer();
		assertThat(times(5, () -> change(person))).containsOnly(400);
		assertThat(change(person).status()).isEqualTo(429);
		assertThat(change(people.customer()).status()).isEqualTo(400);
	}

	@Test
	void otherWritesAreCountedByAccount() {
		Person person = people.customer();
		assertThat(times(120, () -> rename(person))).containsOnly(200);
		assertThat(rename(person).status()).isEqualTo(429);
		assertThat(api.get("/api/users/me", person.accessToken()).status()).as("reading").isEqualTo(200);
	}

	@Test
	void guessingIdsIsSlowedDown() {
		Person person = people.customer();
		assertThat(times(60, () -> api.delete("/api/users/me/addresses/" + BaseEntity.newId(), person.accessToken()))).containsOnly(404);
		assertThat(times(60, () -> api.get("/api/orders/" + BaseEntity.newId(), person.accessToken()))).containsOnly(404);
		assertThat(api.get("/api/users/me", person.accessToken()).status()).isEqualTo(429);
		assertThat(api.get("/api/users/me", people.customer().accessToken()).status()).isEqualTo(200);
	}

	@Test
	void manyAtOnceDoNotSlipThrough() throws Exception {
		Person person = people.customer();
		try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
			List<Future<Integer>> answers = new ArrayList<>();
			for (int i = 0; i < 40; i++) {
				answers.add(pool.submit(() -> change(person).status()));
			}
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> answer : answers) {
				statuses.add(answer.get());
			}
			assertThat(statuses).filteredOn(status -> status == 400).hasSize(5);
		}
	}

	private Answer login(String address, String email) {
		return api.send("POST", "/api/auth/login", Map.of("email", email, "password", People.password()), null,
				Map.of("X-Forwarded-For", address));
	}

	private Answer register(String address) {
		return api.send("POST", "/api/auth/register", Map.of("email", People.email(), "password", People.password(), "firstName",
				"A", "lastName", "B"), null, Map.of("X-Forwarded-For", address));
	}

	private int refresh(String token) {
		return refresh(token, "");
	}

	private int refresh(String token, String address) {
		return api.send("POST", "/api/auth/refresh", Map.of("refreshToken", token), null, Map.of("X-Forwarded-For", address)).status();
	}

	private Answer change(Person person) {
		return api.put("/api/users/me/password", Map.of("currentPassword", People.password(), "newPassword", People.password()),
				person.accessToken());
	}

	private Answer rename(Person person) {
		return api.put("/api/users/me", Map.of("firstName", "A", "lastName", "B"), person.accessToken());
	}

	private static Set<Integer> times(int count, Supplier<?> call) {
		Set<Integer> statuses = new TreeSet<>();
		for (int i = 0; i < count; i++) {
			Object answer = call.get();
			statuses.add((answer instanceof Answer a) ? a.status() : (Integer) answer);
		}
		return statuses;
	}

}
