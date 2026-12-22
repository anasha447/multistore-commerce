package com.ecommerce.store.config.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import com.ecommerce.store.config.mail.Mailer.Mail;

import jakarta.mail.internet.MimeMessage;

/** The adventure store's mails carry their logo; the other store's carry no picture. */
class MailLogoTests {

	@Test
	void theLogoTravelsInsideTheMail() throws Exception {
		assertThat(sent("adventure")).contains("Content-ID: <logo>", "Content-Type: image/png", "multipart/related");
		assertThat(sent("matessa")).doesNotContain("Content-ID", "image/png");
	}

	private static String sent(String look) throws Exception {
		JavaMailSenderImpl smtp = spy(new JavaMailSenderImpl());
		ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
		doNothing().when(smtp).send(any(MimeMessage.class));
		StaticListableBeanFactory beans = new StaticListableBeanFactory();
		beans.addBean("smtp", smtp);
		MailSettings settings = new MailSettings(look, "Shop", "https://shop.example", "Shop <orders@shop.example>", "");
		new MailConfig().mailer("smtp.example", beans.getBeanProvider(JavaMailSender.class), settings)
			.send(new Mail("asha@example.com", "Locked in", "text", "<img src=\"cid:logo\">"));
		verify(smtp).send(message.capture());
		message.getValue().saveChanges();
		ByteArrayOutputStream raw = new ByteArrayOutputStream();
		message.getValue().writeTo(raw);
		return raw.toString(StandardCharsets.UTF_8);
	}

}
