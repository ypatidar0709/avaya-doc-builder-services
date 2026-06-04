package com.avaya.eproject.iso.sow.lifecycle;

import com.avaya.eproject.iso.sow.api.RequestResultDto;
import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.data.repository.AsdSsSowRequestRepository;
import com.avaya.eproject.iso.sow.integration.OpportunityService;
import com.avaya.eproject.iso.sow.ipt.ImportMessage;
import com.avaya.eproject.iso.sow.ipt.ImportResult;
import com.avaya.eproject.iso.sow.ipt.IptImportService;
import com.avaya.eproject.iso.sow.lifecycle.strategy.SowStrategy;
import com.avaya.eproject.iso.sow.render.DocxRenderingService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The invariant request skeleton (plan §3.3) — replaces the orchestration shared across
 * asd{sow,auth,dos}request.rs + asdsscommon.rs:
 *
 * <pre>
 *   load → (build project) → prepare → map → import+validate → populate → render → store
 *        → (attachments/auth) → write result code
 * </pre>
 *
 * <p>Transaction boundary preserved: AUTH runs the pipeline in a transaction (commit/rollback);
 * SOW/DOS run non-transactional. The {@code CODE}/{@code MESSAGE} write-back always happens in its
 * own transaction <em>after</em> the pipeline (mirroring legacy "rollback() then setResponse").
 */
@Service
public class RequestLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(RequestLifecycleService.class);

    private final Map<RequestType, SowStrategy> strategies = new EnumMap<>(RequestType.class);
    private final AsdSsSowRequestRepository requestRepository;
    private final OpportunityService opportunityService;
    private final IptImportService iptImportService;
    private final DocxRenderingService renderingService;
    private final SqlErrorTranslator sqlErrorTranslator;
    private final DocBuilderProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final MeterRegistry meterRegistry;

    public RequestLifecycleService(List<SowStrategy> strategyBeans,
                                   AsdSsSowRequestRepository requestRepository,
                                   OpportunityService opportunityService,
                                   IptImportService iptImportService,
                                   DocxRenderingService renderingService,
                                   SqlErrorTranslator sqlErrorTranslator,
                                   DocBuilderProperties properties,
                                   TransactionTemplate transactionTemplate,
                                   MeterRegistry meterRegistry) {
        strategyBeans.forEach(s -> this.strategies.put(s.type(), s));
        this.requestRepository = requestRepository;
        this.opportunityService = opportunityService;
        this.iptImportService = iptImportService;
        this.renderingService = renderingService;
        this.sqlErrorTranslator = sqlErrorTranslator;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.meterRegistry = meterRegistry;
    }

    /** Entry point for all three request types (and the Japple compatibility shim). */
    public RequestResultDto process(RequestType type, long id) {
        Timer.Sample sample = Timer.start(meterRegistry);
        SowStrategy strategy = strategies.get(type);
        if (strategy == null) {
            return RequestResultDto.businessError(id, "No strategy registered for " + type);
        }

        RequestResultDto result;
        try {
            if (strategy.isTransactional()) {
                result = transactionTemplate.execute(status -> runPipeline(strategy, id));
            } else {
                result = runPipeline(strategy, id);
            }
        } catch (BusinessException be) {
            // AUTH: the transaction has already rolled back here (exception propagated out of execute).
            result = RequestResultDto.businessError(id, be.getMessage());
        } catch (RuntimeException e) {
            log.error("Request {} ({}) failed", id, type, e);
            result = sqlErrorTranslator.translate(id, e);
        } finally {
            sample.stop(meterRegistry.timer("docbuilder.request", "type", type.name()));
        }

        // Result-code write-back, always in its own transaction (legacy Set{type}RequestResultCode).
        return writeResult(id, result);
    }

    private RequestResultDto runPipeline(SowStrategy strategy, long id) {
        AsdSsSowRequest rec = load(id);
        InterviewContext ctx = new InterviewContext();
        seedConfigDefaults(rec, ctx);

        if (strategy.createsProject()) {
            opportunityService.buildOpportunity(rec, ctx);
            rec = load(id); // reload to pick up project_id written by BuildOpportunityFromASDSSRequest
        }

        strategy.prepare(rec, ctx);
        strategy.mapRequestToInterview(rec, ctx);

        ImportResult imported = null;
        if (!strategy.skipImport(rec)) {
            boolean hoursOnly = "Y".equalsIgnoreCase(ctx.getData("hoursonly", ""));
            imported = iptImportService.importAndValidate(rec.getIptDocument(), hoursOnly);
            if (imported.hasErrors()) {
                // Mirrors legacy "rollback(); setResponse(1, firstError)" — throwing rolls back AUTH.
                throw new BusinessException(imported.firstError().map(ImportMessage::message).orElse("Import error"));
            }
            iptImportService.populateInterview(imported, ctx);
        }

        byte[] docx = renderingService.render(ctx, imported);
        rec.setDocument(docx);
        requestRepository.save(rec); // storeDocument → ASD_SS_SOW_REQUEST.DOCUMENT

        if (strategy.createsProject()) {
            strategy.afterDocument(rec, ctx);
        }
        return RequestResultDto.success(id);
    }

    /** Legacy {@code runConfigDP} default seeding: currency=USD, resource country=1003394. */
    private void seedConfigDefaults(AsdSsSowRequest rec, InterviewContext ctx) {
        ctx.put("ac.config.defaultCurrency",
                rec.getCurrency() == null ? properties.defaultCurrency() : rec.getCurrency());
        ctx.put("ac.config.defaultResourceCountry",
                rec.getCountryId() == null ? properties.defaultCountryId() : rec.getCountryId());
    }

    private AsdSsSowRequest load(long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new BusinessException("invalid Request; no ASD_SS_SOW_REQUEST for id " + id));
    }

    private RequestResultDto writeResult(long id, RequestResultDto result) {
        transactionTemplate.executeWithoutResult(status ->
                requestRepository.findById(id).ifPresent(rec -> {
                    rec.setCode(result.code());
                    rec.setMessage(result.message());
                    requestRepository.save(rec);
                }));
        return result;
    }
}
