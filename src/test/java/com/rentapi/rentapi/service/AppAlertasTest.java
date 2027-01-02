package com.rentapi.rentapi.service;

import com.rentapi.rentapi.dto.AppDTO;
import com.rentapi.rentapi.exception.ResourceNotFoundException;
import com.rentapi.rentapi.model.*;
import com.rentapi.rentapi.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppAlertasTest {

    @Mock private AlertaRepository alertaRepo;
    @Mock private NotificacionRepository notificacionRepo;
    @Mock private CiudadRepository ciudadRepo;
    @Mock private BarrioRepository barrioRepo;
    @Mock private PisoRepository pisoRepo;
    @Mock private DispositivoRepository dispositivoRepo;
    @Mock private JdbcTemplate jdbc;
    @Mock private DesviacionService desviaciones;

    @InjectMocks private AlertaService service;

    private final Ciudad girona = Ciudad.builder().id(1L).nombre("Girona").slug("girona").build();
    private final Barrio palau = Barrio.builder().id(7L).nombre("Palau").slug("palau").ciudad(girona).build();
    private final Piso piso = Piso.builder().id(5L).fuente("idealista").ciudad(girona).barrio(palau)
            .precioMes(new BigDecimal("700")).url("https://ejemplo/5").build();

    private static AppDTO.AlertaRequest peticion(String precio, List<String> barrios) {
        return new AppDTO.AlertaRequest("girona", barrios, new BigDecimal(precio), (short) 2, null, null, null);
    }

    private Alerta alerta() {
        return Alerta.builder().id(3L).dispositivoId(9L).ciudadId(1L).precioMax(new BigDecimal("900")).build();
    }

    @Test
    void creaUnaAlertaConBarrios() {
        when(ciudadRepo.findBySlug("girona")).thenReturn(Optional.of(girona));
        when(barrioRepo.findBySlugAndCiudad_Slug("palau", "girona")).thenReturn(Optional.of(palau));
        when(alertaRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ciudadRepo.findById(1L)).thenReturn(Optional.of(girona));
        when(barrioRepo.findAllById(Set.of(7L))).thenReturn(List.of(palau));

        AppDTO.AlertaResponse r = service.crear(9L, peticion("900", List.of("palau")));

        assertThat(r.ciudad()).isEqualTo("girona");
        assertThat(r.barrios()).containsExactly("palau");
        assertThat(r.activa()).isTrue();
    }

    @Test
    void rechazaPrecioNoPositivoYDemasiadasAlertas() {
        assertThatThrownBy(() -> service.crear(9L, peticion("0", null)))
                .isInstanceOf(IllegalArgumentException.class);
        when(alertaRepo.countByDispositivoId(9L)).thenReturn((long) AlertaService.MAX_ALERTAS);
        assertThatThrownBy(() -> service.crear(9L, peticion("900", null)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(alertaRepo, never()).save(any());
    }

    @Test
    void noSePuedeTocarLaAlertaDeOtroDispositivo() {
        when(alertaRepo.findByIdAndDispositivoId(3L, 8L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.borrar(8L, 3L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void lasCoincidenciasLlevanElEnlace() {
        when(alertaRepo.findByIdAndDispositivoId(3L, 9L)).thenReturn(Optional.of(alerta()));
        when(pisoRepo.findCoincidencias(eq(1L), any(), eq((short) 0), eq(0), eq(true), any(), any(), any(), any()))
                .thenReturn(List.of(piso));

        assertThat(service.coincidencias(9L, 3L)).extracting(AppDTO.AnuncioResponse::url)
                .containsExactly("https://ejemplo/5");
    }

    @Test
    void conSoloBajoMedianaSeQuitanLosDemas() {
        Alerta alerta = alerta();
        alerta.setSoloBajoMediana(true);
        when(alertaRepo.findByIdAndDispositivoId(3L, 9L)).thenReturn(Optional.of(alerta));
        when(pisoRepo.findCoincidencias(eq(1L), any(), eq((short) 0), eq(0), eq(true), any(), any(), any(), any()))
                .thenReturn(List.of(piso));
        when(desviaciones.de(List.of(5L))).thenReturn(Map.of(5L, -3), Map.of(5L, -12), Map.of());

        assertThat(service.coincidencias(9L, 3L)).isEmpty();
        assertThat(service.coincidencias(9L, 3L)).extracting(AppDTO.AnuncioResponse::desviacion)
                .containsExactly(-12);
        assertThat(service.coincidencias(9L, 3L)).isEmpty();
    }

    @Test
    void lasNotificacionesIncluyenElAnuncio() {
        when(alertaRepo.findByDispositivoIdOrderById(9L)).thenReturn(List.of(alerta()));
        when(notificacionRepo.findTop100ByAlertaIdInOrderByIdDesc(List.of(3L))).thenReturn(List.of(
                new Notificacion(1L, 3L, 5L, "NUEVO", new BigDecimal("700"), "PENDIENTE", OffsetDateTime.now())));
        when(pisoRepo.findAllById(List.of(5L))).thenReturn(List.of(piso));

        assertThat(service.notificaciones(9L)).singleElement().satisfies(n -> {
            assertThat(n.anuncio().barrio()).isEqualTo("Palau");
            assertThat(n.publicado()).isTrue();
        });

        piso.setActivo(false);
        assertThat(service.notificaciones(9L)).singleElement()
                .satisfies(n -> assertThat(n.publicado()).isFalse());
    }

    @Test
    void registraConCodigoYAutenticaPorElHash() {
        DispositivoService dispositivos =
                new DispositivoService(dispositivoRepo, new LimitadorPeticiones(), "codigo");
        assertThatThrownBy(() -> dispositivos.registrar("otro")).isInstanceOf(ResponseStatusException.class);

        String token = dispositivos.registrar("codigo");

        ArgumentCaptor<Dispositivo> guardado = ArgumentCaptor.forClass(Dispositivo.class);
        verify(dispositivoRepo).save(guardado.capture());
        assertThat(guardado.getValue().getTokenHash()).isEqualTo(DispositivoService.hash(token)).isNotEqualTo(token);

        when(dispositivoRepo.findByTokenHash(DispositivoService.hash(token)))
                .thenReturn(Optional.of(guardado.getValue()));
        assertThat(dispositivos.autenticar(token)).isSameAs(guardado.getValue());
        assertThatThrownBy(() -> dispositivos.autenticar(null)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void elLimitadorCortaAlPasarElMaximo() {
        LimitadorPeticiones limitador =
                new LimitadorPeticiones(Clock.fixed(Instant.ofEpochSecond(1000), ZoneOffset.UTC));
        limitador.comprobar("a", 1);
        assertThatThrownBy(() -> limitador.comprobar("a", 1)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void procesarExigeElSecreto() {
        assertThatThrownBy(() -> new ProcesadorAlertasService(jdbc, "").procesar("x"))
                .isInstanceOf(ResponseStatusException.class);
        ProcesadorAlertasService procesador = new ProcesadorAlertasService(jdbc, "s");
        assertThatThrownBy(() -> procesador.procesar("mal")).isInstanceOf(ResponseStatusException.class);

        when(jdbc.queryForObject(anyString(), any(RowMapper.class)))
                .thenReturn(new AppDTO.ProcesadoResponse(2, 1));
        assertThat(procesador.procesar("s").notificaciones()).isEqualTo(1);
    }
}
