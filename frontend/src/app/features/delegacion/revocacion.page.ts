import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Activity } from '../../core/activity';
import { DelegacionUseCase } from './delegacion.use-case';

@Component({
  selector: 'delegacion-revocacion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './revocacion.page.html',
})
export class RevocacionPage {
  private readonly useCase = inject(DelegacionUseCase);
  protected readonly activity = inject(Activity);
  protected readonly revokeId = new FormControl(this.useCase.lastGrantId(), { nonNullable: true });

  protected revoke(): void {
    if (!this.activity.canRun()) return;
    const id = this.revokeId.value.trim().toLowerCase();
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(id)) {
      this.activity.message.set('Ingresa el identificador del permiso.');
      return;
    }
    this.useCase.revoke(id, () => undefined);
  }
}
