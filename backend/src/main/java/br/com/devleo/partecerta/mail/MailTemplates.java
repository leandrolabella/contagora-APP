package br.com.devleo.partecerta.mail;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Monta os e-mails do app em duas versões: HTML (o layout de {@code resources/mail/message.html}) e texto puro, com
 * as mesmas frases. O texto puro ajuda a não cair no spam e é o que aparece em leitores que não mostram HTML.
 *
 * <p>O nome da pessoa e os demais valores entram no HTML pelo Thymeleaf com {@code th:text}, que escapa tudo: um
 * nome como {@code <b>Ana</b>} aparece como texto, sem virar HTML.
 */
@Component
public class MailTemplates {

    private final TemplateEngine engine;
    private final String site;

    public MailTemplates(@Value("${partecerta.app-url}") String appUrl) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("mail/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        this.engine = new TemplateEngine();
        this.engine.setTemplateResolver(resolver);
        String authority = URI.create(appUrl).getAuthority();
        this.site = authority == null ? appUrl : authority;
    }

    public Email loginCode(String name, String code) {
        return render(code + " é o seu código de acesso ao Parte Certa", new Content()
                .preheader("Vale por 10 minutos. Digite na tela de login.")
                .title("Seu código para entrar")
                .name(name)
                .intro("Digite este código na tela de login para terminar de entrar:")
                .code(code)
                .hint("Vale por 10 minutos e só funciona uma vez.")
                .note("Não foi você? Troque sua senha agora: quem tentou entrar acertou a senha da sua conta."));
    }

    public Email enableTwoFactorCode(String name, String code) {
        return render(code + " é o código para ativar a verificação em duas etapas", new Content()
                .preheader("Digite na página da sua conta.")
                .title("Confirme que este e-mail é seu")
                .name(name)
                .intro("Para ativar a verificação em duas etapas, digite este código na página da sua conta:")
                .code(code)
                .hint("Vale por 10 minutos.")
                .body("Com a verificação ativa, todo login vai pedir um código enviado para este e-mail.")
                .note("Não pediu isso? Pode ignorar este e-mail. Nada muda na sua conta."));
    }

    public Email passwordReset(String name, String link) {
        return render("Redefinir sua senha do Parte Certa", new Content()
                .preheader("O link vale por 30 minutos.")
                .title("Redefinir sua senha")
                .name(name)
                .intro("Recebemos um pedido para redefinir a senha da sua conta.")
                .button("Escolher senha nova", link)
                .body("O link vale por 30 minutos e só pode ser usado uma vez. Quando você salvar a senha nova, "
                        + "sua conta sai de todos os aparelhos em que estiver conectada.")
                .note("Não pediu isso? Pode ignorar este e-mail. Sua senha continua a mesma."));
    }

    private Email render(String subject, Content content) {
        Map<String, Object> vars = new LinkedHashMap<>(content.vars);
        vars.put("site", site);
        String html = engine.process("message", new Context(null, vars));
        return new Email(subject, text(content.vars), html);
    }

    /** A mesma mensagem em texto puro. O código vai numa linha própria, recuado, fácil de achar e de copiar. */
    private String text(Map<String, Object> v) {
        StringBuilder t = new StringBuilder();
        t.append("Olá, ").append(v.get("name")).append(".\n\n").append(v.get("intro")).append("\n\n");
        if (v.get("code") != null) {
            t.append("    ").append(v.get("code")).append("\n\n");
            t.append(v.get("hint")).append("\n\n");
        }
        if (v.get("buttonUrl") != null) {
            t.append(v.get("buttonText")).append(":\n").append(v.get("buttonUrl")).append("\n\n");
        }
        if (v.get("body") != null) {
            t.append(v.get("body")).append("\n\n");
        }
        t.append(v.get("note")).append("\n\n");
        t.append("--\nParte Certa · ").append(site).append('\n');
        return t.toString();
    }

    /** Os campos do layout. Os que ficam de fora (null) somem do e-mail. */
    private static final class Content {
        final Map<String, Object> vars = new LinkedHashMap<>();

        Content preheader(String v) { vars.put("preheader", v); return this; }
        Content title(String v) { vars.put("title", v); return this; }
        Content name(String v) { vars.put("name", v); return this; }
        Content intro(String v) { vars.put("intro", v); return this; }
        Content code(String v) { vars.put("code", v); return this; }
        Content hint(String v) { vars.put("hint", v); return this; }
        Content body(String v) { vars.put("body", v); return this; }
        Content note(String v) { vars.put("note", v); return this; }

        Content button(String text, String url) {
            vars.put("buttonText", text);
            vars.put("buttonUrl", url);
            vars.put("fallbackUrl", url);
            return this;
        }
    }
}
