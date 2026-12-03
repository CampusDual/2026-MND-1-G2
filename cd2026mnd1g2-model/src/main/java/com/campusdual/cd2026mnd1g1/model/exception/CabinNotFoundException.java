package com.campusdual.cd2026mnd1g1.model.exception;

public class CabinNotFoundException extends RuntimeException {
    public CabinNotFoundException(Long cabinId) {
        super("No se ha encontrado el camarote " + cabinId);
    }
}
