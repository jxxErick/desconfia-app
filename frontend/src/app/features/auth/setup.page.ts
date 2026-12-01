import { Component, inject, signal } from '@angular/core';
import {
  FormField,
  email,
  form,
  maxLength,
  minLength,
  pattern,
  required,
  submit,
  validate,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';

import { fieldErrorsOf, messageOf } from '../../core/api/problem';
import { SetupRequest } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';

/** First access: the guardian creates their own login (RF31). */
@Component({
  selector: 'app-setup-page',
  imports: [FormField, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './setup.page.html',
  styleUrl: './auth-page.scss',
})
export class SetupPage {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly model = signal<SetupRequest>({
    name: '',
    username: '',
    email: '',
    password: '',
    confirmation: '',
  });
  protected readonly setupForm = form(this.model, (path) => {
    required(path.name, { message: 'Informe seu nome' });
    maxLength(path.name, 80, { message: 'No máximo 80 caracteres' });
    required(path.username, { message: 'Informe o usuário' });
    minLength(path.username, 3, { message: 'Pelo menos 3 caracteres' });
    pattern(path.username, /^[\p{L}0-9._-]+$/u, {
      message: 'Use letras, números, ponto, hífen ou sublinhado',
    });
    email(path.email, { message: 'E-mail inválido' });
    required(path.password, { message: 'Informe a senha' });
    minLength(path.password, 8, { message: 'Pelo menos 8 caracteres' });
    validate(path.confirmation, ({ value, valueOf }) =>
      value() === valueOf(path.password)
        ? undefined
        : { kind: 'mismatch', message: 'As senhas não conferem' },
    );
  });
  protected readonly error = signal<string | null>(null);

  protected async create(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    await submit(this.setupForm, async () => {
      try {
        await this.auth.setup(this.model());
        await this.router.navigateByUrl('/');
      } catch (failure) {
        const fields = Object.values(fieldErrorsOf(failure));
        this.error.set(fields[0] ?? messageOf(failure));
      }
      return undefined;
    });
  }
}
