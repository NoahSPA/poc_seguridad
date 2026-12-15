import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Activity } from '../../core/activity';
import { GrantBody, Receipt, SimulationFixture } from '../../core/models';

@Injectable({ providedIn: 'root' })
export class DelegacionUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);
  readonly lastGrantId = signal('');

  grant(body: GrantBody, exceptional: boolean, show: (receipt: Receipt) => void, clear: () => void): void {
    const path = exceptional ? '/api/v1/simulacion/grants' : '/api/v1/delegaciones';
    this.activity.run(
      this.activity.csrfPost<Receipt>(path, body),
      (receipt) => {
        this.lastGrantId.set(receipt.id);
        show(receipt);
        this.activity.done(201, `Permiso ${receipt.id} hasta ${receipt.expira}.`);
      },
      exceptional ? 'Esta sesión no puede conceder el acceso excepcional.' : 'Esta sesión no puede delegar esa causa.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }

  revoke(id: string, clear: () => void): void {
    this.activity.run(
      this.activity.csrfPost<void>(`/api/v1/delegaciones/${id}/revocacion`, null),
      () => this.activity.done(204, 'Revocación confirmada.'),
      'Esta sesión no puede revocar ese permiso.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }

  simulation(show: (sample: SimulationFixture) => void, clear: () => void): void {
    this.activity.run(
      this.http.get<SimulationFixture>('/api/v1/simulacion'),
      (sample) => {
        show(sample);
        this.activity.done(200, 'Ejemplo sintético disponible.');
      },
      'La simulación no está disponible para esta sesión.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }
}
