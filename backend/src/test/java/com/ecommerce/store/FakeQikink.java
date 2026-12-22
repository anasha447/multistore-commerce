package com.ecommerce.store;

import com.ecommerce.store.config.fulfilment.Qikink;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Qikink in memory: keeps every order it is given and answers with the statuses a test sets. */
public class FakeQikink implements Qikink {

	private final List<NewOrder> created = new CopyOnWriteArrayList<>();

	private final Map<String, Long> ids = new ConcurrentHashMap<>();

	private final Map<Long, Status> statuses = new ConcurrentHashMap<>();

	private final AtomicLong next = new AtomicLong(17_000_000_000L);

	private volatile RuntimeException nextFailure;

	@Override
	public long create(NewOrder order) {
		RuntimeException failure = nextFailure;
		if (failure != null) {
			nextFailure = null;
			throw failure;
		}
		if (ids.containsKey(order.reference())) {
			throw new Rejected("Order number already exists");
		}
		long id = next.incrementAndGet();
		ids.put(order.reference(), id);
		created.add(order);
		statuses.put(id, new Status(id, "Live", null, null));
		return id;
	}

	@Override
	public Optional<Long> idOf(String reference) {
		return Optional.ofNullable(ids.get(reference));
	}

	@Override
	public List<Status> statuses(Collection<Long> wanted) {
		List<Status> found = new ArrayList<>();
		wanted.forEach(id -> Optional.ofNullable(statuses.get(id)).ifPresent(found::add));
		return found;
	}

	/** The next create throws this. */
	public void failNext(RuntimeException failure) {
		nextFailure = failure;
	}

	public void say(long id, String status, String courier, String awb) {
		statuses.put(id, new Status(id, status, courier, awb));
	}

	public Optional<NewOrder> order(String reference) {
		return created.stream().filter(order -> order.reference().equals(reference)).findFirst();
	}

	public Optional<Long> id(String reference) {
		return Optional.ofNullable(ids.get(reference));
	}

	@TestConfiguration(proxyBeanMethods = false)
	public static class Configuration {

		@Bean
		@Primary
		FakeQikink fakeQikink() {
			return new FakeQikink();
		}

	}

}
