package com.campusdual.cd2026mnd1g1.model.exception;

public class SupplierLinkNotFoundException extends RuntimeException {
    public SupplierLinkNotFoundException(Long supplierId, Long productId) {
        super("No se ha encontrado una vinculacion activa del producto " + productId
                + " con el proveedor " + supplierId);
    }
}
