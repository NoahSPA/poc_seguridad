import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { Receipt } from '../../core/models';
import { DelegacionUseCase } from './delegacion.use-case';
import { plainText } from './delegacion.page';

@Component({
  selector: 'delegacion-excepcional-page',
  imports: [ReactiveFormsModule],
  templateUrl: './excepcional.page.html',
})
export class ExcepcionalPage {
  private readonly useCase = inject(DelegacionUseCase);
  protected readonly activity = inject(Activity);
  protected readonly receipt = signal<Receipt | null>(null);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly beneficiary = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });
  protected readonly minutes = new FormControl(10, {
    nonNullable: true,
    validators: [Validators.required, Validators.min(1), Validators.max(30)],
  });
  protected readonly reason = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(200)],
  });
  protected readonly ticket = new FormControl('', { nonNullable: true, validators: [Validators.maxLength(64)] });

  protected create(): void {
    if (!this.activity.canRun()) return;
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.activity.message.set('Ingresa un RIT con el formato C-100-2026.');
      return;
    }
    const beneficiary = this.beneficiary.value.trim().toLowerCase();
    const minutes = Number(this.minutes.value);
    const reason = this.reason.value;
    const ticket = this.ticket.value.trim();
    if (!/^[a-z0-9][a-z0-9-]{0,63}$/.test(beneficiary) || !Number.isInteger(minutes) || minutes < 1 || minutes > 30
      || !plainText(reason, 200, true) || !plainText(ticket, 64, true)) {
      this.activity.message.set('Revisa beneficiario, duración, motivo y ticket.');
      return;
    }
    this.useCase.grant(
      { rit: this.rit.value, beneficiario: beneficiary, duracionMinutos: minutes, motivo: reason, ticket },
      true,
      (receipt) => this.receipt.set(receipt),
      () => this.receipt.set(null),
    );
  }
}
