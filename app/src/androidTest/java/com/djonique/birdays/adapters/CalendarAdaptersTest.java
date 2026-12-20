/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.adapters;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.djonique.birdays.models.Person;
import com.djonique.birdays.utils.BirthdayCalendar;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Instrumented tests for the calendar adapters' granular notifications and age preference.
 */
@RunWith(AndroidJUnit4.class)
public class CalendarAdaptersTest {

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private static Person person(String name, LocalDate birth) {
        long date = birth.atTime(12, 0).atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        return new Person(name, date, false, null, null);
    }

    @Test
    public void calendarPersonsAdapter_submitAndModeChanges_useGranularNotifications() {
        CalendarPersonsAdapter adapter = new CalendarPersonsAdapter(
                context(), "0", person -> { });
        RecordingObserver observer = new RecordingObserver();
        adapter.registerAdapterDataObserver(observer);

        LocalDate birth = LocalDate.of(1990, 5, 15);
        List<Person> persons = Arrays.asList(person("Alice", birth), person("Bob", birth));
        adapter.submit(persons);

        assertEquals(0, observer.changedCount);
        assertEquals(2, adapter.getItemCount());

        int notificationsAfterFirstSubmit = observer.totalNotifications();
        adapter.submit(new ArrayList<>(persons));
        assertEquals("identical submit must not notify",
                notificationsAfterFirstSubmit, observer.totalNotifications());

        adapter.setDisplayedAge("1");
        assertEquals(0, observer.changedCount);
        assertEquals(notificationsAfterFirstSubmit + 1, observer.totalNotifications());

        adapter.setDisplayedAge("1");
        assertEquals("unchanged mode must not notify",
                notificationsAfterFirstSubmit + 1, observer.totalNotifications());

        adapter.submit(Collections.emptyList());
        assertEquals(0, observer.changedCount);
        assertEquals(0, adapter.getItemCount());
    }

    @Test
    public void calendarMonthAdapter_setPersons_notifiesWithPayloadOnlyWhenChanged() {
        LocalDate today = LocalDate.now();
        CalendarMonthAdapter adapter = new CalendarMonthAdapter(
                context(), DayOfWeek.MONDAY, today, today, date -> { });
        RecordingObserver observer = new RecordingObserver();
        adapter.registerAdapterDataObserver(observer);

        adapter.setPersons(Collections.emptyList());
        assertEquals("empty lookup must not notify", 0, observer.totalNotifications());

        LocalDate birth = LocalDate.of(1990, today.getMonthValue(), today.getDayOfMonth());
        adapter.setPersons(Collections.singletonList(person("Alice", birth)));

        assertEquals(0, observer.changedCount);
        assertEquals(1, observer.payloadChangedCount);
        assertEquals(0, observer.lastPositionStart);
        assertEquals(BirthdayCalendar.TOTAL_MONTHS, observer.lastItemCount);

        adapter.setPersons(Collections.singletonList(person("Alice", birth)));
        assertEquals("unchanged lookup must not notify", 1, observer.totalNotifications());
    }

    private static final class RecordingObserver extends RecyclerView.AdapterDataObserver {
        private int changedCount;
        private int changedWithoutPayloadCount;
        private int payloadChangedCount;
        private int insertedCount;
        private int lastPositionStart = -1;
        private int lastItemCount = -1;

        @Override
        public void onChanged() {
            changedCount++;
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount) {
            changedWithoutPayloadCount++;
            lastPositionStart = positionStart;
            lastItemCount = itemCount;
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount, Object payload) {
            payloadChangedCount++;
            lastPositionStart = positionStart;
            lastItemCount = itemCount;
        }

        @Override
        public void onItemRangeInserted(int positionStart, int itemCount) {
            insertedCount++;
            lastPositionStart = positionStart;
            lastItemCount = itemCount;
        }

        @Override
        public void onItemRangeRemoved(int positionStart, int itemCount) {
            lastPositionStart = positionStart;
            lastItemCount = itemCount;
        }

        int totalNotifications() {
            return changedCount + changedWithoutPayloadCount + payloadChangedCount
                    + insertedCount;
        }
    }
}
