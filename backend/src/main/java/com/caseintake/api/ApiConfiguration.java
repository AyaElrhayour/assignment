package com.caseintake.api;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApiConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ReviewStore reviewStore(PathsProperties paths, Clock clock) {
        return new ReviewStore(paths.reviewDir(), clock);
    }

    @Bean
    Catalog catalog(PathsProperties paths) {
        return CatalogLoader.load(paths.catalogFile());
    }
}
