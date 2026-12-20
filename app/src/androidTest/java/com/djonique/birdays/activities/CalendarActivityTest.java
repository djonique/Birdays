/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.viewpager2.widget.ViewPager2;

import com.djonique.birdays.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Restores the calendar screen after recreation and verifies the selected month and day survive.
 */
@RunWith(AndroidJUnit4.class)
public class CalendarActivityTest {

    @Test
    public void recreate_restoresSelectedMonthAndDate() {
        try (ActivityScenario<CalendarActivity> scenario =
                     ActivityScenario.launch(CalendarActivity.class)) {
            scenario.onActivity(activity -> {
                ViewPager2 pager = activity.findViewById(R.id.viewpager_calendar);
                pager.setCurrentItem(pager.getCurrentItem() + 1, false);
            });

            final String[] expectedMonth = new String[1];
            final String[] expectedDate = new String[1];
            scenario.onActivity(activity -> {
                expectedMonth[0] = ((TextView) activity.findViewById(
                        R.id.textview_calendar_month)).getText().toString();
                expectedDate[0] = ((TextView) activity.findViewById(
                        R.id.textview_calendar_selected_date)).getText().toString();
            });

            scenario.recreate();

            scenario.onActivity(activity -> {
                assertEquals(expectedMonth[0], ((TextView) activity.findViewById(
                        R.id.textview_calendar_month)).getText().toString());
                assertEquals(expectedDate[0], ((TextView) activity.findViewById(
                        R.id.textview_calendar_selected_date)).getText().toString());
            });
        }
    }

    @Test
    public void personsList_disablesItemAnimations() {
        try (ActivityScenario<CalendarActivity> scenario =
                     ActivityScenario.launch(CalendarActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recyclerview_calendar_persons);
                assertNull("Item animations would replay a stale birthday card",
                        list.getItemAnimator());
            });
        }
    }
}
