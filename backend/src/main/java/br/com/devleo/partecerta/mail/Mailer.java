package br.com.devleo.partecerta.mail;

/** Envio de e-mail de texto simples. Nos testes, é trocado por uma implementação que só guarda as mensagens. */
public interface Mailer {

    void send(String to, String subject, String text);
}
