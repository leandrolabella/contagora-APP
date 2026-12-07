package br.com.devleo.partecerta.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MailTemplatesTest {

    private final MailTemplates templates = new MailTemplates("https://partecerta.com.br");

    @Test
    void nomeDaPessoaEntraComoTextoNoHtml() {
        Email email = templates.loginCode("<b>Ana</b> & <script>alert(1)</script>", "482913");

        assertThat(email.html())
                .doesNotContain("<b>Ana</b>", "<script>")
                .contains("&lt;b&gt;Ana&lt;/b&gt; &amp; &lt;script&gt;");
        assertThat(email.text()).startsWith("Olá, <b>Ana</b> & <script>alert(1)</script>.");
    }

    @Test
    void codigoVaiSemEspacoNoHtmlENumaLinhaPropriaNoTexto() {
        Email email = templates.loginCode("Ana", "482913");

        assertThat(email.subject()).isEqualTo("482913 é o seu código de acesso ao Parte Certa");
        assertThat(email.html())
                .contains(">482913<")
                .contains("Vale por 10 minutos. Digite na tela de login.")
                .contains("partecerta.com.br")
                .doesNotContain("th:text", "th:if", "Escolher senha nova");
        assertThat(email.text()).contains("\n    482913\n");
    }

    @Test
    void redefinicaoTemBotaoELinkDeReserva() {
        String link = "https://partecerta.com.br/redefinir-senha?token=abc_123-XYZ";
        Email email = templates.passwordReset("Ana", link);

        assertThat(email.subject()).isEqualTo("Redefinir sua senha do Parte Certa");
        assertThat(email.html())
                .contains("href=\"" + link + "\"")
                .contains("Escolher senha nova")
                .contains("O botão não abriu?");
        assertThat(email.text()).contains(link);
    }
}
