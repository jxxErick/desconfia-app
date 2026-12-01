import { Routes } from '@angular/router';

import { guestGuard, setupGuard, signedInGuard } from './core/auth/auth.guards';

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
    ],
  },
  { path: '**', redirectTo: '' },
];
