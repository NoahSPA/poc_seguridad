import { Component, inject } from '@angular/core';
import { Activity } from '../../core/activity';

@Component({
  selector: 'cuenta-inicio-page',
  templateUrl: './inicio.page.html',
})
export class InicioPage {
  protected readonly activity = inject(Activity);
}
