import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Activity } from '../../../core/activity';
import { ReservedCaseBody, ReservedCaseCreated } from '../../../core/models';

@Injectable({ providedIn: 'root' })
export class CausaReservadaUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  check(rit: string, clear: () => void): void {
    this.activity.run(
      this.http.get<{ resultado: string }>('/api/v1/causas/reservadas', { params: { rit } }),
      () => this.activity.done(200, 'Acceso autorizado para esta causa sintética.'),
      'La consulta reservada no está disponible para esta sesión.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }

  create(body: ReservedCaseBody, show: (cause: ReservedCaseCreated) => void, clear: () => void): void {
    this.activity.run(
      this.activity.csrfPost<ReservedCaseCreated>('/api/v1/causas/reservadas', body),
      (cause) => {
        show(cause);
        this.activity.done(201, 'Causa reservada registrada.');
      },
      'Esta sesión no puede crear causas reservadas.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }
}
