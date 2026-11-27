import { Component, input } from '@angular/core';
import { AbstractControl } from '@angular/forms';

@Component({
  selector: 'app-form-error',
  template: '@if(control().touched && control().invalid){<small class="field-error" [id]="errorId()">{{ message() }}</small>}',
})
export class FormErrorComponent {
  readonly control = input.required<AbstractControl>();
  readonly errorId = input.required<string>();
  protected message(): string {
    const errors = this.control().errors ?? {};
    if (errors['required']) return 'Este campo é obrigatório.';
    if (errors['email']) return 'Informe um e-mail válido.';
    if (errors['maxlength']) return 'O valor ultrapassa o tamanho permitido.';
    if (errors['passwordPolicy']) return 'Use pelo menos 12 caracteres e no máximo 72 bytes UTF-8.';
    if (errors['money']) return 'Informe um valor positivo com até duas casas decimais, sem separador de milhar.';
    if (errors['accountId']) return 'Informe um ID de conta inteiro e positivo.';
    return 'Confira o valor informado.';
  }
}
