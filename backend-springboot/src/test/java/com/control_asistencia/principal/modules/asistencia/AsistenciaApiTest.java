package com.control_asistencia.principal.modules.asistencia;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.control_asistencia.principal.modules.asistencia.model.Asistencia;
import com.control_asistencia.principal.modules.asistencia.model.EstadoAsistencia;
import com.control_asistencia.principal.modules.asistencia.repository.AsistenciaRepository;
import com.control_asistencia.principal.modules.auth.model.Role;
import com.control_asistencia.principal.modules.auth.model.User;
import com.control_asistencia.principal.modules.auth.repository.RoleRepository;
import com.control_asistencia.principal.modules.auth.repository.UserRepository;
import com.control_asistencia.principal.modules.horario.model.DiaSemana;
import com.control_asistencia.principal.modules.horario.model.HorarioEmpleado;
import com.control_asistencia.principal.modules.horario.model.Turno;
import com.control_asistencia.principal.modules.horario.repository.HorarioRepository;
import com.control_asistencia.principal.modules.horario.repository.TurnoRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AsistenciaApiTest {

	private static final LocalDate FECHA = LocalDate.of(2026, 12, 1);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AsistenciaRepository asistenciaRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private HorarioRepository horarioRepository;

	@Autowired
	private TurnoRepository turnoRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private Clock clock;

	private User empleado;

	@BeforeEach
	void setUp() {
		asistenciaRepository.deleteAll();
		horarioRepository.deleteAll();
		turnoRepository.deleteAll();
		userRepository.deleteAll();
		roleRepository.deleteAll();
		Role adminRole = roleRepository.save(new Role(null, "ADMIN"));
		Role empleadoRole = roleRepository.save(new Role(null, "EMPLEADO"));
		userRepository.save(new User(null, "Administrador", "Sistema", "admin@empresa.com",
				passwordEncoder.encode("Admin123!"), adminRole));
		empleado = userRepository.save(new User(null, "Juan", "Perez", "juan@empresa.com",
				passwordEncoder.encode("Empleado123!"), empleadoRole));
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void registrarTodasLasMarcasDejaLaAsistenciaCompleta() throws Exception {
		asignarTurno(FECHA, LocalTime.of(8, 0), LocalTime.of(17, 0), LocalTime.of(12, 0), LocalTime.of(13, 0));
		String[][] marcas = {
				{ "ENTRADA", "07:55" },
				{ "INICIO_REFRIGERIO", "12:00" },
				{ "FIN_REFRIGERIO", "13:05" },
				{ "SALIDA", "17:10" }
		};
		for (String[] marca : marcas) {
			fijarHora(LocalDateTime.of(FECHA, LocalTime.parse(marca[1])));
			mockMvc.perform(post("/api/asistencia/marca")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"tipo\":\"" + marca[0] + "\"}"))
					.andExpect(status().isOk());
		}

		mockMvc.perform(get("/api/asistencia/mi-resumen")
						.param("desde", FECHA.toString())
						.param("hasta", FECHA.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.completos").value(1))
				.andExpect(jsonPath("$.data.incompletos").value(0));
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void empleadoPuedeConsultarSusMarcaciones() throws Exception {
		Asistencia asistencia = new Asistencia(empleado, FECHA);
		asistencia.setHoraEntrada(LocalTime.of(8, 0));
		asistencia.setEstado(EstadoAsistencia.INCOMPLETA);
		asistenciaRepository.save(asistencia);

		mockMvc.perform(get("/api/asistencia/mis-marcaciones")
						.param("desde", FECHA.toString())
						.param("hasta", FECHA.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.length()").value(1))
				.andExpect(jsonPath("$.data[0].horaEntrada").value("08:00:00"));
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void bloqueaEntradaFueraDeTolerancia() throws Exception {
		asignarTurno(FECHA, LocalTime.of(8, 0), LocalTime.of(17, 0), LocalTime.of(12, 0), LocalTime.of(13, 0));
		fijarHora(LocalDateTime.of(FECHA, LocalTime.of(8, 16)));

		mockMvc.perform(post("/api/asistencia/marca")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"tipo\":\"ENTRADA\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void bloqueaSecuenciaDeMarcasInvalida() throws Exception {
		asignarTurno(FECHA, LocalTime.of(8, 0), LocalTime.of(17, 0), LocalTime.of(12, 0), LocalTime.of(13, 0));
		fijarHora(LocalDateTime.of(FECHA, LocalTime.of(12, 0)));

		mockMvc.perform(post("/api/asistencia/marca")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"tipo\":\"INICIO_REFRIGERIO\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void bloqueaMarcasSinTurnoAsignado() throws Exception {
		fijarHora(LocalDateTime.of(FECHA, LocalTime.of(8, 0)));

		mockMvc.perform(post("/api/asistencia/marca")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"tipo\":\"ENTRADA\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@WithMockUser(username = "juan@empresa.com", roles = "EMPLEADO")
	void empleadoNoPuedeListarTodasLasAsistencias() throws Exception {
		mockMvc.perform(get("/api/asistencia"))
				.andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "admin@empresa.com", roles = "ADMIN")
	void adminPuedeCorregirAsistencia() throws Exception {
		Asistencia asistencia = asistenciaRepository.save(new Asistencia(empleado, FECHA));

		mockMvc.perform(patch("/api/asistencia/" + asistencia.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"horaEntrada\":\"08:00:00\",\"estado\":\"AUSENTE\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.estado").value("AUSENTE"));
	}

	private void asignarTurno(LocalDate fecha, LocalTime entrada, LocalTime salida, LocalTime iniRefrigerio,
			LocalTime finRefrigerio) {
		Turno turno = turnoRepository
				.save(new Turno(null, "Turno de prueba", entrada, salida, iniRefrigerio, finRefrigerio));
		horarioRepository.save(new HorarioEmpleado(empleado, turno,
				DiaSemana.values()[fecha.getDayOfWeek().getValue() - 1]));
	}

	private void fijarHora(LocalDateTime fechaHora) {
		ZoneId zone = ZoneId.systemDefault();
		when(clock.getZone()).thenReturn(zone);
		when(clock.instant()).thenReturn(fechaHora.atZone(zone).toInstant());
	}

}
