package com.ecommerce.store;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import com.ecommerce.store.config.mail.Mailer;

/** Keeps every mail instead of sending it. Mails go out on another thread, so tests wait for them. */
public class CapturingMailer implements Mailer {

	private final ConcurrentLinkedQueue<Mail> sent = new ConcurrentLinkedQueue<>();

	private final Map<String, Integer> failures = new ConcurrentHashMap<>();

	@Override
	public void send(Mail mail) {
		String to = mail.to().toLowerCase();
		if (failures.getOrDefault(to, 0) > 0) {
			failures.merge(to, -1, Integer::sum);
			throw new IllegalStateException("refused by the test");
		}
		sent.add(mail);
	}

	/** The next {@code count} mails to the address fail. */
	public void fail(String address, int count) {
		failures.put(address.toLowerCase(), count);
	}

	public List<Mail> to(String address) {
		return sent.stream().filter(mail -> mail.to().equalsIgnoreCase(address)).toList();
	}

	/** Waits up to five seconds for {@code count} mails to the address, then gives what there is. */
	public List<Mail> await(String address, int count) {
		Instant until = Instant.now().plus(Duration.ofSeconds(5));
		while (to(address).size() < count && Instant.now().isBefore(until)) {
			try {
				Thread.sleep(25);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(ex);
			}
		}
		return to(address);
	}

	@TestConfiguration(proxyBeanMethods = false)
	public static class Configuration {

		@Bean
		@Primary
		CapturingMailer capturingMailer() {
			return new CapturingMailer();
		}

	}

}
