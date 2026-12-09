import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';
import { StockProduct } from './stock.service';

export interface SupplierLocation {
  locationId: number;
  locationName: string;
}

export interface Supplier {
  supplierId: number;
  name: string;
  email: string | null;
  phone: string | null;
  contactPerson: string | null;
  active: boolean;
  locations: SupplierLocation[];
  productCount: number;
}

export interface SupplierSummary {
  suppliers: Supplier[];
  totalSuppliers: number;
  totalLinkedProducts: number;
  totalRelationships: number;
}

export interface SupplierProduct {
  productId: number;
  productName: string;
  productType: StockProduct['stockType'];
  supplierId: number;
  supplierName: string;
  contactPerson: string | null;
  email: string | null;
  phone: string | null;
  locations: SupplierLocation[];
  unitPrice: number | null;
  supplierReference: string | null;
  active: boolean;
}

export interface SupplierUpsertRequest {
  name: string;
  email: string | null;
  phone: string | null;
  contactPerson: string | null;
  active: boolean;
}

export interface SupplierProductLink {
  productId: number;
  unitPrice: number;
  supplierReference: string | null;
}

export interface SupplierProductUpdate {
  unitPrice: number;
  supplierReference: string | null;
}

export interface ProductSupplierLink {
  supplierId: number;
  unitPrice: number;
  supplierReference: string | null;
}

@Injectable({ providedIn: 'root' })
export class SupplierService {
  constructor(private readonly http: HttpClient, private readonly authService: AuthService) {}

  getSuppliers(): Observable<SupplierSummary> {
    return this.http.get<SupplierSummary>('/api/suppliers', { headers: this.headers() });
  }

  getSupplier(supplierId: number): Observable<Supplier> {
    return this.http.get<Supplier>(`/api/suppliers/${supplierId}`, { headers: this.headers() });
  }

  createSupplier(request: SupplierUpsertRequest): Observable<Supplier> {
    return this.http.post<Supplier>('/api/suppliers', request, { headers: this.headers() });
  }

  updateSupplier(supplierId: number, request: SupplierUpsertRequest): Observable<Supplier> {
    return this.http.put<Supplier>(`/api/suppliers/${supplierId}`, request, { headers: this.headers() });
  }

  addLocation(supplierId: number, locationName: string): Observable<SupplierLocation> {
    return this.http.post<SupplierLocation>(`/api/suppliers/${supplierId}/locations`, { locationName }, {
      headers: this.headers()
    });
  }

  removeLocation(supplierId: number, locationId: number): Observable<void> {
    return this.http.delete<void>(`/api/suppliers/${supplierId}/locations/${locationId}`, {
      headers: this.headers()
    });
  }

  getSupplierProducts(supplierId: number): Observable<SupplierProduct[]> {
    return this.http.get<SupplierProduct[]>(`/api/suppliers/${supplierId}/products`, {
      headers: this.headers()
    });
  }

  linkProducts(supplierId: number, products: SupplierProductLink[]): Observable<SupplierProduct[]> {
    return this.http.post<SupplierProduct[]>(`/api/suppliers/${supplierId}/products`, { products }, {
      headers: this.headers()
    });
  }

  updateProductLink(
    supplierId: number,
    productId: number,
    request: SupplierProductUpdate
  ): Observable<SupplierProduct> {
    return this.http.put<SupplierProduct>(
      `/api/suppliers/${supplierId}/products/${productId}`,
      request,
      { headers: this.headers() }
    );
  }

  getProductSuppliers(productId: number): Observable<SupplierProduct[]> {
    return this.http.get<SupplierProduct[]>(`/api/stock/${productId}/suppliers`, {
      headers: this.headers()
    });
  }

  linkSupplier(productId: number, request: ProductSupplierLink): Observable<SupplierProduct> {
    return this.http.post<SupplierProduct>(`/api/stock/${productId}/suppliers`, request, {
      headers: this.headers()
    });
  }

  unlinkSupplierFromProduct(productId: number, supplierId: number): Observable<void> {
    return this.http.delete<void>(`/api/stock/${productId}/suppliers/${supplierId}`, {
      headers: this.headers()
    });
  }

  unlinkProductFromSupplier(supplierId: number, productId: number): Observable<void> {
    return this.http.delete<void>(`/api/suppliers/${supplierId}/products/${productId}`, {
      headers: this.headers()
    });
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: this.authService.getAuthHeader() });
  }
}
