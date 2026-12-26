package com.rainwater.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/** Checks and converts text typed by the user. Every problem becomes a clear ServiceException. */
public final class Validation {

    private static final Pattern NUMBER = Pattern.compile("-?(\\d+(\\.\\d*)?|\\.\\d+)");

    private Validation() {
    }

    public static String requireText(String value, String field, int maxLength) throws ServiceException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new ServiceException(field + " is required.");
        }
        if (text.length() > maxLength) {
            throw new ServiceException(field + " must be at most " + maxLength + " characters.");
        }
        return text;
    }

    /** Like requireText, but an empty value is allowed (returns ""). */
    public static String optionalText(String value, String field, int maxLength) throws ServiceException {
        String text = value == null ? "" : value.trim();
        if (text.length() > maxLength) {
            throw new ServiceException(field + " must be at most " + maxLength + " characters.");
        }
        return text;
    }

    /** Parses a plain decimal number such as 12 or 12.5 (no letters, no thousands separators). */
    public static double parseNumber(String value, String field) throws ServiceException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new ServiceException(field + " is required.");
        }
        if (!NUMBER.matcher(text).matches()) {
            throw new ServiceException(field + " must be a number, for example 12.5.");
        }
        double number = Double.parseDouble(text);
        if (!Double.isFinite(number)) {
            throw new ServiceException(field + " is not a valid number.");
        }
        return number;
    }

    /** A number greater than 0 and at most max. */
    public static double positive(String value, String field, double max) throws ServiceException {
        double number = parseNumber(value, field);
        if (number <= 0) {
            throw new ServiceException(field + " must be greater than 0.");
        }
        if (number > max) {
            throw new ServiceException(field + " must not be more than " + format(max) + ".");
        }
        return round2(number);
    }

    /** A number of 0 or more and at most max. */
    public static double nonNegative(String value, String field, double max) throws ServiceException {
        double number = parseNumber(value, field);
        if (number < 0) {
            throw new ServiceException(field + " cannot be negative.");
        }
        if (number > max) {
            throw new ServiceException(field + " must not be more than " + format(max) + ".");
        }
        return round2(number);
    }

    /** A whole number from min to max, for example a number of days. */
    public static int wholeNumber(String value, String field, int min, int max) throws ServiceException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new ServiceException(field + " is required.");
        }
        if (!text.matches("-?\\d{1,9}")) {
            throw new ServiceException(field + " must be a whole number, for example 7.");
        }
        int number = Integer.parseInt(text);
        if (number < min || number > max) {
            throw new ServiceException(field + " must be between " + min + " and " + max + ".");
        }
        return number;
    }

    /** Parses a date written as yyyy-MM-dd, for example 2026-03-15. */
    public static LocalDate parseDate(String value, String field) throws ServiceException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new ServiceException(field + " is required (format yyyy-MM-dd).");
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new ServiceException(field + " is not a valid date. Use yyyy-MM-dd, for example 2026-03-15.");
        }
    }

    /** Like parseDate, but an empty value gives null. */
    public static LocalDate parseOptionalDate(String value, String field) throws ServiceException {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseDate(value, field);
    }

    /** A record date must not be in the future and must not be before the installation date. */
    public static void checkRecordDate(LocalDate date, LocalDate installDate, String field) throws ServiceException {
        if (date.isAfter(LocalDate.now())) {
            throw new ServiceException(field + " cannot be in the future.");
        }
        if (date.isBefore(installDate)) {
            throw new ServiceException(field + " cannot be before the installation date (" + installDate + ").");
        }
    }

    /** Rounds to 2 decimals so stored litres do not collect tiny floating-point errors. */
    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** 12345.6 becomes "12,345.60". */
    public static String format(double value) {
        return String.format(Locale.US, "%,.2f", value);
    }
}
