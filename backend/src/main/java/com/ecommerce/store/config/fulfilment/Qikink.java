package com.ecommerce.store.config.fulfilment;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Qikink's order API, as much as the store uses (ADR-0020). Never called inside a transaction. */
public interface Qikink {

	/** Qikink's id for the new order. {@link Rejected} when Qikink refuses it, {@link Unavailable} when it cannot answer. */
	long create(NewOrder order);

	/** The id of the order sent with this reference, if Qikink has it. */
	Optional<Long> idOf(String reference);

	/** Where these orders stand; at most ten ids a call. */
	List<Status> statuses(Collection<Long> ids);

	/** @param reference our order number in Qikink's alphabet: at most 15 of {@code a-z 0-9 _} */
	record NewOrder(String reference, boolean cashOnDelivery, BigDecimal total, List<Line> lines, Address address) {
	}

	/**
	 * @param sku Qikink's "My Products" SKU, whose design is Qikink's; or, when {@code plain}, a catalogue SKU sent
	 * unprinted (the only kind the sandbox knows: it has no "My Products")
	 */
	record Line(String sku, int quantity, BigDecimal unitPrice, boolean plain) {

		/** {@code plain:MRnHs-Bk-L} in QIKINK_SKUS is the catalogue SKU sent unprinted. */
		public static final String PLAIN = "plain:";

		public static Line of(String mapped, int quantity, BigDecimal unitPrice) {
			boolean plain = mapped.startsWith(PLAIN);
			return new Line(plain ? mapped.substring(PLAIN.length()).strip() : mapped, quantity, unitPrice, plain);
		}

	}

	record Address(String firstName, String lastName, String line1, String line2, String phone, String email,
			String city, String zip, String province, String countryCode) {
	}

	/** @param courier and @param awb are null until a courier has the parcel */
	record Status(long id, String status, String courier, String awb) {
	}

	/** Qikink said no (a 4xx); the message is Qikink's. Trying again unchanged will not help. */
	class Rejected extends RuntimeException {

		public Rejected(String message) {
			super(message);
		}

	}

	/** No answer worth having: the network, a 5xx, the rate limit, or no token. Worth trying again later. */
	class Unavailable extends RuntimeException {

		public Unavailable(String message) {
			super(message);
		}

		public Unavailable(String message, Throwable cause) {
			super(message, cause);
		}

	}

}
