import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';

export type StockType = 'CONSUMABLE' | 'REUSABLE';
export type StockStatus = 'CORRECT' | 'REORDER' | 'ORDERED';
export type StockMovementType =
  | 'STOCK_ENTRY'
  | 'CONSUMPTION'
  | 'TO_LAUNDRY'
  | 'FROM_LAUNDRY'
  | 'DISPOSAL'
  | 'DELIVERY_TO_CABIN'
  | 'COLLECTION_TO_LAUNDRY'
  | 'COLLECTION_TO_DISPOSAL'
  | 'ORDER_RECEIPT'
  | 'ORDER_RECEIPT_REVERSAL';
export type StockSourceState = 'WAREHOUSE' | 'LAUNDRY';

export interface StockProduct {
  productId: number;
  name: string;
  description: string | null;
  stockType: StockType;
  uds: number;
  pendingOrderUnits: number;
  warehouseUnits: number;
  laundryUnits: number;
  minimumStock: number;
  status: StockStatus;
  subcategoryId: number | null;
  subcategoryName: string | null;
  subcategoryIds: number[];
  laundryPendingUnits: number;
  laundryWashingUnits: number;
  laundryCleanUnits: number;
  inUseUnits: number;
  active: boolean;
}

export interface StockSummary {
  products: StockProduct[];
  differentProducts: number;
  correctProducts: number;
  reorderProducts: number;
  orderedProducts: number;
}

export interface StockCreateRequest {
  name: string;
  stockType: StockType;
  initialUnits: number;
  minimumStock: number;
  description: string | null;
  subcategoryId: number | null;
  subcategoryIds: number[];
  idempotencyKey: string;
}

export interface StockUpdateRequest {
  name: string;
  description: string | null;
  minimumStock: number;
  subcategoryIds: number[];
}

export interface StockMovementCreateRequest {
  movementType: StockMovementType;
  quantity: number;
  sourceState: StockSourceState | null;
  reason: string | null;
  idempotencyKey: string;
  serviceRequestId: number | null;
}

export interface StockMovement {
  movementId: number;
  productId: number;
  productName: string;
  movementType: string;
  quantity: number;
  sourceState: StockSourceState | null;
  reason: string | null;
  createdAt: string;
  actorUsername: string;
  workerId: number | null;
  serviceRequestId: number | null;
  supplierOrderId: number | null;
  previousWarehouse: number;
  previousLaundry: number;
  previousTotal: number;
  nextWarehouse: number;
  nextLaundry: number;
  nextTotal: number;
}

@Injectable({ providedIn: 'root' })
export class StockService {
  constructor(private readonly http: HttpClient, private readonly authService: AuthService) {}

  getStock(): Observable<StockSummary> {
    return this.http.get<StockSummary>('/api/stock', { headers: this.headers() });
  }

  createProduct(request: StockCreateRequest): Observable<StockProduct> {
    return this.http.post<StockProduct>('/api/stock', request, { headers: this.headers() });
  }

  updateProduct(productId: number, request: StockUpdateRequest): Observable<StockProduct> {
    return this.http.put<StockProduct>(`/api/stock/${productId}`, request, { headers: this.headers() });
  }

  moveLaundry(productId: number, fromState: 'PENDING' | 'WASHING' | 'CLEAN',
               toState: 'WASHING' | 'CLEAN' | 'WAREHOUSE', quantity: number): Observable<StockProduct> {
    return this.http.post<StockProduct>('/api/stock/laundry/move', {
      productId,
      fromState,
      toState,
      quantity,
      idempotencyKey: crypto.randomUUID(),
      reason: null
    }, { headers: this.headers() });
  }

  getMovements(productId: number): Observable<StockMovement[]> {
    return this.http.get<StockMovement[]>(`/api/stock/${productId}/movements`, {
      headers: this.headers()
    });
  }

  createMovement(
    productId: number,
    request: StockMovementCreateRequest,
    workerId?: number
  ): Observable<StockMovement> {
    const workerQuery = workerId === undefined ? '' : `?workerId=${workerId}`;
    return this.http.post<StockMovement>(`/api/stock/${productId}/movements${workerQuery}`, request, {
      headers: this.headers()
    });
  }

  watchStockUpdates(): Observable<number> {
    return new Observable<number>((subscriber) => {
      const controller = new AbortController();
      const readEvents = async (): Promise<void> => {
        try {
          const response = await fetch('/api/stock/events', {
            headers: { Authorization: this.authService.getAuthHeader() },
            signal: controller.signal
          });
          if (!response.ok) {
            throw new Error(`El flujo de stock respondió con HTTP ${response.status}.`);
          }
          if (!response.body) {
            throw new Error('El navegador no permite recibir eventos de stock.');
          }

          const reader = response.body.getReader();
          const decoder = new TextDecoder();
          let buffer = '';
          while (!controller.signal.aborted) {
            const chunk = await reader.read();
            if (chunk.done) {
              throw new Error('El flujo de eventos de stock se ha cerrado.');
            }
            buffer += decoder.decode(chunk.value, { stream: true }).replace(/\r\n/g, '\n');
            let boundary = buffer.indexOf('\n\n');
            while (boundary >= 0) {
              this.emitStockEvent(buffer.slice(0, boundary), subscriber);
              buffer = buffer.slice(boundary + 2);
              boundary = buffer.indexOf('\n\n');
            }
          }
        } catch (error: unknown) {
          if (!controller.signal.aborted) {
            subscriber.error(error instanceof Error ? error : new Error('Error al recibir eventos de stock.'));
          }
        }
      };

      void readEvents();
      return () => controller.abort();
    });
  }

  private emitStockEvent(eventText: string, subscriber: import('rxjs').Subscriber<number>): void {
    let eventName = '';
    const dataLines: string[] = [];
    for (const line of eventText.split('\n')) {
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim();
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trim());
      }
    }
    if (eventName !== 'stock-updated') {
      return;
    }
    const productId = Number(dataLines.join('\n'));
    if (!Number.isSafeInteger(productId) || productId <= 0) {
      subscriber.error(new Error('El evento de stock recibido no contiene un producto válido.'));
      return;
    }
    subscriber.next(productId);
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: this.authService.getAuthHeader() });
  }
}
