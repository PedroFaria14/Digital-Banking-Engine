import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HealthService } from '../../core/health/health.service';

type ConnectionState = 'checking' | 'available' | 'unavailable';

@Component({
  selector: 'app-welcome',
  templateUrl: './welcome.component.html',
  styleUrl: './welcome.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WelcomeComponent implements OnInit {
  private readonly health = inject(HealthService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly connection = signal<ConnectionState>('checking');

  ngOnInit(): void {
    this.checkConnection();
  }

  protected checkConnection(): void {
    this.connection.set('checking');
    this.health.checkReadiness().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => this.connection.set('available'),
      error: () => this.connection.set('unavailable'),
    });
  }
}
