import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';

export interface RequestSubcategory {
  subcategoryId: number;
  categoryId: number;
  name: string;
  description: string;
  icon: string;
  active: boolean;
}

export interface RequestCategory {
  categoryId: number;
  name: string;
  type: 'INCIDENT' | 'SERVICE';
  description: string;
  icon: string;
  active: boolean;
  subcategories: RequestSubcategory[];
}

export interface ServiceRequest {
  serviceRequestId: number;
  cabinNumber: number;
  category: RequestCategory;
  subcategory: RequestSubcategory;
  quantity: number | null;
  preferredDelivery: string | null;
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'PARTIAL' | 'CANNOT_COMPLETE' | 'RESOLVED' | 'CANCELLED';
  createdAt: string;
  updatedAt: string;
  statusHistory: { previousStatus: string | null; newStatus: string; changedAt: string }[];
}

export interface ServiceRequestCreate {
  categoryId: number;
  subcategoryId: number;
  quantity: number | null;
  preferredDelivery: string | null;
  cabinNumber: number | null;
  description: string | null;
}

export type WorkerDepartment = 'HOUSEKEEPING' | 'MANTENIMIENTO';

export interface WorkerRequest {
  serviceRequestId: number;
  cabinNumber: number;
  itemName: string;
  subcategoryId: number;
  quantity: number | null;
  deliveredQuantity: number | null;
  priority: string;
  attemptCount: number;
  cannotCompleteReason: string | null;
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'PARTIAL' | 'CANNOT_COMPLETE' | 'RESOLVED' | 'CANCELLED';
  products: WorkerTaskProduct[];
}

export interface WorkerTaskProduct {
  productId: number;
  name: string;
  stockType: 'CONSUMABLE' | 'REUSABLE';
  quantity: number;
}

export interface Worker {
  workerId: number;
  username: string;
  department: WorkerDepartment;
  active: boolean;
}

export interface AdminRequest {
  serviceRequestId: number;
  cabinNumber: number;
  categoryName: string;
  categoryType: 'INCIDENT' | 'SERVICE';
  itemName: string;
  description: string;
  quantity: number | null;
  preferredDelivery: string | null;
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'PARTIAL' | 'CANNOT_COMPLETE' | 'RESOLVED' | 'CANCELLED';
  createdAt: string;
  updatedAt: string;
  workerId: number | null;
  workerName: string | null;
  priority: string;
  automaticPriority: string;
  priorityManuallyChanged: boolean;
  attemptCount: number;
  deliveredQuantity: number | null;
}

export interface AdminRequestFilters {
  startDate?: string;
  endDate?: string;
  cabinNumber?: number;
  categoryId?: number;
  subcategoryId?: number;
  assigned?: boolean;
}

export interface TaskProductDestination {
  productId: number;
  deliveredQuantity: number;
  collectedQuantity: number;
  laundryQuantity: number;
  disposalQuantity: number;
}

export interface TaskResolution {
  deliveredQuantity: number | null;
  collectedQuantity: number | null;
  products: TaskProductDestination[];
  idempotencyKey: string;
}

export interface Cabin {
  cabinId: number;
  cabinNumber: number;
  pendingRequestCount: number;
  latestRequestAt: string | null;
  activeStayToken: string | null;
  hasActiveStay: boolean;
  active: boolean;
}

export interface CabinStay {
  stayId: number;
  cabinId: number;
  cabinNumber: number;
  accessToken: string;
  startedAt: string;
}

@Injectable({ providedIn: 'root' })
export class RequestService {
  constructor(private readonly http: HttpClient, private readonly authService: AuthService) {}

  getCategories(type: 'INCIDENT' | 'SERVICE'): Observable<RequestCategory[]> {
    return this.http.get<RequestCategory[]>(`/api/categories?type=${type}`, { headers: this.headers() });
  }

  create(request: ServiceRequestCreate): Observable<ServiceRequest> {
    return this.http.post<ServiceRequest>('/api/requests', request, { headers: this.headers() });
  }

  reportIncident(request: ServiceRequestCreate): Observable<ServiceRequest> {
    return this.http.post<ServiceRequest>('/api/incidents', request, { headers: this.headers() });
  }

  getRequests(): Observable<ServiceRequest[]> {
    return this.http.get<ServiceRequest[]>('/api/requests', { headers: this.headers() });
  }

  getRequest(id: number): Observable<ServiceRequest> {
    return this.http.get<ServiceRequest>(`/api/requests/${id}`, { headers: this.headers() });
  }

  getWorkers(): Observable<Worker[]> {
    return this.http.get<Worker[]>('/api/workers', { headers: this.headers() });
  }

  createWorker(name: string, password: string, department: WorkerDepartment): Observable<Worker> {
    return this.http.post<Worker>('/api/workers', { name, password, department }, { headers: this.headers() });
  }

  updateWorker(workerId: number, request: {
    name: string;
    password: string | null;
    department: WorkerDepartment;
    active: boolean;
  }): Observable<Worker> {
    return this.http.put<Worker>(`/api/workers/${workerId}`, request, { headers: this.headers() });
  }

  deactivateWorker(workerId: number): Observable<Worker> {
    return this.http.post<Worker>(`/api/workers/${workerId}/deactivate`, {}, { headers: this.headers() });
  }

  activateWorker(workerId: number): Observable<Worker> {
    return this.http.post<Worker>(`/api/workers/${workerId}/activate`, {}, { headers: this.headers() });
  }

  deleteWorker(workerId: number): Observable<void> {
    return this.http.delete<void>(`/api/workers/${workerId}`, { headers: this.headers() });
  }

  getCurrentWorker(): Observable<Worker> {
    return this.http.get<Worker>('/api/workers/me', { headers: this.headers() });
  }

  getAssignedWorkerRequests(department: WorkerDepartment, workerId?: number): Observable<WorkerRequest[]> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.get<WorkerRequest[]>(
      `/api/worker-requests/assigned?department=${department}${workerQuery}`,
      { headers: this.headers() });
  }

  getResolvedWorkerRequests(department: WorkerDepartment, workerId?: number): Observable<WorkerRequest[]> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.get<WorkerRequest[]>(
      `/api/worker-requests/resolved?department=${department}${workerQuery}`,
      { headers: this.headers() });
  }

  getAdminRequests(filters: AdminRequestFilters = {}): Observable<AdminRequest[]> {
    let params = new HttpParams();
    if (filters.startDate) params = params.set('startDate', filters.startDate);
    if (filters.endDate) params = params.set('endDate', filters.endDate);
    if (filters.cabinNumber !== undefined) params = params.set('cabinNumber', filters.cabinNumber);
    if (filters.categoryId !== undefined) params = params.set('categoryId', filters.categoryId);
    if (filters.subcategoryId !== undefined) params = params.set('subcategoryId', filters.subcategoryId);
    if (filters.assigned !== undefined) params = params.set('assigned', filters.assigned);
    return this.http.get<AdminRequest[]>('/api/admin/requests', {
      headers: this.headers(),
      params
    });
  }

  getCabins(): Observable<Cabin[]> {
    return this.http.get<Cabin[]>('/api/admin/cabins', { headers: this.headers() });
  }

  createCabin(cabinNumber: number): Observable<Cabin> {
    return this.http.post<Cabin>('/api/admin/cabins', { cabinNumber }, { headers: this.headers() });
  }

  updateCabin(cabinId: number, cabinNumber: number): Observable<Cabin> {
    return this.http.put<Cabin>(`/api/admin/cabins/${cabinId}`, { cabinNumber }, { headers: this.headers() });
  }

  deactivateCabin(cabinId: number): Observable<void> {
    return this.http.post<void>(`/api/admin/cabins/${cabinId}/deactivate`, {}, {
      headers: this.headers()
    });
  }

  activateCabin(cabinId: number): Observable<Cabin> {
    return this.http.post<Cabin>(`/api/admin/cabins/${cabinId}/activate`, {}, {
      headers: this.headers()
    });
  }

  deleteCabin(cabinId: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/cabins/${cabinId}`, { headers: this.headers() });
  }

  startCabinStay(cabinId: number): Observable<CabinStay> {
    return this.http.post<CabinStay>(`/api/admin/cabins/${cabinId}/stays`, {}, { headers: this.headers() });
  }

  endCabinStay(cabinId: number): Observable<void> {
    return this.http.post<void>(`/api/admin/cabins/${cabinId}/stays/end`, {}, { headers: this.headers() });
  }

  getPublicCabin(token: string): Observable<{ cabinNumber: number }> {
    return this.http.get<{ cabinNumber: number }>(`/api/public/cabins/${encodeURIComponent(token)}`);
  }

  getPublicCategories(token: string, type: 'INCIDENT' | 'SERVICE'): Observable<RequestCategory[]> {
    return this.http.get<RequestCategory[]>(
      `/api/public/cabins/${encodeURIComponent(token)}/categories?type=${type}`);
  }

  createPublicRequest(token: string, request: ServiceRequestCreate): Observable<ServiceRequest> {
    return this.http.post<ServiceRequest>(
      `/api/public/cabins/${encodeURIComponent(token)}/requests`, request);
  }

  getPublicRequests(token: string): Observable<ServiceRequest[]> {
    return this.http.get<ServiceRequest[]>(`/api/public/cabins/${encodeURIComponent(token)}/requests`);
  }

  getPublicRequest(token: string, requestId: number): Observable<ServiceRequest> {
    return this.http.get<ServiceRequest>(
      `/api/public/cabins/${encodeURIComponent(token)}/requests/${requestId}`);
  }

  cancelPublicRequest(token: string, requestId: number): Observable<ServiceRequest> {
    return this.http.post<ServiceRequest>(
      `/api/public/cabins/${encodeURIComponent(token)}/requests/${requestId}/cancel`, {});
  }

  assignAdminRequest(requestId: number, workerId: number): Observable<AdminRequest> {
    return this.http.put<AdminRequest>(
      `/api/admin/requests/${requestId}/assignment`,
      { workerId },
      { headers: this.headers() });
  }

  startWorkerRequest(requestId: number, department: WorkerDepartment, workerId?: number): Observable<WorkerRequest> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.post<WorkerRequest>(
      `/api/worker-requests/${requestId}/start?department=${department}${workerQuery}`,
      {},
      { headers: this.headers() });
  }

  resolveWorkerRequest(requestId: number, department: WorkerDepartment,
                       resolution: TaskResolution, workerId?: number): Observable<WorkerRequest> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.post<WorkerRequest>(
      `/api/worker-requests/${requestId}/resolve?department=${department}${workerQuery}`,
      resolution,
      { headers: this.headers() });
  }

  setPriority(requestId: number, priority: string): Observable<AdminRequest> {
    return this.http.put<AdminRequest>(
      `/api/admin/requests/${requestId}/priority?priority=${priority}`,
      {},
      { headers: this.headers() });
  }

  cancelRequest(requestId: number): Observable<ServiceRequest> {
    return this.http.post<ServiceRequest>(`/api/requests/${requestId}/cancel`, {}, { headers: this.headers() });
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: this.authService.getAuthHeader() });
  }
}
