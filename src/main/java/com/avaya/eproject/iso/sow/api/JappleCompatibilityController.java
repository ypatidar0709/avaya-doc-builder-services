package com.avaya.eproject.iso.sow.api;

import com.avaya.eproject.iso.sow.lifecycle.RequestLifecycleService;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Legacy compatibility shim (plan §3.2): preserves the exact upstream contract
 * {@code …/eproject-iso/japple?PAGE=ASD{SOW,Auth,DOS}Request&temp.id=<id>} so the
 * avaya-asd-web-services SOAP service works unchanged during cutover. {@code PAGE} maps to a
 * {@link RequestType}; {@code temp.id} is the ASD_SS_SOW_REQUEST.OBJECTID.
 */
@RestController
@Tag(name = "Japple Compatibility", description = "Legacy upstream contract (do not change params)")
public class JappleCompatibilityController {

    private final RequestLifecycleService lifecycle;

    public JappleCompatibilityController(RequestLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @Operation(summary = "Legacy Japple entry point — PAGE + temp.id")
    @GetMapping("/eproject-iso/japple")
    public RequestResultDto legacy(@RequestParam("PAGE") String page,
                                   @RequestParam("temp.id") long id) {
        return lifecycle.process(RequestType.fromPage(page), id);
    }
}
