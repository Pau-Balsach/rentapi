package com.rentapi.rentapi.repository;

import com.rentapi.rentapi.model.Ciudad;
import com.rentapi.rentapi.model.Piso;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class PisoPendienteTest {

    @Autowired private PisoRepository repo;
    @Autowired private TestEntityManager em;

    private final LocalDateTime ahora = LocalDateTime.now();

    private void guardar(Ciudad ciudad, String id, LocalDateTime pendienteDesde, boolean activo) {
        em.persist(Piso.builder().fuente("idealista").fuenteId(id).ciudad(ciudad)
                .precioMes(new BigDecimal("700")).fechaScraping(ahora.minusDays(1))
                .pendienteDesde(pendienteDesde).activo(activo).build());
    }

    @Test
    void seOcultanLosInactivosYLosPendientesDeMasDe24Horas() {
        Ciudad girona = em.persist(Ciudad.builder().nombre("Girona").slug("girona").build());
        guardar(girona, "visto", null, true);
        guardar(girona, "reciente", ahora.minusHours(1), true);
        guardar(girona, "antiguo", ahora.minusHours(25), true);
        guardar(girona, "retirado", null, false);

        LocalDateTime vistoDesde = ahora.minusDays(7);
        LocalDateTime limite = ahora.minusHours(24);

        assertThat(repo.findActivosByCiudadSlug("girona", vistoDesde, limite))
                .extracting(Piso::getFuenteId).containsExactlyInAnyOrder("visto", "reciente");
        assertThat(repo.findCoincidencias(girona.getId(), new BigDecimal("900"), (short) 0, 0, true,
                Set.of(-1L), vistoDesde, limite, PageRequest.of(0, 50)))
                .extracting(Piso::getFuenteId).containsExactlyInAnyOrder("visto", "reciente");
    }
}
