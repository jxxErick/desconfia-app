import { Routes } from '@angular/router';

import { guardianGuard, guestGuard, setupGuard, signedInGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: 'entrar',
    canActivate: [guestGuard],
    title: 'Entrar · Desconfia',
    loadComponent: () => import('./features/auth/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'configurar',
    canActivate: [setupGuard],
    title: 'Primeiro acesso · Desconfia',
    loadComponent: () => import('./features/auth/setup.page').then((m) => m.SetupPage),
  },
  {
    // the invite link sent by the guardian (RF31); the page itself knows who is signed in
    path: 'convite/:token',
    title: 'Convite · Desconfia',
    loadComponent: () => import('./features/auth/invite.page').then((m) => m.InvitePage),
  },
  {
    path: '',
    canActivate: [signedInGuard],
    loadComponent: () => import('./core/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'analisar' },
      {
        path: 'analisar',
        title: 'Analisar · Desconfia',
        loadComponent: () => import('./features/analyze/analyze.page').then((m) => m.AnalyzePage),
      },
      {
        path: 'resultado/:id',
        title: 'Resultado · Desconfia',
        loadComponent: () => import('./features/analyze/result.page').then((m) => m.ResultPage),
      },
      {
        path: 'historico',
        title: 'Histórico · Desconfia',
        loadComponent: () => import('./features/history/history.page').then((m) => m.HistoryPage),
      },
      {
        path: 'ajuda',
        canActivate: [guardianGuard],
        title: 'Pedidos de ajuda · Desconfia',
        loadComponent: () =>
          import('./features/family/help-inbox.page').then((m) => m.HelpInboxPage),
      },
      {
        path: 'respostas',
        title: 'Respostas · Desconfia',
        loadComponent: () =>
          import('./features/family/my-answers.page').then((m) => m.MyAnswersPage),
      },
      {
        path: 'familia',
        canActivate: [guardianGuard],
        title: 'Família · Desconfia',
        loadComponent: () => import('./features/family/members.page').then((m) => m.MembersPage),
      },
      {
        // in the account menu, like Ajustes: counts of the family's analyses (RF41)
        path: 'painel',
        canActivate: [guardianGuard],
        title: 'Painel · Desconfia',
        loadComponent: () =>
          import('./features/family/dashboard.page').then((m) => m.DashboardPage),
      },
      {
        // in the account menu: the bottom bar already has the five tabs a phone fits
        path: 'ajustes',
        canActivate: [guardianGuard],
        title: 'Ajustes · Desconfia',
        loadComponent: () =>
          import('./features/settings/settings.page').then((m) => m.SettingsPage),
      },
      {
        // the Android share sheet (PWA share target, RF04): a message comes by GET with title, text and url;
        // prints and PDFs by POST to the service worker (public/sw.js), which opens this page with "recebido"
        path: 'compartilhar',
        title: 'Compartilhado · Desconfia',
        loadComponent: () => import('./features/share/share.page').then((m) => m.SharePage),
      },
      {
        path: 'aprender',
        title: 'Aprender · Desconfia',
        loadComponent: () => import('./features/learn/learn.page').then((m) => m.LearnPage),
      },
      {
        path: 'aprender/quiz',
        title: 'Golpe ou não? · Desconfia',
        loadComponent: () => import('./features/learn/quiz.page').then((m) => m.QuizPage),
      },
      {
        // real cases of the family, masked, waiting for a guardian (RF39)
        path: 'aprender/casos',
        canActivate: [guardianGuard],
        title: 'Casos reais · Desconfia',
        loadComponent: () => import('./features/learn/cases.page').then((m) => m.CasesPage),
      },
      {
        path: 'aprender/golpes',
        title: 'Golpes · Desconfia',
        loadComponent: () => import('./features/learn/library.page').then((m) => m.LibraryPage),
      },
      {
        // from a result: opens that scam (RF37)
        path: 'aprender/golpes/:code',
        title: 'Golpes · Desconfia',
        loadComponent: () => import('./features/learn/library.page').then((m) => m.LibraryPage),
      },
      {
        path: 'conta',
        title: 'Conta · Desconfia',
        loadComponent: () => import('./features/account/account.page').then((m) => m.AccountPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
