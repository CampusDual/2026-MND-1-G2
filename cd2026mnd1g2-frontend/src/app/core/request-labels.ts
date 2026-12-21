/** Etiquetas en castellano para los estados y prioridades de las solicitudes. */
const REQUEST_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Pendiente',
  ASSIGNED: 'Asignada',
  IN_PROGRESS: 'En curso',
  RESOLVED: 'Completada',
  PARTIAL: 'Resuelta parcialmente',
  CANNOT_COMPLETE: 'No se pudo completar',
  CANCELLED: 'Cancelada'
};

const REQUEST_PRIORITY_LABELS: Record<string, string> = {
  URGENTE: 'Urgente',
  ALTA: 'Alta',
  NORMAL: 'Normal',
  BAJA: 'Baja'
};

export function requestStatusLabel(status: string): string {
  return REQUEST_STATUS_LABELS[status.trim().toUpperCase()] ?? 'Estado desconocido';
}

export function requestPriorityLabel(priority: string): string {
  return REQUEST_PRIORITY_LABELS[priority] ?? 'Prioridad desconocida';
}
