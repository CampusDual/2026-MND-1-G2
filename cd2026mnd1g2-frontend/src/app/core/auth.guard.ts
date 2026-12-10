import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';
import { RequestService } from './request.service';

/**
 * Guard mínimo para impedir acceso directo sin autenticación.
 */
export const authGuard: CanActivateFn = () => {
  const authService: AuthService = inject(AuthService);
  const router: Router = inject(Router);

  if (authService.isAuthenticated()) {
    return true;
  }

  return router.createUrlTree(['/login']);
};

export const adminGuard: CanActivateFn = () => {
  const authService: AuthService = inject(AuthService);
  const router: Router = inject(Router);

  if (authService.isAuthenticated() && authService.hasRole('ROLE_ADMIN')) {
    return true;
  }

  return router.createUrlTree([
    authService.hasRole('ROLE_PROVIDER') ? '/supplier-orders'
      : authService.hasRole('ROLE_WORKER') ? '/workers' : '/login'
  ]);
};

export const workerGuard: CanActivateFn = () => {
  const authService: AuthService = inject(AuthService);
  const router: Router = inject(Router);

  if (authService.isAuthenticated()
    && (authService.hasRole('ROLE_WORKER') || authService.hasRole('ROLE_ADMIN'))) {
    return true;
  }

  return router.createUrlTree(['/login']);
};

export const supplierOrdersGuard: CanActivateFn = () => {
  const authService: AuthService = inject(AuthService);
  const router: Router = inject(Router);

  if (authService.isAuthenticated()
    && authService.hasRole('ROLE_PROVIDER')) {
    return true;
  }
  return router.createUrlTree([
    authService.hasRole('ROLE_ADMIN') ? '/stock'
      : authService.hasRole('ROLE_WORKER') ? '/workers' : '/login'
  ]);
};

export const housekeepingGuard: CanActivateFn = () => {
  const authService: AuthService = inject(AuthService);
  const requestService: RequestService = inject(RequestService);
  const router: Router = inject(Router);

  if (authService.hasRole('ROLE_ADMIN')) {
    return true;
  }
  if (!authService.isAuthenticated() || !authService.hasRole('ROLE_WORKER')) {
    return router.createUrlTree(['/login']);
  }

  return requestService.getCurrentWorker().pipe(
    map((worker) => worker.department === 'HOUSEKEEPING'
      ? true
      : router.createUrlTree(['/workers']))
  );
};