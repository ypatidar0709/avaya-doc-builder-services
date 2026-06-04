package com.avaya.eproject.iso.sow.lifecycle.strategy;

import com.avaya.eproject.iso.sow.config.DocBuilderProperties;
import com.avaya.eproject.iso.sow.data.entity.AsdSsSowRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateFormatTest {

    private final SowRequestStrategy strategy =
            new SowRequestStrategy(null, null, new DocBuilderProperties(null, null, null, null, null, null, null, null));

    private AsdSsSowRequest req(String simpleSow, String agency) {
        AsdSsSowRequest rec = newRequest();
        set(rec, "simpleSow", simpleSow);
        set(rec, "agency", agency);
        return rec;
    }

    @Test
    void isdMapsToIsdAps() {
        assertThat(strategy.resolveTemplateFormat(req("ISD", "Wholesale"))).isEqualTo("ISD - APS");
    }

    @Test
    void bsdMapsToBsdAps() {
        assertThat(strategy.resolveTemplateFormat(req("BSD", "Wholesale"))).isEqualTo("BSD - APS");
    }

    @Test
    void govtMapsToGovtAps() {
        assertThat(strategy.resolveTemplateFormat(req("GOVT", "Wholesale"))).isEqualTo("Govt - APS");
    }

    @Test
    void retailAgencyAppendsSuffix() {
        assertThat(strategy.resolveTemplateFormat(req("ISD", "Retail"))).isEqualTo("ISD - APS - Retail");
    }

    // ---- reflection helpers (entity has package-private fields, no setters) ----

    private static AsdSsSowRequest newRequest() {
        try {
            var ctor = AsdSsSowRequest.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(AsdSsSowRequest rec, String field, Object value) {
        try {
            Field f = AsdSsSowRequest.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(rec, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
