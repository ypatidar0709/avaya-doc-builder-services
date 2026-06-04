package com.avaya.eproject.iso.sow.lifecycle.strategy;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import com.avaya.eproject.iso.sow.integration.OpportunityService;
import com.avaya.eproject.iso.sow.integration.RequestRefService;
import com.avaya.eproject.iso.sow.lifecycle.BusinessException;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import com.avaya.eproject.iso.sow.lifecycle.RequestType;
import org.springframework.stereotype.Component;

/**
 * Ports asdsowrequest.rs ({@code processCommon} + {@code processSOW} / {@code processSDD}).
 * Non-transactional, no project creation. The SDD branch ({@code requesting_system == "SDD"})
 * skips the IPT import and maps material-code / seat-count fields instead.
 */
@Component
public class SowRequestStrategy implements SowStrategy {

    protected final RequestRefService refService;
    protected final OpportunityService opportunityService;
    protected final DocBuilderProperties properties;

    public SowRequestStrategy(RequestRefService refService,
                              OpportunityService opportunityService,
                              DocBuilderProperties properties) {
        this.refService = refService;
        this.opportunityService = opportunityService;
        this.properties = properties;
    }

    @Override
    public RequestType type() {
        return RequestType.SOW;
    }

    @Override
    public boolean skipImport(AsdSsSowRequest rec) {
        return "SDD".equalsIgnoreCase(rec.getRequestingSystem());
    }

    @Override
    public void prepare(AsdSsSowRequest rec, InterviewContext ctx) {
        opportunityService.bindOpportunityByOtn(rec, ctx);
        if (rec.getUserOid() != null) {
            ctx.put("user.objectID", rec.getUserOid());
        }
        ctx.putData("requesting_system", rec.getRequestingSystem());
    }

    @Override
    public void mapRequestToInterview(AsdSsSowRequest rec, InterviewContext ctx) {
        processCommon(rec, ctx);
        if ("SDD".equalsIgnoreCase(rec.getRequestingSystem())) {
            processSdd(rec, ctx);
        } else {
            processSow(rec, ctx, rec.getRequestingSystem());
        }
    }

    /** asdsowrequest.processCommon — country/language, templateFormat resolution, r3sowVersion=Final. */
    protected void processCommon(AsdSsSowRequest rec, InterviewContext ctx) {
        ctx.put("dc.opportunity.project.customer.country", orDefault(rec.getCountryId(), properties.defaultCountryId()));
        String lang = orDefault(rec.getLanguage(), properties.defaultLanguage());
        ctx.putData("languageCode", lang);

        ctx.putData("templateFormat", resolveTemplateFormat(rec));
        ctx.putData("services_discount", rec.getServicesDiscount());
        ctx.putData("configuration_id", rec.getConfigurationId());
        ctx.put("dc.configurator.interview.data.r3sowVersion", "Final");
    }

    /**
     * templateFormat resolution matrix (plan §2.4 rule 3): isTM → TM; simple_sow ISD/Yes → "ISD - APS";
     * BSD → "BSD - APS"; GOVT → "Govt - APS"; agency Retail → append " - Retail".
     */
    protected String resolveTemplateFormat(AsdSsSowRequest rec) {
        String tf = rec.getTemplateFormat();
        String ss = orDefault(rec.getSimpleSow(), "SOW");
        boolean isTm = "TM".equalsIgnoreCase(rec.getTemplateFormat());
        if (isTm) {
            tf = "TM";
        } else if (ss.equals("ISD") || ss.equals("Yes")) {
            tf = "ISD - APS";
        } else if (ss.equals("BSD")) {
            tf = "BSD - APS";
        } else if (ss.equalsIgnoreCase("GOVT")) {
            tf = "Govt - APS";
        }
        String agency = orDefault(rec.getAgency(), "Wholesale");
        if (agency.equals("Retail")) {
            tf = tf + " - Retail";
        }
        return tf;
    }

    /** asdsowrequest.processSOW — customer/legal-entity mapping; throws if customer name missing. */
    protected void processSow(AsdSsSowRequest rec, InterviewContext ctx, String rs) {
        ctx.put("dc.configuration.name", slash(orDefault(rec.getConfigurationName(), "Self Service Config")));
        ctx.put("dc.opportunity.project.name", slash(rec.getOpportunityName()));
        ctx.put("dc.opportunity.channel", rec.getChannel());
        ctx.put("dc.opportunity.contractDate", rec.getSowExpirationDate());
        ctx.put("dc.opportunity.otnOrsId", rec.getOtn());

        ctx.putData("travel", orDefault(rec.getTravel(), "Included"));
        ctx.putData("sapOrderQuoteNum", rec.getQuotes());
        ctx.putData("masterAgreementRef", rec.getMasterAgreementRef());
        ctx.putData("author.contactName", rec.getGeneratedByName());
        ctx.putData("author.phone", rec.getGeneratedByPhone());
        ctx.putData("author.organization", rec.getGeneratedByOrganization());
        ctx.putData("aps_service_list_price", rec.getApsServiceListPrice());
        ctx.putData("aps_service_net_price", rec.getApsServiceNetPrice());
        ctx.putData("source", "selfserve");
        ctx.putData("salesDescription", rec.getSalesDescription());
        // Cover-details block (getPreparedBy): SOW date + version + generated-by name.
        ctx.putData("config_generated_date", orDefault(rec.getConfigGeneratedDate(), ""));
        ctx.putData("generatedByName", rec.getGeneratedByName());
        ctx.putData("version", "1");

        RequestRefService.CustomerInfo customer = refService.selectCustomer(rec);
        if (customer.name() == null) {
            throw new BusinessException(orDefault(rec.getAgreementWith(), "Agreement With") + " name is required.");
        }
        ctx.putData("customer.name", customer.name());
        ctx.putData("customerContact.name", customer.contactName());
        ctx.putData("customerContact.phone", customer.contactPhone());

        ctx.putData("avayaAddress.contactName", orDefault(rec.getAvayaContact(), "TBD"));
        ctx.putData("avayaAddress.phone", orDefault(rec.getAvayaContactPhone(), "TBD"));

        applyLegalEntity(rec, ctx, rs);
    }

    /** APS/APSQT → returned legal entity; otherwise hard-coded Avaya LLC, Santa Clara (plan §2.4 rule 8). */
    protected void applyLegalEntity(AsdSsSowRequest rec, InterviewContext ctx, String rs) {
        if ("APS".equalsIgnoreCase(rs) || "APSQT".equalsIgnoreCase(rs)) {
            RequestRefService.LegalEntityInfo le = refService.selectLegalEntity(rec);
            ctx.setLegalEntity(le.name(), le.contactName(), le.contactPhone(), le.address(),
                    le.city(), le.state(), le.zip(), le.country());
        } else {
            ctx.setLegalEntity("Avaya LLC.", rec.getGeneratedByName(), rec.getGeneratedByPhone(),
                    "4655 Great America Parkway", "Santa Clara", "CA", "95054-1233",
                    "United States of America");
        }
    }

    /** asdsowrequest.processSDD — material codes + AXP/seat-count user counts. */
    protected void processSdd(AsdSsSowRequest rec, InterviewContext ctx) {
        ctx.putData("packaged", orDefault(rec.getPackaged(), "No"));

        String mcs = orDefault(rec.getMaterialCodes(), "");
        String showGad = orDefault(rec.getShowGad(), "Yes");
        // showGAD=No with all counts present → only the first material code.
        if (showGad.equals("No") && allCountsPresent(rec) && mcs.contains(",")) {
            mcs = mcs.split(",")[0];
        }

        ctx.putData("materialCodes", mcs);
        ctx.putData("showGAD", showGad);
        ctx.putData("GADVersion", orDefault(rec.getGadVersion(), "1"));
        ctx.putData("config_generated_date", orDefault(rec.getConfigGeneratedDate(), ""));
        ctx.putData("generated_by_name", orDefault(rec.getGeneratedByName(), ""));
        ctx.putData("customer_name", orDefault(rec.getCustomerName(), ""));
        ctx.putData("currency", orDefault(rec.getCurrency(), "USD"));
        ctx.putData("allmediauserscount", orDefault(rec.getAllMediaUserCount(), ""));
        ctx.putData("voiceuserscount", orDefault(rec.getVoiceOnlyUserCount(), ""));
        ctx.putData("digitaluserscount", orDefault(rec.getDigitalOnlyUserCount(), ""));
        ctx.putData("standrad1userscount", orDefault(rec.getStandard1UserCount(), ""));
        ctx.putData("axphcguserscount", orDefault(rec.getAxphcgUserCount(), ""));
        ctx.putData("axpworkflowuserscount", orDefault(rec.getAxpworkflowUserCount(), ""));
        ctx.putData("usercount434001", orDefault(rec.getUserCount434001(), ""));
        ctx.putData("usercount434003", orDefault(rec.getUserCount434003(), ""));
        ctx.putData("content434001", orDefault(rec.getContent434001(), ""));
        ctx.putData("content434003", orDefault(rec.getContent434003(), ""));
        ctx.putData("usercntessentialdigital", orDefault(rec.getCntEsseDigital(), ""));
        ctx.putData("usercntessentialvoice", orDefault(rec.getCntEsseVoice(), ""));
        ctx.putData("usercntadvbundles", orDefault(rec.getCntAdvBundles(), ""));
        ctx.putData("usercntaxpessevoice", orDefault(rec.getCntAxpEsseVoice(), ""));
        ctx.putData("usercntaxpessedigital", orDefault(rec.getCntAxpEsseDigital(), ""));
        ctx.putData("usercntaxpadvawe", orDefault(rec.getCntAxpAdvAwe(), ""));
        ctx.putData("usercntaxpultra", orDefault(rec.getCntAxpUltra(), ""));
        ctx.putData("usercntinfinityhybrid", orDefault(rec.getCntInfinityHybrid(), ""));
        ctx.putData("orderdate", orDefault(rec.getOrderDate(), ""));
        ctx.putData("language", orDefault(rec.getLanguage(), "en"));
    }

    private boolean allCountsPresent(AsdSsSowRequest rec) {
        return notZero(rec.getAllMediaUserCount()) && notZero(rec.getVoiceOnlyUserCount())
                && notZero(rec.getDigitalOnlyUserCount()) && notZero(rec.getStandard1UserCount())
                && notZero(rec.getAxphcgUserCount()) && notZero(rec.getAxpworkflowUserCount());
    }

    private boolean notZero(String s) {
        return s != null && !s.equals("0");
    }

    protected static String orDefault(String value, String fallback) {
        return value == null ? fallback : value;
    }

    protected static String slash(String value) {
        return value == null ? null : value.replaceAll("/", "\\\\/");
    }
}
