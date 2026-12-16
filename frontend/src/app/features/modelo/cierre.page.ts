import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-cierre-page',
  imports: [ReactiveFormsModule],
  templateUrl: './cierre.page.html',
})
export class CierrePage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly usuario = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });
  protected readonly rol = new FormControl('CONSULTOR', { nonNullable: true });

  /**
   * Propósito: cerrar un rol vigente como modificación de la asignación.
   * Detalle: envía la cuenta y el rol que deja de estar abierto.
   * Observación: no asigna otro rol en la misma acción.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const usuario = this.usuario.value.trim().toLowerCase();
    if (!/^[a-z0-9][a-z0-9-]{0,63}$/.test(usuario)) {
      this.activity.message.set('Revisa la cuenta.');
      return;
    }
    this.activity.run(
      this.modelo.cerrarRol(usuario, this.rol.value),
      () => this.activity.done(204, 'Rol cerrado.'),
      'Esta sesión no puede cerrar ese rol.',
    );
  }
}
