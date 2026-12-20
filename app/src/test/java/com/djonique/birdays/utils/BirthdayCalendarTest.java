/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.djonique.birdays.models.Person;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * JVM tests for {@link BirthdayCalendar}: month positions, month grids, recurring birthdays and
 * the February 29 rule (observed on February 28 in non-leap years).
 */
public class BirthdayCalendarTest {

    private static long millis(LocalDate date) {
        return date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static Person person(String name, LocalDate birth) {
        return new Person(name, millis(birth), false, null, null);
    }

    // ------------------------------------------------------------------ months

    @Test
    public void positionFor_validYearAndMonth_roundTrips() {
        assertEquals(0, BirthdayCalendar.positionFor(1900, Calendar.JANUARY));
        assertEquals(BirthdayCalendar.TOTAL_MONTHS - 1,
                BirthdayCalendar.positionFor(2100, Calendar.DECEMBER));

        int position = BirthdayCalendar.positionFor(2026, Calendar.DECEMBER);
        assertEquals(2026, BirthdayCalendar.yearFor(position));
        assertEquals(Calendar.DECEMBER, BirthdayCalendar.monthFor(position));
    }

    @Test
    public void positionFor_outOfRange_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayCalendar.positionFor(1899, Calendar.JANUARY));
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayCalendar.positionFor(2101, Calendar.JANUARY));
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayCalendar.positionFor(2026, 12));
    }

    @Test
    public void positionForDateClamped_outOfRangeYears_clampsToSupportedRange() {
        assertEquals(BirthdayCalendar.positionFor(1900, Calendar.MARCH),
                BirthdayCalendar.positionForDateClamped(LocalDate.of(1800, 3, 10)));
        assertEquals(BirthdayCalendar.positionFor(2100, Calendar.MARCH),
                BirthdayCalendar.positionForDateClamped(LocalDate.of(2200, 3, 10)));
    }

    @Test
    public void positionFor_boundaryMonths_roundTrip() {
        int first = BirthdayCalendar.positionFor(LocalDate.of(1900, 1, 1));
        int last = BirthdayCalendar.positionFor(LocalDate.of(2100, 12, 31));
        assertEquals(0, first);
        assertEquals(BirthdayCalendar.TOTAL_MONTHS - 1, last);
        assertEquals(1900, BirthdayCalendar.yearFor(first));
        assertEquals(Calendar.JANUARY, BirthdayCalendar.monthFor(first));
        assertEquals(2100, BirthdayCalendar.yearFor(last));
        assertEquals(Calendar.DECEMBER, BirthdayCalendar.monthFor(last));
        assertTrue(BirthdayCalendar.isSupported(LocalDate.of(1900, 1, 1)));
        assertTrue(BirthdayCalendar.isSupported(LocalDate.of(2100, 12, 31)));
        assertFalse(BirthdayCalendar.isSupported(LocalDate.of(1899, 12, 31)));
        assertFalse(BirthdayCalendar.isSupported(LocalDate.of(2101, 1, 1)));
    }

    @Test
    public void buildMonthDays_boundaryMonths_containEveryDayAndFullGrid() {
        List<LocalDate> january1900 = BirthdayCalendar.buildMonthDays(1900, Calendar.JANUARY,
                DayOfWeek.MONDAY);
        assertEquals(BirthdayCalendar.GRID_SIZE, january1900.size());
        assertTrue(january1900.contains(LocalDate.of(1900, 1, 1)));
        assertTrue(january1900.contains(LocalDate.of(1900, 1, 31)));

        List<LocalDate> december2100 = BirthdayCalendar.buildMonthDays(2100, Calendar.DECEMBER,
                DayOfWeek.MONDAY);
        assertEquals(BirthdayCalendar.GRID_SIZE, december2100.size());
        assertTrue(december2100.contains(LocalDate.of(2100, 12, 1)));
        assertTrue(december2100.contains(LocalDate.of(2100, 12, 31)));
    }

    @Test
    public void buildMonthDays_december2026_mondayFirst_startsOnPreviousMonth() {
        List<LocalDate> days = BirthdayCalendar.buildMonthDays(2026, Calendar.DECEMBER,
                DayOfWeek.MONDAY);

        assertEquals(BirthdayCalendar.GRID_SIZE, days.size());
        // December 1, 2026 is a Tuesday, so the grid starts on Monday, November 30.
        assertEquals(LocalDate.of(2026, 11, 30), days.get(0));
        assertEquals(LocalDate.of(2026, 12, 1), days.get(1));
        assertEquals(LocalDate.of(2026, 12, 31), days.get(31));
        assertEquals(LocalDate.of(2027, 1, 10), days.get(41));
    }

    @Test
    public void buildMonthDays_december2026_sundayFirst_startsOnPreviousMonth() {
        List<LocalDate> days = BirthdayCalendar.buildMonthDays(2026, Calendar.DECEMBER,
                DayOfWeek.SUNDAY);

        // Sunday-first grid has two leading days before Tuesday, December 1.
        assertEquals(LocalDate.of(2026, 11, 29), days.get(0));
        assertEquals(LocalDate.of(2026, 12, 1), days.get(2));
        assertEquals(LocalDate.of(2027, 1, 9), days.get(41));
    }

    @Test
    public void buildMonthDays_februaryLeapYear_containsLeapDay() {
        List<LocalDate> days = BirthdayCalendar.buildMonthDays(2024, Calendar.FEBRUARY,
                DayOfWeek.MONDAY);

        assertEquals(BirthdayCalendar.GRID_SIZE, days.size());
        assertTrue(days.contains(LocalDate.of(2024, 2, 29)));
        assertEquals(LocalDate.of(2024, 2, 1), days.get(3));
    }

    @Test
    public void clampDayToMonth_shorterMonth_clampsDay() {
        LocalDate january31 = LocalDate.of(2026, 1, 31);

        assertEquals(LocalDate.of(2026, 2, 28),
                BirthdayCalendar.clampDayToMonth(january31, 2026, Calendar.FEBRUARY));
        assertEquals(LocalDate.of(2024, 2, 29),
                BirthdayCalendar.clampDayToMonth(january31, 2024, Calendar.FEBRUARY));
        assertEquals(LocalDate.of(2026, 4, 30),
                BirthdayCalendar.clampDayToMonth(january31, 2026, Calendar.APRIL));
        assertEquals(LocalDate.of(2026, 5, 31),
                BirthdayCalendar.clampDayToMonth(january31, 2026, Calendar.MAY));
    }

    @Test
    public void dayOfWeekFromCalendar_mapsCalendarConstants() {
        assertEquals(DayOfWeek.SUNDAY,
                BirthdayCalendar.dayOfWeekFromCalendar(Calendar.SUNDAY));
        assertEquals(DayOfWeek.MONDAY,
                BirthdayCalendar.dayOfWeekFromCalendar(Calendar.MONDAY));
        assertEquals(DayOfWeek.SATURDAY,
                BirthdayCalendar.dayOfWeekFromCalendar(Calendar.SATURDAY));
    }

    // --------------------------------------------------------------- birthdays

    @Test
    public void hasBirthdayOn_sameMonthAndDay_otherYear_returnsTrue() {
        Person alice = person("Alice", LocalDate.of(1990, 5, 15));

        assertTrue(BirthdayCalendar.hasBirthdayOn(alice, LocalDate.of(2026, 5, 15)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(alice, LocalDate.of(2026, 5, 16)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(alice, LocalDate.of(2026, 4, 15)));
    }

    @Test
    public void hasBirthdayOn_february29_leapAndNonLeapYears() {
        Person leapling = person("Leap", LocalDate.of(2000, 2, 29));

        assertTrue(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2024, 2, 29)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2024, 2, 28)));
        assertTrue(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2025, 2, 28)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2025, 3, 1)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2025, 2, 27)));
    }

    @Test
    public void ageOn_birthday_returnsAgeTurnedThatYear() {
        Person alice = person("Alice", LocalDate.of(1990, 5, 15));

        assertEquals(36, BirthdayCalendar.ageOn(alice, LocalDate.of(2026, 5, 15)));
        assertEquals(35, BirthdayCalendar.ageOn(alice, LocalDate.of(2025, 5, 15)));
    }

    @Test
    public void ageOn_february29_leapAndNonLeapYears() {
        Person leapling = person("Leap", LocalDate.of(2000, 2, 29));

        assertEquals(24, BirthdayCalendar.ageOn(leapling, LocalDate.of(2024, 2, 29)));
        assertEquals(25, BirthdayCalendar.ageOn(leapling, LocalDate.of(2025, 2, 28)));
        assertTrue(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2025, 2, 28)));
        assertFalse(BirthdayCalendar.hasBirthdayOn(leapling, LocalDate.of(2025, 3, 1)));
    }

    @Test
    public void ageOn_yearUnknown_returnsMinusOne() {
        Person unknown = new Person("Unknown", millis(LocalDate.of(1990, 5, 15)),
                true, null, null);

        assertEquals(-1, BirthdayCalendar.ageOn(unknown, LocalDate.of(2026, 5, 15)));
        // The month/day still takes part in the calendar even without a usable year.
        assertTrue(BirthdayCalendar.hasBirthdayOn(unknown, LocalDate.of(2026, 5, 15)));
    }

    @Test
    public void personsOn_returnsMatchesSortedByName() {
        Person anna = person("Anna", LocalDate.of(1990, 5, 15));
        Person carol = person("Carol", LocalDate.of(1985, 5, 15));
        Person boris = person("Boris", LocalDate.of(2000, 2, 29));
        Person john = person("John", LocalDate.of(1995, 6, 1));
        List<Person> all = Arrays.asList(john, carol, boris, anna);

        List<Person> may15 = BirthdayCalendar.personsOn(all, LocalDate.of(2026, 5, 15));
        assertEquals(2, may15.size());
        assertEquals("Anna", may15.get(0).getName());
        assertEquals("Carol", may15.get(1).getName());

        List<Person> feb28NonLeap = BirthdayCalendar.personsOn(all, LocalDate.of(2025, 2, 28));
        assertEquals(1, feb28NonLeap.size());
        assertEquals("Boris", feb28NonLeap.get(0).getName());

        List<Person> feb28Leap = BirthdayCalendar.personsOn(all, LocalDate.of(2024, 2, 28));
        assertTrue(feb28Leap.isEmpty());

        List<Person> feb29Leap = BirthdayCalendar.personsOn(all, LocalDate.of(2024, 2, 29));
        assertEquals(1, feb29Leap.size());
        assertEquals("Boris", feb29Leap.get(0).getName());
    }

    @Test
    public void personsOn_nullAndEmptyNames_sortedWithoutCrashing() {
        LocalDate day = LocalDate.of(1990, 5, 15);
        Person nullName = new Person(null, millis(day), false, null, null);
        Person emptyName = person("", day);
        Person alice = person("Alice", day);

        List<Person> result = BirthdayCalendar.personsOn(
                Arrays.asList(alice, emptyName, nullName), LocalDate.of(2026, 5, 15));

        assertEquals(3, result.size());
        assertEquals("Alice", result.get(2).getName());
        for (int i = 0; i < 2; i++) {
            String name = result.get(i).getName();
            assertTrue(name == null || name.isEmpty());
        }
    }

    @Test
    public void personsOn_usesCurrentLocaleCollation() {
        Locale original = Locale.getDefault();
        try {
            LocalDate birth = LocalDate.of(1990, 5, 15);
            LocalDate observed = LocalDate.of(2026, 5, 15);
            Person arlig = person("\u00c4rlig", birth);
            Person zoe = person("Zoe", birth);

            // In Swedish Ä is a separate letter after Z; in English it sorts with A.
            Locale.setDefault(Locale.forLanguageTag("sv-SE"));
            List<Person> swedish = BirthdayCalendar.personsOn(
                    Arrays.asList(arlig, zoe), observed);
            assertEquals("Zoe", swedish.get(0).getName());
            assertEquals("\u00c4rlig", swedish.get(1).getName());

            Locale.setDefault(Locale.forLanguageTag("en-US"));
            List<Person> english = BirthdayCalendar.personsOn(
                    Arrays.asList(arlig, zoe), observed);
            assertEquals("\u00c4rlig", english.get(0).getName());
            assertEquals("Zoe", english.get(1).getName());
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void birthdayLookup_marksRecurringAndFebruary29Days() {
        BirthdayCalendar.BirthdayLookup lookup = new BirthdayCalendar.BirthdayLookup(Arrays.asList(
                person("Alice", LocalDate.of(1990, 5, 15)),
                person("Leap", LocalDate.of(2000, 2, 29))));

        assertTrue(lookup.hasBirthday(LocalDate.of(2026, 5, 15)));
        assertFalse(lookup.hasBirthday(LocalDate.of(2026, 5, 16)));
        assertTrue(lookup.hasBirthday(LocalDate.of(2024, 2, 29)));
        assertFalse(lookup.hasBirthday(LocalDate.of(2024, 2, 28)));
        assertTrue(lookup.hasBirthday(LocalDate.of(2025, 2, 28)));
        assertFalse(lookup.hasBirthday(LocalDate.of(2025, 3, 1)));
    }

    @Test
    public void birthdayLookup_emptyList_hasNoBirthdays() {
        BirthdayCalendar.BirthdayLookup lookup =
                new BirthdayCalendar.BirthdayLookup(Collections.emptyList());

        assertFalse(lookup.hasBirthday(LocalDate.of(2026, 12, 19)));
    }
}
