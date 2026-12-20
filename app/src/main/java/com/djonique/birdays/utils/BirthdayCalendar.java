/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.utils;

import androidx.annotation.NonNull;

import com.djonique.birdays.models.Person;

import java.text.Collator;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure calendar math for the birthday calendar screen.
 *
 * <p>Months are addressed by a linear position so the pager can scroll endlessly in both
 * directions: position {@code (year - MIN_YEAR) * 12 + month}, where {@code month} is the
 * zero-based {@link Calendar} month ({@link Calendar#JANUARY} = 0). It contains no Android view
 * code and can be covered by plain JVM tests.</p>
 *
 * <p>February 29 is observed on February 28 in non-leap years; in leap years it is shown on
 * February 29 only.</p>
 */
public final class BirthdayCalendar {

    public static final int MIN_YEAR = 1900;
    public static final int MAX_YEAR = 2100;
    public static final int TOTAL_MONTHS = (MAX_YEAR - MIN_YEAR + 1) * 12;
    /**
     * A month grid always has six rows of seven days, so the pager never changes height and
     * every month has room for its first and last days plus trailing adjacent-month days.
     */
    public static final int DAYS_IN_WEEK = 7;
    public static final int GRID_SIZE = 42;

    private BirthdayCalendar() {
    }

    // ------------------------------------------------------------------ months

    /**
     * @param month zero-based month, {@link Calendar#JANUARY} = 0
     */
    public static int positionFor(int year, int month) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new IllegalArgumentException("Year out of supported range: " + year);
        }
        if (month < Calendar.JANUARY || month > Calendar.DECEMBER) {
            throw new IllegalArgumentException("Month out of range: " + month);
        }
        return (year - MIN_YEAR) * 12 + month;
    }

    public static int positionFor(@NonNull LocalDate date) {
        return positionFor(date.getYear(), date.getMonthValue() - 1);
    }

    /**
     * Like {@link #positionFor(LocalDate)} but clamps a device date outside the supported range
     * to the nearest supported month instead of failing. Used for "today" on first launch.
     */
    public static int positionForDateClamped(@NonNull LocalDate date) {
        int year = Math.max(MIN_YEAR, Math.min(MAX_YEAR, date.getYear()));
        return positionFor(year, date.getMonthValue() - 1);
    }

    public static int yearFor(int position) {
        return MIN_YEAR + position / 12;
    }

    /**
     * @return zero-based month, {@link Calendar#JANUARY} = 0
     */
    public static int monthFor(int position) {
        return position % 12;
    }

    public static boolean isSupported(@NonNull LocalDate date) {
        return date.getYear() >= MIN_YEAR && date.getYear() <= MAX_YEAR;
    }

    /**
     * Converts {@link Calendar#getFirstDayOfWeek()} ({@link Calendar#SUNDAY} = 1 ..
     * {@link Calendar#SATURDAY} = 7) into a {@link DayOfWeek}.
     */
    @NonNull
    public static DayOfWeek dayOfWeekFromCalendar(int calendarDayOfWeek) {
        // DayOfWeek: MONDAY = 1 .. SUNDAY = 7.
        return DayOfWeek.of((calendarDayOfWeek + 5) % 7 + 1);
    }

    /**
     * Builds the 42 dates shown on a month page: leading days of the previous month, every day
     * of the requested month, and trailing days of the following month.
     *
     * @param month zero-based month, {@link Calendar#JANUARY} = 0
     */
    @NonNull
    public static List<LocalDate> buildMonthDays(int year, int month,
                                                 @NonNull DayOfWeek firstDayOfWeek) {
        YearMonth yearMonth = YearMonth.of(year, month + 1);
        LocalDate firstOfMonth = yearMonth.atDay(1);
        int offset = (firstOfMonth.getDayOfWeek().getValue() - firstDayOfWeek.getValue() + 7) % 7;
        LocalDate gridStart = firstOfMonth.minusDays(offset);

        List<LocalDate> days = new ArrayList<>(GRID_SIZE);
        for (int i = 0; i < GRID_SIZE; i++) {
            days.add(gridStart.plusDays(i));
        }
        return days;
    }

    /**
     * Moves the selected day into another month, clamping it to the last day when the target
     * month is shorter (January 31 -> February 28/29).
     *
     * @param month zero-based target month
     */
    @NonNull
    public static LocalDate clampDayToMonth(@NonNull LocalDate source, int year, int month) {
        int length = YearMonth.of(year, month + 1).lengthOfMonth();
        int day = Math.min(source.getDayOfMonth(), length);
        return LocalDate.of(year, month + 1, day);
    }

    // --------------------------------------------------------------- birthdays

    /**
     * The local calendar date on which the person was born. Stored timestamps are absolute
     * milliseconds, so the local time zone decides the day, matching {@link Person#getDay()}.
     */
    @NonNull
    public static LocalDate birthDateOf(@NonNull Person person) {
        return Instant.ofEpochMilli(person.getDate())
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }

    public static boolean hasBirthdayOn(@NonNull Person person, @NonNull LocalDate date) {
        LocalDate birth = birthDateOf(person);
        if (birth.getMonthValue() != date.getMonthValue()) {
            return false;
        }
        if (birth.getDayOfMonth() == date.getDayOfMonth()) {
            return true;
        }
        // February 29 is observed on February 28 in non-leap years.
        return birth.getMonthValue() == 2 && birth.getDayOfMonth() == 29
                && date.getDayOfMonth() == 28 && !date.isLeapYear();
    }

    /**
     * The age the person turns on {@code date} (normally their birthday in that year).
     *
     * @return {@code -1} when the birth year is unknown, because no age can be derived then
     */
    public static int ageOn(@NonNull Person person, @NonNull LocalDate date) {
        if (person.isYearUnknown()) {
            return -1;
        }
        return date.getYear() - birthDateOf(person).getYear();
    }

    /**
     * Everyone from {@code persons} whose birthday falls on {@code date}, sorted by name for
     * the current locale.
     */
    @NonNull
    public static List<Person> personsOn(@NonNull List<Person> persons, @NonNull LocalDate date) {
        List<Person> result = new ArrayList<>();
        for (Person person : persons) {
            if (person != null && hasBirthdayOn(person, date)) {
                result.add(person);
            }
        }
        final Collator collator = Collator.getInstance(Locale.getDefault());
        result.sort((first, second) -> collator.compare(safeName(first), safeName(second)));
        return result;
    }

    @NonNull
    private static String safeName(Person person) {
        return person.getName() == null ? "" : person.getName();
    }

    /**
     * Precomputed month/day index of all birthdays, used to decorate month grids without
     * scanning the whole person list for every one of the 42 cells.
     */
    public static final class BirthdayLookup {

        private final Set<Integer> leapYearKeys = new HashSet<>();
        private final Set<Integer> commonYearKeys = new HashSet<>();

        public BirthdayLookup(@NonNull List<Person> persons) {
            for (Person person : persons) {
                if (person == null) {
                    continue;
                }
                LocalDate birth = birthDateOf(person);
                int month = birth.getMonthValue();
                int day = birth.getDayOfMonth();
                if (month == 2 && day == 29) {
                    leapYearKeys.add(dayKey(2, 29));
                    commonYearKeys.add(dayKey(2, 28));
                } else {
                    int key = dayKey(month, day);
                    leapYearKeys.add(key);
                    commonYearKeys.add(key);
                }
            }
        }

        public boolean hasBirthday(@NonNull LocalDate date) {
            Set<Integer> keys = date.isLeapYear() ? leapYearKeys : commonYearKeys;
            return keys.contains(dayKey(date.getMonthValue(), date.getDayOfMonth()));
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof BirthdayLookup lookup)) {
                return false;
            }
            return leapYearKeys.equals(lookup.leapYearKeys)
                    && commonYearKeys.equals(lookup.commonYearKeys);
        }

        @Override
        public int hashCode() {
            return 31 * leapYearKeys.hashCode() + commonYearKeys.hashCode();
        }

        private static int dayKey(int month, int day) {
            return month * 32 + day;
        }
    }
}
