package com.campusdual.cd2026mnd1g1.model.exception;

public class SupplierNotFoundException extends RuntimeException {
    public SupplierNotFoundException(Long supplierId) {
        super("No se ha encontrado el proveedor con id " + supplierId);
    }

    public SupplierNotFoundException(String message) {
        super(message);
    }
}
