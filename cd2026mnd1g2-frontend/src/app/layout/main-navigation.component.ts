import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { RequestService, WorkerDepartment } from '../core/request.service';

interface NavigationItem {
  label: string;
  route: string | null;
}

/** Navegación común para las rutas internas protegidas, adaptada al rol autenticado. */
@Component({
  selector: 'app-main-navigation',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <header class="main-navigation">
      <div class="navigation-brand" aria-label="Gestión del crucero">
        <span>CRUCERO</span>
        <strong>OPERACIONES</strong>
      </div>
      <nav aria-label="Navegación principal">
        @for (item of navigationItems; track item.label) {
          @if (item.route) {
            <a [routerLink]="item.route" routerLinkActive="navigation-active"
              [routerLinkActiveOptions]="{ exact: true }">{{ item.label }}</a>
          } @else {
            <button type="button" (click)="logout()">{{ item.label }}</button>
          }
        }
      </nav>
    </header>
    @if (navigationError) {
      <p class="navigation-error" role="alert">{{ navigationError }}</p>
    }
    <router-outlet></router-outlet>
  `,
  styleUrl: './main-navigation.component.scss'
})
export class MainNavigationComponent implements OnInit {
  department: WorkerDepartment | null = null;
  navigationError = '';

  constructor(
    private readonly authService: AuthService,
    private readonly requestService: RequestService,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    if (!this.authService.hasRole('ROLE_ADMIN') && this.authService.hasRole('ROLE_WORKER')) {
      this.requestService.getCurrentWorker().subscribe({
        next: (worker) => this.department = worker.department,
        error: () => this.navigationError = 'No se ha podido identificar el departamento del usuario.'
      });
    }
  }

  get navigationItems(): NavigationItem[] {
    if (this.authService.hasRole('ROLE_ADMIN')) {
      return [
        { label: 'Camarotes', route: '/admin/cabins' },
        { label: 'Panel de gestión', route: '/admin' },
        { label: 'Trabajadores', route: '/workers' },
        { label: 'Lavandería', route: '/laundry' },
        { label: 'Stock', route: '/stock' },
        { label: 'Cerrar sesión', route: null }
      ];
    }

    if (this.authService.hasRole('ROLE_PROVIDER')) {
      return [
        { label: 'Mis pedidos', route: '/supplier-orders' },
        { label: 'Cerrar sesión', route: null }
      ];
    }

    if (this.department === 'HOUSEKEEPING') {
      return [
        { label: 'Tareas', route: '/workers' },
        { label: 'Stock', route: '/stock' },
        { label: 'Lavandería', route: '/laundry' },
        { label: 'Cerrar sesión', route: null }
      ];
    }

    if (this.department === 'MANTENIMIENTO') {
      return [
        { label: 'Tareas', route: '/workers' },
        { label: 'Stock', route: '/stock' },
        { label: 'Cerrar sesión', route: null }
      ];
    }

    return [];
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }
}
