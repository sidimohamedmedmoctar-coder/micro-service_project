import { Routes } from '@angular/router';
import { roleGuard } from './security/role.guard';

// Les gardes évitent d'afficher une page inutile ; les droits réels sont vérifiés par les micro-services
const client = [roleGuard('CLIENT')];
const conseiller = [roleGuard('CONSEILLER')];

export const routes: Routes = [
  { path: '', loadComponent: () => import('./pages/home/home').then((m) => m.Home) },
  {
    path: 'mes-demandes',
    canActivate: client,
    loadComponent: () => import('./pages/my-credits/my-credits').then((m) => m.MyCredits),
  },
  {
    path: 'mes-comptes',
    canActivate: client,
    loadComponent: () => import('./pages/my-accounts/my-accounts').then((m) => m.MyAccounts),
  },
  {
    path: 'telegram',
    canActivate: client,
    loadComponent: () => import('./pages/telegram-link/telegram-link').then((m) => m.TelegramLink),
  },
  {
    path: 'tableau-de-bord',
    canActivate: conseiller,
    loadComponent: () => import('./pages/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'demandes',
    canActivate: conseiller,
    loadComponent: () => import('./pages/credits/credits').then((m) => m.Credits),
  },
  {
    path: 'clients',
    canActivate: conseiller,
    loadComponent: () => import('./pages/customers/customers').then((m) => m.Customers),
  },
  {
    path: 'assistant',
    canActivate: conseiller,
    loadComponent: () => import('./pages/assistant/assistant').then((m) => m.Assistant),
  },
  { path: '**', redirectTo: '' },
];
