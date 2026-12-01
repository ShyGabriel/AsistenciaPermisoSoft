import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { environment } from '../../../environments/environment';
import { ApiResponse } from '../models/api-response.model';
import { DashboardResumen } from '../models/dashboard.model';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/dashboard`;

  resumen(): Observable<DashboardResumen> {
    return this.http
      .get<ApiResponse<DashboardResumen>>(`${this.baseUrl}/resumen`)
      .pipe(map((response) => response.data));
  }
}