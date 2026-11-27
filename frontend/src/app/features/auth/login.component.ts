import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiFailure } from '../../core/api/api-failure';
import { AuthService } from '../../core/auth/auth.service';
import { safeReturnUrl } from '../../core/auth/auth.guard';
import { Session } from '../../core/auth/session.service';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { FormErrorComponent } from '../../shared/form-error.component';
import { passwordValidator } from '../../shared/form-validators';
import { AuthLayoutComponent } from './auth-layout.component';

@Component({
  selector: 'app-login', imports: [ReactiveFormsModule, RouterLink, ApiAlertComponent, FormErrorComponent, AuthLayoutComponent],
  templateUrl: './login.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly session = inject(Session);
  protected readonly registered = this.route.snapshot.queryParamMap.get('cadastro') === 'ok';
  protected readonly busy = signal(false);
  protected readonly visible = signal(false);
  protected readonly error = signal<ApiFailure | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]], password: ['', passwordValidator],
  });

  protected submit(): void {
    if (this.busy()) return;
    this.form.controls.email.setValue(this.form.controls.email.value.trim());
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.busy.set(true); this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.form.controls.password.reset(); void this.router.navigateByUrl(safeReturnUrl(this.route.snapshot.queryParamMap.get('voltar'))); },
      error: (error: ApiFailure) => { this.error.set(error); this.busy.set(false); },
    });
  }
}
