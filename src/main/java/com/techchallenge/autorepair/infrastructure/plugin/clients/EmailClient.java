package com.techchallenge.autorepair.infrastructure.plugin.clients;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Cliente do provedor de e-mail (sistema externo do Event Storming), por SMTP
 * (ADR-0026). No desenvolvimento, o SMTP é o Mailpit do docker-compose, que guarda as
 * mensagens sem entregá-las.
 */
@Component
public class EmailClient {

	private final JavaMailSender mailSender;

	public EmailClient(JavaMailSender mailSender) {
		this.mailSender = mailSender;
	}

	/**
	 * Envia um e-mail em texto simples.
	 *
	 * @throws MailException se o servidor SMTP recusar ou não responder
	 */
	public void send(String from, String to, String subject, String text) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(to);
		message.setSubject(subject);
		message.setText(text);
		mailSender.send(message);
	}

}
