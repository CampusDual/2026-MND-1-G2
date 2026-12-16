import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin, Subscription } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { RequestCategory, RequestService, RequestSubcategory } from '../core/request.service';
import {
  ProductSupplierLink,
  Supplier,
  SupplierProduct,
  SupplierProductLink,
  SupplierProductUpdate,
  SupplierService,
  SupplierSummary,
  SupplierUpsertRequest
} from '../core/supplier.service';
import {
  SupplierNeed,
  SupplierOrder,
  SupplierOrderService,
  supplierOrderStatusClass
} from '../core/supplier-order.service';
import {
  StockMovement,
  StockProduct,
  StockService,
  StockStatus,
  StockSummary,
  StockType
} from '../core/stock.service';

/**
 * Panel de inventario persistido para productos del Servicio de habitaciones.
 */
@Component({
  selector: 'app-stock',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './stock.component.html',
  styleUrl: './stock.component.scss'
})
export class StockComponent implements OnInit, OnDestroy {
  readonly isAdmin: boolean;
  readonly supplierOrderStatusClass = supplierOrderStatusClass;
  activeSection: 'INVENTORY' | 'SUPPLIERS' = 'INVENTORY';
  products: StockProduct[] = [];
  summary: StockSummary | null = null;
  subcategories: RequestSubcategory[] = [];
  movements: StockMovement[] = [];
  selectedProduct: StockProduct | null = null;
  editingProduct: StockProduct | null = null;
  isLoading = false;
  isSaving = false;
  isAdjustingStock = false;
  showEditor = false;
  searchTerm = '';
  typeFilter: StockType | 'ALL' = 'ALL';
  statusFilter: StockStatus | 'ALL' = 'ALL';
  attentionOnly = false;
  errorMessage = '';
  successMessage = '';
  subcategoryError = '';
  formName = '';
  formType: StockType = 'CONSUMABLE';
  formInitialUnits = 0;
  formMinimumStock = 0;
  formDescription = '';
  formSubcategoryId: number | null = null;
  formSubcategoryIds: number[] = [];
  adjustmentWarehouseUnits = 0;
  adjustmentReason = '';
  supplierSummary: SupplierSummary | null = null;
  suppliers: Supplier[] = [];
  supplierNeeds: SupplierNeed[] = [];
  supplierOrders: SupplierOrder[] = [];
  expandedSupplierId: number | null = null;
  expandedSupplierPanel: 'details' | 'order' | null = null;
  selectedSupplierOrderId: number | null = null;
  supplierOrderQuantityByProductId: Record<number, number> = {};
  supplierOrderUsername = '';
  supplierOrderPassword = '';
  supplierAccountUsername: string | null = null;
  isLoadingSupplierAccount = false;
  isLoadingSupplierOrders = false;
  isCreatingSupplierOrder = false;
  isReceivingSupplierOrderId: number | null = null;
  isProvisioningSupplierAccount = false;
  supplierProductIdsBySupplier = new Map<number, Set<number>>();
  selectedSupplier: Supplier | null = null;
  supplierProducts: SupplierProduct[] = [];
  productSuppliers: SupplierProduct[] = [];
  inventorySupplierProductId: number | null = null;
  inventoryProductSuppliers: SupplierProduct[] = [];
  isLoadingInventoryProductSuppliers = false;
  inventoryProductSuppliersError = '';
  isLoadingSuppliers = false;
  isLoadingSupplierDetails = false;
  isLoadingSupplierProducts = false;
  isLoadingProductSuppliers = false;
  isSavingSupplier = false;
  isSavingSupplierLocation = false;
  isLinkingSupplierProducts = false;
  isLinkingProductSupplier = false;
  isUpdatingSupplierPrice = false;
  showSupplierEditor = false;
  showSupplierProductLink = false;
  showProductSupplierLink = false;
  editingSupplier: Supplier | null = null;
  supplierSearchTerm = '';
  supplierProductFilterTerm = '';
  supplierCityFilterTerm = '';
  supplierStockFilter: 'ALL' | 'CORRECT' | 'REORDER' = 'ALL';
  supplierProductSearchTerm = '';
  supplierLinkSearchTerm = '';
  supplierName = '';
  supplierEmail = '';
  supplierPhone = '';
  supplierContactPerson = '';
  supplierActive = true;
  supplierLocationName = '';
  supplierLinkRows: Array<{
    productId: number;
    productName: string;
    productType: StockType;
    unitPrice: number;
    supplierReference: string;
  }> = [];
  selectedProductSupplierId: number | null = null;
  productSupplierUnitPrice = 0;
  productSupplierReference = '';
  supplierPriceProductId: number | null = null;
  supplierPrice = 0;
  supplierPriceReference = '';
  private stockUpdatesSubscription: Subscription | null = null;

  constructor(
    private readonly stockService: StockService,
    private readonly supplierService: SupplierService,
    private readonly supplierOrderService: SupplierOrderService,
    private readonly requestService: RequestService,
    private readonly authService: AuthService,
    private readonly router: Router
  ) {
    this.isAdmin = this.authService.hasRole('ROLE_ADMIN');
  }

  ngOnInit(): void {
    this.loadStock();
    if (this.isAdmin) {
      this.loadServiceSubcategories();
    }
    this.stockUpdatesSubscription = this.stockService.watchStockUpdates().subscribe({
      next: () => {
        this.loadStock();
        if (this.selectedProduct) {
          this.loadMovements(this.selectedProduct.productId);
        }
        if (this.isAdmin && this.activeSection === 'SUPPLIERS') {
          this.loadSupplierOrderData();
        }
      },
      error: (error: Error) => {
        this.errorMessage = error.message || 'Se ha perdido la conexión de actualización del stock.';
      }
    });
  }

  ngOnDestroy(): void {
    this.stockUpdatesSubscription?.unsubscribe();
  }

  get filteredProducts(): StockProduct[] {
    const search = this.searchTerm.trim().toLocaleLowerCase();
    return this.products.filter((product) => {
      const matchesName = !search || product.name.toLocaleLowerCase().includes(search);
      const matchesType = this.typeFilter === 'ALL' || product.stockType === this.typeFilter;
      const matchesStatus = this.statusFilter === 'ALL' || product.status === this.statusFilter;
      const matchesAttention = !this.attentionOnly || product.status !== 'CORRECT';
      return matchesName && matchesType && matchesStatus && matchesAttention;
    });
  }

  get filteredSuppliers(): Supplier[] {
    const nameSearch = this.supplierSearchTerm.trim().toLocaleLowerCase();
    const productSearch = this.supplierProductFilterTerm.trim().toLocaleLowerCase();
    const citySearch = this.supplierCityFilterTerm.trim().toLocaleLowerCase();
    return this.suppliers.filter((supplier) => {
      const linkedProductIds = this.supplierProductIdsBySupplier.get(supplier.supplierId) ?? new Set<number>();
      const linkedProducts = this.products.filter((product) => linkedProductIds.has(product.productId));
      const matchesName = !nameSearch || supplier.name.toLocaleLowerCase().includes(nameSearch);
      const matchesProduct = !productSearch
        || linkedProducts.some((product) => product.name.toLocaleLowerCase().includes(productSearch));
      const matchesCity = !citySearch || supplier.locations.some((location) =>
        location.locationName.toLocaleLowerCase().includes(citySearch));
      const matchesStock = this.supplierStockFilter === 'ALL'
        || linkedProducts.some((product) => this.supplierStockFilter === 'CORRECT'
          ? product.status === 'CORRECT'
          : product.status !== 'CORRECT');
      return matchesName && matchesProduct && matchesCity && matchesStock;
    });
  }

  get availableSupplierProducts(): StockProduct[] {
    const linkedIds = new Set(this.supplierProducts.map((item) => item.productId));
    const search = this.supplierProductSearchTerm.trim().toLocaleLowerCase();
    return this.products.filter((product) =>
      product.active
      && !linkedIds.has(product.productId)
      && product.name.toLocaleLowerCase().includes(search));
  }

  get availableProductSuppliers(): Supplier[] {
    const linkedIds = new Set(this.productSuppliers.map((item) => item.supplierId));
    const search = this.supplierLinkSearchTerm.trim().toLocaleLowerCase();
    return (this.supplierSummary?.suppliers ?? []).filter((supplier) =>
      supplier.active
      && !linkedIds.has(supplier.supplierId)
      && supplier.name.toLocaleLowerCase().includes(search));
  }

  isSupplierProductSelected(productId: number): boolean {
    return this.supplierLinkRows.some((row) => row.productId === productId);
  }

  supplierLocationsText(locations: SupplierProduct['locations'], emptyText = 'Sin localizaciones registradas'): string {
    return locations.length
      ? locations.map((location) => location.locationName).join(', ')
      : emptyText;
  }

  formatPrice(price: number | null): string {
    return price === null
      ? '—'
      : new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' }).format(price);
  }

  clearSupplierFilters(): void {
    this.supplierSearchTerm = '';
    this.supplierProductFilterTerm = '';
    this.supplierCityFilterTerm = '';
    this.supplierStockFilter = 'ALL';
  }

  toggleInventoryProductSuppliers(product: StockProduct): void {
    if (this.inventorySupplierProductId === product.productId) {
      this.inventorySupplierProductId = null;
      this.inventoryProductSuppliers = [];
      this.inventoryProductSuppliersError = '';
      this.isLoadingInventoryProductSuppliers = false;
      return;
    }

    this.inventorySupplierProductId = product.productId;
    this.inventoryProductSuppliers = [];
    this.inventoryProductSuppliersError = '';
    this.isLoadingInventoryProductSuppliers = true;
    this.supplierService.getProductSuppliers(product.productId).subscribe({
      next: (suppliers: SupplierProduct[]) => {
        if (this.inventorySupplierProductId !== product.productId) {
          return;
        }
        this.inventoryProductSuppliers = suppliers;
        this.isLoadingInventoryProductSuppliers = false;
      },
      error: (error: HttpErrorResponse) => {
        if (this.inventorySupplierProductId !== product.productId) {
          return;
        }
        this.inventoryProductSuppliersError = this.readError(
          error,
          'No se han podido cargar los proveedores del producto.'
        );
        this.isLoadingInventoryProductSuppliers = false;
      }
    });
  }

  selectSection(section: 'INVENTORY' | 'SUPPLIERS'): void {
    this.activeSection = section;
    this.errorMessage = '';
    this.successMessage = '';
    if (section === 'SUPPLIERS') {
      this.loadSuppliers();
      if (this.isAdmin) {
        this.loadSupplierOrderData();
      }
    } else {
      this.loadStock();
    }
  }

  supplierNeedsFor(supplierId: number): SupplierNeed[] {
    return this.supplierNeeds.filter((need) =>
      need.suppliers.some((supplier) => supplier.supplierId === supplierId));
  }

  supplierNeedsAlreadyOrderedFor(supplierId: number): SupplierNeed[] {
    return this.supplierNeeds.filter((need) =>
      need.alreadyOrdered
      && need.suppliers.some((supplier) => supplier.supplierId === supplierId));
  }

  hasAvailableSupplierNeeds(supplierId: number): boolean {
    return this.supplierNeedsFor(supplierId).length > 0;
  }

  toggleSupplierOrder(supplier: Supplier): void {
    if (this.expandedSupplierId === supplier.supplierId && this.expandedSupplierPanel === 'order') {
      this.expandedSupplierId = null;
      this.expandedSupplierPanel = null;
      return;
    }
    this.expandedSupplierId = supplier.supplierId;
    this.expandedSupplierPanel = 'order';
    this.selectedSupplier = null;
    this.supplierProducts = [];
    this.showSupplierProductLink = false;
    this.selectedSupplierOrderId = null;
    this.supplierNeedsFor(supplier.supplierId).forEach((need) => {
      this.supplierOrderQuantityByProductId[need.productId] = need.suggestedQuantity;
    });
  }

  createSupplierOrder(supplierId: number): void {
    const lines = this.supplierNeedsFor(supplierId)
      .map((need) => ({
        productId: need.productId,
        quantity: this.supplierOrderQuantityByProductId[need.productId]
      }))
      .filter((line) => line.quantity !== undefined && line.quantity !== null);
    if (lines.length === 0 || lines.some((line) =>
      !Number.isInteger(line.quantity) || line.quantity <= 0)) {
      this.errorMessage = 'Indica al menos una cantidad entera positiva para un producto disponible.';
      return;
    }
    this.errorMessage = '';
    this.successMessage = '';
    this.isCreatingSupplierOrder = true;
    this.supplierOrderService.createOrder({ supplierId, lines }).subscribe({
      next: (order) => {
        this.isCreatingSupplierOrder = false;
        this.successMessage = `Pedido #${order.orderId} creado correctamente.`;
        this.loadStock();
        this.loadSupplierOrderData();
      },
      error: (error: HttpErrorResponse) => {
        this.isCreatingSupplierOrder = false;
        this.errorMessage = this.readError(
          error,
          'No se pudo crear el pedido. Comprueba si alguno de los productos ya tiene un pedido activo.'
        );
        this.loadStock();
        this.loadSupplierOrderData();
      }
    });
  }

  provisionSupplierAccount(supplierId: number): void {
    if (!this.supplierOrderUsername.trim() || this.supplierOrderPassword.length < 8) {
      this.errorMessage = 'Indica un usuario y una contraseña de al menos 8 caracteres.';
      return;
    }
    this.errorMessage = '';
    this.successMessage = '';
    this.isProvisioningSupplierAccount = true;
    this.supplierOrderService.provisionAccount(
      supplierId, this.supplierOrderUsername.trim(), this.supplierOrderPassword
    ).subscribe({
      next: () => {
        this.isProvisioningSupplierAccount = false;
        this.supplierOrderPassword = '';
        this.supplierAccountUsername = this.supplierOrderUsername.trim();
        this.successMessage = 'Acceso de proveedor guardado. Comunica la contraseña por un canal seguro.';
      },
      error: (error: HttpErrorResponse) => {
        this.isProvisioningSupplierAccount = false;
        this.errorMessage = this.readError(error, 'No se pudieron guardar las credenciales.');
      }
    });
  }

  loadSupplierAccount(supplierId: number): void {
    this.isLoadingSupplierAccount = true;
    this.supplierOrderService.getSupplierAccount(supplierId).subscribe({
      next: (account) => {
        this.supplierAccountUsername = account.username;
        this.supplierOrderUsername = account.username ?? '';
        this.isLoadingSupplierAccount = false;
      },
      error: (error: HttpErrorResponse) => {
        this.isLoadingSupplierAccount = false;
        this.errorMessage = this.readError(error, 'No se pudieron cargar las credenciales del proveedor.');
      }
    });
  }

  toggleSupplierOrderDetails(orderId: number): void {
    this.selectedSupplierOrderId = this.selectedSupplierOrderId === orderId ? null : orderId;
  }

  private loadSupplierOrderData(): void {
    this.isLoadingSupplierOrders = true;
    forkJoin({
      needs: this.supplierOrderService.getNeeds(),
      orders: this.supplierOrderService.getAdminOrders()
    }).subscribe({
      next: ({ needs, orders }) => {
        this.supplierNeeds = needs;
        this.supplierOrders = orders;
        this.supplierNeeds.forEach((need) => {
          if (!Number.isInteger(this.supplierOrderQuantityByProductId[need.productId])
            || this.supplierOrderQuantityByProductId[need.productId] <= 0) {
            this.supplierOrderQuantityByProductId[need.productId] = need.suggestedQuantity;
          }
        });
        this.isLoadingSupplierOrders = false;
      },
      error: (error: HttpErrorResponse) => {
        this.isLoadingSupplierOrders = false;
        this.errorMessage = this.readError(
          error,
          'No se pudieron cargar las necesidades y pedidos de proveedores.'
        );
      }
    });
  }

  loadStock(): void {
    this.isLoading = true;
    this.errorMessage = '';
    this.stockService.getStock().subscribe({
      next: (summary: StockSummary) => {
        this.summary = summary;
        this.products = summary.products;
        if (this.selectedProduct) {
          this.selectedProduct = this.products.find(
            (product) => product.productId === this.selectedProduct?.productId
          ) ?? null;
        }
        if (this.editingProduct) {
          this.editingProduct = this.products.find(
            (product) => product.productId === this.editingProduct?.productId
          ) ?? null;
        }
        this.isLoading = false;
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido cargar el stock.');
        this.isLoading = false;
      }
    });
  }

  startCreate(): void {
    this.editingProduct = null;
    this.adjustmentReason = '';
    this.formName = '';
    this.formType = 'CONSUMABLE';
    this.formInitialUnits = 0;
    this.formMinimumStock = 0;
    this.formDescription = '';
    this.formSubcategoryId = null;
    this.formSubcategoryIds = [];
    this.showEditor = true;
    this.errorMessage = '';
    this.successMessage = '';
  }

  editProduct(product: StockProduct): void {
    this.editingProduct = product;
    this.formName = product.name;
    this.formType = product.stockType;
    this.formInitialUnits = 0;
    this.formMinimumStock = product.minimumStock;
    this.formDescription = product.description ?? '';
    this.formSubcategoryId = product.subcategoryId;
    this.formSubcategoryIds = product.subcategoryIds?.length
      ? [...product.subcategoryIds]
      : product.subcategoryId === null ? [] : [product.subcategoryId];
    this.adjustmentWarehouseUnits = product.warehouseUnits;
    this.adjustmentReason = '';
    this.showEditor = true;
    this.errorMessage = '';
    this.successMessage = '';
  }

  saveProduct(): void {
    if (!this.formName.trim() || this.formMinimumStock < 0
      || (!this.editingProduct && this.formInitialUnits < 0)) {
      this.errorMessage = 'Revisa el nombre y las cantidades del producto.';
      return;
    }
    if (this.editingProduct && this.isAdmin
      && (!Number.isSafeInteger(this.adjustmentWarehouseUnits) || this.adjustmentWarehouseUnits < 0)) {
      this.errorMessage = 'Indica una cantidad entera de stock igual o superior a cero.';
      return;
    }
    if (this.editingProduct && this.isAdmin
      && this.adjustmentWarehouseUnits < this.editingProduct.warehouseUnits
      && !this.adjustmentReason.trim()) {
      this.errorMessage = 'Indica el motivo de la reducción de stock.';
      return;
    }
    this.isSaving = true;
    this.errorMessage = '';
    const description = this.formDescription.trim() || null;
    if (this.editingProduct) {
      const product = this.editingProduct;
      this.stockService.updateProduct(product.productId, {
        name: this.formName.trim(),
        description,
        minimumStock: this.formMinimumStock,
        subcategoryIds: this.formSubcategoryIds
      }).subscribe({
        next: () => this.saveWarehouseAdjustment(product),
        error: (error: HttpErrorResponse) => this.failSave(error)
      });
      return;
    }
    this.stockService.createProduct({
      name: this.formName.trim(),
      stockType: this.formType,
      initialUnits: this.formInitialUnits,
      minimumStock: this.formMinimumStock,
      description,
      subcategoryId: this.formSubcategoryId,
      subcategoryIds: this.formSubcategoryIds,
      idempotencyKey: crypto.randomUUID()
    }).subscribe({
      next: () => this.finishProductSave('Producto creado correctamente.'),
      error: (error: HttpErrorResponse) => this.failSave(error)
    });
  }

  closeEditor(): void {
    this.showEditor = false;
    this.editingProduct = null;
  }

  openDetails(product: StockProduct): void {
    if (this.editingProduct && this.editingProduct.productId !== product.productId) {
      this.showEditor = false;
      this.editingProduct = null;
    }
    this.selectedProduct = product;
    this.loadMovements(product.productId);
    this.loadProductSuppliers(product.productId);
  }

  closeDetails(): void {
    this.selectedProduct = null;
    this.movements = [];
    this.productSuppliers = [];
    this.showProductSupplierLink = false;
  }

  toggleSupplierOrderReceipt(order: SupplierOrder): void {
    if (!this.isAdmin || this.isReceivingSupplierOrderId !== null || order.status === 'Cancelado') {
      return;
    }
    this.isReceivingSupplierOrderId = order.orderId;
    this.errorMessage = '';
    this.successMessage = '';
    const undoReceipt = order.status === 'Recibido';
    const update$ = undoReceipt
      ? this.supplierOrderService.undoReceipt(order.orderId)
      : this.supplierOrderService.confirmReceipt(order.orderId);
    update$.subscribe({
      next: (updatedOrder) => {
        this.isReceivingSupplierOrderId = null;
        this.successMessage = undoReceipt
          ? `Se ha deshecho la recepción del pedido #${updatedOrder.orderId}.`
          : `Recepción del pedido #${updatedOrder.orderId} confirmada.`;
        this.loadStock();
        this.loadSupplierOrderData();
      },
      error: (error: HttpErrorResponse) => {
        this.isReceivingSupplierOrderId = null;
        this.errorMessage = this.readError(error, undoReceipt
          ? 'No se ha podido deshacer la recepción.'
          : 'No se ha podido confirmar la recepción.');
        this.loadStock();
        this.loadSupplierOrderData();
      }
    });
  }

  statusLabel(status: StockStatus): string {
    const labels: Record<StockStatus, string> = {
      CORRECT: 'Correcto',
      REORDER: 'Reponer',
      ORDERED: 'Pedido'
    };
    return labels[status];
  }

  typeLabel(type: StockType): string {
    return type === 'REUSABLE' ? 'Reutilizable' : 'Consumible';
  }

  movementLabel(type: string): string {
    const labels: Record<string, string> = {
      STOCK_ENTRY: 'Entrada de stock',
      ORDER_RECEIPT: 'Recepción de pedido',
      ORDER_RECEIPT_REVERSAL: 'Reversión de recepción',
      CONSUMPTION: 'Consumo / entrega',
      TO_LAUNDRY: 'Envío a lavandería',
      FROM_LAUNDRY: 'Devolución de lavandería',
      DISPOSAL: 'Desecho'
    };
    return labels[type] ?? type;
  }

  backToWorkers(): void {
    this.router.navigate(['/workers']);
  }

  goToAdmin(): void {
    if (this.isAdmin) {
      this.router.navigate(['/admin']);
    }
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  loadSuppliers(): void {
    this.isLoadingSuppliers = true;
    this.supplierProductIdsBySupplier = new Map<number, Set<number>>();
    this.supplierService.getSuppliers().subscribe({
      next: (summary: SupplierSummary) => {
        this.supplierSummary = summary;
        this.suppliers = summary.suppliers;
        if (this.selectedSupplier) {
          this.selectedSupplier = this.suppliers.find(
            (supplier) => supplier.supplierId === this.selectedSupplier?.supplierId
          ) ?? this.selectedSupplier;
        }
        if (summary.suppliers.length === 0) {
          this.isLoadingSuppliers = false;
          return;
        }
        forkJoin(summary.suppliers.map((supplier) =>
          this.supplierService.getSupplierProducts(supplier.supplierId)
        )).subscribe({
          next: (supplierProducts: SupplierProduct[][]) => {
            const productIdsBySupplier = new Map<number, Set<number>>();
            summary.suppliers.forEach((supplier, index) => {
              productIdsBySupplier.set(
                supplier.supplierId,
                new Set(supplierProducts[index].map((product) => product.productId))
              );
            });
            this.supplierProductIdsBySupplier = productIdsBySupplier;
            this.isLoadingSuppliers = false;
          },
          error: (error: HttpErrorResponse) => {
            this.errorMessage = this.readError(
              error,
              'No se han podido cargar los productos asociados a los proveedores.'
            );
            this.isLoadingSuppliers = false;
          }
        });
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se han podido cargar los proveedores.');
        this.isLoadingSuppliers = false;
      }
    });
  }

  startCreateSupplier(): void {
    this.selectedSupplier = null;
    this.supplierProducts = [];
    this.editingSupplier = null;
    this.supplierName = '';
    this.supplierEmail = '';
    this.supplierPhone = '';
    this.supplierContactPerson = '';
    this.supplierActive = true;
    this.showSupplierEditor = true;
    this.errorMessage = '';
    this.successMessage = '';
  }

  editSupplier(supplier: Supplier): void {
    this.editingSupplier = supplier;
    this.supplierName = supplier.name;
    this.supplierEmail = supplier.email ?? '';
    this.supplierPhone = supplier.phone ?? '';
    this.supplierContactPerson = supplier.contactPerson ?? '';
    this.supplierActive = supplier.active;
    this.showSupplierEditor = true;
    this.errorMessage = '';
  }

  saveSupplier(): void {
    if (!this.supplierName.trim()) {
      this.errorMessage = 'El nombre comercial es obligatorio.';
      return;
    }
    if (this.supplierEmail.trim()
      && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(this.supplierEmail.trim())) {
      this.errorMessage = 'Introduce un correo electrónico válido.';
      return;
    }
    const request: SupplierUpsertRequest = {
      name: this.supplierName.trim(),
      email: this.supplierEmail.trim() || null,
      phone: this.supplierPhone.trim() || null,
      contactPerson: this.supplierContactPerson.trim() || null,
      active: this.supplierActive
    };
    this.isSavingSupplier = true;
    this.errorMessage = '';
    const operation = this.editingSupplier
      ? this.supplierService.updateSupplier(this.editingSupplier.supplierId, request)
      : this.supplierService.createSupplier(request);
    operation.subscribe({
      next: (supplier: Supplier) => {
        this.isSavingSupplier = false;
        this.showSupplierEditor = false;
        this.successMessage = this.editingSupplier
          ? 'Proveedor actualizado correctamente.'
          : 'Proveedor registrado correctamente.';
        this.editingSupplier = null;
        this.loadSuppliers();
        if (supplier.supplierId) {
          this.openSupplier(supplier);
        }
      },
      error: (error: HttpErrorResponse) => {
        this.isSavingSupplier = false;
        this.errorMessage = this.readError(error, 'No se ha podido guardar el proveedor.');
      }
    });
  }

  closeSupplierEditor(): void {
    this.showSupplierEditor = false;
    this.editingSupplier = null;
  }

  openSupplier(supplier: Supplier): void {
    if (this.expandedSupplierId === supplier.supplierId && this.expandedSupplierPanel === 'details') {
      this.closeSupplierDetails();
      return;
    }
    this.expandedSupplierId = supplier.supplierId;
    this.expandedSupplierPanel = 'details';
    this.selectedSupplierOrderId = null;
    this.selectedSupplier = supplier;
    this.showSupplierProductLink = false;
    this.errorMessage = '';
    this.loadSupplierDetails(supplier.supplierId);
    this.supplierOrderUsername = '';
    this.supplierOrderPassword = '';
    this.supplierAccountUsername = null;
    if (this.isAdmin) {
      this.loadSupplierAccount(supplier.supplierId);
    }
  }

  loadSupplierDetails(supplierId: number): void {
    this.isLoadingSupplierDetails = true;
    this.supplierService.getSupplier(supplierId).subscribe({
      next: (supplier: Supplier) => {
        this.selectedSupplier = supplier;
        this.isLoadingSupplierDetails = false;
      },
      error: (error: HttpErrorResponse) => {
        this.isLoadingSupplierDetails = false;
        this.errorMessage = this.readError(error, 'No se ha podido cargar la ficha del proveedor.');
      }
    });
    this.supplierService.getSupplierProducts(supplierId).subscribe({
      next: (products: SupplierProduct[]) => {
        this.supplierProducts = products;
        this.isLoadingSupplierProducts = false;
      },
      error: (error: HttpErrorResponse) => {
        this.isLoadingSupplierProducts = false;
        this.errorMessage = this.readError(error, 'No se han podido cargar los productos del proveedor.');
      }
    });
    this.isLoadingSupplierProducts = true;
  }

  closeSupplierDetails(): void {
    if (this.expandedSupplierPanel === 'details') {
      this.expandedSupplierId = null;
      this.expandedSupplierPanel = null;
    }
    this.selectedSupplier = null;
    this.supplierProducts = [];
    this.showSupplierProductLink = false;
    this.supplierOrderPassword = '';
  }

  addSupplierLocation(): void {
    if (!this.selectedSupplier || !this.supplierLocationName.trim()) {
      this.errorMessage = 'Escribe una localización antes de añadirla.';
      return;
    }
    this.isSavingSupplierLocation = true;
    this.supplierService.addLocation(this.selectedSupplier.supplierId, this.supplierLocationName.trim())
      .subscribe({
        next: () => {
          this.supplierLocationName = '';
          this.isSavingSupplierLocation = false;
          this.successMessage = 'Localización añadida correctamente.';
          this.refreshSupplierDetails();
        },
        error: (error: HttpErrorResponse) => {
          this.isSavingSupplierLocation = false;
          this.errorMessage = this.readError(error, 'No se ha podido añadir la localización.');
        }
      });
  }

  removeSupplierLocation(locationId: number, locationName: string): void {
    if (!this.selectedSupplier || !window.confirm(`¿Eliminar la localización «${locationName}»?`)) {
      return;
    }
    this.supplierService.removeLocation(this.selectedSupplier.supplierId, locationId).subscribe({
      next: () => {
        this.successMessage = 'Localización eliminada correctamente.';
        this.refreshSupplierDetails();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido eliminar la localización.');
      }
    });
  }

  openSupplierProductLink(): void {
    if (!this.selectedSupplier || !this.isAdmin) {
      return;
    }
    this.supplierProductSearchTerm = '';
    this.supplierLinkRows = [];
    this.showSupplierProductLink = true;
  }

  toggleSupplierProduct(product: StockProduct, selected: boolean): void {
    const existingIndex = this.supplierLinkRows.findIndex((row) => row.productId === product.productId);
    if (selected && existingIndex < 0) {
      this.supplierLinkRows = [...this.supplierLinkRows, {
        productId: product.productId,
        productName: product.name,
        productType: product.stockType,
        unitPrice: 0,
        supplierReference: ''
      }];
    } else if (!selected && existingIndex >= 0) {
      this.supplierLinkRows = this.supplierLinkRows.filter((row) => row.productId !== product.productId);
    }
  }

  handleSupplierProductToggle(product: StockProduct, event: Event): void {
    const target = event.target;
    if (target instanceof HTMLInputElement) {
      this.toggleSupplierProduct(product, target.checked);
    }
  }

  saveSupplierProductLinks(): void {
    if (!this.selectedSupplier || this.supplierLinkRows.length === 0) {
      this.errorMessage = 'Selecciona al menos un producto.';
      return;
    }
    if (this.supplierLinkRows.some((row) => !Number.isFinite(row.unitPrice) || row.unitPrice < 0)) {
      this.errorMessage = 'Los precios deben ser números iguales o superiores a cero.';
      return;
    }
    const links: SupplierProductLink[] = this.supplierLinkRows.map((row) => ({
      productId: row.productId,
      unitPrice: row.unitPrice,
      supplierReference: row.supplierReference.trim() || null
    }));
    this.isLinkingSupplierProducts = true;
    this.supplierService.linkProducts(this.selectedSupplier.supplierId, links).subscribe({
      next: (products: SupplierProduct[]) => {
        this.supplierProducts = products;
        this.isLinkingSupplierProducts = false;
        this.showSupplierProductLink = false;
        this.successMessage = 'Productos vinculados correctamente.';
        this.loadSuppliers();
      },
      error: (error: HttpErrorResponse) => {
        this.isLinkingSupplierProducts = false;
        this.errorMessage = this.readError(error, 'No se han podido vincular los productos.');
      }
    });
  }

  unlinkSupplierProduct(product: SupplierProduct): void {
    if (!this.selectedSupplier
      || !window.confirm(`¿Desvincular «${product.productName}» de este proveedor?`)) {
      return;
    }
    this.supplierService.unlinkProductFromSupplier(this.selectedSupplier.supplierId, product.productId)
      .subscribe({
        next: () => {
          this.successMessage = 'Producto desvinculado correctamente.';
          this.refreshSupplierDetails();
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage = this.readError(error, 'No se ha podido desvincular el producto.');
        }
      });
  }

  startEditSupplierPrice(product: SupplierProduct): void {
    this.supplierPriceProductId = product.productId;
    this.supplierPrice = product.unitPrice ?? 0;
    this.supplierPriceReference = product.supplierReference ?? '';
  }

  saveSupplierPrice(product: SupplierProduct): void {
    if (!this.selectedSupplier || !Number.isFinite(this.supplierPrice) || this.supplierPrice < 0) {
      this.errorMessage = 'El precio unitario debe ser un número igual o superior a cero.';
      return;
    }
    const request: SupplierProductUpdate = {
      unitPrice: this.supplierPrice,
      supplierReference: this.supplierPriceReference.trim() || null
    };
    this.isUpdatingSupplierPrice = true;
    this.supplierService.updateProductLink(
      this.selectedSupplier.supplierId,
      product.productId,
      request
    ).subscribe({
      next: () => {
        this.isUpdatingSupplierPrice = false;
        this.supplierPriceProductId = null;
        this.successMessage = 'Último precio de compra actualizado.';
        this.refreshSupplierDetails();
      },
      error: (error: HttpErrorResponse) => {
        this.isUpdatingSupplierPrice = false;
        this.errorMessage = this.readError(error, 'No se ha podido actualizar el precio.');
      }
    });
  }

  openProductSupplierLink(): void {
    if (!this.selectedProduct || !this.isAdmin) {
      return;
    }
    if (!this.supplierSummary) {
      this.supplierService.getSuppliers().subscribe({
        next: (summary: SupplierSummary) => {
          this.supplierSummary = summary;
          this.suppliers = summary.suppliers;
          this.supplierLinkSearchTerm = '';
          this.selectedProductSupplierId = null;
          this.productSupplierUnitPrice = 0;
          this.productSupplierReference = '';
          this.showProductSupplierLink = true;
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage = this.readError(error, 'No se han podido cargar los proveedores.');
        }
      });
      return;
    }
    this.showProductSupplierLink = true;
    this.supplierLinkSearchTerm = '';
    this.selectedProductSupplierId = null;
    this.productSupplierUnitPrice = 0;
    this.productSupplierReference = '';
    this.selectedProductSupplierId = null;
    this.productSupplierUnitPrice = 0;
    this.productSupplierReference = '';
  }

  linkSupplierToProduct(): void {
    if (!this.selectedProduct || !this.selectedProductSupplierId
      || !Number.isFinite(this.productSupplierUnitPrice) || this.productSupplierUnitPrice < 0) {
      this.errorMessage = 'Selecciona un proveedor e indica un precio igual o superior a cero.';
      return;
    }
    const request: ProductSupplierLink = {
      supplierId: this.selectedProductSupplierId,
      unitPrice: this.productSupplierUnitPrice,
      supplierReference: this.productSupplierReference.trim() || null
    };
    const productId = this.selectedProduct.productId;
    this.isLinkingProductSupplier = true;
    this.supplierService.linkSupplier(productId, request).subscribe({
      next: () => {
        this.isLinkingProductSupplier = false;
        this.showProductSupplierLink = false;
        this.successMessage = 'Proveedor vinculado correctamente.';
        this.loadProductSuppliers(productId);
        this.loadSuppliers();
      },
      error: (error: HttpErrorResponse) => {
        this.isLinkingProductSupplier = false;
        this.errorMessage = this.readError(error, 'No se ha podido vincular el proveedor.');
      }
    });
  }

  unlinkProductSupplier(supplier: SupplierProduct): void {
    if (!this.selectedProduct
      || !window.confirm(`¿Desvincular «${supplier.supplierName}» de este producto?`)) {
      return;
    }
    const productId = this.selectedProduct.productId;
    this.supplierService.unlinkSupplierFromProduct(productId, supplier.supplierId)
      .subscribe({
        next: () => {
          this.successMessage = 'Proveedor desvinculado correctamente.';
          this.loadProductSuppliers(productId);
          this.loadSuppliers();
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage = this.readError(error, 'No se ha podido desvincular el proveedor.');
        }
      });
  }

  openSupplierFromProduct(supplierId: number): void {
    this.selectSection('SUPPLIERS');
    this.supplierService.getSupplier(supplierId).subscribe({
      next: (supplier: Supplier) => {
        this.openSupplier(supplier);
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido cargar la ficha del proveedor.');
      }
    });
  }

  cancelProductSupplierLink(): void {
    this.showProductSupplierLink = false;
    this.selectedProductSupplierId = null;
  }

  cancelSupplierProductLink(): void {
    this.showSupplierProductLink = false;
    this.supplierLinkRows = [];
  }

  private loadProductSuppliers(productId: number): void {
    this.isLoadingProductSuppliers = true;
    this.supplierService.getProductSuppliers(productId).subscribe({
      next: (suppliers: SupplierProduct[]) => {
        this.productSuppliers = suppliers;
        this.isLoadingProductSuppliers = false;
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se han podido cargar los proveedores del producto.');
        this.isLoadingProductSuppliers = false;
      }
    });
  }

  private refreshSupplierDetails(): void {
    if (this.selectedSupplier) {
      this.loadSupplierDetails(this.selectedSupplier.supplierId);
      this.loadSuppliers();
    }
  }

  private loadServiceSubcategories(): void {
    this.requestService.getCategories('SERVICE').subscribe({
      next: (categories: RequestCategory[]) => {
        this.subcategories = categories.flatMap((category) => category.subcategories);
      },
      error: () => {
        this.subcategoryError = 'No se han podido cargar las subcategorías de servicio.';
      }
    });
  }

  private loadMovements(productId: number): void {
    this.stockService.getMovements(productId).subscribe({
      next: (movements: StockMovement[]) => this.movements = movements,
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido cargar el historial.');
      }
    });
  }

  private finishProductSave(message: string): void {
    this.isSaving = false;
    this.showEditor = false;
    this.editingProduct = null;
    this.successMessage = message;
    this.loadStock();
  }

  private saveWarehouseAdjustment(product: StockProduct): void {
    const difference = this.isAdmin
      ? this.adjustmentWarehouseUnits - product.warehouseUnits
      : 0;
    if (difference === 0) {
      this.finishProductSave('Producto actualizado correctamente.');
      return;
    }

    this.isAdjustingStock = true;
    this.stockService.createMovement(product.productId, {
      movementType: difference > 0 ? 'STOCK_ENTRY' : 'DISPOSAL',
      quantity: Math.abs(difference),
      sourceState: difference > 0 ? null : 'WAREHOUSE',
      reason: difference > 0 ? null : this.adjustmentReason.trim(),
      idempotencyKey: crypto.randomUUID(),
      serviceRequestId: null
    }).subscribe({
      next: () => {
        this.isAdjustingStock = false;
        this.loadMovements(product.productId);
        this.finishProductSave('Producto y stock del almacén actualizados correctamente.');
      },
      error: (error: HttpErrorResponse) => {
        this.isAdjustingStock = false;
        this.isSaving = false;
        this.errorMessage = this.readError(error, 'No se ha podido actualizar el stock del almacén.');
      }
    });
  }

  private failSave(error: HttpErrorResponse): void {
    this.isSaving = false;
    this.errorMessage = this.readError(error, 'No se ha podido guardar el producto.');
  }

  private readError(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}
