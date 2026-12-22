import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { CausaModelo } from '../../core/models';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'documento-verificacion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './verificacion.page.html',
})
export class VerificacionPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly result = signal<CausaModelo | null>(null);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });

  /**
   * Propósito: levantar la reserva vigente de una causa.
   * Detalle: envía el RIT y muestra la clasificación resultante.
   * Observación: sin reserva vigente el servidor responde 409 y conserva la causa.
   */
  protected save(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.activity.run(
      this.modelo.levantar(rit),
      (cause) => {
        this.result.set(cause);
        this.activity.done(200, 'Reserva levantada.');
      },
      'Esta sesión no puede levantar la reserva.',
      'No hay una causa para ese RIT.',
      () => this.result.set(null),
    );
  }

  /**
   * Propósito: obtener un RIT usable antes de levantar la reserva.
   * Detalle: exige sesión, recorta el valor y valida el formato.
   * Observación: un RIT inválido deja el aviso y no envía el levantamiento.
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
