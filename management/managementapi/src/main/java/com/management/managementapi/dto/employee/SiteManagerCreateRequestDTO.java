package com.management.managementapi.dto.employee;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Pedido para criar um gestor de obra (perfil sem conta)")
public record SiteManagerCreateRequestDTO(

        @NotBlank(message = "O nome é obrigatório")
        @Size(max = 120, message = "Nome demasiado longo")
        @Schema(example = "Pedro Gomes")
        String name,

        @Pattern(regexp = "^\\+?[0-9\\s-]{6,20}$", message = "Nº de telefone inválido")
        @Schema(example = "+351 912 345 678")
        String phoneNumber
) {}
