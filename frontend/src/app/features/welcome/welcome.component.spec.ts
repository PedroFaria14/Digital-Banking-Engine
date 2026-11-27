import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { HealthService } from '../../core/health/health.service';
import { WelcomeComponent } from './welcome.component';

describe('WelcomeComponent', () => {
  let fixture: ComponentFixture<WelcomeComponent>;
  let readiness: Subject<void>;
  let health: { checkReadiness: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    readiness = new Subject<void>();
    health = { checkReadiness: vi.fn(() => readiness.asObservable()) };
    await TestBed.configureTestingModule({
      imports: [WelcomeComponent],
      providers: [{ provide: HealthService, useValue: health }],
    }).compileComponents();
    fixture = TestBed.createComponent(WelcomeComponent);
    fixture.detectChanges();
  });

  function page(): HTMLElement { return fixture.nativeElement as HTMLElement; }

  it('shows the educational scope and loading state without inventing banking data', () => {
    expect(page().querySelector('h1')?.textContent).toContain('Uma base sólida.');
    expect(page().textContent).toContain('Nenhuma funcionalidade utiliza dinheiro real');
    expect(page().querySelector('[role="status"]')?.textContent).toContain('Verificando');
    expect(page().querySelector('button')?.disabled).toBe(true);
  });

  it('confirms a successful backend connection', () => {
    readiness.next();
    readiness.complete();
    fixture.detectChanges();
    expect(page().querySelector('[role="status"]')?.textContent).toContain('Backend e PostgreSQL disponíveis.');
    expect(page().querySelector('button')?.disabled).toBe(false);
  });

  it('explains an unavailable backend and allows retrying', () => {
    readiness.error(new Error('Unavailable'));
    fixture.detectChanges();
    expect(page().querySelector('[role="status"]')?.textContent).toContain('Confira se o backend');
    readiness = new Subject<void>();
    page().querySelector('button')?.click();
    fixture.detectChanges();
    expect(health.checkReadiness).toHaveBeenCalledTimes(2);
    expect(page().querySelector('button')?.disabled).toBe(true);
  });

  it('cancels the pending request when the page is destroyed', () => {
    fixture.destroy();
    expect(readiness.observed).toBe(false);
  });
});
