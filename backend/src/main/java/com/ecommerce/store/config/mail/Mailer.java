package com.ecommerce.store.config.mail;

/** Sends one mail now. SMTP in a running shop; a capturing fake in tests. Never called inside a transaction. */
public interface Mailer {

	void send(Mail mail);

	/** Plain text and simple HTML of the same message. */
	record Mail(String to, String subject, String text, String html) {
	}

}
