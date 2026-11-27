import { Routes } from '@angular/router';
import { guestGuard, privateGuard } from './core/auth/auth.guard';
import { pendingOperationGuard } from './core/navigation/pending-operation.guard';

export const routes: Routes = [
  { path: 'entrar', canActivate: [guestGuard], title: 'Entrar | Finora', loadComponent: () => import('./features/auth/login.component').then(module => module.LoginComponent) },
  { path: 'cadastro', canActivate: [guestGuard], title: 'Criar conta | Finora', loadComponent: () => import('./features/auth/register.component').then(module => module.RegisterComponent) },
  {
    path: 'status',
    title: 'Finora | Ambiente de desenvolvimento',
    loadComponent: () => import('./features/welcome/welcome.component').then((module) => module.WelcomeComponent),
  },
  { path: '', canActivateChild: [privateGuard], loadComponent: () => import('./features/layout/shell.component').then(module => module.ShellComponent), children: [
    { path: '', pathMatch: 'full', redirectTo: 'inicio' },
    { path: 'inicio', title: 'Visão geral | Finora', loadComponent: () => import('./features/dashboard/dashboard.component').then(module => module.DashboardComponent) },
    { path: 'contas', title: 'Minhas contas | Finora', loadComponent: () => import('./features/accounts/accounts.component').then(module => module.AccountsComponent) },
    { path: 'contas/:id', title: 'Detalhes da conta | Finora', loadComponent: () => import('./features/accounts/account-detail.component').then(module => module.AccountDetailComponent) },
    { path: 'operacoes', title: 'Operações | Finora', canDeactivate: [pendingOperationGuard], runGuardsAndResolvers: 'paramsOrQueryParamsChange', loadComponent: () => import('./features/operations/operations.component').then(module => module.OperationsComponent) },
    { path: 'extrato', title: 'Extrato | Finora', loadComponent: () => import('./features/statement/statement.component').then(module => module.StatementComponent) },
    { path: 'notificacoes', title: 'Notificações | Finora', loadComponent: () => import('./features/notifications/notifications.component').then(module => module.NotificationsComponent) },
    { path: 'perfil', title: 'Meu perfil | Finora', loadComponent: () => import('./features/profile/profile.component').then(module => module.ProfileComponent) },
  ] },
  { path: '**', redirectTo: 'inicio' },
];
