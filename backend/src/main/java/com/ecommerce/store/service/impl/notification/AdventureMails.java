package com.ecommerce.store.service.impl.notification;

import java.util.ArrayList;
import java.util.List;
import com.ecommerce.store.config.mail.MailSettings;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.service.impl.notification.MailTemplates.Message;

/**
 * What the adventure store tells its customers, in its own voice (docs/adventure-dose/brand_identity.md section 5:
 * short, physical, rider to rider). The facts are the same as in the other store's mails.
 */
final class AdventureMails {

	private AdventureMails() {
	}

	static Message orderPlaced(MailSettings store, Order order, List<String[]> rows) {
		String number = order.getOrderNumber();
		String amount = MailTemplates.rupees(order.getTotal());
		if (MailTemplates.awaitingUpi(order)) {
			String until = MailTemplates.deadline(order);
			return new Message("Your gear is on hold" + (until.isEmpty() ? "" : " until " + until) + ": " + number, "We are holding your gear",
					List.of("Order " + number + " is yours once " + MailTemplates.exact(order.getTotal()) + " lands by UPI."
							+ (until.isEmpty() ? "" : " We hold it until " + until + "."),
							"Open your order and scan the QR code, or tap Pay with a UPI app on your phone. Leave " + number
									+ " in the note, so we know it is you.",
							"We check the payment ourselves, then get your gear ready. Not paid in time, the order is cancelled and the "
									+ "pieces go back on the shelf."),
					rows, "Pay now", MailTemplates.orderLink(store, order));
		}
		String payment = (order.getPaymentStatus() == PaymentStatus.COMPLETED) ? "Your payment of " + amount + " has landed."
				: (order.getPaymentMethod() == PaymentMethod.COD) ? "Cash on delivery: keep " + amount + " ready."
						: "We are waiting for your payment of " + amount + ".";
		return new Message("Locked in: " + number, "Your gear is locked in",
				List.of("Order " + number + " is in. We are getting it ready for the road.", payment, "We mail you again when it leaves."), rows,
				label(order), MailTemplates.orderLink(store, order));
	}

	static Message paymentReceived(MailSettings store, Order order) {
		return message(store, order, "Payment landed. Gear next: " + order.getOrderNumber(), "Payment landed",
				List.of(MailTemplates.exact(order.getTotal()) + " received for order " + order.getOrderNumber() + ". We are getting your gear ready.",
						"Next mail: your gear is on the road."));
	}

	static Message orderShipped(MailSettings store, Order order) {
		List<String> says = new ArrayList<>();
		says.add("Order " + order.getOrderNumber() + " is on the road to you now.");
		if (order.getShippingMethod() != null) {
			says.add("Shipping: " + order.getShippingMethod() + ".");
		}
		if (order.getTrackingNumber() != null) {
			says.add("Tracking number: " + order.getTrackingNumber() + ".");
		}
		return message(store, order, order.getOrderNumber() + " has left base", "Your gear has left base", says);
	}

	static Message orderDelivered(MailSettings store, Order order) {
		return message(store, order, "Your gear landed: " + order.getOrderNumber(), "Your gear landed",
				List.of("Order " + order.getOrderNumber() + " has arrived. Now take it somewhere worth the trip.",
						"Not received it, or something is wrong? Reply to this mail and we sort it out."));
	}

	static Message orderCancelled(MailSettings store, Order order) {
		List<String> says = new ArrayList<>();
		says.add("Order " + order.getOrderNumber() + " is cancelled.");
		boolean refund = order.getPaymentStatus() == PaymentStatus.REFUNDED;
		if (refund) {
			says.add("Your " + MailTemplates.exact(order.getTotal()) + " goes back to the way you paid within " + MailTemplates.REFUND_DAYS
					+ " business days.");
		}
		says.add(MailTemplates.awaitingUpi(order)
				? "Your UPI payment had not reached us. If you did pay, reply to this mail with the UPI transaction ID and we sort it out."
				: "Did not ask for this? Reply to this mail.");
		return message(store, order, order.getOrderNumber() + " is cancelled" + (refund ? ". Your money comes back." : ""),
				"This one is grounded", says);
	}

	private static Message message(MailSettings store, Order order, String subject, String heading, List<String> says) {
		return new Message(subject, heading, says, List.of(), label(order), MailTemplates.orderLink(store, order));
	}

	private static String label(Order order) {
		return (order.getUserId() == null) ? "Track order" : "View order";
	}

}
