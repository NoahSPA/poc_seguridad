import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { CausaReservadaUseCase } from './causa-reservada.use-case';

@Component({
  selector: 'causa-reservada-page',
  imports: [ReactiveFormsModule],
  templateUrl: './reservada.page.html',
})
export class ReservadaPage {
  private readonly useCase = inject(CausaReservadaUseCase);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });

  protected check(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.useCase.check(rit, () => undefined);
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
