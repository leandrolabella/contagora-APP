package br.com.devleo.partecerta.mail;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Envia pelo SMTP configurado em spring.mail.* (no dev, o Mailpit do docker-compose).
 *
 * <p>O envio roda em segundo plano: a requisição não espera o servidor de e-mail. Isso também evita que o tempo de
 * resposta do "esqueci minha senha" revele se o e-mail tem conta (com conta haveria envio, sem conta não).
 */
@Component
public class SmtpMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(SmtpMailer.class);

    private final JavaMailSender sender;
    private final String from;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public SmtpMailer(JavaMailSender sender, @Value("${partecerta.mail-from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        executor.execute(() -> {
            try {
                sender.send(message);
            } catch (RuntimeException e) {
                log.error("Falha ao enviar e-mail \"{}\"", subject, e);
            }
        });
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
