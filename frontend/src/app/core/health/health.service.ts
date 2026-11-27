import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, timeout } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class HealthService {
  private readonly http = inject(HttpClient);

  checkReadiness(): Observable<void> {
    return this.http.get<unknown>('/actuator/health/readiness').pipe(
      timeout(5000),
      map((response) => {
        if (typeof response !== 'object' || response === null || !('status' in response) || response.status !== 'UP') {
          throw new Error('Backend is not ready');
        }
      }),
    );
  }
}
