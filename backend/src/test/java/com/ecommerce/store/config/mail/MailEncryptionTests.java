package com.ecommerce.store.config.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.ecommerce.store.People;

/** A mail server that offers no encryption gets neither the password nor the mail. */
class MailEncryptionTests {

	@Test
	void nothingIsSentWithoutEncryption() throws Exception {
		List<String> heard = new CopyOnWriteArrayList<>();
		try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
			Thread.ofPlatform().daemon().start(() -> answer(server, heard));
			new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
				.withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
				.withPropertyValues("spring.mail.host=127.0.0.1", "spring.mail.port=" + server.getLocalPort(),
						"spring.mail.username=shop", "spring.mail.password=" + People.password())
				.run(context -> {
					SimpleMailMessage mail = new SimpleMailMessage();
					mail.setFrom("shop@example.com");
					mail.setTo("asha@example.com");
					mail.setText("Your order");
					assertThatThrownBy(() -> context.getBean(JavaMailSender.class).send(mail)).isInstanceOf(MailException.class);
				});
		}
		assertThat(heard).anyMatch(line -> line.startsWith("EHLO")).noneMatch(line -> line.matches("(AUTH|MAIL|DATA).*"));
	}

	private static void answer(ServerSocket server, List<String> heard) {
		try (Socket client = server.accept();
				var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII))) {
			say(client, "220 mail");
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				heard.add(line);
				say(client, line.startsWith("EHLO") ? "250-mail\r\n250 AUTH PLAIN LOGIN" : "535 no");
			}
		}
		catch (IOException ex) {
			// the sender hung up
		}
	}

	private static void say(Socket client, String line) throws IOException {
		client.getOutputStream().write((line + "\r\n").getBytes(StandardCharsets.US_ASCII));
		client.getOutputStream().flush();
	}

}
