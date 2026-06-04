package com.avaya.eproject.iso.sow.content.macro;

import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.graalvm.polyglot.HostAccess;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The macro root object exposed (via {@code with(root)}) to the GraalVM JS sandbox — the Java port
 * of the ~80 offer-aggregation helpers the legacy {@code <@…@>} macros call (documentbuildercommon.rs §d):
 * {@code sumFields, getFirst, getFirstByLoc, print, sum, sumDouble, calculateFields, compareFields,
 * roundUp/roundDown/roundUpCM, matchesOffers, matchesOffersAndLocation, decode, getDays, getSites,
 * listOffers, getIPPhones(Tot), getSWUpgradeServerCounts, getAAC*, getMM*, cmServers, mmApps,
 * getCMCutoverHours*}, …
 *
 * <p>Only methods annotated {@link HostAccess.Export} are reachable from JS (the engine uses
 * {@link HostAccess#EXPLICIT}). This is a <b>per-request</b> object built over the interview state;
 * it is not a Spring singleton.
 *
 * <p><b>Porting note:</b> the helpers below establish signatures and the value/format conventions
 * (e.g. {@code <0,000,000.00>} zero placeholder, BSD round-up-to-100). The aggregation bodies that
 * walk parsed offers/locations must be ported from documentbuildercommon.rs.
 */
public class OfferMacroRoot {

    /** Legacy zero-price placeholder. */
    public static final String ZERO_PLACEHOLDER = "<0,000,000.00>";

    private final InterviewContext ctx;
    private final List<String> locationNames;
    private final MacroDbSupport dbSupport;
    private final DataAccessor dataAccessor = new DataAccessor();

    // ---- section-id (sid) state, ported from documentbuildercommon.rs §c ----
    private String currentSequence;
    private int headerLevel;
    private int attachmentNumber = -1;
    private final java.util.Map<Integer, String> levelParent = new java.util.HashMap<>();
    private final java.util.Map<Integer, String> levelCurrent = new java.util.HashMap<>();
    private final java.util.Map<Integer, Integer> levelId = new java.util.HashMap<>();
    private String tableOfContents = "";

    public OfferMacroRoot(InterviewContext ctx, List<String> locationNames, MacroDbSupport dbSupport) {
        this.ctx = ctx;
        this.locationNames = locationNames == null ? new ArrayList<>() : locationNames;
        this.dbSupport = dbSupport;
    }

    /** Used by the macro engine's locationRepeater (not exported to JS by name). */
    public List<String> getLocationNames() {
        return locationNames;
    }

    // ---- section numbering / table of contents ----

    /** Set the sequence + header level for the {@code sid()} call about to expand a header. */
    public void setCurrentSection(String sequence, int headerLevel) {
        this.currentSequence = sequence;
        this.headerLevel = headerLevel;
    }

    /** Reset the per-level section counters (legacy {@code sectionIds = {}} before TOC and body passes). */
    public void resetSectionIds() {
        levelParent.clear();
        levelCurrent.clear();
        levelId.clear();
    }

    public void setTableOfContents(String toc) {
        this.tableOfContents = toc == null ? "" : toc;
    }

    /** Legacy {@code showTOC()} — returns the table of contents built before the body pass. */
    @HostAccess.Export
    public String showTOC() {
        return tableOfContents;
    }

    /** Legacy {@code sid()} — the dotted section number for the current header ("1", "2.1", …). */
    @HostAccess.Export
    public String sid() {
        if (currentSequence == null) {
            return "?";
        }
        StringBuilder s = new StringBuilder(currAid());
        s.append(getId(1));
        if (headerLevel > 2) {
            s.append('.').append(getId(2));
        }
        if (headerLevel > 3) {
            s.append('.').append(getId(3));
        }
        if (headerLevel > 4) {
            s.append('.').append(getId(4));
        }
        return s.toString();
    }

    /** Attachment letter prefix; empty for the main body (legacy {@code intToAttachmentId}, JS charAt). */
    private String currAid() {
        if (attachmentNumber < 0) {
            return "";
        }
        return attachmentNumber < 26 ? String.valueOf((char) ('A' + attachmentNumber)) : "?";
    }

    private String getId(int level) {
        String[] seqs = currentSequence.split("\\.");
        StringBuilder seq = new StringBuilder();
        for (int i = 0; i < level && i < seqs.length; i++) {
            if (seq.length() > 0) {
                seq.append('.');
            }
            seq.append(seqs[i]);
        }
        String cur = level < seqs.length ? seqs[level] : "";
        return getIdByLevel(level, seq.toString(), cur);
    }

    /** Legacy {@code getIdByLevel}: sequential counter per level, reset when the parent path changes. */
    private String getIdByLevel(int level, String parent, String seq) {
        String path = currAid() + "-" + parent;
        if (!path.equals(levelParent.get(level))) {
            levelParent.put(level, path);
            levelCurrent.put(level, seq);
            levelId.put(level, 1);
        } else if (!seq.equals(levelCurrent.get(level))) {
            levelCurrent.put(level, seq);
            levelId.put(level, levelId.get(level) + 1);
        }
        return String.valueOf(levelId.get(level));
    }

    // ---- value access ----

    /**
     * Legacy {@code getFirst(accessors, offers)} — first non-empty interview value for the accessor(s).
     * Our interview model is flat (answers under {@code dc.configuration.interview.data.<Sequence>}),
     * so the per-offer scope is collapsed and the {@code offers} argument is ignored. The accessor
     * already carries its {@code data.} prefix (e.g. {@code data.Q_INFINITY_ASC}).
     */
    @HostAccess.Export
    public String getFirst(String accessor, Object offers) {
        return getFirst(accessor);
    }

    @HostAccess.Export
    public String getFirst(String accessor) {
        return ctx.getString("dc.configuration.interview." + accessor, "");
    }

    @HostAccess.Export
    public String getFirstByLoc(String field, String location) {
        return ctx.getData(field + "." + location, "");
    }

    // ---- document headers / labels ----

    /** Legacy {@code templateHeader(sh, bh)} — BSD templates use the budgetary header, else the SOW one. */
    @HostAccess.Export
    public String templateHeader(String sowHeader, String bsdHeader) {
        String tf = ctx.templateFormat();
        return tf != null && tf.contains("BSD") ? bsdHeader : sowHeader;
    }

    /** Legacy {@code offerHeader(directory)} — the offer's SOW display name (OfferSelectUniqueByDirectory). */
    @HostAccess.Export
    public String offerHeader(String directory) {
        return dbSupport == null ? "Unknown" : dbSupport.offerHeader(directory);
    }

    /** Legacy {@code sowdosDisplay(len)} — document-type label, short ({@code "s"}) or long. */
    @HostAccess.Export
    public String sowdosDisplay(String len) {
        String tf = ctx.templateFormat() == null ? "" : ctx.templateFormat();
        boolean shortForm = "s".equals(len);
        if (tf.equals("DOS") || tf.equals("Simple SOW")) {
            return shortForm ? "DOS" : "Description of Services";
        }
        if (tf.contains("ISD")) {
            return shortForm ? "ISD" : "Implementation Services Description";
        }
        return shortForm ? "SOW" : "Statement of Work";
    }

    /** Legacy {@code isWordMode()} — always true in the document build (no blue directions text). */
    @HostAccess.Export
    public boolean isWordMode() {
        return true;
    }

    /** Legacy {@code getContextUrl()} — servlet context base for embedded links; not used in this build. */
    @HostAccess.Export
    public String getContextUrl() {
        return "";
    }

    /**
     * Legacy {@code getPreparedBy(language)} — the centered cover-details block:
     * {@code Project Code}, {@code Prepared By}, {@code SOW Date Prepared} + {@code SOW Version}.
     */
    @HostAccess.Export
    public String getPreparedBy() {
        return getPreparedBy(null);
    }

    @HostAccess.Export
    public String getPreparedBy(Object language) {
        String name = ctx.getData("author.contactName", "");
        if (name == null || name.isBlank()) {
            name = ctx.getData("generatedByName", "");
        }
        String pc = ctx.getString("dc.opportunity.project.projectCode", "");
        if (pc == null || pc.isBlank()) {
            pc = "<b style=\"color: red;\">&lt;xx&gt;</b>";
        }
        String date = formatSowDate(ctx.getData("config_generated_date", ""));
        String version = ctx.getData("version", "1");
        return "<br />"
                + "<div style=\"text-align: center; font-size: 11pt;\">"
                + "<b>Project Code: </b>" + pc + "<br />"
                + "<b>Prepared By: </b>" + (name == null ? "" : name) + "<br />"
                + "<b>SOW Date Prepared: </b>" + date + " <b>SOW Version: </b>V" + version + "<br />"
                + "</div><br /><br />";
    }

    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"};

    /** Format an ISO-ish stored date ({@code yyyy-MM-dd[...]}) as {@code dd-Mon-yyyy}; today if blank. */
    private static String formatSowDate(String stored) {
        java.time.LocalDate d;
        try {
            d = (stored != null && stored.length() >= 10)
                    ? java.time.LocalDate.parse(stored.substring(0, 10))
                    : java.time.LocalDate.now();
        } catch (RuntimeException e) {
            d = java.time.LocalDate.now();
        }
        String mon = MONTHS[d.getMonthValue() - 1].substring(0, 3);
        return String.format("%02d-%s-%d", d.getDayOfMonth(), mon, d.getYear());
    }

    // ---- customer / project identity ----

    @HostAccess.Export
    public String getCustomerContactName() {
        return ctx.getData("customerContact.name", "");
    }

    @HostAccess.Export
    public String getCustomerContactPhone() {
        return ctx.getData("customerContact.phone", "");
    }

    @HostAccess.Export
    public String getCustomerContactEmail() {
        return ctx.getData("customerContact.email", "");
    }

    @HostAccess.Export
    public String getOtnOrSid() {
        return ctx.getString("dc.opportunity.otnOrsId", "");
    }

    /** Legacy {@code getCodeAndOrPT()} — "<code> / <pt>" with TBD fallbacks. */
    @HostAccess.Export
    public String getCodeAndOrPT() {
        String c = trimOr(ctx.getString("dc.opportunity.project.projectCode", ""), "n");
        String pt = trimOr(ctx.getData("ptNumber", ""), "n");
        if (c.equals("n") && !pt.equals("n")) {
            return "TBD / " + pt;
        }
        if (pt.equals("n") && !c.equals("n")) {
            return c + " / TBD";
        }
        if (pt.equals("n") && c.equals("n")) {
            return "";
        }
        return c + " / " + pt;
    }

    private static String trimOr(String s, String fallback) {
        return (s == null || s.trim().isEmpty()) ? fallback : s.trim();
    }

    /** Legacy {@code getTLLanguage(language)} — travel & living paragraph (zero T&L price variant). */
    @HostAccess.Export
    public String getTLLanguage(Object language) {
        return "<p>Avaya anticipates all work will be performed remotely. If on-site support becomes "
                + "necessary as agreed to by the parties, travel and living expenses will be invoiced at "
                + "cost, and in accordance with the Avaya travel policy.</p>";
    }

    /** Legacy {@code getLocationQRNs()} — comma-separated QRNs, or the {@code nbsp;} placeholder. */
    @HostAccess.Export
    public String getLocationQRNs() {
        return "nbsp;";
    }

    /** Legacy {@code exhibitId()} — attachment exhibit number; relies on un-ported traversal state. */
    @HostAccess.Export
    public String exhibitId() {
        return "";
    }

    /** Legacy {@code listOffers(loc)} — {@code <li>} per offer, excluding internal/PM offers. */
    @HostAccess.Export
    public String listOffers() {
        return listOffers(null);
    }

    @HostAccess.Export
    public String listOffers(Object loc) {
        Object names = ctx.get("dc.configuration.interview.data.offerNamesList");
        if (!(names instanceof List<?> list)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Object o : list) {
            String name = String.valueOf(o);
            if (name.isBlank() || name.equals("APSNOW") || name.equals("Travel and Living")
                    || name.equals("Project Management Services")) {
                continue;
            }
            if (sb.indexOf("<li>" + name + "</li>") < 0) {
                sb.append("<li>").append(name).append("</li>");
            }
        }
        return sb.toString();
    }

    /** Legacy {@code getLocationDetailsTable(language)} — the section-3.3 location/work table. */
    @HostAccess.Export
    public String getLocationDetailsTable(Object language) {
        StringBuilder t = new StringBuilder();
        t.append("<table width=\"100%\" border=\"1\" cellspacing=\"0\" style=\"border-collapse: collapse\">")
                .append("<tr>")
                .append("<th style=\"background-color: #D9D9D9; width: 10%;\">Location Number</th>")
                .append("<th style=\"background-color: #D9D9D9; width: 20%;\">Location Name</th>")
                .append("<th style=\"background-color: #D9D9D9; width: 35%;\">Address</th>")
                .append("<th style=\"background-color: #D9D9D9; width: 35%;\">Work to be Performed</th>")
                .append("</tr>");
        String offers = listOffers(null);
        int n = 0;
        for (String loc : locationNames) {
            n++;
            t.append("<tr><td>").append(String.format("%03d", n)).append("</td>")
                    .append("<td>").append(loc == null ? "" : loc).append("</td>")
                    .append("<td>&nbsp;</td>")
                    .append("<td><ul>").append(offers).append("</ul></td></tr>");
        }
        t.append("</table>");
        return t.toString();
    }

    /** Legacy {@code getAvayaCompanyName()} — salesDescription / avayaAddress.name / country-based default. */
    @HostAccess.Export
    public String getAvayaCompanyName() {
        String salesDescription = ctx.getData("salesDescription", "");
        if (salesDescription != null && !salesDescription.isBlank()) {
            return salesDescription;
        }
        String avayaName = ctx.getData("avayaAddress.name", "");
        if (avayaName != null && !avayaName.isBlank()) {
            return avayaName;
        }
        String country = ctx.getString("dc.opportunity.project.customer.country", "");
        return "Canada".equals(country) ? "Avaya Canada Corp." : "Avaya LLC";
    }

    /** Legacy {@code getCustomerNameText()} — CMMC placeholder, else the interview customer name. */
    @HostAccess.Export
    public String getCustomerNameText() {
        String cmmc = ctx.getString("dc.configuration.cmmcSowFlag", "");
        if ("Yes".equals(cmmc)) {
            return "&lt;L_CUSTOMER_NAME&gt;";
        }
        return ctx.getData("customer.name", "Customer");
    }

    /** Legacy {@code businessPartnerHeader(bpr, cr)} — partner header only for APAC + indirect channel. */
    @HostAccess.Export
    public String businessPartnerHeader(String partnerHeader, String customerHeader) {
        String tf = ctx.templateFormat() == null ? "" : ctx.templateFormat();
        String channel = ctx.getString("dc.configuration.interview.data.channel",
                ctx.getString("dc.opportunity.channel", ""));
        boolean apac = tf.equals("APAC - APS") || tf.equals("APAC");
        boolean indirect = "Indirect: 1-Tier".equals(channel) || "Indirect: 2-Tier".equals(channel)
                || "Indirect".equals(channel);
        return apac && indirect ? partnerHeader : customerHeader;
    }

    /**
     * The legacy global {@code data} object — content calls {@code data.get(key[, default])}. Exposed
     * as a property so {@code with(root)} resolves the bare {@code data} identifier to this accessor.
     */
    @HostAccess.Export
    public DataAccessor getData() {
        return dataAccessor;
    }

    /** Read-only view over the interview context for the macro {@code data.get(...)} calls. */
    public final class DataAccessor {
        @HostAccess.Export
        public Object get(String key) {
            return ctx.get(key);
        }

        @HostAccess.Export
        public String get(String key, String defaultValue) {
            String v = ctx.getString(key);
            return v == null ? defaultValue : v;
        }
    }

    // ---- numeric aggregation ----

    @HostAccess.Export
    public double sum(double a, double b) {
        return a + b;
    }

    @HostAccess.Export
    public double sumFields(String... fields) {
        double total = 0;
        for (String f : fields) {
            total += parse(ctx.getData(f, "0"));
        }
        return total;
    }

    @HostAccess.Export
    public double sumDouble(String field) {
        return parse(ctx.getData(field, "0"));
    }

    @HostAccess.Export
    public long roundUp(double value) {
        return (long) Math.ceil(value);
    }

    @HostAccess.Export
    public long roundDown(double value) {
        return (long) Math.floor(value);
    }

    /** BSD rounds up to the nearest 100 (legacy roundUpCM / pricing rule). */
    @HostAccess.Export
    public long roundUpCM(double value) {
        return (long) (Math.ceil(value / 100.0) * 100);
    }

    // ---- predicates / decode ----

    @HostAccess.Export
    public boolean matchesOffers(String csvOfferIds, String offerId) {
        if (csvOfferIds == null || offerId == null) {
            return false;
        }
        for (String id : csvOfferIds.split(",")) {
            if (id.trim().equals(offerId.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Legacy {@code decode(value, k1,v1, k2,v2, …, default)} — Oracle DECODE semantics. */
    @HostAccess.Export
    public String decode(Object value, Object... pairs) {
        String v = value == null ? "" : value.toString();
        int i = 0;
        for (; i + 1 < pairs.length; i += 2) {
            if (v.equals(String.valueOf(pairs[i]))) {
                return String.valueOf(pairs[i + 1]);
            }
        }
        return i < pairs.length ? String.valueOf(pairs[i]) : "";
    }

    // ---- formatting ----

    @HostAccess.Export
    public String print(Object value) {
        return value == null ? "" : value.toString();
    }

    @HostAccess.Export
    public String formatCurrency(double value) {
        if (value == 0) {
            return ZERO_PLACEHOLDER;
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(value);
    }

    private static double parse(String s) {
        if (s == null || s.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(s.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
