import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { CausaModelo } from '../../../core/models';
import { ModeloCliente } from '../../../core/modelo.client';

@Component({
  selector: 'causa-alta-reservada-page',
  imports: [ReactiveFormsModule],
  templateUrl: './alta-reservada.page.html',
})
export class AltaReservadaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly result = signal<CausaModelo | null>(null);

  /**
   * Propósito: aplicar reserva a una causa.
   * Detalle: envía el RIT y muestra la clasificación que devuelve el servidor.
   * Observación: el cliente no elige RESERVADO.
   */
  protected save(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.activity.run(
      this.modelo.reservar(rit),
      (cause) => {
        this.result.set(cause);
        this.activity.done(200, 'Reserva aplicada.');
      },
      'Esta sesión no puede reservar la causa.',
      'No hay una causa para ese RIT.',
      () => this.result.set(null),
    );
  }

  /**
   * Propósito: obtener un RIT usable antes de aplicar la reserva.
   * Detalle: exige sesión, recorta el valor y valida el formato.
   * Observación: un RIT inválido deja el aviso y no envía la reserva.
   */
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
