import { requestPriorityLabel, requestStatusLabel } from './request-labels';

describe('request labels', () => {
  it('translates every request status', () => {
    expect(requestStatusLabel('PENDING')).toBe('Pendiente');
    expect(requestStatusLabel('Pending')).toBe('Pendiente');
    expect(requestStatusLabel(' PENDING  ')).toBe('Pendiente');
    expect(requestStatusLabel('ASSIGNED')).toBe('Asignada');
    expect(requestStatusLabel('IN_PROGRESS')).toBe('En curso');
    expect(requestStatusLabel('RESOLVED')).toBe('Completada');
    expect(requestStatusLabel('PARTIAL')).toBe('Resuelta parcialmente');
    expect(requestStatusLabel('CANNOT_COMPLETE')).toBe('No se pudo completar');
    expect(requestStatusLabel('CANCELLED')).toBe('Cancelada');
  });

  it('translates priorities and presents Spanish fallbacks', () => {
    expect(requestPriorityLabel('URGENTE')).toBe('Urgente');
    expect(requestPriorityLabel('ALTA')).toBe('Alta');
    expect(requestPriorityLabel('NORMAL')).toBe('Normal');
    expect(requestPriorityLabel('BAJA')).toBe('Baja');
    expect(requestStatusLabel('UNKNOWN_STATE')).toBe('Estado desconocido');
    expect(requestPriorityLabel('UNKNOWN_PRIORITY')).toBe('Prioridad desconocida');
  });
});
