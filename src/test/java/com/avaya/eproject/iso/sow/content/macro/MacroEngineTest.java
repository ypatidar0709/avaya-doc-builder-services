package com.avaya.eproject.iso.sow.content.macro;

import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MacroEngineTest {

    private final MacroEngine engine = new MacroEngine();

    private OfferMacroRoot root(InterviewContext ctx, List<String> locations) {
        return new OfferMacroRoot(ctx, locations, null);
    }

    @Test
    void expandsInlineExpressionUsingFacadeHelpers() {
        InterviewContext ctx = new InterviewContext();
        ctx.putData("aps_service_net_price", "1234.5");
        String out = engine.expand("Net: <@ formatCurrency(sumDouble('aps_service_net_price')) @>",
                root(ctx, List.of()));
        assertThat(out).isEqualTo("Net: 1,234.50");
    }

    @Test
    void zeroPriceRendersLegacyPlaceholder() {
        InterviewContext ctx = new InterviewContext();
        String out = engine.expand("<@ formatCurrency(0) @>", root(ctx, List.of()));
        assertThat(out).isEqualTo(OfferMacroRoot.ZERO_PLACEHOLDER);
    }

    @Test
    void preprocessIncludesBlockOnlyWhenTruthy() {
        InterviewContext ctx = new InterviewContext();
        String tmpl = "{{preprocess matchesOffers('A,B','B')}}KEEP{{/preprocess}}"
                + "{{preprocess matchesOffers('A,B','Z')}}DROP{{/preprocess}}";
        assertThat(engine.expand(tmpl, root(ctx, List.of()))).isEqualTo("KEEP");
    }

    @Test
    void locationRepeaterRepeatsPerLocation() {
        InterviewContext ctx = new InterviewContext();
        String tmpl = "{{locationRepeater}}[@#@]{{/locationRepeater}}";
        String out = engine.expand(tmpl, root(ctx, List.of("NYC", "LON")));
        assertThat(out).isEqualTo("[location NYC][location LON]");
    }

    @Test
    void macroErrorRendersRedSpanInsteadOfThrowing() {
        InterviewContext ctx = new InterviewContext();
        String out = engine.expand("<@ thisHelperDoesNotExist() @>", root(ctx, List.of()));
        assertThat(out).contains("macro error");
    }
}
