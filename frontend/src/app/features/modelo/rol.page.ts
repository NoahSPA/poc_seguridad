import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-rol-page',
  imports: [ReactiveFormsModule],
  templateUrl: './rol.page.html',
})
export class RolPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly usuario = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });
  protected readonly rol = new FormControl('CONSULTOR', { nonNullable: true });

  /**
   * Propósito: asignar un rol del modelo a otra cuenta.
   * Detalle: envía el usuario y el código de rol.
   * Observación: el servidor niega la asignación a la propia cuenta.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const usuario = this.usuario.value.trim().toLowerCase();
    if (!/^[a-z0-9][a-z0-9-]{0,63}$/.test(usuario)) {
      this.activity.message.set('Revisa la cuenta.');
      return;
    }
    this.activity.run(
      this.modelo.asignarRol(usuario, this.rol.value),
      () => this.activity.done(204, 'Rol asignado.'),
      'Esta sesión no puede asignar ese rol.',
    );
  }
}
