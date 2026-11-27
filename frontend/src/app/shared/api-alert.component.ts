import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ApiFailure } from '../core/api/api-failure';

@Component({
  selector: 'app-api-alert',
  template: `@if (error(); as failure) {
    <section class="notice error-notice" role="alert">
      <strong>{{ failure.message }}</strong>
      @if (failure.details.length) { <ul>@for (detail of failure.details; track $index) { <li>{{ detail.message }}</li> }</ul> }
      @if (failure.retryAfter) { <p>Aguarde aproximadamente {{ failure.retryAfter }} segundos antes de tentar novamente.</p> }
      @if (failure.reference) { <small class="technical-reference">Referência técnica: {{ failure.reference }}</small> }
    </section>
  }`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ApiAlertComponent { readonly error = input<ApiFailure | null>(null); }
