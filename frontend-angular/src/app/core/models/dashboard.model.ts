export interface PermisosPorEmpleadoMes {
  usuarioId: number;
  nombres: string;
  apellidos: string;
  total: number;
}

export interface DashboardResumen {
  totalEmpleados: number;
  totalAsistencias: number;
  asistenciasCompletas: number;
  asistenciasIncompletas: number;
  ausentes: number;
  permisosPendientes: number;
  permisosAprobados: number;
  permisosRechazados: number;
  permisosPorEmpleadoMes: PermisosPorEmpleadoMes[];
}