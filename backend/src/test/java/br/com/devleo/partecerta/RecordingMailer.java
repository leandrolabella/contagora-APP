package br.com.devleo.partecerta;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.devleo.partecerta.mail.Email;
import br.com.devleo.partecerta.mail.Mailer;

/** Mailer dos testes: não envia nada, só guarda as mensagens para o teste ler o código ou o link. */
public class RecordingMailer implements Mailer {

    public record Message(String to, String subject, String text, String html) {}

    private final List<Message> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String to, Email email) {
        sent.add(new Message(to, email.subject(), email.text(), email.html()));
    }

    public List<Message> to(String email) {
        return sent.stream().filter(m -> m.to().equals(email)).toList();
    }

    public Message last(String email) {
        List<Message> messages = to(email);
        if (messages.isEmpty()) {
            throw new AssertionError("Nenhum e-mail para " + email);
        }
        return messages.getLast();
    }

    /** O código de 6 dígitos do último e-mail para o endereço. */
    public String lastCode(String email) {
        return find(last(email).text(), "(?m)^\\s+(\\d{6})\\s*$");
    }

    /** O token do link de redefinição de senha do último e-mail para o endereço. */
    public String lastResetToken(String email) {
        return find(last(email).text(), "redefinir-senha\\?token=([A-Za-z0-9_-]+)");
    }

    private static String find(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (!m.find()) {
            throw new AssertionError("Não achei /" + regex + "/ em:\n" + text);
        }
        return m.group(1);
    }
}
