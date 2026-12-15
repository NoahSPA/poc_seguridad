import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { PublicCase } from '../../../core/models';
import { CausaPublicaUseCase } from './causa-publica.use-case';

@Component({
  selector: 'causa-alta-publica-page',
  imports: [ReactiveFormsModule],
  templateUrl: './alta-publica.page.html',
})
export class AltaPublicaPage {
  private readonly useCase = inject(CausaPublicaUseCase);
  protected readonly activity = inject(Activity);
  protected readonly caseStatus = new FormControl('En tramitación', { nonNullable: true });
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly result = signal<PublicCase | null>(null);

  protected create(): void {
    const rit = this.prepared();
    if (!rit) return;
    const estado = this.caseStatus.value;
    if (estado !== 'En tramitación' && estado !== 'Terminada') {
      this.activity.message.set('Elige un estado de la lista.');
      return;
    }
    this.useCase.create({ rit, estado }, (cause) => this.result.set(cause), () => this.result.set(null));
  }

  private prepared(): string | null {
    if (!this.activity.canRun()) return null;
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.activity.message.set('Ingresa un RIT con el formato C-100-2026.');
      return null;
    }
    return this.rit.value;
  }
}
