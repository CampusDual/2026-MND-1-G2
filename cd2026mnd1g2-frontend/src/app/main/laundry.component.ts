import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { RequestService } from '../core/request.service';
import { StockProduct, StockService, StockSummary } from '../core/stock.service';

@Component({
  selector: 'app-laundry',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './laundry.component.html',
  styleUrl: './laundry.component.scss'
})
export class LaundryComponent implements OnInit, OnDestroy {
  readonly isAdmin: boolean;
  canManageLaundry = false;
  products: StockProduct[] = [];
  quantities: Record<number, number> = {};
  errorMessage = '';
  successMessage = '';
  isMoving = false;
  private subscription: Subscription | null = null;

  constructor(
    private readonly stockService: StockService,
    private readonly authService: AuthService,
    private readonly requestService: RequestService,
    private readonly router: Router
  ) {
    this.isAdmin = this.authService.hasRole('ROLE_ADMIN');
    this.canManageLaundry = this.isAdmin;
  }

  ngOnInit(): void {
    this.load();
    if (!this.isAdmin) {
      this.requestService.getCurrentWorker().subscribe({
        next: (worker) => this.canManageLaundry = worker.department === 'HOUSEKEEPING',
        error: (error: HttpErrorResponse) => {
          this.errorMessage = typeof error.error?.message === 'string'
            ? error.error.message : 'No se ha podido comprobar el permiso de Lavandería.';
        }
      });
    }
    this.subscription = this.stockService.watchStockUpdates().subscribe({
      next: () => this.load(),
      error: () => this.errorMessage = 'No se ha podido actualizar Lavandería.'
    });
  }

  ngOnDestroy(): void {
    this.subscription?.unsubscribe();
  }

  load(): void {
    this.stockService.getStock().subscribe({
      next: (summary: StockSummary) => {
        this.products = summary.products.filter((product) => product.stockType === 'REUSABLE');
        for (const product of this.products) {
          this.normalizeQuantity(product);
        }
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = typeof error.error?.message === 'string'
          ? error.error.message : 'No se ha podido cargar Lavandería.';
      }
    });
  }

  move(product: StockProduct, from: 'PENDING' | 'WASHING' | 'CLEAN',
       to: 'WASHING' | 'CLEAN' | 'WAREHOUSE'): void {
    if (!this.canManageLaundry || this.isMoving) {
      return;
    }
    const quantity = from === 'PENDING'
      ? this.quantities[product.productId]
      : from === 'WASHING' ? product.laundryWashingUnits : product.laundryCleanUnits;
    const availableUnits = from === 'PENDING'
      ? product.laundryPendingUnits
      : from === 'WASHING' ? product.laundryWashingUnits : product.laundryCleanUnits;
    if (!Number.isInteger(quantity) || quantity <= 0 || quantity > availableUnits) {
      this.errorMessage = 'Indica una cantidad entera entre 1 y las unidades disponibles.';
      return;
    }
    this.errorMessage = '';
    this.successMessage = '';
    this.isMoving = true;
    this.stockService.moveLaundry(product.productId, from, to, quantity).subscribe({
      next: (updatedProduct) => {
        this.isMoving = false;
        this.successMessage = 'Movimiento registrado correctamente.';
        this.products = this.products.map((item) =>
          item.productId === updatedProduct.productId ? updatedProduct : item);
        this.normalizeQuantity(updatedProduct);
        this.load();
      },
      error: (error: HttpErrorResponse) => {
        this.isMoving = false;
        this.errorMessage = typeof error.error?.message === 'string'
          ? error.error.message : 'No se ha podido mover el producto.';
      }
    });
  }

  goToWorkers(): void {
    this.router.navigate(['/workers']);
  }

  goToStock(): void {
    this.router.navigate(['/stock']);
  }

  goToAdmin(): void {
    if (this.authService.hasRole('ROLE_ADMIN')) {
      this.router.navigate(['/admin']);
    }
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  get pendingProducts(): StockProduct[] {
    return this.products.filter((product) => product.laundryPendingUnits > 0);
  }

  get washingProducts(): StockProduct[] {
    return this.products.filter((product) => product.laundryWashingUnits > 0);
  }

  get cleanProducts(): StockProduct[] {
    return this.products.filter((product) => product.laundryCleanUnits > 0);
  }

  isValidPendingQuantity(product: StockProduct): boolean {
    const quantity = this.quantities[product.productId];
    return Number.isInteger(quantity)
      && quantity >= 1
      && quantity <= product.laundryPendingUnits;
  }

  private normalizeQuantity(product: StockProduct): void {
    const quantity = this.quantities[product.productId];
    if (product.laundryPendingUnits <= 0) {
      this.quantities[product.productId] = 0;
      return;
    }
    if (!Number.isInteger(quantity) || quantity < 1 || quantity > product.laundryPendingUnits) {
      this.quantities[product.productId] = 1;
    }
  }
}
