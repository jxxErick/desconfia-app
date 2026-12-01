import { Component, inject, signal } from '@angular/core';
import { FormField, form, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';

@Component({
  selector: 'app-login-page',
  imports: [FormField, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './login.page.html',
  styleUrl: './auth-page.scss',
})
export class LoginPage {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly model = signal({ username: '', password: '' });
  protected readonly loginForm = form(this.model, (path) => {
    required(path.username, { message: 'Informe o usuário' });
    required(path.password, { message: 'Informe a senha' });
  });
  protected readonly error = signal<string | null>(null);
  protected readonly showPassword = signal(false);

  protected async signIn(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    await submit(this.loginForm, async () => {
      try {
        await this.auth.login(this.model());
        await this.router.navigateByUrl('/');
      } catch (failure) {
        this.error.set(messageOf(failure, 'Usuário ou senha inválidos.'));
      }
      return undefined;
    });
  }
}
