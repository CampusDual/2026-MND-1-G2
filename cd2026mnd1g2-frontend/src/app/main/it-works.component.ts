import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Subscription, interval } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { RequestCategory, RequestService, RequestSubcategory, ServiceRequest } from '../core/request.service';
import { ScrollResetService } from '../core/scroll-reset.service';

/**
 * Pantalla del pasajero para crear y consultar peticiones de su camarote.
 */
@Component({
  selector: 'app-it-works',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './it-works.component.html',
  styleUrl: './it-works.component.scss'
})
export class ItWorksComponent implements OnInit, OnDestroy {
  screen: 'loading' | 'home' | 'categories' | 'subcategories' | 'details' | 'confirmation' | 'requests' | 'request-detail' = 'home';
  requestType: 'INCIDENT' | 'SERVICE' = 'INCIDENT';
  categories: RequestCategory[] = [];
  subcategories: RequestSubcategory[] = [];
  selectedCategory: RequestCategory | null = null;
  selectedSubcategory: RequestSubcategory | null = null;
  selectedRequest: ServiceRequest | null = null;
  requests: ServiceRequest[] = [];
  quantity: number = 1;
  preferredDelivery: string = 'ASAP';
  isLoading: boolean = false;
  errorMessage: string = '';
  accessToken: string | null = null;
  cabinNumber: number | null = null;
  isPublicAccess = false;
  private readonly subscriptions = new Subscription();

  constructor(
    private readonly authService: AuthService,
    private readonly router: Router,
    private readonly requestService: RequestService,
    private readonly route: ActivatedRoute,
    private readonly scrollResetService: ScrollResetService
  ) {}

  ngOnInit(): void {
    this.accessToken = this.route.snapshot.paramMap.get('token');
    if (!this.accessToken) {
      return;
    }
    this.isPublicAccess = true;
    this.setScreen('loading');
    this.requestService.getPublicCabin(this.accessToken).subscribe({
      next: (cabin) => {
        this.cabinNumber = cabin.cabinNumber;
        this.setScreen('home');
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'El enlace del camarote no es válido o está desactivado.');
      }
    });
    this.subscriptions.add(interval(15000).subscribe(() => {
      if (this.isPublicAccess && (this.screen === 'requests' || this.screen === 'request-detail')) {
        this.refreshPublicRequests();
      }
    }));
    window.addEventListener('focus', this.onWindowFocus);
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
    window.removeEventListener('focus', this.onWindowFocus);
  }

  start(type: 'INCIDENT' | 'SERVICE'): void {
    this.requestType = type;
    this.setScreen('categories');
    this.errorMessage = '';
    const categoriesRequest = this.isPublicAccess && this.accessToken
      ? this.requestService.getPublicCategories(this.accessToken, type)
      : this.requestService.getCategories(type);
    categoriesRequest.subscribe({
      next: (categories: RequestCategory[]) => this.categories = categories,
      error: () => this.errorMessage = 'No se ha podido cargar el catálogo.'
    });
  }

  selectCategory(category: RequestCategory): void {
    this.selectedCategory = category;
    this.subcategories = category.subcategories;
    this.setScreen('subcategories');
  }

  selectSubcategory(subcategory: RequestSubcategory): void {
    this.selectedSubcategory = subcategory;
    if (this.requestType === 'SERVICE') {
      this.setScreen('details');
      return;
    }
    this.sendRequest();
  }

  sendRequest(): void {
    if (!this.selectedCategory || !this.selectedSubcategory) return;
    this.isLoading = true;
    const request = {
      categoryId: this.selectedCategory.categoryId,
      subcategoryId: this.selectedSubcategory.subcategoryId,
      quantity: this.requestType === 'SERVICE' ? this.quantity : null,
      preferredDelivery: this.requestType === 'SERVICE' ? this.preferredDelivery : null,
      cabinNumber: this.isPublicAccess ? null : this.cabinNumber,
      description: null
    };
    const createRequest = this.isPublicAccess && this.accessToken
      ? this.requestService.createPublicRequest(this.accessToken, request)
      : this.requestService.create(request);
    createRequest.subscribe({
      next: () => { this.setScreen('confirmation'); this.isLoading = false; },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido enviar la petición.');
        this.isLoading = false;
      }
    });
  }

  changeQuantity(amount: number): void {
    this.quantity = Math.max(1, this.quantity + amount);
  }

  showRequests(): void {
    this.setScreen('requests');
    const requestsRequest = this.isPublicAccess && this.accessToken
      ? this.requestService.getPublicRequests(this.accessToken)
      : this.requestService.getRequests();
    requestsRequest.subscribe({
      next: (requests: ServiceRequest[]) => this.requests = requests,
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se han podido cargar tus solicitudes.');
      }
    });
  }

  showRequest(request: ServiceRequest): void {
    this.selectedRequest = request;
    this.setScreen('request-detail');
    const detailRequest = this.isPublicAccess && this.accessToken
      ? this.requestService.getPublicRequest(this.accessToken, request.serviceRequestId)
      : this.requestService.getRequest(request.serviceRequestId);
    detailRequest.subscribe({
      next: (detail: ServiceRequest) => this.selectedRequest = detail,
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido cargar el detalle.');
      }
    });
  }

  cancelRequest(request: ServiceRequest): void {
    if (!['PENDING', 'ASSIGNED'].includes(request.status)
      || !confirm('¿Confirmas que quieres cancelar esta solicitud?')) {
      return;
    }
    this.isLoading = true;
    const cancelRequest = this.isPublicAccess && this.accessToken
      ? this.requestService.cancelPublicRequest(this.accessToken, request.serviceRequestId)
      : this.requestService.cancelRequest(request.serviceRequestId);
    cancelRequest.subscribe({
      next: (cancelled: ServiceRequest) => {
        this.isLoading = false;
        this.selectedRequest = cancelled;
        this.requests = this.requests.map((item) =>
          item.serviceRequestId === cancelled.serviceRequestId ? cancelled : item);
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;
        this.errorMessage = typeof error.error?.message === 'string'
          ? error.error.message : 'No se ha podido cancelar la solicitud.';
      }
    });
  }

  home(): void {
    this.setScreen('home');
    this.errorMessage = '';
    this.selectedCategory = null;
    this.selectedSubcategory = null;
  }

  goToWorkers(): void {
    this.router.navigate(['/workers']);
  }

  goToAdmin(): void {
    this.router.navigate(['/admin']);
  }

  goToLogin(): void {
    this.router.navigate(['/login']);
  }

  goToStock(): void {
    this.router.navigate(['/stock']);
  }

  statusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'Pendiente',
      ASSIGNED: 'Asignada',
      IN_PROGRESS: 'En proceso',
      PARTIAL: 'Resuelta parcialmente',
      CANNOT_COMPLETE: 'No se pudo completar',
      RESOLVED: 'Completada',
      CANCELLED: 'Cancelada'
    };
    return labels[status] ?? status;
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private readonly onWindowFocus = (): void => {
    if (this.isPublicAccess && this.accessToken
      && (this.screen === 'requests' || this.screen === 'request-detail')) {
      this.refreshPublicRequests();
    }
  };

  private refreshPublicRequests(): void {
    if (!this.accessToken) {
      return;
    }
    this.requestService.getPublicRequests(this.accessToken).subscribe({
      next: (requests) => {
        this.requests = requests;
        if (this.selectedRequest) {
          this.selectedRequest = requests.find((request) =>
            request.serviceRequestId === this.selectedRequest?.serviceRequestId) ?? null;
          if (!this.selectedRequest && this.screen === 'request-detail') {
            this.setScreen('requests');
          }
        }
      },
      error: (error: HttpErrorResponse) => this.errorMessage = this.readError(error, 'No se han podido actualizar tus solicitudes.')
    });
  }

  private setScreen(screen: typeof this.screen): void {
    if (this.screen === screen) {
      return;
    }
    this.screen = screen;
    this.scrollResetService.resetAfterRender();
  }

  private readError(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}