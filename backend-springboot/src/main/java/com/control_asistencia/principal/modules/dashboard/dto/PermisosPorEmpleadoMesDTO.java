package com.control_asistencia.principal.modules.dashboard.dto;

public record PermisosPorEmpleadoMesDTO(
		Long usuarioId,
		String nombres,
		String apellidos,
		Long total) {

}