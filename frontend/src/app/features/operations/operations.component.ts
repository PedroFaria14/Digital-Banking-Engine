import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { distinctUntilChanged, map } from 'rxjs';
import { ApiFailure } from '../../core/api/api-failure';
import { BankingApi } from '../../core/api/banking-api.service';
import { Account, Operation, Transaction, TransactionType } from '../../core/api/models';
import { Session } from '../../core/auth/session.service';
import { isId, normaliseMoney } from '../../core/money/money';
import { createIntent, definitiveRejection, OperationIntent } from '../../core/operations/operation-intent';
import { PendingWork } from '../../core/operations/pending-work.service';
import { ReadState } from '../../core/state/read-state';
import { AccountPickerComponent } from '../../shared/account-picker.component';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { FormErrorComponent } from '../../shared/form-error.component';
import { idValidator, moneyValidator } from '../../shared/form-validators';
import { IconComponent } from '../../shared/icon.component';
import { MoneyPipe } from '../../shared/money.pipe';
import { transactionLabels } from '../../shared/transaction-list.component';

type Stage = 'editing' | 'review' | 'sending' | 'uncertain' | 'rejected' | 'success';
@Component({
  selector: 'app-operations', imports: [ReactiveFormsModule, RouterLink, DatePipe, AccountPickerComponent, ApiAlertComponent, FormErrorComponent, IconComponent, MoneyPipe],
  templateUrl: './operations.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OperationsComponent {
  private readonly api = inject(BankingApi);
  private readonly session = inject(Session);
  private readonly pending = inject(PendingWork);
  private readonly destroy = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  private focusTimer: ReturnType<typeof setTimeout> | undefined;
  protected readonly stage = signal<Stage>('editing');
  protected readonly intent = signal<OperationIntent | null>(null);
  protected readonly receipt = signal<Transaction | null>(null);
  protected readonly error = signal<ApiFailure | null>(null);
  protected readonly navigationNotice = signal('');
  protected readonly account = new ReadState<Account>(this.destroy);
  protected readonly labels = transactionLabels;
  protected readonly selected = signal('');
  protected readonly form = inject(FormBuilder).nonNullable.group({
    type: ['DEPOSIT' as TransactionType, Validators.required], accountId: [this.selected(), idValidator],
    destinationId: [''], amount: ['', [Validators.required, moneyValidator]],
  });

  constructor() {
    this.configureDestination(this.form.controls.type.value);
    this.form.controls.type.valueChanges.pipe(takeUntilDestroyed(this.destroy)).subscribe(type => this.configureDestination(type));
    this.route.queryParamMap.pipe(
      map(params => ({ id: params.get('conta') ?? '', type: params.get('tipo') ?? 'DEPOSIT' })),
      distinctUntilChanged((previous, current) => previous.id === current.id && previous.type === current.type),
      takeUntilDestroyed(this.destroy),
    ).subscribe(params => {
      // The route guard has approved the change before these parameters are activated.
      const id = isId(params.id) ? params.id : this.selected();
      const type = params.type === 'WITHDRAWAL' || params.type === 'TRANSFER' ? params.type : 'DEPOSIT';
      clearTimeout(this.focusTimer);
      this.intent.set(null); this.receipt.set(null); this.error.set(null); this.navigationNotice.set('');
      this.form.reset({ type, accountId: id, destinationId: '', amount: '' });
      this.setStage('editing');
      if (id) this.select(id);
    });
    this.destroy.onDestroy(() => { this.pending.status.set('idle'); clearTimeout(this.focusTimer); });
  }

  protected select(id: string): void {
    this.selected.set(id); this.form.controls.accountId.setValue(id); this.form.controls.destinationId.updateValueAndValidity();
    this.account.load(this.api.account(id));
  }
  private configureDestination(type: TransactionType): void {
    this.form.controls.destinationId.setValidators(type === 'TRANSFER' ? [Validators.required, idValidator] : []);
    this.form.controls.destinationId.updateValueAndValidity();
  }
  protected review(): void {
    this.form.markAllAsTouched(); this.error.set(null); this.navigationNotice.set('');
    if (this.form.invalid || !this.account.value() || this.account.value()?.status !== 'ACTIVE') return;
    const value = this.form.getRawValue();
    if (value.type === 'TRANSFER' && value.destinationId === value.accountId) {
      this.form.controls.destinationId.setErrors({ accountId: true });
      this.error.set(new ApiFailure(400, null, 'A origem e o destino devem ser contas diferentes.')); return;
    }
    const amount = normaliseMoney(value.amount, true);
    if (!amount) return;
    const operation: Operation = { type: value.type,
      sourceAccountId: value.type === 'DEPOSIT' ? null : value.accountId,
      destinationAccountId: value.type === 'TRANSFER' ? value.destinationId : value.type === 'DEPOSIT' ? value.accountId : null,
      amount };
    this.intent.set(createIntent(operation, this.account.value()!.number));
    this.setStage('review'); this.focusResult();
  }
  protected send(): void {
    const intent = this.intent();
    if (!intent || !['review', 'uncertain'].includes(this.stage())) return;
    this.setStage('sending'); this.error.set(null); this.navigationNotice.set('');
    this.api.process(intent.operation, intent.key).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: receipt => { this.receipt.set(receipt); this.setStage('success'); this.account.load(this.api.account(this.selected())); this.focusResult(); },
      error: (error: ApiFailure) => { this.error.set(error); this.setStage(definitiveRejection(error) ? 'rejected' : 'uncertain'); this.focusResult(); },
    });
  }
  protected edit(): void {
    if (!['review', 'rejected', 'success'].includes(this.stage())) return;
    this.intent.set(null); this.receipt.set(null); this.error.set(null); this.setStage('editing');
    this.navigationNotice.set('');
    if (this.selected()) this.account.load(this.api.account(this.selected()));
  }
  protected newOperation(): void { this.form.controls.amount.reset(); this.form.controls.destinationId.reset(); this.edit(); }
  private focusResult(): void {
    clearTimeout(this.focusTimer);
    this.focusTimer = setTimeout(() => document.getElementById('operation-result-title')?.focus(), 0);
  }
  private setStage(stage: Stage): void {
    this.stage.set(stage);
    this.pending.status.set(stage === 'sending' ? 'sending' : stage === 'uncertain' ? 'uncertain' : 'idle');
  }

  canLeave(): boolean {
    if (!this.session.validToken()) return true;
    if (this.stage() === 'sending') { this.navigationNotice.set('Aguarde a resposta da operação antes de sair desta tela.'); return false; }
    return this.stage() !== 'uncertain' || window.confirm('O resultado ainda é desconhecido. Sair perde a chave em memória. Confira o extrato antes de criar outra operação. Deseja continuar?');
  }
  @HostListener('window:beforeunload', ['$event']) warnBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.stage() === 'sending' || this.stage() === 'uncertain') { event.preventDefault(); event.returnValue = ''; }
  }
}
