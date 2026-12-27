package com.rentapi.rentapi.service;

import com.rentapi.rentapi.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class HistorialServiceTest {

    @Test
    void unAnuncioQueNoExisteDaError() {
        HistorialService service = new HistorialService(mock(JdbcTemplate.class));

        assertThatThrownBy(() -> service.de(1L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void lasSubidasNoGeneranAvisos() {
        assertThat(ProcesadorAlertasService.SQL)
                .contains("SELECT * FROM ev WHERE tipo IN ('NUEVO', 'BAJADA')")
                .contains("FROM avisables ev")
                .contains("FROM avisables e2");
    }
}
