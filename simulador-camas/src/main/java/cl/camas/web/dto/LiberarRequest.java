package cl.camas.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record LiberarRequest(
        @NotNull(message = "clave es obligatoria")
        @Pattern(regexp = Formato.CODIGO, message = "clave debe tener de 1 a 50 letras, números o guiones")
        @JsonProperty("clave")
        String clave) {}
