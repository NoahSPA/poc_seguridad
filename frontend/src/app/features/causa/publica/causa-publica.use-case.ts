import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Activity } from '../../../core/activity';
import { PublicCase, PublicCaseBody } from '../../../core/models';

@Injectable({ providedIn: 'root' })
export class CausaPublicaUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  search(rit: string, show: (cause: PublicCase) => void, clear: () => void): void {
    this.activity.run(
      this.http.get<PublicCase>('/api/v1/causas/publicas', { params: { rit } }),
      (cause) => {
        show(cause);
        this.activity.done(200, 'Causa pública encontrada.');
      },
      'Esta sesión no puede consultar causas públicas.',
      'No se encontró una causa pública para ese RIT.',
      clear,
    );
  }

  create(body: PublicCaseBody, show: (cause: PublicCase) => void, clear: () => void): void {
    this.activity.run(
      this.activity.csrfPost<PublicCase>('/api/v1/causas/publicas', body),
      (cause) => {
        show(cause);
        this.activity.done(201, 'Causa pública registrada.');
      },
      'Esta sesión no puede crear causas públicas.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }
}
