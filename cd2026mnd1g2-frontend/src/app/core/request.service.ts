import { HttpClient, HttpHeaders } from '@angular/common/http';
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
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED' | 'CANCELLED';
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

export interface TaskAttempt {
  reason: string;
  comment: string | null;
  resolved: boolean;
  idempotencyKey: string;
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

  getAdminRequests(): Observable<AdminRequest[]> {
    return this.http.get<AdminRequest[]>('/api/admin/requests', { headers: this.headers() });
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

  registerAttempt(requestId: number, department: WorkerDepartment,
                  attempt: TaskAttempt, workerId?: number): Observable<WorkerRequest> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.post<WorkerRequest>(
      `/api/worker-requests/${requestId}/attempt?department=${department}${workerQuery}`,
      attempt,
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
