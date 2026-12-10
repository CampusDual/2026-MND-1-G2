import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Supplier, SupplierProduct, SupplierService } from '../core/supplier.service';
import {
  SupplierNeed,
  SupplierOrder,
  SupplierOrderService,
  SupplierOrderUpdate,
  SUPPLIER_ORDER_STATUSES,
  isTerminalSupplierOrderStatus,
  supplierOrderStatusClass
} from '../core/supplier-order.service';
import { AuthService } from '../core/auth.service';

/** Gestión persistida de órdenes de compra y seguimiento aislado por proveedor. */
@Component({
  selector: 'app-supplier-orders',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './supplier-orders.component.html',
  styleUrl: './supplier-orders.component.scss'
})
export class SupplierOrdersComponent implements OnInit {
  readonly statuses = SUPPLIER_ORDER_STATUSES;
  readonly supplierOrderStatusClass = supplierOrderStatusClass;
  readonly isAdmin: boolean;
  suppliers: Supplier[] = [];
  products: SupplierProduct[] = [];
  needs: SupplierNeed[] = [];
  orders: SupplierOrder[] = [];
  selectedSupplierId: number | null = null;
  selectedProductId: number | null = null;
  quantity: number = 1;
  orderLines: { productId: number; productName: string; quantity: number }[] = [];
  accountSupplierId: number | null = null;
  accountUsername: string = '';
  accountPassword: string = '';
  statusByOrder: Record<number, string> = {};
  deliveryDateByOrder: Record<number, string> = {};
  errorMessage: string = '';
  successMessage: string = '';
  loading: boolean = true;

  constructor(
    private readonly authService: AuthService,
    private readonly orderService: SupplierOrderService,
    private readonly supplierService: SupplierService
  ) {
    this.isAdmin = this.authService.hasRole('ROLE_ADMIN');
  }

  ngOnInit(): void {
    if (this.isAdmin) {
      this.supplierService.getSuppliers().subscribe({
        next: (summary) => this.suppliers = summary.suppliers,
        error: () => this.errorMessage = 'No se pudieron cargar los proveedores.'
      });
      this.refreshAdminData();
    } else {
      this.refreshProviderOrders();
    }
  }

  loadSupplierProducts(): void {
    this.orderLines = [];
    this.products = [];
    if (this.selectedSupplierId === null) {
      return;
    }
    this.supplierService.getSupplierProducts(this.selectedSupplierId).subscribe({
      next: (products) => this.products = products,
      error: () => this.errorMessage = 'No se pudieron cargar los productos del proveedor.'
    });
  }

  addLine(): void {
    if (this.selectedProductId === null || !Number.isInteger(this.quantity) || this.quantity <= 0) {
      this.errorMessage = 'Selecciona un producto e indica una cantidad entera positiva.';
      return;
    }
    if (this.orderLines.some((line) => line.productId === this.selectedProductId)) {
      this.errorMessage = 'El producto ya está incluido en la orden.';
      return;
    }
    const product = this.products.find((item) => item.productId === this.selectedProductId);
    if (!product) {
      this.errorMessage = 'El producto seleccionado no está disponible.';
      return;
    }
    this.orderLines = [...this.orderLines, {
      productId: product.productId,
      productName: product.productName,
      quantity: this.quantity
    }];
    this.selectedProductId = null;
    this.quantity = 1;
    this.errorMessage = '';
  }

  removeLine(productId: number): void {
    this.orderLines = this.orderLines.filter((line) => line.productId !== productId);
  }

  createOrder(): void {
    if (this.selectedSupplierId === null || this.orderLines.length === 0) {
      this.errorMessage = 'Selecciona proveedor y añade al menos un producto.';
      return;
    }
    this.errorMessage = '';
    this.orderService.createOrder({
      supplierId: this.selectedSupplierId,
      lines: this.orderLines.map(({ productId, quantity }) => ({ productId, quantity }))
    }).subscribe({
      next: () => {
        this.successMessage = 'Orden creada correctamente.';
        this.orderLines = [];
        this.selectedSupplierId = null;
        this.products = [];
        this.refreshAdminData();
      },
      error: (error: { error?: { message?: string } }) =>
        this.errorMessage = error.error?.message ?? 'No se pudo crear la orden.'
    });
  }

  provisionAccount(): void {
    if (this.accountSupplierId === null || !this.accountUsername.trim() || this.accountPassword.length < 8) {
      this.errorMessage = 'Indica proveedor, usuario y contraseña de al menos 8 caracteres.';
      return;
    }
    this.errorMessage = '';
    this.orderService.provisionAccount(
      this.accountSupplierId, this.accountUsername.trim(), this.accountPassword
    ).subscribe({
      next: () => {
        this.successMessage = 'Credenciales guardadas. Comunícalas al proveedor de forma segura.';
        this.accountPassword = '';
      },
      error: (error: { error?: { message?: string } }) =>
        this.errorMessage = error.error?.message ?? 'No se pudieron guardar las credenciales.'
    });
  }

  updateOrder(order: SupplierOrder): void {
    const update: SupplierOrderUpdate = {
      status: this.statusByOrder[order.orderId] ?? order.status,
      deliveryDate: this.deliveryDateByOrder[order.orderId] || null
    };
    const request = this.isAdmin
      ? this.orderService.updateAdminOrder(order.orderId, update)
      : this.orderService.updateProviderOrder(order.orderId, update);
    request.subscribe({
      next: () => {
        this.successMessage = `Orden #${order.orderId} actualizada.`;
        this.isAdmin ? this.refreshAdminData() : this.refreshProviderOrders();
      },
      error: (error: { error?: { message?: string } }) =>
        this.errorMessage = error.error?.message ?? 'No se pudo actualizar la orden.'
    });
  }

  chooseNeedSupplier(need: SupplierNeed, supplierId: string): void {
    const parsedSupplierId = Number(supplierId);
    if (!Number.isInteger(parsedSupplierId) || parsedSupplierId <= 0) {
      this.selectedSupplierId = null;
      this.selectedProductId = null;
      return;
    }
    this.selectedSupplierId = parsedSupplierId;
    this.loadSupplierProducts();
    this.selectedProductId = need.productId;
    this.quantity = need.suggestedQuantity;
  }

  isTerminal(order: SupplierOrder): boolean {
    return isTerminalSupplierOrderStatus(order.status);
  }

  private refreshAdminData(): void {
    this.loading = true;
    this.orderService.getAdminOrders().subscribe({
      next: (orders) => {
        this.orders = orders;
        this.initializeOrderFields(orders);
        this.loading = false;
      },
      error: () => {
        this.errorMessage = 'No se pudieron cargar las órdenes.';
        this.loading = false;
      }
    });
    this.orderService.getNeeds().subscribe({
      next: (needs) => this.needs = needs,
      error: () => this.errorMessage = 'No se pudieron calcular las necesidades de reposición.'
    });
  }

  private refreshProviderOrders(): void {
    this.loading = true;
    this.orderService.getProviderOrders().subscribe({
      next: (orders) => {
        this.orders = orders;
        this.initializeOrderFields(orders);
        this.loading = false;
      },
      error: () => {
        this.errorMessage = 'No se pudieron cargar las órdenes de este proveedor.';
        this.loading = false;
      }
    });
  }

  private initializeOrderFields(orders: SupplierOrder[]): void {
    for (const order of orders) {
      this.statusByOrder[order.orderId] = order.status;
      this.deliveryDateByOrder[order.orderId] = order.deliveryDate ?? '';
    }
  }
}
