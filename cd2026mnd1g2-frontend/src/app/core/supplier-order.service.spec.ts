import {
  isTerminalSupplierOrderStatus,
  supplierOrderStatusClass,
  SUPPLIER_ORDER_STATUSES
} from './supplier-order.service';

describe('supplier order contract', () => {
  it('exposes the approved status values in order', () => {
    expect(SUPPLIER_ORDER_STATUSES).toEqual([
      'Pendiente', 'Aceptado', 'Enviado', 'Recibido', 'Cancelado'
    ]);
  });

  it('marks only received and cancelled orders as terminal', () => {
    expect(isTerminalSupplierOrderStatus('Recibido')).toBeTrue();
    expect(isTerminalSupplierOrderStatus('Cancelado')).toBeTrue();
    expect(isTerminalSupplierOrderStatus('Enviado')).toBeFalse();
  });

  it('uses the same color categories for the five supported statuses', () => {
    expect([
      supplierOrderStatusClass('Pendiente'),
      supplierOrderStatusClass('Aceptado'),
      supplierOrderStatusClass('Enviado'),
      supplierOrderStatusClass('Recibido'),
      supplierOrderStatusClass('Cancelado')
    ]).toEqual([
      'status-pending', 'status-accepted', 'status-sent', 'status-received', 'status-cancelled'
    ]);
  });
});
