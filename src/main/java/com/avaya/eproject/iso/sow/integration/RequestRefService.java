package com.avaya.eproject.iso.sow.integration;

import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Reference lookups the SOW/AUTH mapping needs: {@code ASDSSRequestCustomerSelect} and
 * {@code ASDSSRequestLegalEntitySelect}, both against {@code ASD_SS_SOW_REQUEST_CUST} joined to
 * {@code COUNTRY}. Ported 1:1 from the legacy {@code *.dbstatement.jmo} named SQL.
 *
 * <p>The customer name is required (the legacy throws "agreement_with name is required" when absent).
 */
@Service
public class RequestRefService {

    /**
     * {@code ASDSSRequestCustomerSelect} — picks the customer row whose {@code type} matches the
     * request's {@code agreement_with}, outer-joined to {@code country} by abbreviation.
     */
    private static final String CUSTOMER_SQL = """
            select c.name,
                   c.address,
                   c.city,
                   c.state as state_province,
                   c.postal_code as zip,
                   cy.objectid as country,
                   c.contact_first_name || ' ' || c.contact_last_name as contact_name,
                   c.contact_phone as contact_phone
              from asd_ss_sow_request r,
                   asd_ss_sow_request_cust c,
                   country cy
             where r.objectid = c.asd_ss_sow_req_oid
               and case
                     when r.agreement_with = 'End Customer' then 'CUSTOMER'
                     when r.agreement_with = 'Distributor' then 'DISTRIBUTOR'
                     when r.agreement_with = 'Business Partner' then 'PARTNER'
                     else 'CUSTOMER'
                   end = c.type
               and c.country = cy.abbreviation(+)
               and r.objectid = ?
               and rownum = 1
            """;

    /** {@code ASDSSRequestLegalEntitySelect} — the {@code type='LEGALENTITY'} row for the request. */
    private static final String LEGAL_ENTITY_SQL = """
            select c.name,
                   c.address,
                   c.city,
                   c.state,
                   c.postal_code as zip,
                   cy.objectid as country,
                   c.contact_first_name || ' ' || c.contact_last_name as contact_name,
                   c.contact_phone as contact_phone
              from asd_ss_sow_request r,
                   asd_ss_sow_request_cust c,
                   country cy
             where r.objectid = c.asd_ss_sow_req_oid
               and c.type = 'LEGALENTITY'
               and c.country = cy.abbreviation(+)
               and r.objectid = ?
               and rownum = 1
            """;

    private final JdbcTemplate jdbc;

    public RequestRefService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public CustomerInfo selectCustomer(AsdSsSowRequest rec) {
        return jdbc.query(CUSTOMER_SQL, rs -> {
            if (!rs.next()) {
                return new CustomerInfo(null, null, null);
            }
            return new CustomerInfo(
                    rs.getString("name"),
                    blankToNull(rs.getString("contact_name")),
                    rs.getString("contact_phone"));
        }, rec.getObjectId());
    }

    public LegalEntityInfo selectLegalEntity(AsdSsSowRequest rec) {
        return jdbc.query(LEGAL_ENTITY_SQL, rs -> {
            if (!rs.next()) {
                return new LegalEntityInfo(null, null, null, null, null, null, null, null);
            }
            return new LegalEntityInfo(
                    rs.getString("name"),
                    blankToNull(rs.getString("contact_name")),
                    rs.getString("contact_phone"),
                    rs.getString("address"),
                    rs.getString("city"),
                    rs.getString("state"),
                    rs.getString("zip"),
                    rs.getString("country"));
        }, rec.getObjectId());
    }

    /** {@code first || ' ' || last} yields a lone space when both parts are null — normalise to null. */
    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    public record CustomerInfo(String name, String contactName, String contactPhone) {
    }

    public record LegalEntityInfo(String name, String contactName, String contactPhone,
                                  String address, String city, String state, String zip, String country) {
    }
}
