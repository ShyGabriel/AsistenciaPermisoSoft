import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { User, UserCreateRequest, UserUpdateRequest } from '../models/user.model';

@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/user`;

  listar(): Observable<User[]> {
    return this.http.get<User[]>(this.baseUrl);
  }

  crear(payload: UserCreateRequest): Observable<User> {
    return this.http.post<User>(this.baseUrl, payload);
  }

  actualizar(id: number, payload: UserUpdateRequest): Observable<User> {
    return this.http.put<User>(`${this.baseUrl}/${id}`, payload);
  }

  desactivar(id: number): Observable<User> {
    return this.http.delete<User>(`${this.baseUrl}/${id}`);
  }

  reactivar(usuario: User): Observable<User> {
    return this.actualizar(usuario.id, {
      nombres: usuario.nombres,
      apellidos: usuario.apellidos,
      email: usuario.email,
      roleId: usuario.rolId,
      estado: true,
    });
  }
}
