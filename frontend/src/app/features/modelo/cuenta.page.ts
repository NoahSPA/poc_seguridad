import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-cuenta-page',
  imports: [ReactiveFormsModule],
  templateUrl: './cuenta.page.html',
})
export class CuentaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly usuario = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{2,63}$/)],
  });

  /**
   * Propósito: agregar una cuenta judicial sin clave de ingreso.
   * Detalle: envía el subject y muestra el estado activo.
   * Observación: esta PoC usa la misma clave y la misma semilla para cada cuenta nueva.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const usuario = this.usuario.value.trim().toLowerCase();
    if (!/^[a-z0-9][a-z0-9-]{2,63}$/.test(usuario)) {
      this.activity.message.set('Revisa la cuenta.');
      return;
    }
    this.activity.run(
      this.modelo.crearUsuario(usuario),
      (cuenta) => this.activity.done(201, cuenta.clave
        ? 'Cuenta activa. Clave ' + cuenta.clave + '. Semilla ' + cuenta.semilla + '.'
        : 'Cuenta activa. Conserva la clave anterior.'),
      'Esta sesión no puede agregar esa cuenta.',
      'No hay un recurso para ese dato.',
      () => undefined,
      'Esa cuenta ya está activa.',
    );
  }
}
