package com.avaya.eproject.iso.sow.ipt.handler;

import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.springframework.stereotype.Component;

/**
 * Porting seam for the legacy {@code processDefaultSummary} handler (registered for both
 * "Default Summary" and "Location Summary"). In the legacy this also invoked the
 * {@code project.configurator.offers.SetEnabledCapabilities} RHINOSCRIPT JMO to enable
 * capabilities for the Default Summary.
 *
 * <p>The question-to-accessor mapping body (legacy {@code processQuestion} +
 * {@code getQuestionMapping}) is the large per-offer logic that must be ported from
 * xmlimportcommon.rs; this bean establishes the registry wiring.
 */
@Component
public class DefaultSummaryHandler implements SubCategoryHandler {

    @Override
    public String iptName() {
        return "Default Summary";
    }

    private final GenericOfferHandler generic;

    public DefaultSummaryHandler(GenericOfferHandler generic) {
        this.generic = generic;
    }

    @Override
    public void handle(IptNode subCategory, InterviewContext ctx) {
        // TODO(port): processDefaultSummary additionally runs the SetEnabledCapabilities RHINOSCRIPT
        // JMO after mapping questions. The question→accessor mapping itself is the same generic
        // Sequence→Response walk used elsewhere (IPT questions carry Sequence/Response attributes).
        generic.handle(subCategory, ctx);
    }
}
