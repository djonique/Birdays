/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.djonique.birdays.database.DbHelper;
import com.djonique.birdays.models.Person;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;

@RunWith(AndroidJUnit4.class)
public class WidgetViewsFactoryInstrumentedTest {

    private Context context;
    private Person person;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();

        Calendar birthday = Calendar.getInstance();
        birthday.add(Calendar.DAY_OF_YEAR, 2);
        person = new Person("Widget Test Person", birthday.getTimeInMillis(), false, "", "");

        try (DbHelper dbHelper = DbHelper.getInstance(context)) {
            dbHelper.addRecord(person);
        }
    }

    @After
    public void tearDown() {
        if (person != null) {
            try (DbHelper dbHelper = DbHelper.getInstance(context)) {
                dbHelper.removeRecord(person.getTimeStamp());
            }
        }
    }

    @Test
    public void factoryLifecycle_onDataSetChangedAfterOnDestroy_doesNotThrowNpe() {
        WidgetViewsFactory factory = new WidgetViewsFactory(context);
        factory.onCreate();
        factory.onDataSetChanged();

        assertNotNull(factory.getViewAt(0));

        factory.onDestroy();
        assertEquals(0, factory.getCount());

        // Ensure calling onDataSetChanged after onDestroy works safely without throwing NPE.
        factory.onDataSetChanged();
    }
}
