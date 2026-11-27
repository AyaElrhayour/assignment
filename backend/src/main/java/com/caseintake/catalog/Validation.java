package com.caseintake.catalog;

import java.math.BigDecimal;

/** Optional validation keys of a field; any member may be null. */
public record Validation(String pattern, BigDecimal min, BigDecimal max) {}
