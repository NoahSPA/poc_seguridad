import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-permiso-page',
  imports: [ReactiveFormsModule],
  templateUrl: './permiso.page.html',
})
export class PermisoPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly rol = new FormControl('CONSULTOR', { nonNullable: true });
  protected readonly permiso = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{1,39}$/)],
  });

  /**
   * Propósito: asignar un permiso a un rol.
   * Detalle: envía el rol y el código de permiso.
   * Observación: DOCUMENTO_EXPORTAR lo rechaza el servidor.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const permiso = this.permiso.value.trim().toUpperCase();
    this.permiso.setValue(permiso);
    if (this.permiso.invalid) {
      this.activity.message.set('Revisa el código del permiso.');
      return;
    }
    this.activity.run(
      this.modelo.asignarPermiso(this.rol.value, permiso),
      () => this.activity.done(204, 'Permiso asignado.'),
      'Esta sesión no puede asignar ese permiso.',
    );
  }
}
