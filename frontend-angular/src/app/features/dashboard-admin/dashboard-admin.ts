import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { Asistencia } from '../../core/models/asistencia.model';
import { DashboardResumen } from '../../core/models/dashboard.model';
import { DiaSemana, Horario, Turno } from '../../core/models/horario.model';
import { EstadoSolicitud, Permiso } from '../../core/models/permiso.model';
import { Role } from '../../core/models/role.model';
import { User } from '../../core/models/user.model';
import { AsistenciaService } from '../../core/services/asistencia.service';
import { AuthService } from '../../core/services/auth.service';
import { DashboardService } from '../../core/services/dashboard.service';
import { HorarioService } from '../../core/services/horario.service';
import { PermisoService } from '../../core/services/permiso.service';
import { RoleService } from '../../core/services/role.service';
import { UserService } from '../../core/services/user.service';

@Component({
  selector: 'app-dashboard-admin',
  imports: [ReactiveFormsModule],
  templateUrl: './dashboard-admin.html',
  styleUrl: './dashboard-admin.css',
})
export class DashboardAdmin implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly asistenciaService = inject(AsistenciaService);
  private readonly permisoService = inject(PermisoService);
  private readonly horarioService = inject(HorarioService);
  private readonly userService = inject(UserService);
  private readonly roleService = inject(RoleService);
  private readonly dashboardService = inject(DashboardService);
  private readonly formBuilder = inject(FormBuilder);

  readonly dias: DiaSemana[] = [
    'LUNES',
    'MARTES',
    'MIERCOLES',
    'JUEVES',
    'VIERNES',
    'SABADO',
    'DOMINGO',
  ];

  readonly session = this.auth.session;
  readonly message = signal<string | null>(null);
  readonly error = signal<string | null>(null);

  readonly asistencias = signal<Asistencia[]>([]);
  readonly permisos = signal<Permiso[]>([]);
  readonly turnos = signal<Turno[]>([]);
  readonly asignaciones = signal<Horario[]>([]);
  readonly usuarios = signal<User[]>([]);
  readonly roles = signal<Role[]>([]);
  readonly resumenDashboard = signal<DashboardResumen | null>(null);
  readonly mostrarFormEmpleado = signal(false);
  readonly modoEdicionEmpleado = signal<'crear' | 'editar'>('crear');
  readonly usuarioEditando = signal<User | null>(null);
  readonly mesActual = new Date().toLocaleString('es-PE', { month: 'long', year: 'numeric' });
  readonly maxPermisosMes = computed(() => {
    const items = this.resumenDashboard()?.permisosPorEmpleadoMes ?? [];
    return Math.max(1, ...items.map((item) => item.total));
  });

  readonly turnoForm = this.formBuilder.nonNullable.group({
    nombre: ['', Validators.required],
    horaEntrada: ['', Validators.required],
    horaSalida: ['', Validators.required],
    horaIniRefrigerio: [''],
    horaFinRefrigerio: [''],
  });

  readonly asignarForm = this.formBuilder.nonNullable.group({
    usuarioId: [0, Validators.min(1)],
    turnoId: [0, Validators.min(1)],
    diaSemana: ['LUNES' as DiaSemana, Validators.required],
  });

  readonly empleadoForm = this.formBuilder.nonNullable.group({
    nombres: ['', Validators.required],
    apellidos: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    password: [''],
    roleId: [0, Validators.min(1)],
  });

  ngOnInit(): void {
    this.cargarTodo();
  }

  cargarTodo(): void {
    this.error.set(null);
    this.asistenciaService.listar().subscribe({
      next: (data) => this.asistencias.set(data),
      error: () => this.error.set('No se pudieron cargar las asistencias'),
    });
    this.cargarPermisos();
    this.horarioService.listarTurnos().subscribe({
      next: (data) => this.turnos.set(data),
      error: () => this.error.set('No se pudieron cargar los turnos'),
    });
    this.horarioService.listarAsignaciones().subscribe({
      next: (data) => this.asignaciones.set(data),
      error: () => this.error.set('No se pudieron cargar las asignaciones'),
    });
    this.userService.listar().subscribe({
      next: (data) => this.usuarios.set(data),
      error: () => this.error.set('No se pudieron cargar los empleados'),
    });
    this.roleService.listar().subscribe({
      next: (data) => this.roles.set(data),
      error: () => this.error.set('No se pudieron cargar los roles'),
    });
    this.dashboardService.resumen().subscribe({
      next: (data) => this.resumenDashboard.set(data),
      error: () => this.error.set('No se pudo cargar el resumen del dashboard'),
    });
  }

  cargarUsuarios(): void {
    this.userService.listar().subscribe({
      next: (data) => this.usuarios.set(data),
      error: (err) =>
        this.error.set(typeof err.error === 'string' ? err.error : 'No se pudieron cargar los empleados'),
    });
  }

  abrirCrearEmpleado(): void {
    this.modoEdicionEmpleado.set('crear');
    this.usuarioEditando.set(null);
    this.empleadoForm.reset({ nombres: '', apellidos: '', email: '', password: '', roleId: 0 });
    this.mostrarFormEmpleado.set(true);
    this.message.set(null);
    this.error.set(null);
  }

  abrirEditarEmpleado(usuario: User): void {
    this.modoEdicionEmpleado.set('editar');
    this.usuarioEditando.set(usuario);
    this.empleadoForm.reset({
      nombres: usuario.nombres,
      apellidos: usuario.apellidos,
      email: usuario.email,
      password: '',
      roleId: usuario.rolId ?? 0,
    });
    this.mostrarFormEmpleado.set(true);
    this.message.set(null);
    this.error.set(null);
  }

  cerrarFormEmpleado(): void {
    this.mostrarFormEmpleado.set(false);
    this.usuarioEditando.set(null);
    this.empleadoForm.reset({ nombres: '', apellidos: '', email: '', password: '', roleId: 0 });
  }

  guardarEmpleado(): void {
    const value = this.empleadoForm.getRawValue();
    const esCrear = this.modoEdicionEmpleado() === 'crear';
    if (
      this.empleadoForm.invalid ||
      value.roleId < 1 ||
      (esCrear && !value.password.trim())
    ) {
      this.empleadoForm.markAllAsTouched();
      return;
    }
    this.message.set(null);
    this.error.set(null);

    if (esCrear) {
      this.userService
        .crear({
          nombres: value.nombres,
          apellidos: value.apellidos,
          email: value.email,
          password: value.password,
          roleId: Number(value.roleId),
        })
        .subscribe({
          next: () => {
            this.message.set('Empleado creado correctamente');
            this.cerrarFormEmpleado();
            this.cargarUsuarios();
            this.dashboardService.resumen().subscribe((data) => this.resumenDashboard.set(data));
          },
          error: (err) =>
            this.error.set(typeof err.error === 'string' ? err.error : 'No se pudo crear el empleado'),
        });
      return;
    }

    const usuario = this.usuarioEditando();
    if (!usuario) return;
    const payload: { nombres: string; apellidos: string; email: string; roleId: number; password?: string } = {
      nombres: value.nombres,
      apellidos: value.apellidos,
      email: value.email,
      roleId: Number(value.roleId),
    };
    if (value.password.trim()) payload.password = value.password;
    this.userService.actualizar(usuario.id, payload).subscribe({
      next: () => {
        this.message.set('Empleado actualizado correctamente');
        this.cerrarFormEmpleado();
        this.cargarUsuarios();
      },
      error: (err) =>
        this.error.set(typeof err.error === 'string' ? err.error : 'No se pudo actualizar el empleado'),
    });
  }

  cambiarEstado(usuario: User): void {
    if (usuario.email === this.session()?.email) {
      this.error.set('No puede desactivar su propia cuenta');
      return;
    }
    this.message.set(null);
    this.error.set(null);
    const accion = usuario.estado
      ? this.userService.desactivar(usuario.id)
      : this.userService.reactivar(usuario);
    accion.subscribe({
      next: () => {
        this.message.set(usuario.estado ? 'Empleado suspendido correctamente' : 'Empleado reactivado correctamente');
        this.cargarUsuarios();
      },
      error: (err) =>
        this.error.set(typeof err.error === 'string' ? err.error : 'No se pudo actualizar el estado del empleado'),
    });
  }

  cargarPermisos(): void {
    this.permisoService.listar('PENDIENTE').subscribe({
      next: (data) => this.permisos.set(data),
      error: () => this.error.set('No se pudieron cargar los permisos'),
    });
  }

  resolver(permiso: Permiso, estado: EstadoSolicitud): void {
    this.message.set(null);
    this.error.set(null);
    this.permisoService.resolver(permiso.id, estado).subscribe({
      next: () => {
        this.message.set(`Permiso ${estado.toLowerCase()} correctamente`);
        this.cargarPermisos();
      },
      error: () => this.error.set('No se pudo resolver el permiso'),
    });
  }

  crearTurno(): void {
    if (this.turnoForm.invalid) {
      this.turnoForm.markAllAsTouched();
      return;
    }
    const value = this.turnoForm.getRawValue();
    this.message.set(null);
    this.error.set(null);
    this.horarioService
      .crearTurno({
        nombre: value.nombre,
        horaEntrada: value.horaEntrada,
        horaSalida: value.horaSalida,
        horaIniRefrigerio: value.horaIniRefrigerio || null,
        horaFinRefrigerio: value.horaFinRefrigerio || null,
      })
      .subscribe({
        next: () => {
          this.message.set('Turno creado correctamente');
          this.turnoForm.reset({ nombre: '', horaEntrada: '', horaSalida: '', horaIniRefrigerio: '', horaFinRefrigerio: '' });
          this.horarioService.listarTurnos().subscribe((data) => this.turnos.set(data));
        },
        error: () => this.error.set('No se pudo crear el turno'),
      });
  }

  asignar(): void {
    const value = this.asignarForm.getRawValue();
    if (value.usuarioId < 1 || value.turnoId < 1) {
      this.asignarForm.markAllAsTouched();
      return;
    }
    this.message.set(null);
    this.error.set(null);
    this.horarioService
      .asignar({
        usuarioId: Number(value.usuarioId),
        turnoId: Number(value.turnoId),
        diaSemana: value.diaSemana,
      })
      .subscribe({
        next: () => {
          this.message.set('Horario asignado correctamente');
          this.horarioService.listarAsignaciones().subscribe((data) => this.asignaciones.set(data));
        },
        error: () => this.error.set('No se pudo asignar el horario'),
      });
  }

  logout(): void {
    this.auth.logout();
  }
}
