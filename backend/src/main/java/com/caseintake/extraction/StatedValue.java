package com.caseintake.extraction;

import com.caseintake.catalog.FieldType;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class StatedValue {
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)*");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final List<String> MONTHS = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug",
            "sep", "oct", "nov", "dec");

    private StatedValue() {}

    static boolean isStated(FieldType type, JsonNode value, List<String> quotes) {
        String text = String.join(" ", quotes).toLowerCase(Locale.ROOT);
        return switch (type) {
            case INTEGER, NUMBER -> value.isNumber() && numbers(text).stream()
                    .anyMatch(n -> n.compareTo(value.decimalValue().abs()) == 0);
            case DATE -> dateStated(value.asText(), text);
            default -> true;
        };
    }

    private static List<BigDecimal> numbers(String text) {
        List<BigDecimal> out = new ArrayList<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String token = m.group();
            String withoutGrouping = token.replace(",", "");
            if (withoutGrouping.indexOf('.') == withoutGrouping.lastIndexOf('.')) {
                out.add(new BigDecimal(withoutGrouping));
            }
            if (token.indexOf('.') < 0 && token.indexOf(',') >= 0 && token.indexOf(',') == token.lastIndexOf(',')) {
                out.add(new BigDecimal(token.replace(',', '.')));
            }
        }
        return out;
    }

    private static List<String> digitRuns(String text) {
        List<String> runs = new ArrayList<>();
        Matcher m = DIGITS.matcher(text);
        while (m.find()) {
            runs.add(m.group());
        }
        return runs;
    }

    private static boolean dateStated(String iso, String text) {
        LocalDate date;
        try {
            date = LocalDate.parse(iso);
        } catch (DateTimeException e) {
            return false;
        }
        List<String> tokens = digitRuns(text);
        String year = Integer.toString(date.getYear());
        boolean yearStated = tokens.contains(year)
                || tokens.stream().anyMatch(t -> t.length() == 2 && year.endsWith(t));
        boolean dayStated = tokens.stream().anyMatch(t -> isSmall(t, date.getDayOfMonth()));
        boolean monthStated = tokens.stream().anyMatch(t -> isSmall(t, date.getMonthValue()))
                || Pattern.compile("\\b" + MONTHS.get(date.getMonthValue() - 1)).matcher(text).find();
        return yearStated && dayStated && monthStated;
    }

    private static boolean isSmall(String token, int expected) {
        return token.length() <= 2 && Integer.parseInt(token) == expected;
    }
}
