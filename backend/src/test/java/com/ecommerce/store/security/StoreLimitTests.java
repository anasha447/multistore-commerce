package com.ecommerce.store.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.ModelAndView;

import com.ecommerce.store.security.ratelimit.RateLimiter;
import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.exception.RateLimitException;
import com.ecommerce.store.security.request.ClientAddress;

class StoreLimitTests {

	private final StoreProperties store = new StoreProperties("matessa", "", "", "storefront.invalid", true, 10, 1);

	private final RateLimiter limiter = new RateLimiter(null, null, store,
			Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneOffset.UTC));

	private final List<Exception> refused = new ArrayList<>();

	private final RequestFilter filter = new RequestFilter(store, limiter, new ClientAddress(store), (request, response, handler, ex) -> {
		refused.add(ex);
		return new ModelAndView();
	});

	@Test
	void aFloodIsRefusedButNobodyIsSignedOut() throws Exception {
		for (int i = 0; i < 10; i++) {
			send("/api/products", "198.51.100." + i);
		}
		assertThat(refused).isEmpty();
		send("/api/products", "198.51.100.10");
		assertThat(refused).singleElement()
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(503));
		send("/api/auth/refresh", "198.51.100.10");
		assertThat(refused).hasSize(1);
	}

	@Test
	void aFloodOfRefreshesLeavesTheShopAlone() throws Exception {
		for (int i = 0; i < 11; i++) {
			send("/api/auth/refresh", "198.51.100." + i);
		}
		assertThat(refused).as("only beyond their own limit").singleElement()
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(503));
		refused.clear();
		send("/api/products", "198.51.100.20");
		assertThat(refused).isEmpty();
	}

	@Test
	void oneVisitorCannotUseUpTheShop() throws Exception {
		for (int i = 0; i < 50; i++) {
			send("/api/products", "203.0.113.7");
		}
		assertThat(refused).hasSize(46).allSatisfy(ex -> assertThat(ex).isInstanceOf(RateLimitException.class));
		refused.clear();
		for (int i = 0; i < 6; i++) {
			send("/api/products", "198.51.100." + i);
		}
		assertThat(refused).as("the others").isEmpty();
	}

	@Test
	void aFloodOfPicturesLeavesTheShopAlone() throws Exception {
		for (int i = 0; i < 11; i++) {
			send("/media/matessa/x.webp", "172.18.0.2");
		}
		assertThat(refused).as("only beyond the pictures' own limit").hasSize(1);
		refused.clear();
		send("/api/products", "172.18.0.2");
		assertThat(refused).isEmpty();
	}

	private void send(String path, String from) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
		request.setServletPath(path);
		request.setRemoteAddr(from);
		request.addHeader("X-Tenant-ID", "matessa");
		filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
	}

}
