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
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED';
  createdAt: string;
  updatedAt: string;
  statusHistory: { previousStatus: string | null; newStatus: string; changedAt: string }[];
}

export interface ServiceRequestCreate {
  categoryId: number;
  subcategoryId: number;
  quantity: number | null;
  preferredDelivery: string | null;
}

export type WorkerDepartment = 'HOUSEKEEPING' | 'MANTENIMIENTO';

export interface WorkerRequest {
  serviceRequestId: number;
  cabinNumber: number;
  itemName: string;
  subcategoryId: number;
  quantity: number | null;
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED';
}

export interface Worker {
  workerId: number;
  username: string;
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
  status: 'PENDING' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED';
  createdAt: string;
  updatedAt: string;
  workerId: number | null;
  workerName: string | null;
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

  getRequests(): Observable<ServiceRequest[]> {
    return this.http.get<ServiceRequest[]>('/api/requests', { headers: this.headers() });
  }

  getRequest(id: number): Observable<ServiceRequest> {
    return this.http.get<ServiceRequest>(`/api/requests/${id}`, { headers: this.headers() });
  }

  getWorkers(): Observable<Worker[]> {
    return this.http.get<Worker[]>('/api/workers', { headers: this.headers() });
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

  resolveWorkerRequest(requestId: number, department: WorkerDepartment, workerId?: number): Observable<WorkerRequest> {
    const workerQuery = workerId === undefined ? '' : `&workerId=${workerId}`;
    return this.http.post<WorkerRequest>(
      `/api/worker-requests/${requestId}/resolve?department=${department}${workerQuery}`,
      {},
      { headers: this.headers() });
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: this.authService.getAuthHeader() });
  }
}
