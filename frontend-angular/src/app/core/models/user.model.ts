export type Rol = 'ADMIN' | 'EMPLEADO';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  email: string;
  rol: Rol;
  nombre: string;
}

export interface Session extends AuthResponse {
  exp?: number;
}

export interface User {
  id: number;
  nombres: string;
  apellidos: string;
  email: string;
  rolId: number | null;
  rolNombre: string | null;
  estado: boolean;
}

export interface UserCreateRequest {
  nombres: string;
  apellidos: string;
  email: string;
  password: string;
  roleId: number;
}

export interface UserUpdateRequest {
  nombres: string;
  apellidos: string;
  email: string;
  password?: string;
  roleId: number | null;
  estado?: boolean;
}
