package br.com.devleo.partecerta.purchase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class SharesTest {

    @Test
    void sobraVaiUmCentavoPorPessoaAPartirDaPrimeira() {
        assertThat(Shares.split(new BigDecimal("100.01"), 3))
                .containsExactly(new BigDecimal("33.34"), new BigDecimal("33.34"), new BigDecimal("33.33"));
        assertThat(Shares.split(new BigDecimal("90.00"), 3))
                .containsExactly(new BigDecimal("30.00"), new BigDecimal("30.00"), new BigDecimal("30.00"));
    }

    @Test
    void comOffsetASobraComecaEmOutraPessoa() {
        assertThat(Shares.split(new BigDecimal("50.00"), 3, 2))
                .containsExactly(new BigDecimal("16.67"), new BigDecimal("16.66"), new BigDecimal("16.67"));
    }
}
