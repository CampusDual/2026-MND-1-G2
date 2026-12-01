import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { RequestCategory, RequestService, TaskResolution, Worker, WorkerDepartment, WorkerRequest } from '../core/request.service';
import {
  StockMovementType,
  StockProduct,
  StockService,
  StockSourceState,
  StockSummary
} from '../core/stock.service';

/**
 * Pantalla de gestión de tareas y operaciones de inventario de Housekeeping.
 */
@Component({
  selector: 'app-workers',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './workers.component.html',
  styleUrl: './workers.component.scss'
})
export class WorkersComponent implements OnInit {
  workers: Worker[] = [];
  selectedWorkerId: number | null = null;
  isAdmin = false;
  department: WorkerDepartment | null = null;
  pending: WorkerRequest[] = [];
  inProgress: WorkerRequest[] = [];
  resolved: WorkerRequest[] = [];
  reusableProducts: StockProduct[] = [];
  consumableProducts: StockProduct[] = [];
  inventoryOperations: Partial<Record<number, StockMovementType | ''>> = {};
  inventoryProductIds: Record<number, number | null> = {};
  inventoryQuantities: Record<number, number> = {};
  inventorySources: Partial<Record<number, StockSourceState>> = {};
  inventoryReasons: Record<number, string> = {};
  inventorySaving: Record<number, boolean> = {};
  inventorySuccess: Record<number, string> = {};
  isLoading = false;
  errorMessage = '';
  incidentCategories: RequestCategory[] = [];
  showIncidentForm = false;
  incidentCategoryId: number | null = null;
  incidentSubcategoryId: number | null = null;
  incidentDescription = '';
  incidentCabinNumber: number | null = 405;
  attemptReason: Record<number, string> = {};
  attemptComment: Record<number, string> = {};
  deliveredQuantities: Record<number, number> = {};
  collectedQuantities: Record<number, number> = {};
  laundryQuantities: Record<number, Record<number, number>> = {};
  disposalQuantities: Record<number, Record<number, number>> = {};
  priorityFilter: 'ALL' | 'URGENTE' | 'ALTA' | 'NORMAL' | 'BAJA' = 'ALL';
  resolvingRequests: Record<number, boolean> = {};

  constructor(
    private readonly authService: AuthService,
    private readonly router: Router,
    private readonly requestService: RequestService,
    private readonly stockService: StockService
  ) {}

  ngOnInit(): void {
    this.isAdmin = this.authService.hasRole('ROLE_ADMIN');
    if (this.isAdmin) {
      this.requestService.getWorkers().subscribe({
        next: (workers: Worker[]) => this.workers = workers,
        error: (error: HttpErrorResponse) => {
          this.errorMessage = this.readError(error, 'No se ha podido cargar la lista de trabajadores.');
        }
      });
      return;
    }

    this.requestService.getCurrentWorker().subscribe({
      next: (worker: Worker) => {
        this.selectedWorkerId = worker.workerId;
        this.department = worker.department;
        this.loadRequests();
        if (worker.department === 'HOUSEKEEPING') {
          this.loadInventoryProducts();
        }
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido identificar al trabajador autenticado.');
      }
    });
    this.requestService.getCategories('INCIDENT').subscribe({
      next: (categories) => this.incidentCategories = categories,
      error: () => this.errorMessage = 'No se han podido cargar las categorías de incidencia.'
    });
  }

  selectWorker(workerId: number | null): void {
    if (!this.isAdmin) {
      return;
    }
    this.selectedWorkerId = workerId;
    this.pending = [];
    this.inProgress = [];
    this.resolved = [];
    const worker = this.workers.find((item) => item.workerId === workerId);
    this.department = worker?.department ?? null;
    if (this.department) {
      this.loadRequests();
      if (this.department === 'HOUSEKEEPING') {
        this.loadInventoryProducts();
      }
    }
  }

  enterDepartment(department: WorkerDepartment): void {
    if (this.selectedWorkerId === null) {
      this.errorMessage = 'Selecciona un trabajador antes de continuar.';
      return;
    }
    this.department = department;
    if (department === 'HOUSEKEEPING') {
      this.loadInventoryProducts();
    } else {
      this.reusableProducts = [];
      this.consumableProducts = [];
    }
    this.loadRequests();
  }

  get visiblePending(): WorkerRequest[] {
    return this.filterByPriority(this.pending);
  }

  get visibleInProgress(): WorkerRequest[] {
    return this.filterByPriority(this.inProgress);
  }

  loadRequests(): void {
    if (!this.department || this.selectedWorkerId === null) {
      return;
    }
    const workerId = this.selectedWorkerId;
    const requestedWorkerId = this.isAdmin ? workerId : undefined;
    this.isLoading = true;
    this.errorMessage = '';
    forkJoin({
      active: this.requestService.getAssignedWorkerRequests(this.department, requestedWorkerId),
      resolved: this.requestService.getResolvedWorkerRequests(this.department, requestedWorkerId)
    }).subscribe({
      next: (lists) => {
        if (this.selectedWorkerId !== workerId) {
          return;
        }
        this.pending = lists.active.filter((request) => request.status === 'ASSIGNED');
        this.inProgress = lists.active.filter((request) => request.status === 'IN_PROGRESS');
        this.resolved = lists.resolved;
        for (const request of this.inProgress) {
          this.laundryQuantities[request.serviceRequestId] ??= {};
          this.disposalQuantities[request.serviceRequestId] ??= {};
          for (const product of request.products) {
            this.laundryQuantities[request.serviceRequestId][product.productId] ??= 0;
            this.disposalQuantities[request.serviceRequestId][product.productId] ??= 0;
          }
        }
        this.isLoading = false;
      },
      error: () => {
        if (this.selectedWorkerId !== workerId) {
          return;
        }
        this.errorMessage = 'No se han podido cargar las solicitudes del departamento.';
        this.isLoading = false;
      }
    });
  }

  start(request: WorkerRequest): void {
    if (!this.department || this.selectedWorkerId === null) {
      return;
    }
    const workerId = this.isAdmin ? this.selectedWorkerId : undefined;
    this.requestService.startWorkerRequest(request.serviceRequestId, this.department, workerId).subscribe({
      next: () => this.loadRequests(),
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido iniciar la solicitud.');
      }
    });
  }

  resolve(request: WorkerRequest): void {
    if (!this.department || this.selectedWorkerId === null) {
      return;
    }
    if (this.resolvingRequests[request.serviceRequestId]) {
      return;
    }
    this.resolvingRequests[request.serviceRequestId] = true;
    const delivered = this.deliveredQuantities[request.serviceRequestId]
      ?? request.quantity ?? null;
    const resolution: TaskResolution = {
      deliveredQuantity: delivered,
      collectedQuantity: this.collectedQuantities[request.serviceRequestId] ?? 0,
      idempotencyKey: crypto.randomUUID(),
      products: request.products.map((product) => ({
        productId: product.productId,
        deliveredQuantity: delivered ?? 0,
        collectedQuantity: this.collectedQuantities[request.serviceRequestId] ?? 0,
        laundryQuantity: this.laundryQuantities[request.serviceRequestId]?.[product.productId] ?? 0,
        disposalQuantity: this.disposalQuantities[request.serviceRequestId]?.[product.productId] ?? 0
      }))
    };
    this.requestService.resolveWorkerRequest(
      request.serviceRequestId,
      this.department,
      resolution,
      this.isAdmin ? this.selectedWorkerId : undefined
    ).subscribe({
      next: () => {
        this.resolvingRequests[request.serviceRequestId] = false;
        this.loadRequests();
      },
      error: (error: HttpErrorResponse) => {
        this.resolvingRequests[request.serviceRequestId] = false;
        this.errorMessage = this.readError(error, 'No se ha podido finalizar la solicitud.');
      }
    });
  }

  selectInventoryOperation(requestId: number, operation: string): void {
    if (operation === '' || operation === 'TO_LAUNDRY'
      || operation === 'FROM_LAUNDRY' || operation === 'DISPOSAL'
      || operation === 'CONSUMPTION') {
      this.inventoryOperations[requestId] = operation;
      this.inventoryProductIds[requestId] = null;
    }
    this.inventorySuccess[requestId] = '';
  }

  selectInventoryProduct(requestId: number, productId: number | null): void {
    this.inventoryProductIds[requestId] = productId;
  }

  selectInventorySource(requestId: number, source: string): void {
    if (source === 'WAREHOUSE' || source === 'LAUNDRY') {
      this.inventorySources[requestId] = source;
    }
  }

  recordInventoryOperation(request: WorkerRequest): void {
    const requestId = request.serviceRequestId;
    if (this.selectedWorkerId === null) {
      this.errorMessage = 'Selecciona un trabajador antes de registrar movimientos.';
      return;
    }
    if (this.inventorySaving[requestId]) {
      return;
    }
    const operation = this.inventoryOperations[requestId];
    const productId = this.inventoryProductIds[requestId];
    const quantity = this.inventoryQuantities[requestId];
    if (!operation || !productId || typeof quantity !== 'number'
      || !Number.isInteger(quantity) || quantity <= 0) {
      this.errorMessage = 'Selecciona un producto e introduce una cantidad entera positiva.';
      return;
    }
    const isDisposal = operation === 'DISPOSAL';
    const reason = this.inventoryReasons[requestId] || '';
    const product = this.findInventoryProduct(productId);
    if (isDisposal && !reason) {
      this.errorMessage = 'Selecciona el motivo del desecho.';
      return;
    }
    if (operation === 'CONSUMPTION'
      && (!product || product.stockType !== 'CONSUMABLE' || product.subcategoryId !== request.subcategoryId)) {
      this.errorMessage = 'Selecciona el producto consumible asociado a esta solicitud.';
      return;
    }
    if (isDisposal && product?.stockType === 'CONSUMABLE'
      && product.subcategoryId !== request.subcategoryId) {
      this.errorMessage = 'El producto consumible debe corresponder a esta solicitud.';
      return;
    }

    this.errorMessage = '';
    this.inventorySaving[requestId] = true;
    this.stockService.createMovement(productId, {
      movementType: operation,
      quantity,
      sourceState: isDisposal
        ? product?.stockType === 'CONSUMABLE' ? 'WAREHOUSE' : this.inventorySources[requestId] ?? 'WAREHOUSE'
        : null,
      reason: isDisposal ? reason : null,
      idempotencyKey: crypto.randomUUID(),
      serviceRequestId: requestId
    }, this.isAdmin ? this.selectedWorkerId ?? undefined : undefined).subscribe({
      next: () => {
        this.inventorySaving[requestId] = false;
        this.inventorySuccess[requestId] = 'Movimiento de inventario registrado.';
        this.inventoryQuantities[requestId] = 1;
        this.loadInventoryProducts();
      },
      error: (error: HttpErrorResponse) => {
        this.inventorySaving[requestId] = false;
        this.errorMessage = this.readError(error, 'No se ha podido registrar el movimiento.');
      }
    });
  }

  reportIncident(): void {
    if (this.incidentCategoryId === null || this.incidentSubcategoryId === null) {
      this.errorMessage = 'Selecciona tipo y ubicación de la incidencia.';
      return;
    }
    this.requestService.reportIncident({
      categoryId: this.incidentCategoryId,
      subcategoryId: this.incidentSubcategoryId,
      quantity: null,
      preferredDelivery: null,
      cabinNumber: this.incidentCabinNumber,
      description: this.incidentDescription.trim() || null
    }).subscribe({
      next: () => {
        this.showIncidentForm = false;
        this.incidentDescription = '';
        this.loadRequests();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido registrar la incidencia.');
      }
    });
  }

  registerAttempt(request: WorkerRequest): void {
    if (!this.department) {
      return;
    }
    const reason = this.attemptReason[request.serviceRequestId]?.trim();
    if (!reason) {
      this.errorMessage = 'Indica el motivo por el que no se pudo completar.';
      return;
    }
    this.requestService.registerAttempt(request.serviceRequestId, this.department, {
      reason,
      comment: this.attemptComment[request.serviceRequestId]?.trim() || null,
      resolved: false,
      idempotencyKey: crypto.randomUUID()
    }, this.isAdmin ? this.selectedWorkerId ?? undefined : undefined).subscribe({
      next: () => this.loadRequests(),
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido registrar el intento.');
      }
    });
  }

  statusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'Pendiente',
      ASSIGNED: 'Asignada',
      IN_PROGRESS: 'En curso',
      PARTIAL: 'Resuelta parcialmente',
      CANNOT_COMPLETE: 'No se pudo completar',
      RESOLVED: 'Finalizada'
    };
    return labels[status] ?? status;
  }

  priorityLabel(priority: string): string {
    const labels: Record<string, string> = {
      URGENTE: 'Urgente',
      ALTA: 'Alta',
      NORMAL: 'Normal',
      BAJA: 'Baja'
    };
    return labels[priority] ?? 'Normal';
  }

  backToDepartments(): void {
    if (!this.isAdmin) {
      return;
    }
    this.department = null;
    this.pending = [];
    this.inProgress = [];
    this.resolved = [];
    this.reusableProducts = [];
    this.consumableProducts = [];
  }

  backToCabin(): void {
    if (this.isAdmin) {
      this.router.navigate(['/it-works']);
    }
  }

  goToAdmin(): void {
    if (this.isAdmin) {
      this.router.navigate(['/admin']);
    }
  }

  goToStock(): void {
    this.router.navigate(['/stock']);
  }

  goToLaundry(): void {
    if (this.isAdmin || this.department === 'HOUSEKEEPING') {
      this.router.navigate(['/laundry']);
    }
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  getInventoryProducts(request: WorkerRequest): StockProduct[] {
    const operation = this.inventoryOperations[request.serviceRequestId];
    if (operation === 'CONSUMPTION') {
      return this.consumableProducts.filter((product) => product.subcategoryId === request.subcategoryId);
    }
    if (operation === 'DISPOSAL') {
      return [
        ...this.reusableProducts,
        ...this.consumableProducts.filter((product) => product.subcategoryId === request.subcategoryId)
      ];
    }
    return this.reusableProducts;
  }

  selectedInventoryProduct(requestId: number): StockProduct | null {
    const productId = this.inventoryProductIds[requestId];
    return productId === undefined || productId === null ? null : this.findInventoryProduct(productId);
  }

  private filterByPriority(requests: WorkerRequest[]): WorkerRequest[] {
    if (this.priorityFilter === 'ALL') {
      return requests;
    }
    return requests.filter((request) => request.priority === this.priorityFilter);
  }

  private findInventoryProduct(productId: number): StockProduct | null {
    return [...this.reusableProducts, ...this.consumableProducts]
      .find((product) => product.productId === productId) ?? null;
  }

  private loadInventoryProducts(): void {
    this.stockService.getStock().subscribe({
      next: (summary: StockSummary) => {
        this.reusableProducts = summary.products.filter((product) => product.stockType === 'REUSABLE');
        this.consumableProducts = summary.products.filter((product) => product.stockType === 'CONSUMABLE');
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se han podido cargar los productos de inventario.');
      }
    });
  }

  private readError(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}
