package br.com.devleo.partecerta.common.text;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Regras de nomes de pessoas e apelidos de cartão. Ficam num lugar só para que validação e gravação
 * usem a mesma limpeza: o texto validado é exatamente o texto salvo.
 */
public final class Names {

    public static final int PERSON_MIN = 2;
    public static final int PERSON_MAX = 40;
    public static final int CARD_MIN = 2;
    public static final int CARD_MAX = 30;

    /** Letras (com acento), espaço, apóstrofo, hífen e ponto. Começa com letra. Ex.: "Maria d'Ávila", "Tia Zé". */
    private static final Pattern PERSON = Pattern.compile("\\p{L}[\\p{L}\\p{M} '’.\\-]*");

    /** Letras, números, espaço e alguns sinais comuns em apelidos. Começa com letra ou número. Ex.: "C6", "Itaú (mãe)". */
    private static final Pattern CARD = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} '’.&/+()\\-]*");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private Names() {}

    /** Normaliza acentos (NFC), tira espaços das pontas e junta espaços repetidos. */
    public static String clean(String value) {
        if (value == null) {
            return null;
        }
        return SPACES.matcher(Normalizer.normalize(value, Normalizer.Form.NFC).strip()).replaceAll(" ");
    }

    /** Mensagem do problema com o nome da pessoa, ou {@code null} se estiver ok. */
    public static String personProblem(String value) {
        String name = clean(value);
        if (name == null || name.isEmpty()) {
            return "Informe o nome.";
        }
        int length = name.codePointCount(0, name.length());
        if (length < PERSON_MIN) {
            return "O nome precisa ter pelo menos " + PERSON_MIN + " letras.";
        }
        if (length > PERSON_MAX) {
            return "O nome pode ter até " + PERSON_MAX + " caracteres.";
        }
        if (!PERSON.matcher(name).matches()) {
            return "Use só letras, espaços, apóstrofo, hífen ou ponto. O nome começa com uma letra.";
        }
        return null;
    }

    /** Mensagem do problema com o apelido do cartão, ou {@code null} se estiver ok. */
    public static String cardProblem(String value) {
        String nickname = clean(value);
        if (nickname == null || nickname.isEmpty()) {
            return "Informe o apelido do cartão.";
        }
        int length = nickname.codePointCount(0, nickname.length());
        if (length < CARD_MIN) {
            return "O apelido precisa ter pelo menos " + CARD_MIN + " caracteres.";
        }
        if (length > CARD_MAX) {
            return "O apelido pode ter até " + CARD_MAX + " caracteres.";
        }
        if (!CARD.matcher(nickname).matches()) {
            return "Use letras, números, espaços e os sinais - . & / + ( ). O apelido começa com letra ou número.";
        }
        return null;
    }
}
