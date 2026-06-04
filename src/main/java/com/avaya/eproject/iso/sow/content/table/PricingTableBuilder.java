package com.avaya.eproject.iso.sow.content.table;

import com.avaya.eproject.iso.sow.content.macro.OfferMacroRoot;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.springframework.stereotype.Component;

/**
 * Porting seam for the legacy {@code getPricingTable(language)} (documentbuildercommon.rs §Pricing):
 * Description / Net Price / T&amp;L estimate / Grand Total columns, "exclusive of taxes" note,
 * BSD round-up-to-100, {@code <0,000,000.00>} placeholder when a price is zero.
 *
 * <p>Returns an HTML table fragment that is merged into the assembled document body. Sibling
 * builders ({@code PhasingTableBuilder}, {@code LocationDetailsTableBuilder},
 * {@code SddSeatCountTableBuilder}) follow the same shape.
 */
@Component
public class PricingTableBuilder {

    public String build(InterviewContext ctx, OfferMacroRoot root, String language) {
        // TODO(port): getSOWCostList/Net/Discount + getPricingTable layout from documentbuildercommon.rs.
        String netPrice = root.formatCurrency(parse(ctx.getData("aps_service_net_price", "0")));
        String listPrice = root.formatCurrency(parse(ctx.getData("aps_service_list_price", "0")));
        return """
                <table class="pricingTable">
                  <tr><th>Description</th><th>List Price</th><th>Net Price</th></tr>
                  <tr><td>Avaya Professional Services</td><td>%s</td><td>%s</td></tr>
                </table>
                <p>All prices are exclusive of taxes.</p>
                """.formatted(listPrice, netPrice);
    }

    private static double parse(String s) {
        try {
            return s == null || s.isBlank() ? 0 : Double.parseDouble(s.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
