package com.campusdual.cd2026mnd1g1.model.exception;

public class SupplierLocationNotFoundException extends RuntimeException {
    public SupplierLocationNotFoundException(Long locationId) {
        super("No se ha encontrado la localizacion con id " + locationId);
    }
}
