package br.com.devleo.partecerta.mail;

/** Envio de e-mail. Nos testes, é trocado por uma implementação que só guarda as mensagens. */
public interface Mailer {

    void send(String to, Email email);
}
