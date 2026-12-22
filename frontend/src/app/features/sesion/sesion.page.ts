import { HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';

@Component({
  selector: 'sesion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './sesion.page.html',
})
export class SesionPage {
  protected readonly activity = inject(Activity);
  protected readonly credentials = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(64)] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(256)] }),
    otp: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^[0-9]{6}$/)] }),
  });

  /**
   * Propósito: enviar el formulario de ingreso con usuario, clave y código.
   * Detalle: recorta y valida, borra clave y código del formulario y delega el envío; un rechazo deja el aviso según el estado.
   * Observación: no conserva la clave ni el código en el formulario tras enviar.
   */
  protected signIn(): void {
    if (this.activity.authPending() || this.activity.session() !== 'signedOut') return;
    const username = this.credentials.controls.username.value.trim();
    const password = this.credentials.controls.password.value.trim();
    const otp = this.credentials.controls.otp.value.trim();
    this.credentials.setValue({ username, password, otp });
    if (this.credentials.invalid) {
      this.activity.authMessage.set(otp.length > 0 && !/^[0-9]{6}$/.test(otp)
        ? 'El código son 6 dígitos. No pegues el secreto.'
        : 'Ingresa usuario, clave y código de 6 dígitos.');
      return;
    }
    const body = new HttpParams({ fromObject: this.credentials.getRawValue() });
    this.credentials.controls.password.reset();
    this.credentials.controls.otp.reset();
    this.activity.signIn(body, (error: HttpErrorResponse) => {
      if (error.status === 401) this.activity.authMessage.set('Respuesta 401. Usuario, clave o código incorrectos.');
      else if (error.status === 429) this.activity.authMessage.set('Respuesta 429. Espera un minuto y vuelve a intentarlo.');
      else if (error.status === 403) this.activity.authMessage.set('Respuesta 403. No se pudo validar la sesión.');
      else this.activity.authMessage.set('No se pudo iniciar sesión. Intenta nuevamente.');
    });
  }
}
