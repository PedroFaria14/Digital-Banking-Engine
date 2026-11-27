import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { BankingApi } from '../../core/api/banking-api.service';
import { ApiFailure } from '../../core/api/api-failure';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { FormErrorComponent } from '../../shared/form-error.component';
import { confirmationValidator, passwordValidator } from '../../shared/form-validators';
import { AuthLayoutComponent } from './auth-layout.component';

@Component({
  selector: 'app-register', imports: [ReactiveFormsModule, RouterLink, ApiAlertComponent, FormErrorComponent, AuthLayoutComponent],
  templateUrl: './register.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RegisterComponent {
  private readonly api = inject(BankingApi);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly busy = signal(false);
  protected readonly visible = signal(false);
  protected readonly error = signal<ApiFailure | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120)]], email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: ['', passwordValidator], confirmation: ['', Validators.required],
  }, { validators: confirmationValidator });

  protected submit(): void {
    if (this.busy()) return;
    this.form.controls.name.setValue(this.form.controls.name.value.trim());
    this.form.controls.email.setValue(this.form.controls.email.value.trim());
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.busy.set(true); this.error.set(null);
    const { name, email, password } = this.form.getRawValue();
    this.api.register(name, email, password).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.form.reset(); void this.router.navigate(['/entrar'], { queryParams: { cadastro: 'ok' } }); },
      error: (error: ApiFailure) => { this.error.set(error); this.busy.set(false); },
    });
  }
}
