import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'modelo-definir-rol-page',
  imports: [ReactiveFormsModule],
  templateUrl: './definir-rol.page.html',
})
export class DefinirRolPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly catalogo = signal<{ codigo: string; operacion: string }[]>([]);
  protected readonly elegidos = signal<string[]>([]);
  protected readonly codigo = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{1,39}$/)],
  });
  protected readonly nombre = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(200)],
  });

  /**
   * Propósito: cargar el catálogo de permisos al abrir la pantalla de alta de rol.
   * Detalle: pide el catálogo y oculta DOCUMENTO_EXPORTAR; si falla, deja el aviso de sesión.
   * Observación: no crea el rol en este paso.
   */
  constructor() {
    this.modelo.catalogoPermisos().subscribe({
      next: (items) => this.catalogo.set(items.filter((item) => item.codigo !== 'DOCUMENTO_EXPORTAR')),
      error: () => this.activity.message.set('Esta sesión no puede crear roles.'),
    });
  }

  /**
   * Propósito: marcar o quitar un permiso del rol que se está creando.
   * Detalle: agrega el código si no está y lo saca si ya estaba.
   * Observación: la lista vacía no se envía.
   */
  protected alternar(codigo: string): void {
    const actual = this.elegidos();
    this.elegidos.set(actual.includes(codigo) ? actual.filter((item) => item !== codigo) : [...actual, codigo]);
  }

  /**
   * Propósito: crear el rol con los permisos marcados.
   * Detalle: valida código y nombre y envía la selección.
   * Observación: el servidor rechaza DOCUMENTO_EXPORTAR y un código ya usado.
   */
  protected save(): void {
    if (!this.activity.canRun()) return;
    const codigo = this.codigo.value.trim().toUpperCase();
    const nombre = this.nombre.value.trim();
    this.codigo.setValue(codigo);
    this.nombre.setValue(nombre);
    if (this.codigo.invalid || this.nombre.invalid || this.elegidos().length === 0) {
      this.activity.message.set('Revisa el rol y marca al menos un permiso.');
      return;
    }
    this.activity.run(
      this.modelo.crearRol(codigo, nombre, this.elegidos()),
      () => this.activity.done(201, 'Rol creado. Asígnarlo en Roles.'),
      'Esta sesión no puede crear roles.',
      'Hay un permiso que no existe.',
      () => undefined,
      'Ese rol ya existe o incluye un permiso rechazado.',
    );
  }
}
