package com.avaya.eproject.iso.sow.lifecycle.strategy;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.integration.AuthService;
import com.avaya.eproject.iso.sow.integration.FileManagerClient;
import com.avaya.eproject.iso.sow.integration.OpportunityService;
import com.avaya.eproject.iso.sow.integration.RequestRefService;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;
import org.springframework.stereotype.Component;

/**
 * Ports asdauthrequest.rs — does everything SOW does, plus creates the opportunity/project, stores
 * IPT/RQT attachments, saves the interview + auth info, optionally creates a task request, and
 * <b>commits the transaction</b> (the only transactional path). Never takes the SDD branch.
 */
@Component
public class AuthRequestStrategy extends SowRequestStrategy {

    private final FileManagerClient fileManager;
    private final AuthService authService;

    public AuthRequestStrategy(RequestRefService refService,
                               OpportunityService opportunityService,
                               DocBuilderProperties properties,
                               FileManagerClient fileManager,
                               AuthService authService) {
        super(refService, opportunityService, properties);
        this.fileManager = fileManager;
        this.authService = authService;
    }

    @Override
    public RequestType type() {
        return RequestType.AUTH;
    }

    @Override
    public boolean isTransactional() {
        return true;
    }

    @Override
    public boolean createsProject() {
        return true;
    }

    @Override
    public boolean skipImport(AsdSsSowRequest rec) {
        return false; // AUTH always imports the IPT
    }

    @Override
    public void prepare(AsdSsSowRequest rec, InterviewContext ctx) {
        // Opportunity/project already built by RequestLifecycleService before the row was reloaded.
        ctx.put("ac.opportunity.project.objectid", rec.getProjectId());
        if (rec.getUserOid() != null) {
            ctx.put("user.objectID", rec.getUserOid());
        }
    }

    @Override
    public void mapRequestToInterview(AsdSsSowRequest rec, InterviewContext ctx) {
        processCommon(rec, ctx);
        processSow(rec, ctx, rec.getRequestingSystem());
        // AUTH additionally carries the MEA id and requesting_system.
        ctx.putData("meaId", rec.getMeaId());
        ctx.putData("requesting_system", rec.getRequestingSystem());
    }

    @Override
    public void afterDocument(AsdSsSowRequest rec, InterviewContext ctx) {
        storeIptAttachment(rec, ctx);
        storeRqtAttachment(rec, ctx);
        // saveSOWAsProjectAttachment is intentionally disabled (KSS 09/05/18 — pricing team attaches their own).
        authService.saveAuthInfo(rec.getObjectId(), ctx.getString("dc.configuration.objectid"), null);
        authService.maybeCreateTaskRequest(rec);
    }

    private void storeIptAttachment(AsdSsSowRequest rec, InterviewContext ctx) {
        byte[] bytes = rec.getIptDocument();
        if (bytes == null) {
            return;
        }
        fileManager.storeFile(new FileManagerClient.Attachment(
                orDefault(rec.getIptFileName(), "IPT File"), bytes, "application/xml", bytes.length,
                null, ctx.getString("user.objectID"), "IPT file", null,
                FileManagerClient.internalFlag(null)));
    }

    private void storeRqtAttachment(AsdSsSowRequest rec, InterviewContext ctx) {
        byte[] doc = rec.getRqtDocument();
        if (doc == null) {
            return;
        }
        fileManager.storeFile(new FileManagerClient.Attachment(
                orDefault(rec.getRqtFileName(), "RQT_File.RQT"), doc, "application/x-zip-compressed", doc.length,
                "RQT", ctx.getString("user.objectID"), "RQT file", null,
                FileManagerClient.internalFlag(null)));
    }
}
