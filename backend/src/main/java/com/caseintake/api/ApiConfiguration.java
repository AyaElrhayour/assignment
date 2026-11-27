package com.caseintake.api;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApiConfiguration {

    @Bean
    Catalog catalog(PathsProperties paths) {
        return CatalogLoader.load(paths.catalogFile());
    }
}
