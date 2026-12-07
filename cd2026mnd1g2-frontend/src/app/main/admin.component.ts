import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { AdminRequest, RequestService, Worker } from '../core/request.service';

/**
 * Panel para asignar solicitudes existentes y revisar su estado.
 */
@Component({
  selector: 'app-admin',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin.component.html',
  styleUrl: './admin.component.scss'
})
export class AdminComponent implements OnInit {
  requests: AdminRequest[] = [];
  workers: Worker[] = [];
  workerSelections: Record<number, number | null> = {};
  savingRequests: Record<number, boolean> = {};
  isLoading = false;
  errorMessage = '';
  successMessage = '';
  showWorkerForm = false;
  workerSearchTerm = '';
  workerStateFilter: 'ACTIVE' | 'INACTIVE' | 'ALL' = 'ACTIVE';
  selectedWorker: Worker | null = null;
  workerName = '';
  workerPassword = '';
  workerDepartment: 'HOUSEKEEPING' | 'MANTENIMIENTO' = 'HOUSEKEEPING';
  isCreatingWorker = false;
  editingWorkerId: number | null = null;
  editingWorkerActive = true;
  workerEditPassword = '';

  constructor(
    private readonly authService: AuthService,
    private readonly requestService: RequestService,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  get unassignedRequests(): AdminRequest[] {
    return this.requests.filter((request) => request.workerId === null);
  }

  get assignedRequests(): AdminRequest[] {
    return this.requests.filter((request) => request.workerId !== null);
  }

  get filteredWorkers(): Worker[] {
    const search = this.workerSearchTerm.trim().toLocaleLowerCase();
    return this.workers.filter((worker) =>
      (this.workerStateFilter === 'ALL'
        || (this.workerStateFilter === 'ACTIVE' && worker.active)
        || (this.workerStateFilter === 'INACTIVE' && !worker.active))
      && (worker.username.toLocaleLowerCase().includes(search)
        || worker.department.toLocaleLowerCase().includes(search)));
  }

  get activeWorkers(): Worker[] {
    return this.workers.filter((worker) => worker.active);
  }

  get activeWorkerCount(): number {
    return this.activeWorkers.length;
  }

  loadData(): void {
    this.isLoading = true;
    this.errorMessage = '';
    forkJoin({
      requests: this.requestService.getAdminRequests(),
      workers: this.requestService.getWorkers()
    }).subscribe({
      next: (data) => {
        this.requests = data.requests;
        this.workers = data.workers;
        for (const request of this.requests) {
          this.workerSelections[request.serviceRequestId] = request.workerId;
        }
        this.isLoading = false;
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se han podido cargar las tareas del administrador.');
        this.isLoading = false;
      }
    });
  }

  assign(request: AdminRequest): void {
    const workerId = this.workerSelections[request.serviceRequestId];
    if (workerId === null || workerId === undefined || request.status === 'RESOLVED'
      || request.status === 'CANCELLED'
      || this.savingRequests[request.serviceRequestId]) {
      return;
    }

    this.savingRequests[request.serviceRequestId] = true;
    this.errorMessage = '';
    this.successMessage = '';
    this.requestService.assignAdminRequest(request.serviceRequestId, workerId).subscribe({
      next: (updatedRequest: AdminRequest) => {
        this.savingRequests[request.serviceRequestId] = false;
        this.successMessage = `Tarea ${updatedRequest.serviceRequestId} asignada a ${updatedRequest.workerName}.`;
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.savingRequests[request.serviceRequestId] = false;
        this.errorMessage = this.readError(error, 'No se ha podido asignar la tarea.');
      }
    });
  }

  canAssign(request: AdminRequest): boolean {
    const selectedWorkerId = this.workerSelections[request.serviceRequestId];
    return request.status !== 'RESOLVED'
      && request.status !== 'CANCELLED'
      && selectedWorkerId !== null
      && selectedWorkerId !== undefined
      && selectedWorkerId !== request.workerId
      && !this.savingRequests[request.serviceRequestId];
  }

  statusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'Pendiente de asignación',
      ASSIGNED: 'Pendiente',
      IN_PROGRESS: 'En curso',
      RESOLVED: 'Completada',
      CANCELLED: 'Cancelada'
    };
    return labels[status] ?? status;
  }

  typeLabel(type: string): string {
    return type === 'SERVICE' ? 'Servicio' : 'Incidencia';
  }

  openWorkerForm(): void {
    this.showWorkerForm = true;
    this.selectedWorker = null;
    this.editingWorkerId = null;
    this.editingWorkerActive = true;
    this.workerName = '';
    this.workerPassword = '';
    this.workerDepartment = 'HOUSEKEEPING';
  }

  editWorker(worker: Worker): void {
    this.selectedWorker = null;
    this.editingWorkerId = worker.workerId;
    this.workerName = worker.username;
    this.workerPassword = '';
    this.workerEditPassword = '';
    this.workerDepartment = worker.department;
    this.editingWorkerActive = worker.active;
    this.showWorkerForm = true;
  }

  saveWorker(): void {
    if (this.editingWorkerId === null) {
      this.createWorker();
      return;
    }
    if (!this.workerName.trim()) {
      this.errorMessage = 'Indica el nombre del trabajador.';
      return;
    }
    this.isCreatingWorker = true;
    this.requestService.updateWorker(this.editingWorkerId, {
      name: this.workerName.trim(),
      password: this.workerEditPassword || null,
      department: this.workerDepartment,
      active: this.editingWorkerActive
    }).subscribe({
      next: () => {
        this.isCreatingWorker = false;
        this.editingWorkerId = null;
        this.showWorkerForm = false;
        this.successMessage = 'Trabajador actualizado correctamente.';
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.isCreatingWorker = false;
        this.errorMessage = this.readError(error, 'No se ha podido actualizar el trabajador.');
      }
    });
  }

  deactivateWorker(worker: Worker): void {
    if (!confirm(`¿Confirmas que quieres desactivar a ${worker.username}?`)) {
      return;
    }
    this.requestService.deactivateWorker(worker.workerId).subscribe({
      next: () => {
        this.selectedWorker = null;
        this.successMessage = 'Trabajador desactivado correctamente.';
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido desactivar al trabajador.');
      }
    });
  }

  activateWorker(worker: Worker): void {
    this.requestService.activateWorker(worker.workerId).subscribe({
      next: () => {
        this.selectedWorker = null;
        this.successMessage = `${worker.username} reactivado correctamente.`;
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido reactivar al trabajador.');
      }
    });
  }

  deleteWorker(worker: Worker): void {
    if (!confirm(`Eliminar definitivamente al trabajador ${worker.username}. Esta operación es irreversible. Si tiene tareas o movimientos históricos, el backend rechazará la eliminación y deberás desactivarlo para conservar el historial. ¿Confirmas la eliminación definitiva?`)) {
      return;
    }
    this.requestService.deleteWorker(worker.workerId).subscribe({
      next: () => {
        this.selectedWorker = null;
        this.successMessage = `${worker.username} eliminado definitivamente.`;
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido eliminar definitivamente al trabajador.');
      }
    });
  }

  createWorker(): void {
    if (!this.workerName.trim() || this.workerPassword.length < 8) {
      this.errorMessage = 'Indica nombre y una contraseña de al menos 8 caracteres.';
      return;
    }
    this.isCreatingWorker = true;
    this.requestService.createWorker(
      this.workerName.trim(), this.workerPassword, this.workerDepartment).subscribe({
      next: () => {
        this.isCreatingWorker = false;
        this.showWorkerForm = false;
        this.successMessage = 'Trabajador creado correctamente.';
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.isCreatingWorker = false;
        this.errorMessage = this.readError(error, 'No se ha podido crear el trabajador.');
      }
    });
  }

  setPriority(request: AdminRequest, priority: string): void {
    this.requestService.setPriority(request.serviceRequestId, priority).subscribe({
      next: () => this.loadData(),
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido cambiar la prioridad.');
      }
    });
  }

  openWorkerDetails(worker: Worker): void {
    this.selectedWorker = worker;
  }

  closeWorkerDetails(): void {
    this.selectedWorker = null;
  }

  goToCabins(): void {
    this.router.navigate(['/admin/cabins']);
  }

  goToWorkers(): void {
    this.router.navigate(['/workers']);
  }

  goToStock(): void {
    this.router.navigate(['/stock']);
  }

  goToLaundry(): void {
    this.router.navigate(['/laundry']);
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private readError(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}
