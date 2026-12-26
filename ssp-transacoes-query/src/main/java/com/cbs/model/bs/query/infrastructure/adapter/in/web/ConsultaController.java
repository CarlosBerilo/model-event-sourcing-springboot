package com.cbs.model.bs.query.infrastructure.adapter.in.web;

import com.cbs.model.bs.query.application.AlertaResponse;
import com.cbs.model.bs.query.application.ConsultaService;
import com.cbs.model.bs.query.application.PaginaResponse;
import com.cbs.model.bs.query.application.UsuarioExtratoResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/consultas")
public class ConsultaController {
    private final ConsultaService consultaService;

    public ConsultaController(ConsultaService consultaService) {
        this.consultaService = consultaService;
    }

    @GetMapping("/usuarios/{usuarioId}")
    public UsuarioExtratoResponse consultarUsuario(@PathVariable String usuarioId) {
        return consultaService.consultarUsuario(usuarioId);
    }

    @GetMapping("/alertas")
    public PaginaResponse<AlertaResponse> consultarAlertas(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return consultaService.consultarAlertas(page, size);
    }

    @GetMapping("/alertas/{alertaId}")
    public AlertaResponse consultarAlerta(@PathVariable String alertaId) {
        return consultaService.consultarAlerta(alertaId);
    }
}
