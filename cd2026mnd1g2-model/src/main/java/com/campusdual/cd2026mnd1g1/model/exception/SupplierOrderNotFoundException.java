package com.campusdual.cd2026mnd1g1.model.exception;

public class SupplierOrderNotFoundException extends RuntimeException {
    public SupplierOrderNotFoundException(Long orderId) {
        super("No se encontró la orden de proveedor con id " + orderId);
    }
}
