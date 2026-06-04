package com.avaya.eproject.iso.sow.api;

import com.avaya.eproject.iso.sow.data.repository.AsdSsSowRequestRepository;
import com.avaya.eproject.iso.sow.lifecycle.RequestLifecycleService;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Modern, documented REST surface for the ASD Self-Serve document engine (plan §3.2).
 * Each endpoint maps to one legacy entry page; the response mirrors the legacy result-code contract.
 */
@RestController
@RequestMapping("/api/v1/sow-requests")
@Tag(name = "SOW Requests", description = "ASD Self-Serve SOW/DOS/SDD document generation")
public class SowRequestController {

    private static final String DOCX_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final RequestLifecycleService lifecycle;
    private final AsdSsSowRequestRepository requestRepository;

    public SowRequestController(RequestLifecycleService lifecycle,
                                AsdSsSowRequestRepository requestRepository) {
        this.lifecycle = lifecycle;
        this.requestRepository = requestRepository;
    }

    @Operation(summary = "Build a SOW/SDD document (asdsowrequest.rs)")
    @PostMapping("/{id}/sow")
    public ResponseEntity<RequestResultDto> buildSow(@PathVariable long id) {
        return toResponse(lifecycle.process(RequestType.SOW, id));
    }

    @Operation(summary = "Authorize: build doc + create project + attachments, commit (asdauthrequest.rs)")
    @PostMapping("/{id}/auth")
    public ResponseEntity<RequestResultDto> authorize(@PathVariable long id) {
        return toResponse(lifecycle.process(RequestType.AUTH, id));
    }

    @Operation(summary = "Build a budgetary/DOS document (asddosrequest.rs)")
    @PostMapping("/{id}/dos")
    public ResponseEntity<RequestResultDto> buildDos(@PathVariable long id) {
        return toResponse(lifecycle.process(RequestType.DOS, id));
    }

    @Operation(summary = "Stream the stored .docx (mirrors upstream SOWDocumentRequest)")
    @GetMapping(value = "/{id}/document", produces = DOCX_MEDIA_TYPE)
    public ResponseEntity<byte[]> document(@PathVariable long id) {
        return requestRepository.findById(id)
                .map(rec -> rec.getDocument())
                .filter(bytes -> bytes != null && bytes.length > 0)
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"SOW_" + id + ".docx\"")
                        .contentType(MediaType.parseMediaType(DOCX_MEDIA_TYPE))
                        .body(bytes))
                .orElse(ResponseEntity.notFound().build());
    }

    /** Map the result contract to HTTP: code 0 → 200, otherwise 422 (still carrying the DTO). */
    private ResponseEntity<RequestResultDto> toResponse(RequestResultDto result) {
        return result.isSuccess()
                ? ResponseEntity.ok(result)
                : ResponseEntity.unprocessableEntity().body(result);
    }
}
