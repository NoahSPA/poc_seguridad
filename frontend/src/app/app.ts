import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { Activity } from './core/activity';
import { TASKS } from './core/tasks';
import { SesionPage } from './features/sesion/sesion.page';

@Component({
  selector: 'unijud-app',
  imports: [RouterOutlet, SesionPage],
  templateUrl: './app.html',
})
export class App {
  protected readonly activity = inject(Activity);
  private readonly router = inject(Router);
  protected readonly tasks = TASKS;
  private readonly path = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects),
      startWith(this.router.url),
    ),
    { initialValue: this.router.url },
  );
  protected readonly current = computed(() => {
    const path = this.path().replace(/^\//, '').split('?')[0];
    return this.tasks.find((item) => item.path === path) ?? this.tasks[0];
  });

  constructor() {
    this.router.events.pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd)).subscribe((event) => {
      const path = event.urlAfterRedirects.replace(/^\//, '').split('?')[0];
      this.activity.label = this.tasks.find((item) => item.path === path)?.label ?? this.activity.label;
      this.activity.message.set('');
    });
  }

  protected open(path: string): void {
    if (this.activity.pending() || this.activity.authPending()) return;
    this.activity.label = this.tasks.find((item) => item.path === path)?.label ?? this.activity.label;
    void this.router.navigateByUrl(path);
  }
}
