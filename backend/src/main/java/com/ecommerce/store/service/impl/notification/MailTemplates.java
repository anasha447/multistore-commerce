package com.ecommerce.store.service.impl.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.ecommerce.store.config.mail.MailSettings;
import com.ecommerce.store.config.mail.Mailer.Mail;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.model.order.OrderItem;
import com.ecommerce.store.service.support.OrderNumbers;

/**
 * Every mail as plain text and simple HTML in the store's look ({@link MailLook}), rupees without paise. Customers
 * of the adventure store read {@link AdventureMails}. Never a password, a token or payment details; guests' links carry the order
 * number only.
 */
final class MailTemplates {

	/** What the customer is promised for a refund (BUSINESS-RULES section 7). */
	static final String REFUND_DAYS = "5–7";

	private static final DateTimeFormatter DEADLINE = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

	private MailTemplates() {
	}

	/** What a mail says, before it is written out twice. Rows are label and amount. */
	record Message(String subject, String heading, List<String> paragraphs, List<String[]> rows, String button, String link) {
	}

	static Mail orderPlaced(MailSettings store, String to, Order order, List<OrderItem> items) {
		List<String[]> rows = rows(order, items);
		if (store.adventure()) {
			return render(store, to, AdventureMails.orderPlaced(store, order, rows));
		}
		List<String> says = new ArrayList<>();
		if (awaitingUpi(order)) {
			says.add("We have your order " + order.getOrderNumber() + " and will get it ready as soon as your payment arrives.");
			says.add("Please pay " + exact(order.getTotal()) + " by UPI" + by(order) + ". Open your order below and scan the QR code, "
					+ "or tap Pay with a UPI app on your phone. The amount is filled in for you; keep " + order.getOrderNumber()
					+ " in the note so we can match your payment.");
			says.add("We confirm the payment ourselves and then send your order. An order not paid in time is cancelled and its "
					+ "pieces go back on the shelf.");
		}
		else {
			says.add("We have your order " + order.getOrderNumber() + " and are getting it ready.");
			says.add(order.getPaymentStatus() == PaymentStatus.COMPLETED
					? "Your payment of " + rupees(order.getTotal()) + " has been received."
					: (order.getPaymentMethod() == PaymentMethod.COD) ? "You pay " + rupees(order.getTotal()) + " in cash when it arrives."
							: "We are waiting for your payment of " + rupees(order.getTotal()) + ".");
		}
		return render(store, to, new Message("Your " + store.storeName() + " order " + order.getOrderNumber(), "Thank you for your order",
				says, rows, awaitingUpi(order) ? "Pay for your order" : viewLabel(order), orderLink(store, order)));
	}

	private static List<String[]> rows(Order order, List<OrderItem> items) {
		List<String[]> rows = new ArrayList<>();
		for (OrderItem item : items) {
			rows.add(new String[] { item.getProductName() + " × " + item.getQuantity(),
					rupees(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))) });
		}
		if (order.getDiscountAmount().signum() > 0) {
			rows.add(new String[] { "Discount", "−" + rupees(order.getDiscountAmount()) });
		}
		rows.add(new String[] { "Total", rupees(order.getTotal()) });
		return rows;
	}

	/** Staff have seen the UPI payment arrive (ADR-0021). */
	static Mail paymentReceived(MailSettings store, String to, Order order) {
		if (store.adventure()) {
			return render(store, to, AdventureMails.paymentReceived(store, order));
		}
		return render(store, to, new Message("Payment received for your order " + order.getOrderNumber(), "Payment received",
				List.of("We have your " + exact(order.getTotal()) + " for order " + order.getOrderNumber() + " and are getting it ready."),
				List.of(), viewLabel(order), orderLink(store, order)));
	}

	static Mail orderShipped(MailSettings store, String to, Order order) {
		if (store.adventure()) {
			return render(store, to, AdventureMails.orderShipped(store, order));
		}
		List<String> says = new ArrayList<>();
		says.add("Your order " + order.getOrderNumber() + " has left us and is on its way to you.");
		if (order.getShippingMethod() != null) {
			says.add("Shipping: " + order.getShippingMethod() + ".");
		}
		if (order.getTrackingNumber() != null) {
			says.add("Tracking number: " + order.getTrackingNumber() + ".");
		}
		return render(store, to, new Message("Your order " + order.getOrderNumber() + " is on its way", "On its way", says, List.of(),
				viewLabel(order), orderLink(store, order)));
	}

	static Mail orderDelivered(MailSettings store, String to, Order order) {
		if (store.adventure()) {
			return render(store, to, AdventureMails.orderDelivered(store, order));
		}
		return render(store, to, new Message("Your order " + order.getOrderNumber() + " has been delivered", "Delivered",
				List.of("Your order " + order.getOrderNumber() + " has been delivered. We hope you enjoy every cup."), List.of(),
				viewLabel(order), orderLink(store, order)));
	}

	static Mail orderCancelled(MailSettings store, String to, Order order) {
		if (store.adventure()) {
			return render(store, to, AdventureMails.orderCancelled(store, order));
		}
		List<String> says = new ArrayList<>();
		says.add("Your order " + order.getOrderNumber() + " has been cancelled.");
		if (order.getPaymentStatus() == PaymentStatus.REFUNDED) {
			says.add("You paid " + exact(order.getTotal()) + " online. We will refund it to the way you paid within " + REFUND_DAYS
					+ " business days.");
		}
		if (awaitingUpi(order)) {
			says.add("We had not received your UPI payment for it. If you did pay, reply to this mail with the UPI transaction ID "
					+ "and we will sort it out.");
		}
		else {
			says.add("If you did not expect this, reply to this mail and we will look into it.");
		}
		return render(store, to, new Message("Your order " + order.getOrderNumber() + " has been cancelled", "Order cancelled", says,
				List.of(), viewLabel(order), orderLink(store, order)));
	}

	/** No password: the admin passes it on, and it must be changed at first sign-in. */
	static Mail staffCreated(MailSettings store, String to, String firstName) {
		return render(store, to, new Message("Your " + store.storeName() + " staff account", "Hello " + firstName,
				List.of("An account has been made for you to look after the " + store.storeName() + " shop.",
						"Sign in with this email and the password the admin gave you. You will be asked to choose a new one."),
				List.of(), "Sign in", store.link("/login")));
	}

	static Mail stockLow(MailSettings store, String to, String sku, String product, int left, int restockLevel) {
		return render(store, to, new Message("Low stock: " + sku, "Low stock",
				List.of(product + " (" + sku + ") is down to " + left + ". Its restock level is " + restockLevel + "."),
				List.of(), "Open the dashboard", store.link("/admin")));
	}

	/** To the staff alert address: a UPI order to look for in the Google Pay Business app (ADR-0021). */
	static Mail upiToCheck(MailSettings store, String to, Order order) {
		return render(store, to, new Message("UPI payment to check: " + order.getOrderNumber() + ", " + exact(order.getTotal()),
				"UPI payment to check",
				List.of("Order " + order.getOrderNumber() + " waits for " + exact(order.getTotal()) + " by UPI" + by(order) + ".",
						"Look in the Google Pay Business app for exactly that amount with " + order.getOrderNumber()
								+ " in the note, then open the order and press Payment received. Unpaid, it is cancelled on its own."),
				List.of(), "Open the order",
				store.link("/admin/orders/" + URLEncoder.encode(order.getOrderNumber(), StandardCharsets.UTF_8).replace("+", "%20"))));
	}

	/** To the staff alert address: a cancelled UPI order whose money must be sent back by hand (ADR-0021). */
	static Mail upiToRefund(MailSettings store, String to, Order order) {
		return render(store, to, new Message("UPI refund to send: " + order.getOrderNumber() + ", " + exact(order.getTotal()),
				"UPI refund to send",
				List.of("Order " + order.getOrderNumber() + " was cancelled after its UPI payment of " + exact(order.getTotal())
						+ " was received.",
						"Send the money back from the Google Pay Business app within " + REFUND_DAYS
								+ " business days: the customer has been told it will arrive by then."),
				List.of(), "Open the order",
				store.link("/admin/orders/" + URLEncoder.encode(order.getOrderNumber(), StandardCharsets.UTF_8).replace("+", "%20"))));
	}

	/** A cancelled UPI order that had been paid: the site moves no money, so staff send it back. */
	static boolean upiRefundDue(Order order) {
		return order.getPaymentMethod() == PaymentMethod.UPI && order.getPaymentStatus() == PaymentStatus.REFUNDED;
	}

	/** A UPI order still waiting for its money. */
	static boolean awaitingUpi(Order order) {
		return order.getPaymentMethod() == PaymentMethod.UPI && order.getPaymentStatus() == PaymentStatus.PENDING;
	}

	/** " by 8 Dec, 3:15 pm" in the shop's time, or nothing when the order has no hold. */
	private static String by(Order order) {
		String deadline = deadline(order);
		return deadline.isEmpty() ? "" : " by " + deadline;
	}

	/** "8 Dec, 3:15 pm" in the shop's time, or nothing when the order has no hold. */
	static String deadline(Order order) {
		return (order.getHoldExpiresAt() == null) ? ""
				: DEADLINE.format(order.getHoldExpiresAt().atZone(OrderNumbers.SHOP_ZONE)).replace("AM", "am").replace("PM", "pm");
	}

	/** ₹ with Indian grouping and paise, as the UPI app shows it: ₹1,598.00. */
	static String exact(BigDecimal amount) {
		BigDecimal money = amount.setScale(2, RoundingMode.HALF_UP).abs();
		String paise = money.toPlainString().substring(money.toPlainString().indexOf('.'));
		return rupees(money.setScale(0, RoundingMode.DOWN)) + paise;
	}

	/** Guests track with the order number only; their email never goes in an address. */
	static String orderLink(MailSettings store, Order order) {
		return (order.getUserId() == null)
				? store.link("/track?number=" + URLEncoder.encode(order.getOrderNumber(), StandardCharsets.UTF_8))
				: store.link("/orders/" + URLEncoder.encode(order.getOrderNumber(), StandardCharsets.UTF_8).replace("+", "%20"));
	}

	/** ₹ with Indian grouping and no paise: ₹1,23,456. */
	static String rupees(BigDecimal amount) {
		String digits = amount.setScale(0, RoundingMode.HALF_UP).abs().toPlainString();
		StringBuilder grouped = new StringBuilder();
		int length = digits.length();
		for (int i = 0; i < length; i++) {
			int left = length - i;
			if (i > 0 && (left == 3 || (left > 3 && (left - 3) % 2 == 0))) {
				grouped.append(',');
			}
			grouped.append(digits.charAt(i));
		}
		return "₹" + grouped;
	}

	static Mail render(MailSettings store, String to, Message message) {
		return new Mail(to, message.subject(), text(store, message), html(store, message));
	}

	private static String viewLabel(Order order) {
		return (order.getUserId() == null) ? "Track your order" : "View your order";
	}

	private static String text(MailSettings store, Message message) {
		StringBuilder text = new StringBuilder(message.heading()).append("\n\n");
		message.paragraphs().forEach(paragraph -> text.append(paragraph).append("\n\n"));
		for (String[] row : message.rows()) {
			text.append(row[0]).append("  ").append(row[1]).append('\n');
		}
		if (!message.rows().isEmpty()) {
			text.append('\n');
		}
		if (message.link() != null) {
			text.append(message.button()).append(": ").append(message.link()).append("\n\n");
		}
		return text.append(store.storeName()).append('\n').append(store.link("/")).append('\n').toString();
	}

	private static String html(MailSettings store, Message message) {
		MailLook look = MailLook.of(store);
		StringBuilder body = new StringBuilder();
		body.append("<h1 style=\"margin:0 0 16px;font-family:").append(look.headingFont()).append(";font-size:24px;color:").append(look.heading()).append(look.capitals()).append("\">")
			.append(escape(message.heading())).append("</h1>");
		for (String paragraph : message.paragraphs()) {
			body.append("<p style=\"margin:0 0 12px\">").append(escape(paragraph)).append("</p>");
		}
		if (!message.rows().isEmpty()) {
			body.append("<table role=\"presentation\" width=\"100%\" style=\"border-collapse:collapse;margin:8px 0 16px\">");
			for (String[] row : message.rows()) {
				body.append("<tr><td style=\"padding:6px 0;border-bottom:1px solid #E5E7EB\">").append(escape(row[0]))
					.append("</td><td align=\"right\" style=\"padding:6px 0;border-bottom:1px solid #E5E7EB;color:").append(look.amount())
					.append(";font-weight:bold\">").append(escape(row[1])).append("</td></tr>");
			}
			body.append("</table>");
		}
		if (message.link() != null) {
			body.append("<p style=\"margin:20px 0\"><a href=\"").append(escape(message.link()))
				.append("\" style=\"display:inline-block;padding:12px 24px;border-radius:").append(look.buttonRadius()).append(";background:").append(look.button())
				.append(";color:").append(look.buttonText()).append(";text-decoration:none;font-weight:bold").append(look.capitals()).append("\">").append(escape(message.button())).append("</a></p>");
		}
		return "<!doctype html><html><body style=\"margin:0;background:" + look.page() + "\">"
				+ "<table role=\"presentation\" width=\"100%\" style=\"background:" + look.page() + "\"><tr><td align=\"center\" style=\"padding:24px 12px\">"
				+ "<table role=\"presentation\" width=\"100%\" style=\"max-width:560px;background:#FFFFFF;border-radius:" + look.radius() + ";overflow:hidden\">"
				+ "<tr><td style=\"background:" + look.bar() + ";padding:20px 24px;font-family:" + look.headingFont() + ";font-size:22px;color:" + look.barText()
				+ look.capitals() + "\">" + logo(store) + escape(store.storeName()) + "</td></tr>"
				+ "<tr><td style=\"padding:24px;font-family:" + look.bodyFont() + ";font-size:15px;line-height:1.5;color:" + look.body() + "\">"
				+ body + "</td></tr>"
				+ "<tr><td style=\"padding:16px 24px;font-family:" + look.bodyFont() + ";font-size:12px;color:" + look.muted() + "\"><a href=\""
				+ escape(store.link("/")) + "\" style=\"color:" + look.muted() + "\">" + escape(store.storeName()) + "</a></td></tr>"
				+ "</table></td></tr></table></body></html>";
	}

	/** The winged helmet beside the adventure store's name; the picture is inside the mail (MailConfig). No alt text: the name follows. */
	private static String logo(MailSettings store) {
		return store.adventure() ? "<img src=\"cid:" + MailSettings.LOGO
				+ "\" width=\"64\" height=\"36\" alt=\"\" style=\"vertical-align:middle;border:0;margin-right:12px\">" : "";
	}

	private static String escape(String value) {
		StringBuilder escaped = new StringBuilder(value.length());
		for (char c : value.toCharArray()) {
			switch (c) {
				case '&' -> escaped.append("&amp;");
				case '<' -> escaped.append("&lt;");
				case '>' -> escaped.append("&gt;");
				case '"' -> escaped.append("&quot;");
				case '\'' ->escaped.append("&#39;");
				default -> escaped.append(c);
			}
		}
		return escaped.toString();
	}

}
