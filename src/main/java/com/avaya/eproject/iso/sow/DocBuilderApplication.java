package com.avaya.eproject.iso.sow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Spring Boot rebuild of the eproject-iso Japple ASD Self-Serve document engine.
 *
 * <p>Replaces the legacy Rhino {@code asd{sow,auth,dos}request.rs} pages plus the
 * {@code *common.rs} engines with a controller + four cohesive services
 * (lifecycle / import / content / render), preserving the upstream
 * {@code …/eproject-iso/japple?PAGE=…&temp.id=…} contract and the
 * {@code ASD_SS_SOW_REQUEST.CODE/MESSAGE/DOCUMENT} write-back semantics.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching
public class DocBuilderApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocBuilderApplication.class, args);
    }
}
