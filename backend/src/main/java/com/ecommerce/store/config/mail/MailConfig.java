package com.ecommerce.store.config.mail;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * SMTP when a host is set. Without one (development) mails are dropped with a log line that names only the
 * subject; production refuses to start without a host.
 */
@Configuration
@Slf4j
class MailConfig {

	@Bean
	Mailer mailer(@Value("${spring.mail.host:}") String host, ObjectProvider<JavaMailSender> sender, MailSettings settings) {
		if (host.isBlank()) {
			return mail -> log.info("No SMTP host: not sent \"{}\"", mail.subject());
		}
		JavaMailSender javaMail = sender.getObject();
		return mail -> {
			MimeMessage message = javaMail.createMimeMessage();
			try {
				MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
				helper.setFrom(settings.from());
				helper.setTo(mail.to());
				helper.setSubject(mail.subject());
				helper.setText(mail.text(), mail.html());
				if (settings.adventure()) {
					// after setText: some mail programs need the text before the picture it shows
					helper.addInline(MailSettings.LOGO, new ClassPathResource("mail/adventure-logo.png"), "image/png");
				}
			}
			catch (jakarta.mail.MessagingException ex) {
				throw new MailPreparationException(ex);
			}
			javaMail.send(message);
		};
	}

}
