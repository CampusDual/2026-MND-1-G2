import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import QRCode from 'qrcode';
import { Subscription, interval } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { AdminRequest, Cabin, CabinStay, RequestService } from '../core/request.service';

@Component({
  selector: 'app-cabins',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './cabins.component.html',
  styleUrl: './cabins.component.scss'
})
export class CabinsComponent implements OnInit, OnDestroy {
  cabins: Cabin[] = [];
  requests: AdminRequest[] = [];
  selectedCabin: Cabin | null = null;
  searchTerm = '';
  statusFilter: 'ALL' | 'PENDING' | 'CLEAR' = 'ALL';
  cabinStateFilter: 'ACTIVE' | 'INACTIVE' | 'ALL' = 'ACTIVE';
  isLoading = false;
  isSaving = false;
  errorMessage = '';
  successMessage = '';
  showCabinForm = false;
  editingCabin: Cabin | null = null;
  cabinNumber: number | null = null;
  cabinUrl = '';
  qrDataUrl = '';
  isStartingStay = false;
  private readonly subscriptions = new Subscription();

  constructor(
    private readonly requestService: RequestService,
    private readonly authService: AuthService,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    this.loadData();
    this.subscriptions.add(interval(15000).subscribe(() => this.loadData(true)));
    window.addEventListener('focus', this.onWindowFocus);
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
    window.removeEventListener('focus', this.onWindowFocus);
  }

  get filteredCabins(): Cabin[] {
    const search = this.searchTerm.trim();
    return this.cabins.filter((cabin) => {
      const matchesNumber = !search || String(cabin.cabinNumber).includes(search);
      const hasPending = cabin.pendingRequestCount > 0;
      const matchesStatus = this.statusFilter === 'ALL'
        || (this.statusFilter === 'PENDING' && hasPending)
        || (this.statusFilter === 'CLEAR' && !hasPending);
      const matchesState = this.cabinStateFilter === 'ALL'
        || (this.cabinStateFilter === 'ACTIVE' && cabin.active)
        || (this.cabinStateFilter === 'INACTIVE' && !cabin.active);
      return matchesNumber && matchesStatus && matchesState;
    });
  }

  get cabinsWithPending(): number {
    return this.cabins.filter((cabin) => cabin.pendingRequestCount > 0).length;
  }

  get cabinsWithoutPending(): number {
    return this.cabins.length - this.cabinsWithPending;
  }

  get activeCabinCount(): number {
    return this.cabins.filter((cabin) => cabin.active).length;
  }

  get selectedRequests(): AdminRequest[] {
    if (!this.selectedCabin) {
      return [];
    }
    return this.requests.filter((request) => request.cabinNumber === this.selectedCabin?.cabinNumber);
  }

  loadData(silent = false): void {
    if (!silent) {
      this.isLoading = true;
    }
    this.errorMessage = '';
    this.subscriptions.add(
      this.requestService.getCabins().subscribe({
        next: (cabins: Cabin[]) => {
          this.cabins = cabins;
          this.refreshSelectedCabin();
          this.requestService.getAdminRequests().subscribe({
            next: (requests: AdminRequest[]) => this.requests = requests,
            error: (error: HttpErrorResponse) => {
              this.errorMessage = this.readError(error, 'No se han podido cargar las solicitudes.');
            }
          });
          this.isLoading = false;
        },
        error: (error: HttpErrorResponse) => {
          this.errorMessage = this.readError(error, 'No se han podido cargar los camarotes.');
          this.isLoading = false;
        }
      })
    );
  }

  addCabin(): void {
    this.editingCabin = null;
    this.cabinNumber = null;
    this.showCabinForm = true;
    this.errorMessage = '';
  }

  editCabin(cabin: Cabin, event: Event): void {
    event.stopPropagation();
    if (!cabin.active) {
      return;
    }
    this.editingCabin = cabin;
    this.cabinNumber = cabin.cabinNumber;
    this.showCabinForm = true;
    this.errorMessage = '';
  }

  saveCabin(): void {
    const cabinNumber = this.cabinNumber;
    if (cabinNumber === null || !Number.isSafeInteger(cabinNumber) || cabinNumber <= 0) {
      this.errorMessage = 'Indica un número de camarote entero y positivo.';
      return;
    }
    if (this.isSaving) {
      return;
    }
    this.isSaving = true;
    const operation = this.editingCabin
      ? this.requestService.updateCabin(this.editingCabin.cabinId, cabinNumber)
      : this.requestService.createCabin(cabinNumber);
    operation.subscribe({
      next: () => {
        this.isSaving = false;
        this.showCabinForm = false;
        this.successMessage = this.editingCabin ? 'Camarote actualizado.' : 'Camarote añadido.';
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.isSaving = false;
        this.errorMessage = this.readError(error, 'No se ha podido guardar el camarote.');
      }
    });
  }

  deactivateCabin(cabin: Cabin, event: Event): void {
    event.stopPropagation();
    if (!confirm(`¿Desactivar el camarote ${cabin.cabinNumber}? Se conservarán sus datos e historial, pero no podrá utilizarse para nuevas estancias.`)) {
      return;
    }
    this.requestService.deactivateCabin(cabin.cabinId).subscribe({
      next: () => {
        this.successMessage = `Camarote ${cabin.cabinNumber} desactivado; su historial se conserva.`;
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido desactivar el camarote.');
      }
    });
  }

  activateCabin(cabin: Cabin, event: Event): void {
    event.stopPropagation();
    this.requestService.activateCabin(cabin.cabinId).subscribe({
      next: () => {
        this.successMessage = `Camarote ${cabin.cabinNumber} reactivado.`;
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido reactivar el camarote.');
      }
    });
  }

  deleteCabin(cabin: Cabin, event: Event): void {
    event.stopPropagation();
    if (!confirm(`Eliminar definitivamente el camarote ${cabin.cabinNumber}. Esta operación es irreversible. Si tiene estancias o solicitudes históricas, el backend rechazará la eliminación y deberás desactivarlo para conservar los datos. ¿Confirmas la eliminación definitiva?`)) {
      return;
    }
    this.requestService.deleteCabin(cabin.cabinId).subscribe({
      next: () => {
        this.successMessage = `Camarote ${cabin.cabinNumber} eliminado definitivamente.`;
        if (this.selectedCabin?.cabinId === cabin.cabinId) {
          this.closeDrawer();
        }
        this.loadData();
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido eliminar definitivamente el camarote.');
      }
    });
  }

  selectCabin(cabin: Cabin): void {
    this.selectedCabin = cabin;
    this.updateAccessLink(cabin.activeStayToken);
  }

  closeDrawer(): void {
    this.selectedCabin = null;
    this.qrDataUrl = '';
  }

  startStay(): void {
    if (!this.selectedCabin || this.isStartingStay) {
      return;
    }
    const cabinId = this.selectedCabin.cabinId;
    this.isStartingStay = true;
    this.requestService.startCabinStay(cabinId).subscribe({
      next: (stay: CabinStay) => {
        this.isStartingStay = false;
        if (this.selectedCabin?.cabinId === cabinId) {
          this.selectedCabin = {
            ...this.selectedCabin,
            hasActiveStay: true,
            activeStayToken: stay.accessToken
          };
          this.updateAccessLink(stay.accessToken);
        }
        this.successMessage = `Enlace único creado para la estancia del camarote ${stay.cabinNumber}.`;
        this.loadData(true);
      },
      error: (error: HttpErrorResponse) => {
        this.isStartingStay = false;
        this.errorMessage = this.readError(error, 'No se ha podido iniciar la estancia.');
      }
    });
  }

  endStay(): void {
    if (!this.selectedCabin || !confirm('¿Finalizar la estancia activa?')) {
      return;
    }
    this.requestService.endCabinStay(this.selectedCabin.cabinId).subscribe({
      next: () => {
        if (this.selectedCabin) {
          this.selectedCabin = { ...this.selectedCabin, hasActiveStay: false, activeStayToken: null };
          this.updateAccessLink(null);
        }
        this.successMessage = 'Estancia finalizada. El enlace anterior ha quedado invalidado.';
        this.loadData(true);
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = this.readError(error, 'No se ha podido finalizar la estancia.');
      }
    });
  }

  async copyLink(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.cabinUrl);
      this.successMessage = 'Enlace copiado.';
    } catch {
      this.errorMessage = 'El navegador no ha permitido copiar el enlace.';
    }
  }

  downloadQr(): void {
    if (!this.qrDataUrl || !this.selectedCabin) {
      return;
    }
    const link = document.createElement('a');
    link.href = this.qrDataUrl;
    link.download = `camarote-${this.selectedCabin.cabinNumber}-qr.png`;
    link.click();
  }

  departmentLabel(request: AdminRequest): string {
    return request.categoryType === 'SERVICE' || request.categoryName === 'Limpieza'
      ? 'Servicio de habitaciones' : 'Mantenimiento';
  }

  statusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'Pendiente',
      ASSIGNED: 'Pendiente',
      IN_PROGRESS: 'En curso',
      PARTIAL: 'Resuelta parcialmente',
      CANNOT_COMPLETE: 'No se pudo completar',
      RESOLVED: 'Resuelta',
      CANCELLED: 'Cancelada'
    };
    return labels[status] ?? status;
  }

  goToAdmin(): void {
    this.router.navigate(['/admin']);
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

  private readonly onWindowFocus = (): void => this.loadData(true);

  private refreshSelectedCabin(): void {
    if (!this.selectedCabin) {
      return;
    }
    const updated = this.cabins.find((cabin) => cabin.cabinId === this.selectedCabin?.cabinId);
    if (updated) {
      const previousToken = this.selectedCabin.activeStayToken;
      this.selectedCabin = updated;
      if (updated.activeStayToken !== previousToken) {
        this.updateAccessLink(updated.hasActiveStay ? updated.activeStayToken : null);
      }
    } else {
      this.closeDrawer();
    }
  }

  private updateAccessLink(token: string | null): void {
    this.cabinUrl = token
      ? `${window.location.origin}/cliente/${encodeURIComponent(token)}`
      : '';
    this.qrDataUrl = '';
    if (!token) {
      return;
    }
    const activeToken = token;
    QRCode.toDataURL(this.cabinUrl, { width: 220, margin: 2, errorCorrectionLevel: 'Q' })
      .then((dataUrl: string) => {
        if (this.selectedCabin?.activeStayToken === activeToken) {
          this.qrDataUrl = dataUrl;
        }
      })
      .catch(() => this.errorMessage = 'No se ha podido generar el código QR.');
  }

  private readError(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}
