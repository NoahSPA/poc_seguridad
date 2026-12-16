import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-baja-page',
  imports: [ReactiveFormsModule],
  templateUrl: './baja.page.html',
})
export class BajaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly usuario = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{2,63}$/)],
  });

  /**
   * Propósito: dar de baja una cuenta distinta de la sesión.
   * Detalle: envía el subject y espera el cierre.
   * Observación: la propia cuenta se rechaza en el servidor.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const usuario = this.usuario.value.trim().toLowerCase();
    if (!/^[a-z0-9][a-z0-9-]{2,63}$/.test(usuario)) {
      this.activity.message.set('Revisa la cuenta.');
      return;
    }
    this.activity.run(
      this.modelo.cerrarUsuario(usuario),
      () => this.activity.done(204, 'Cuenta dada de baja.'),
      'Esta sesión no puede dar de baja esa cuenta.',
    );
  }
}
