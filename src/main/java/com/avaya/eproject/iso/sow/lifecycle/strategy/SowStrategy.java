package com.avaya.eproject.iso.sow.lifecycle.strategy;

import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;

/**
 * Template-Method + Strategy replacement for asdsscommon.rs and the per-page overrides
 * ({@code processSOW}/{@code processCommon}/{@code processSDD}/DOS mapping). The invariant skeleton
 * lives in {@code RequestLifecycleService}; each strategy supplies the type-specific behaviour.
 *
 * <p>Spring auto-wires all implementations into a {@code Map<RequestType, SowStrategy>} keyed by
 * {@link #type()}.
 */
public interface SowStrategy {

    RequestType type();

    /** AUTH only — wrap the whole pipeline in a transaction (commit/rollback). SOW/DOS are not. */
    default boolean isTransactional() {
        return false;
    }

    /** AUTH only — create the eProject opportunity/project before mapping. */
    default boolean createsProject() {
        return false;
    }

    /**
     * SDD branch skips the IPT import/validate path (it builds from material-code/seat-count
     * fields instead). Default: import the IPT.
     */
    default boolean skipImport(AsdSsSowRequest rec) {
        return false;
    }

    /**
     * Bind opportunity / set user before field mapping. SOW: {@code setOpportunity} (GetOpportunityByOTN);
     * AUTH: project already built; DOS: nothing.
     */
    default void prepare(AsdSsSowRequest rec, InterviewContext ctx) {
    }

    /**
     * Map request fields into the interview context — the heart of each page's {@code processSOW}/
     * {@code processCommon}/{@code processSDD} or the DOS Budgetary mapping. May throw a
     * {@link com.avaya.eproject.iso.sow.lifecycle.BusinessException} for missing required fields
     * (e.g. customer name), which becomes {@code code 1}.
     */
    void mapRequestToInterview(AsdSsSowRequest rec, InterviewContext ctx);

    /**
     * AUTH post-document steps: store IPT/RQT attachments, save interview, save auth info, maybe
     * create task request. No-op for SOW/DOS.
     */
    default void afterDocument(AsdSsSowRequest rec, InterviewContext ctx) {
    }
}
