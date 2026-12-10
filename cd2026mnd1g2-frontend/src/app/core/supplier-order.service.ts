import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';

export const SUPPLIER_ORDER_STATUSES: readonly string[] = [
  'Pendiente', 'Aceptado', 'Enviado', 'Recibido', 'Cancelado'
];

export function isTerminalSupplierOrderStatus(status: string): boolean {
  return status === 'Recibido' || status === 'Cancelado';
}

export function supplierOrderStatusClass(status: string): string {
  switch (status) {
    case 'Pendiente': return 'status-pending';
    case 'Aceptado': return 'status-accepted';
    case 'Enviado': return 'status-sent';
    case 'Recibido': return 'status-received';
    case 'Cancelado': return 'status-cancelled';
    default: return 'status-unknown';
  }
}

export interface SupplierOrderLine {
  productId: number;
  productName: string;
  quantity: number;
}

export interface SupplierAccount {
  supplierId: number;
  username: string | null;
  accountConfigured: boolean;
}

export interface SupplierOrder {
  orderId: number;
  supplierId: number;
  supplierName: string;
  status: string;
  creationDate: string;
  deliveryDate: string | null;
  receivedAt: string | null;
  lines: SupplierOrderLine[];
}

export interface SupplierNeed {
  productId: number;
  productName: string;
  currentStock: number;
  minimumStock: number;
  suggestedQuantity: number;
  alreadyOrdered: boolean;
  suppliers: { supplierId: number; supplierName: string }[];
}

export interface SupplierOrderCreate {
  supplierId: number;
  lines: { productId: number; quantity: number }[];
}

export interface SupplierOrderUpdate {
  status: string;
  deliveryDate: string | null;
}

@Injectable({ providedIn: 'root' })
export class SupplierOrderService {
  constructor(private readonly http: HttpClient, private readonly authService: AuthService) {}

  getNeeds(): Observable<SupplierNeed[]> {
    return this.http.get<SupplierNeed[]>('/api/supplier-orders/needs', { headers: this.headers() });
  }

  getAdminOrders(): Observable<SupplierOrder[]> {
    return this.http.get<SupplierOrder[]>('/api/supplier-orders', { headers: this.headers() });
  }

  getProviderOrders(): Observable<SupplierOrder[]> {
    return this.http.get<SupplierOrder[]>('/api/provider/orders', { headers: this.headers() });
  }

  createOrder(request: SupplierOrderCreate): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>('/api/supplier-orders', request, { headers: this.headers() });
  }

  updateAdminOrder(orderId: number, request: SupplierOrderUpdate): Observable<SupplierOrder> {
    return this.http.patch<SupplierOrder>(`/api/supplier-orders/${orderId}`, request, {
      headers: this.headers()
    });
  }

  confirmReceipt(orderId: number): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>(
      `/api/supplier-orders/${orderId}/receive`, null, { headers: this.headers() }
    );
  }

  undoReceipt(orderId: number): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>(
      `/api/supplier-orders/${orderId}/undo-receipt`, null, { headers: this.headers() }
    );
  }

  updateProviderOrder(orderId: number, request: SupplierOrderUpdate): Observable<SupplierOrder> {
    return this.http.patch<SupplierOrder>(`/api/provider/orders/${orderId}`, request, {
      headers: this.headers()
    });
  }

  provisionAccount(supplierId: number, username: string, password: string): Observable<void> {
    return this.http.put<void>(`/api/suppliers/${supplierId}/account`, { username, password }, {
      headers: this.headers()
    });
  }

  getSupplierAccount(supplierId: number): Observable<SupplierAccount> {
    return this.http.get<SupplierAccount>(`/api/suppliers/${supplierId}/account`, {
      headers: this.headers()
    });
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: this.authService.getAuthHeader() });
  }
}
