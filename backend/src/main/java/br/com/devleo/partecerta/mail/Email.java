package br.com.devleo.partecerta.mail;

/** Um e-mail pronto para envio: assunto, versão em texto puro e versão em HTML (vão juntas, multipart). */
public record Email(String subject, String text, String html) {}
