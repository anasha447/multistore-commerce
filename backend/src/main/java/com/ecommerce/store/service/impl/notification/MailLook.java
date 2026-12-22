package com.ecommerce.store.service.impl.notification;

import com.ecommerce.store.config.mail.MailSettings;

/**
 * The colours, fonts and shapes of a store's mails. Mail programs read no style sheet, so every value is written
 * into the HTML; a font the reader does not have falls back to the next one.
 */
record MailLook(String bar, String barText, String page, String heading, String body, String muted, String amount, String button,
		String buttonText, String headingFont, String bodyFont, String radius, String buttonRadius, String capitals) {

	/** BRAND.md: dark green bar, cream name, green pill button. */
	private static final MailLook MATESSA = new MailLook("#2F3B28", "#EADBA2", "#F9F7F3", "#2F3B28", "#374151", "#6B7280", "#3E5F2D",
			"#3E5F2D", "#FFFFFF", "Asul,Georgia,serif", "Quicksand,Arial,sans-serif", "16px", "9999px", "");

	/** adventure-dose/brand-guidelines.md: ink on cold grey, capitals, and orange for the one action. */
	private static final MailLook ADVENTURE = new MailLook("#14171C", "#EEF1F4", "#EEF1F4", "#14171C", "#14171C", "#5A6675", "#14171C",
			"#FF6B1A", "#3A1500", "'Barlow Condensed','Arial Narrow',Arial,sans-serif", "Barlow,Arial,sans-serif", "6px", "6px",
			";text-transform:uppercase;letter-spacing:.04em;font-weight:700");

	static MailLook of(MailSettings store) {
		return store.adventure() ? ADVENTURE : MATESSA;
	}

}
