import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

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

  return router.createUrlTree([authService.hasRole('ROLE_WORKER') ? '/workers' : '/login']);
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