package br.com.devleo.partecerta.purchase;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import br.com.devleo.partecerta.person.Person;

/**
 * Divisão de uma compra entre as pessoas que a fizeram, em partes iguais.
 * <p>
 * Os centavos que não dividem por igual vão um para cada pessoa, a começar pela primeira da ordem {@link #ORDER}
 * (R$ 100,01 entre 3 = 33,34 + 33,34 + 33,33). Numa compra parcelada, cada parcela é dividida assim, mas a sobra de
 * cada parcela continua de onde a anterior parou (rodízio). Com isso o total de cada pessoa, somando as parcelas,
 * é exatamente a divisão do valor total: ninguém acumula os centavos de todas as parcelas.
 */
public final class Shares {

    /** Dono do cartão primeiro, depois por nome. É a ordem em que as pessoas aparecem e recebem os centavos. */
    public static final Comparator<Person> ORDER = Comparator.comparing(Person::isOwner).reversed()
            .thenComparing(p -> p.getName().toLowerCase())
            .thenComparing(Person::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private Shares() {}

    /** Reparte {@code amount} em {@code people} partes iguais; a sobra vai, um centavo por pessoa, a partir da 1ª. */
    public static List<BigDecimal> split(BigDecimal amount, int people) {
        return split(amount, people, 0);
    }

    /** Como {@link #split(BigDecimal, int)}, mas a sobra começa na pessoa de índice {@code offset}. */
    public static List<BigDecimal> split(BigDecimal amount, int people, int offset) {
        if (people < 1) {
            throw new IllegalArgumentException("people deve ser >= 1");
        }
        long cents = amount.movePointRight(2).longValueExact();
        long base = cents / people;
        int remainder = (int) (cents % people);
        List<BigDecimal> result = new ArrayList<>(people);
        for (int k = 0; k < people; k++) {
            boolean extra = Math.floorMod(k - offset, people) < remainder;
            result.add(BigDecimal.valueOf(extra ? base + 1 : base, 2));
        }
        return result;
    }

    /**
     * Parte de cada pessoa numa parcela da compra. A sobra começa onde a das parcelas anteriores parou; essas
     * parcelas são recalculadas pela mesma regra do {@link InstallmentPlanner} (sem precisar carregá-las).
     */
    public static List<BigDecimal> ofInstallment(Purchase purchase, Installment installment, int people) {
        long totalCents = purchase.getTotalAmount().movePointRight(2).longValueExact();
        int count = purchase.getInstallmentCount();
        long base = totalCents / count;
        long first = base + totalCents % count;
        long offset = 0;
        for (int number = 1; number < installment.getNumber(); number++) {
            offset += (number == 1 ? first : base) % people;
        }
        return split(installment.getAmount(), people, (int) (offset % people));
    }
}
