import { Component, effect, inject, input, signal } from '@angular/core';
import {
  FormField,
  email,
  form,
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
import { AcceptInviteRequest, InvitePreview } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';

/** The invite link (RF31): who invited, then a username and password, already signed in. */
@Component({
  selector: 'app-invite-page',
  imports: [FormField, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './invite.page.html',
  styleUrl: './auth-page.scss',
})
export class InvitePage {
  readonly token = input.required<string>();

  protected readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly preview = signal<InvitePreview | null>(null);
  protected readonly invalid = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly model = signal<AcceptInviteRequest>({
    username: '',
    email: '',
    password: '',
    confirmation: '',
  });
  protected readonly inviteForm = form(this.model, (path) => {
    required(path.username, { message: 'Escolha um usuário' });
    minLength(path.username, 3, { message: 'Pelo menos 3 caracteres' });
    pattern(path.username, /^[\p{L}0-9._-]+$/u, {
      message: 'Use letras, números, ponto, hífen ou sublinhado',
    });
    email(path.email, { message: 'E-mail inválido' });
    required(path.password, { message: 'Crie uma senha' });
    minLength(path.password, 8, { message: 'Pelo menos 8 caracteres' });
    validate(path.confirmation, ({ value, valueOf }) =>
      value() === valueOf(path.password)
        ? undefined
        : { kind: 'mismatch', message: 'As senhas não conferem' },
    );
  });

  constructor() {
    // no guard on this page: find out whether someone is already signed in on this phone
    this.auth.load().catch(() => null);
    effect(() => {
      const token = this.token();
      this.auth.previewInvite(token).then(
        (preview) => this.preview.set(preview),
        (failure: unknown) =>
          this.invalid.set(messageOf(failure, 'Este convite não vale mais. Peça um novo.')),
      );
    });
  }

  protected async signOutFirst(): Promise<void> {
    await this.auth.logout();
  }

  protected async accept(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    await submit(this.inviteForm, async () => {
      try {
        await this.auth.acceptInvite(this.token(), this.model());
        await this.router.navigateByUrl('/');
      } catch (failure) {
        const fields = Object.values(fieldErrorsOf(failure));
        this.error.set(fields[0] ?? messageOf(failure));
      }
      return undefined;
    });
  }
}
