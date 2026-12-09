package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierUpsertRequestDto(
        @NotBlank(message = "El nombre comercial es obligatorio")
        @Size(max = 160, message = "El nombre comercial no puede superar 160 caracteres")
        String name,
        @Email(message = "El correo electronico no tiene un formato valido")
        @Size(max = 160, message = "El correo electronico no puede superar 160 caracteres")
        String email,
        @Size(max = 40, message = "El telefono no puede superar 40 caracteres")
        String phone,
        @Size(max = 120, message = "La persona de contacto no puede superar 120 caracteres")
        String contactPerson,
        Boolean active
) {
}
