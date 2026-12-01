package com.control_asistencia.principal.modules.asistencia.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.control_asistencia.principal.common.exception.ResourceNotFoundException;
import com.control_asistencia.principal.modules.asistencia.dto.CorreccionAsistenciaDTO;
import com.control_asistencia.principal.modules.asistencia.dto.RegistrarMarcaDTO;
import com.control_asistencia.principal.modules.asistencia.dto.RegistrarMarcaDTO.TipoMarca;
import com.control_asistencia.principal.modules.asistencia.dto.ResumenAsistenciaDTO;
import com.control_asistencia.principal.modules.asistencia.model.Asistencia;
import com.control_asistencia.principal.modules.asistencia.model.EstadoAsistencia;
import com.control_asistencia.principal.modules.asistencia.repository.AsistenciaRepository;
import com.control_asistencia.principal.modules.auth.model.User;
import com.control_asistencia.principal.modules.auth.repository.UserRepository;
import com.control_asistencia.principal.modules.horario.model.DiaSemana;
import com.control_asistencia.principal.modules.horario.model.HorarioEmpleado;
import com.control_asistencia.principal.modules.horario.model.Turno;
import com.control_asistencia.principal.modules.horario.repository.HorarioRepository;

@Service
public class AsistenciaServiceImpl implements AsistenciaService {

	private final AsistenciaRepository asistenciaRepository;
	private final UserRepository userRepository;
	private final HorarioRepository horarioRepository;
	private final Clock clock;

	public AsistenciaServiceImpl(AsistenciaRepository asistenciaRepository, UserRepository userRepository,
			HorarioRepository horarioRepository, Clock clock) {
		this.asistenciaRepository = asistenciaRepository;
		this.userRepository = userRepository;
		this.horarioRepository = horarioRepository;
		this.clock = clock;
	}

	@Override
	@Transactional
	public Asistencia registrarMarca(String email, RegistrarMarcaDTO dto) {
		if (dto == null || dto.tipo() == null) {
			throw new IllegalArgumentException("El tipo de marca es obligatorio");
		}
		User usuario = buscarUsuario(email);
		LocalDate hoy = LocalDate.now(clock);
		Asistencia asistencia = asistenciaRepository.findByUsuarioIdAndFecha(usuario.getId(), hoy)
				.orElseGet(() -> new Asistencia(usuario, hoy));

		LocalTime ahora = LocalTime.now(clock).withNano(0);
		validarSecuencia(asistencia, dto.tipo());
		validarTurno(usuario, hoy, ahora, dto.tipo());
		switch (dto.tipo()) {
			case ENTRADA -> asistencia.setHoraEntrada(ahora);
			case INICIO_REFRIGERIO -> asistencia.setHoraIniRefrigerio(ahora);
			case FIN_REFRIGERIO -> asistencia.setHoraFinRefrigerio(ahora);
			case SALIDA -> asistencia.setHoraSalida(ahora);
		}
		asistencia.setEstado(asistencia.estaCompleta() ? EstadoAsistencia.COMPLETA : EstadoAsistencia.INCOMPLETA);
		return asistenciaRepository.save(asistencia);
	}

	@Override
	@Transactional(readOnly = true)
	public ResumenAsistenciaDTO resumen(String email, LocalDate desde, LocalDate hasta) {
		User usuario = buscarUsuario(email);
		LocalDate inicio = desde != null ? desde : LocalDate.now(clock).withDayOfMonth(1);
		LocalDate fin = hasta != null ? hasta : LocalDate.now(clock);
		List<Asistencia> registros = asistenciaRepository
				.findByUsuarioIdAndFechaBetweenOrderByFechaDesc(usuario.getId(), inicio, fin);
		long completos = registros.stream().filter(a -> a.getEstado() == EstadoAsistencia.COMPLETA).count();
		long incompletos = registros.stream().filter(a -> a.getEstado() == EstadoAsistencia.INCOMPLETA).count();
		long ausentes = registros.stream().filter(a -> a.getEstado() == EstadoAsistencia.AUSENTE).count();
		return new ResumenAsistenciaDTO(inicio, fin, registros.size(), completos, incompletos, ausentes);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Asistencia> misMarcaciones(String email, LocalDate desde, LocalDate hasta) {
		User usuario = buscarUsuario(email);
		LocalDate inicio = desde != null ? desde : LocalDate.now(clock).withDayOfMonth(1);
		LocalDate fin = hasta != null ? hasta : LocalDate.now(clock);
		return asistenciaRepository.findByUsuarioIdAndFechaBetweenOrderByFechaDesc(usuario.getId(), inicio, fin);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Asistencia> listar() {
		return asistenciaRepository.findAllByOrderByFechaDesc();
	}

	@Override
	@Transactional(readOnly = true)
	public List<Asistencia> listarPorUsuario(Long usuarioId) {
		return asistenciaRepository.findByUsuarioIdOrderByFechaDesc(usuarioId);
	}

	@Override
	@Transactional
	public Asistencia corregir(Long id, CorreccionAsistenciaDTO dto) {
		Asistencia asistencia = asistenciaRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Asistencia no encontrada con id " + id));
		if (dto == null) {
			throw new IllegalArgumentException("La corrección no puede estar vacía");
		}
		if (dto.horaEntrada() != null) {
			asistencia.setHoraEntrada(dto.horaEntrada());
		}
		if (dto.horaIniRefrigerio() != null) {
			asistencia.setHoraIniRefrigerio(dto.horaIniRefrigerio());
		}
		if (dto.horaFinRefrigerio() != null) {
			asistencia.setHoraFinRefrigerio(dto.horaFinRefrigerio());
		}
		if (dto.horaSalida() != null) {
			asistencia.setHoraSalida(dto.horaSalida());
		}
		if (dto.estado() != null) {
			asistencia.setEstado(dto.estado());
		} else {
			asistencia.setEstado(asistencia.estaCompleta() ? EstadoAsistencia.COMPLETA : EstadoAsistencia.INCOMPLETA);
		}
		return asistenciaRepository.save(asistencia);
	}

	private void validarSecuencia(Asistencia asistencia, TipoMarca tipo) {
		switch (tipo) {
			case ENTRADA -> {
				if (asistencia.getHoraEntrada() != null) {
					throw new IllegalArgumentException("La entrada ya fue registrada");
				}
			}
			case INICIO_REFRIGERIO -> {
				if (asistencia.getHoraEntrada() == null) {
					throw new IllegalArgumentException("Debe registrar la entrada antes del refrigerio");
				}
				if (asistencia.getHoraIniRefrigerio() != null) {
					throw new IllegalArgumentException("El inicio de refrigerio ya fue registrado");
				}
			}
			case FIN_REFRIGERIO -> {
				if (asistencia.getHoraIniRefrigerio() == null) {
					throw new IllegalArgumentException("Debe iniciar el refrigerio antes de terminarlo");
				}
				if (asistencia.getHoraFinRefrigerio() != null) {
					throw new IllegalArgumentException("El fin de refrigerio ya fue registrado");
				}
			}
			case SALIDA -> {
				if (asistencia.getHoraFinRefrigerio() == null) {
					throw new IllegalArgumentException("Debe terminar el refrigerio antes de registrar la salida");
				}
				if (asistencia.getHoraSalida() != null) {
					throw new IllegalArgumentException("La salida ya fue registrada");
				}
			}
		}
	}

	private void validarTurno(User usuario, LocalDate fecha, LocalTime hora, TipoMarca tipo) {
		DiaSemana dia = DiaSemana.values()[fecha.getDayOfWeek().getValue() - 1];
		HorarioEmpleado horario = horarioRepository.findByUsuarioIdAndDiaSemana(usuario.getId(), dia)
				.orElseThrow(() -> new IllegalArgumentException("No tienes turno asignado para hoy"));
		Turno turno = horario.getTurno();
		switch (tipo) {
			case ENTRADA -> {
				if (hora.isAfter(turno.getHoraEntrada().plusMinutes(15))) {
					throw new IllegalArgumentException("La entrada supera la tolerancia de 15 minutos");
				}
			}
			case SALIDA -> {
				if (hora.isBefore(turno.getHoraSalida().minusMinutes(15))) {
					throw new IllegalArgumentException("La salida anticipada supera la tolerancia de 15 minutos");
				}
			}
			case INICIO_REFRIGERIO, FIN_REFRIGERIO -> {
				if (turno.getHoraIniRefrigerio() == null || turno.getHoraFinRefrigerio() == null) {
					throw new IllegalArgumentException("El turno no tiene refrigerio configurado");
				}
				LocalTime inicio = turno.getHoraIniRefrigerio().minusMinutes(15);
				LocalTime fin = turno.getHoraFinRefrigerio().plusMinutes(15);
				if (hora.isBefore(inicio) || hora.isAfter(fin)) {
					throw new IllegalArgumentException("El refrigerio está fuera del horario permitido");
				}
			}
		}
	}

	private User buscarUsuario(String email) {
		return userRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + email));
	}

}
