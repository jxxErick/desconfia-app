import { DOCUMENT, DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';

import { messageOf } from '../../core/api/problem';
import { Member, Role } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';
import { FamilyApi } from './family.api';
import { CreatedInvite, PendingInvite } from './family.models';

/** The link to send, and the text that goes with it on WhatsApp. */
export function inviteLink(origin: string, invite: CreatedInvite): string {
  return `${origin}/convite/${invite.token}`;
}

export function inviteMessage(link: string, invite: CreatedInvite, invitedBy: string): string {
  return (
    `Oi, ${invite.name}! ${invitedBy} te convidou para o Desconfia, o app que confere se uma mensagem` +
    ` é golpe. Abra este link para criar seu acesso (vale por 7 dias, uma vez só): ${link}`
  );
}

/** Members and invites, for the guardian (RF31): who is in, who asks for help on their own. */
@Component({
  selector: 'app-members-page',
  imports: [
    DatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSlideToggleModule,
  ],
  templateUrl: './members.page.html',
  styleUrl: './family-pages.scss',
})
export class MembersPage {
  private readonly api = inject(FamilyApi);
  private readonly auth = inject(AuthStore);
  private readonly origin = inject(DOCUMENT).location.origin;

  protected readonly me = this.auth.user;
  protected readonly members = signal<Member[]>([]);
  protected readonly invites = signal<PendingInvite[]>([]);
  protected readonly error = signal<string | null>(null);

  protected readonly name = signal('');
  protected readonly role = signal<Role>('PROTECTED');
  protected readonly creating = signal(false);
  protected readonly created = signal<CreatedInvite | null>(null);
  protected readonly copied = signal(false);

  protected readonly link = computed(() => {
    const invite = this.created();
    return invite ? inviteLink(this.origin, invite) : '';
  });
  protected readonly whatsApp = computed(() => {
    const invite = this.created();
    if (!invite) {
      return '';
    }
    const text = inviteMessage(this.link(), invite, this.me()?.name ?? 'Sua família');
    return `https://wa.me/?text=${encodeURIComponent(text)}`;
  });

  constructor() {
    this.reload();
  }

  protected onName(event: Event): void {
    this.name.set((event.target as HTMLInputElement).value);
  }

  protected createInvite(event: Event): void {
    event.preventDefault();
    if (!this.name().trim()) {
      this.error.set('Escreva o nome de quem você vai convidar.');
      return;
    }
    this.creating.set(true);
    this.error.set(null);
    this.copied.set(false);
    this.api.invite(this.name(), this.role()).subscribe({
      next: (invite) => {
        this.creating.set(false);
        this.created.set(invite);
        this.name.set('');
        this.reload();
      },
      error: (failure: unknown) => {
        this.creating.set(false);
        this.error.set(messageOf(failure));
      },
    });
  }

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.link());
      this.copied.set(true);
    } catch {
      this.error.set('Não deu para copiar sozinho: selecione o link e copie.');
    }
  }

  protected revoke(invite: PendingInvite): void {
    this.api.revokeInvite(invite.id).subscribe({
      next: () => this.invites.update((all) => all.filter((item) => item.id !== invite.id)),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }

  protected setAutoHelp(member: Member, autoHelp: boolean): void {
    this.api.setAutoHelp(member.id, autoHelp).subscribe({
      next: (updated) =>
        this.members.update((all) => all.map((item) => (item.id === updated.id ? updated : item))),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }

  protected remove(member: Member): void {
    if (!confirm(`Tirar ${member.name} da família? O login para de funcionar.`)) {
      return;
    }
    this.api.removeMember(member.id).subscribe({
      next: () => this.members.update((all) => all.filter((item) => item.id !== member.id)),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }

  private reload(): void {
    this.api.members().subscribe({
      next: (members) => this.members.set(members),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
    this.api.pendingInvites().subscribe({
      next: (invites) => this.invites.set(invites),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }
}
