import { isTerminalSupplierOrderStatus, SUPPLIER_ORDER_STATUSES } from './supplier-order.service';

describe('supplier order contract', () => {
  it('exposes the approved status values in order', () => {
    expect(SUPPLIER_ORDER_STATUSES).toEqual([
      'Borrador', 'Enviado', 'Confirmado', 'Preparando', 'En tránsito', 'Recibido', 'Cancelado'
    ]);
  });

  it('marks only received and cancelled orders as terminal', () => {
    expect(isTerminalSupplierOrderStatus('Recibido')).toBeTrue();
    expect(isTerminalSupplierOrderStatus('Cancelado')).toBeTrue();
    expect(isTerminalSupplierOrderStatus('Enviado')).toBeFalse();
  });
});
