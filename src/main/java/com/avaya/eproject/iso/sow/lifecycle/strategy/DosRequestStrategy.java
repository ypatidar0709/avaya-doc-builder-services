package com.avaya.eproject.iso.sow.lifecycle.strategy;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.lifecycle.BusinessException;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;
import org.springframework.stereotype.Component;

/**
 * Ports asddosrequest.rs — budgetary/DOS document. No opportunity/project, no attachments, no commit.
 * Forces {@code templateFormat=Budgetary} and {@code r3sowVersion=Budgetary}; requires
 * {@code customer_name}; uses the lightweight config profile (not the full interview DP pair).
 */
@Component
public class DosRequestStrategy implements SowStrategy {

    private final DocBuilderProperties properties;

    public DosRequestStrategy(DocBuilderProperties properties) {
        this.properties = properties;
    }

    @Override
    public RequestType type() {
        return RequestType.DOS;
    }

    @Override
    public void mapRequestToInterview(AsdSsSowRequest rec, InterviewContext ctx) {
        String customerName = rec.getCustomerName();
        if (customerName == null) {
            String label = rec.getAgreementWith() == null ? "" : rec.getAgreementWith();
            throw new BusinessException(label + " name is required.");
        }

        ctx.put("dc.opportunity.project.customer.country",
                rec.getCountryId() == null ? properties.defaultCountryId() : rec.getCountryId());
        ctx.putData("languageCode", rec.getLanguage() == null ? properties.defaultLanguage() : rec.getLanguage());

        ctx.putData("templateFormat", "Budgetary");
        ctx.putData("author.contactName", rec.getGeneratedByName());
        ctx.putData("author.organization", rec.getGeneratedByOrganization());
        ctx.putData("customer.name", customerName);
        ctx.putData("source", "selfserve");
        ctx.put("dc.configurator.interview.data.r3sowVersion", "Budgetary");
        ctx.put("temp.rqt_file_name", rec.getRqtFileName());
    }
}
