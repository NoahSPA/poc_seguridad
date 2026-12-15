import { Component, inject, signal } from '@angular/core';
import { Activity } from '../../core/activity';
import { SimulationFixture } from '../../core/models';
import { DelegacionUseCase } from './delegacion.use-case';

@Component({
  selector: 'delegacion-simulacion-page',
  imports: [],
  templateUrl: './simulacion.page.html',
})
export class SimulacionPage {
  private readonly useCase = inject(DelegacionUseCase);
  protected readonly activity = inject(Activity);
  protected readonly simulation = signal<SimulationFixture | null>(null);

  protected load(): void {
    if (!this.activity.canRun()) return;
    this.useCase.simulation((sample) => this.simulation.set(sample), () => this.simulation.set(null));
  }
}
