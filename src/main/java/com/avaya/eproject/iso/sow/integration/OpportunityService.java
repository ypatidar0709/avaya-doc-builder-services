package com.avaya.eproject.iso.sow.integration;

import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Porting seam for the AUTH-only opportunity/project creation
 * ({@code BuildOpportunityFromASDSSRequest} → OPPORTUNITY/PROJECT/PROJECT_CUSTOMER) plus
 * {@code GetOpportunityByOTN}. Runs inside the AUTH transaction (see {@code RequestLifecycleService}).
 */
@Service
public class OpportunityService {

    private static final Logger log = LoggerFactory.getLogger(OpportunityService.class);

    /**
     * Legacy {@code buildOpportunity(id)} — creates the project skeleton from the request before
     * mapping. Must run before {@code getRecord} re-reads the row (which now has {@code project_id}).
     */
    public void buildOpportunity(AsdSsSowRequest rec, InterviewContext ctx) {
        // TODO(port): BuildOpportunityFromASDSSRequest — insert OPPORTUNITY/PROJECT/PROJECT_CUSTOMER
        // from ASD_SS_SOW_REQUEST and set user.objectID / project_id.
        log.info("buildOpportunity for request {}", rec.getObjectId());
    }

    /** Legacy {@code setOpportunity(rec)} — {@code GetOpportunityByOTN} → project objectid. */
    public void bindOpportunityByOtn(AsdSsSowRequest rec, InterviewContext ctx) {
        // TODO(port): GetOpportunityByOTN(rec.otn) → set ac/dc.opportunity.project.objectid.
        ctx.put("ac.opportunity.project.objectid", "");
        ctx.put("dc.opportunity.project.objectid", "");
    }
}
