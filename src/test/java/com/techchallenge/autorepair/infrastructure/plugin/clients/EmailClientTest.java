package com.techchallenge.autorepair.infrastructure.plugin.clients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class EmailClientTest {

	@Mock
	private JavaMailSender mailSender;

	@InjectMocks
	private EmailClient emailClient;

	@Test
	void shouldSendAPlainTextMessage() {
		emailClient.send("oficina@exemplo.com", "maria@exemplo.com", "Assunto", "Texto");

		ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(message.capture());
		assertThat(message.getValue().getFrom()).isEqualTo("oficina@exemplo.com");
		assertThat(message.getValue().getTo()).containsExactly("maria@exemplo.com");
		assertThat(message.getValue().getSubject()).isEqualTo("Assunto");
		assertThat(message.getValue().getText()).isEqualTo("Texto");
	}

	@Test
	void shouldLetTheProviderFailureThrough() {
		doThrow(new MailSendException("SMTP fora do ar")).when(mailSender).send(any(SimpleMailMessage.class));

		assertThatThrownBy(() -> emailClient.send("oficina@exemplo.com", "maria@exemplo.com", "Assunto", "Texto"))
			.isInstanceOf(MailSendException.class);
	}

}
