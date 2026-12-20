/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.djonique.birdays.R;
import com.djonique.birdays.ad.NativeAdHelper;
import com.djonique.birdays.adapters.CalendarMonthAdapter;
import com.djonique.birdays.adapters.CalendarPersonsAdapter;
import com.djonique.birdays.adapters.FamousFragmentAdapter;
import com.djonique.birdays.models.Person;
import com.djonique.birdays.repository.BirdaysRepository;
import com.djonique.birdays.utils.BirdaysPreferencesManager;
import com.djonique.birdays.utils.BirthdayCalendar;
import com.djonique.birdays.utils.Constants;
import com.djonique.birdays.utils.Utils;
import com.google.android.material.appbar.AppBarLayout;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.nativeads.NativeAd;
import com.yandex.mobile.ads.nativeads.NativeAdLoadListener;
import com.yandex.mobile.ads.nativeads.NativeAdView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Material 3 birthday calendar: a swipeable month pager on top and the birthdays of the
 * selected day below it.
 */
public class CalendarActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_DATE = "STATE_SELECTED_DATE";
    private static final String STATE_MONTH_POSITION = "STATE_MONTH_POSITION";

    private ViewPager2 viewPager;
    private CalendarMonthAdapter monthAdapter;
    private CalendarPersonsAdapter personsAdapter;
    private FamousFragmentAdapter famousAdapter;
    private TextView monthTitleView;
    private TextView selectedDateView;
    private RecyclerView personsRecyclerView;
    private RecyclerView famousRecyclerView;
    private View emptyView;
    private ImageButton previousButton;
    private ImageButton nextButton;
    private NativeAd mNativeAd;

    private List<Person> persons = Collections.emptyList();
    private LocalDate selectedDate;
    private boolean loaded;
    private int loadGeneration;
    private int famousLoadGeneration;
    private String[] monthNames;
    private DateTimeFormatter selectedDateFormatter;
    private String displayedAgeMode = "0";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);
        Utils.setupSystemBarAppearance(this);

        SharedPreferences preferences = BirdaysPreferencesManager.getDefaultSharedPreferences(this);
        Utils.setupDayNightTheme(preferences);

        NativeAdView nativeAdView = findViewById(R.id.native_ad_card);
        if (nativeAdView != null) {
            nativeAdView.setVisibility(View.GONE);
            if (preferences.getBoolean(getString(R.string.show_ads_key), true)) {
                loadNativeAd(nativeAdView);
            }
        }

        CoordinatorLayout container = findViewById(R.id.container_calendar);
        AppBarLayout appBarLayout = findViewById(R.id.appbar_calendar);
        View contentContainer = findViewById(R.id.layout_calendar_content);
        Utils.applySystemBarsInsets(container, appBarLayout, null, contentContainer);

        Toolbar toolbar = findViewById(R.id.toolbar_calendar);
        toolbar.setTitle(R.string.calendar);
        setSupportActionBar(toolbar);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
        }

        monthTitleView = findViewById(R.id.textview_calendar_month);
        selectedDateView = findViewById(R.id.textview_calendar_selected_date);
        viewPager = findViewById(R.id.viewpager_calendar);
        previousButton = findViewById(R.id.imagebutton_calendar_previous);
        nextButton = findViewById(R.id.imagebutton_calendar_next);
        personsRecyclerView = findViewById(R.id.recyclerview_calendar_persons);
        emptyView = findViewById(R.id.layout_calendar_empty);

        monthNames = getResources().getStringArray(R.array.months);
        selectedDateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(Utils.getAppLocale(this));
        displayedAgeMode = preferences.getString(Constants.DISPLAYED_AGE_KEY, "0");

        LocalDate today = LocalDate.now();
        int initialPosition;
        if (savedInstanceState != null) {
            selectedDate = LocalDate.ofEpochDay(savedInstanceState.getLong(
                    STATE_SELECTED_DATE, today.toEpochDay()));
            initialPosition = savedInstanceState.getInt(STATE_MONTH_POSITION,
                    BirthdayCalendar.positionForDateClamped(today));
        } else {
            selectedDate = today;
            initialPosition = BirthdayCalendar.positionForDateClamped(today);
        }
        initialPosition = Math.max(0,
                Math.min(BirthdayCalendar.TOTAL_MONTHS - 1, initialPosition));

        DayOfWeek firstDayOfWeek = BirthdayCalendar.dayOfWeekFromCalendar(
                Calendar.getInstance().getFirstDayOfWeek());
        buildWeekdayHeader(firstDayOfWeek);

        monthAdapter = new CalendarMonthAdapter(this, firstDayOfWeek, selectedDate, today,
                this::onDayClicked);
        viewPager.setAdapter(monthAdapter);
        disablePagerItemAnimator();
        viewPager.setOffscreenPageLimit(1);
        if (viewPager.getCurrentItem() != initialPosition) {
            viewPager.setCurrentItem(initialPosition, false);
        }
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                onMonthSelected(position);
            }
        });
        updateMonthHeader(initialPosition);

        personsAdapter = new CalendarPersonsAdapter(this, displayedAgeMode,
                this::openPersonDetails);
        personsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        // List updates happen while the list can be hidden behind the empty state; keeping the
        // default animator would replay the old card when the next day with birthdays appears.
        personsRecyclerView.setItemAnimator(null);
        personsRecyclerView.setAdapter(personsAdapter);

        famousAdapter = new FamousFragmentAdapter();
        famousRecyclerView = findViewById(R.id.recyclerview_calendar_famous);
        famousRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        // Date changes clear and refill the list; disabling animations avoids stale rows replaying.
        famousRecyclerView.setItemAnimator(null);
        famousRecyclerView.setAdapter(famousAdapter);

        previousButton.setOnClickListener(v -> moveMonthBy(-1));
        nextButton.setOnClickListener(v -> moveMonthBy(1));

        updateSelectedDateUi();
        updatePersonsUi();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
                Utils.overrideCloseTransition(CalendarActivity.this,
                        R.anim.activity_primary_in, R.anim.activity_secondary_out);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences preferences = BirdaysPreferencesManager.getDefaultSharedPreferences(this);
        displayedAgeMode = preferences.getString(Constants.DISPLAYED_AGE_KEY, "0");
        personsAdapter.setDisplayedAge(displayedAgeMode);
        loadPersons();
        loadFamousBornThisDay();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_SELECTED_DATE, selectedDate.toEpochDay());
        outState.putInt(STATE_MONTH_POSITION, viewPager.getCurrentItem());
    }

    @Override
    protected void onDestroy() {
        releaseNativeAd();
        super.onDestroy();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void buildWeekdayHeader(@NonNull DayOfWeek firstDayOfWeek) {
        LinearLayout weekdays = findViewById(R.id.layout_calendar_weekdays);
        weekdays.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        Locale locale = Utils.getAppLocale(this);

        for (int i = 0; i < BirthdayCalendar.DAYS_IN_WEEK; i++) {
            DayOfWeek day = firstDayOfWeek.plus(i);
            String label = day.getDisplayName(TextStyle.SHORT, locale);
            if (!label.isEmpty()) {
                label = label.substring(0, 1).toUpperCase(locale) + label.substring(1);
            }
            TextView view = (TextView) inflater.inflate(R.layout.item_calendar_weekday,
                    weekdays, false);
            view.setText(label);
            weekdays.addView(view);
        }
    }

    private void disablePagerItemAnimator() {
        // ViewPager2 hosts its pages in an internal RecyclerView; disabling the default
        // change animation keeps selection updates instant instead of cross-fading pages.
        if (viewPager.getChildCount() > 0
                && viewPager.getChildAt(0) instanceof RecyclerView internal) {
            internal.setItemAnimator(null);
        }
    }

    private void moveMonthBy(int delta) {
        int target = viewPager.getCurrentItem() + delta;
        if (target < 0 || target >= BirthdayCalendar.TOTAL_MONTHS) {
            return;
        }
        viewPager.setCurrentItem(target, true);
        updateMonthHeader(target);
    }

    private void onMonthSelected(int position) {
        updateMonthHeader(position);
        LocalDate targetDate = BirthdayCalendar.clampDayToMonth(selectedDate,
                BirthdayCalendar.yearFor(position), BirthdayCalendar.monthFor(position));
        if (!targetDate.equals(selectedDate)) {
            selectDate(targetDate);
        }
    }

    private void onDayClicked(@NonNull LocalDate date) {
        if (!BirthdayCalendar.isSupported(date)) {
            return;
        }
        selectDate(date);
        int targetPosition = BirthdayCalendar.positionFor(date);
        if (viewPager.getCurrentItem() != targetPosition) {
            viewPager.setCurrentItem(targetPosition, true);
            updateMonthHeader(targetPosition);
        }
    }

    private void selectDate(@NonNull LocalDate date) {
        if (date.equals(selectedDate)) {
            return;
        }
        selectedDate = date;
        monthAdapter.setSelectedDate(date);
        updateSelectedDateUi();
        updatePersonsUi();
        loadFamousBornThisDay();
        personsRecyclerView.scrollToPosition(0);
    }

    private void updateMonthHeader(int position) {
        int year = BirthdayCalendar.yearFor(position);
        int month = BirthdayCalendar.monthFor(position);
        monthTitleView.setText(getString(R.string.calendar_month_year, monthNames[month], year));

        boolean hasPrevious = position > 0;
        boolean hasNext = position < BirthdayCalendar.TOTAL_MONTHS - 1;
        previousButton.setEnabled(hasPrevious);
        previousButton.setAlpha(hasPrevious ? 1f : 0.38f);
        nextButton.setEnabled(hasNext);
        nextButton.setAlpha(hasNext ? 1f : 0.38f);
    }

    private void updateSelectedDateUi() {
        selectedDateView.setText(selectedDateFormatter.format(selectedDate));
    }

    private void releaseNativeAd() {
        if (mNativeAd != null) {
            mNativeAd.setNativeAdEventListener(null);
            mNativeAd = null;
        }
    }

    private void loadNativeAd(@NonNull NativeAdView nativeAdView) {
        nativeAdView.setVisibility(View.GONE);
        com.djonique.birdays.ad.NativeAdCache.getInstance().loadAd(this,
                new NativeAdLoadListener() {
                    @Override
                    public void onAdLoaded(@NonNull NativeAd nativeAd) {
                        if (isFinishing() || isDestroyed()) return;
                        releaseNativeAd();
                        mNativeAd = nativeAd;
                        if (NativeAdHelper.bindNativeAd(nativeAdView, nativeAd)) {
                            nativeAdView.setVisibility(View.VISIBLE);
                        } else {
                            releaseNativeAd();
                            nativeAdView.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull AdRequestError adRequestError) {
                        if (isFinishing() || isDestroyed()) return;
                        Log.w("BirdaysAds", "Calendar native ad failed to load: code="
                                + adRequestError.getCode() + ", description="
                                + adRequestError.getDescription());
                        nativeAdView.setVisibility(View.GONE);
                    }
                });
    }

    private void loadFamousBornThisDay() {
        if (famousAdapter == null) return;
        final int generation = ++famousLoadGeneration;
        long dateTimestamp = selectedDate.atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        BirdaysRepository.getInstance(this).getFamousBornThisDay(dateTimestamp,
                new BirdaysRepository.Callback<>() {
                    @Override
                    public void onSuccess(List<Person> famousPersons) {
                        if (isFinishing() || isDestroyed()
                                || generation != famousLoadGeneration) {
                            return;
                        }
                        famousAdapter.removeAllPersons();
                        if (famousPersons == null) return;
                        for (Person famousPerson : famousPersons) {
                            famousAdapter.addPerson(famousPerson);
                        }
                    }

                    @Override
                    public void onError(Throwable t) {
                        if (isFinishing() || isDestroyed()
                                || generation != famousLoadGeneration) {
                            return;
                        }
                        famousAdapter.removeAllPersons();
                    }
                });
    }

    private void loadPersons() {
        final int generation = ++loadGeneration;
        BirdaysRepository.getInstance(this).getPersons(new BirdaysRepository.Callback<>() {
            @Override
            public void onSuccess(List<Person> result) {
                if (isFinishing() || isDestroyed() || generation != loadGeneration) {
                    return;
                }
                loaded = true;
                persons = result != null ? result : Collections.emptyList();
                monthAdapter.setPersons(persons);
                updatePersonsUi();
            }

            @Override
            public void onError(Throwable t) {
                if (isFinishing() || isDestroyed() || generation != loadGeneration) {
                    return;
                }
                loaded = true;
                Toast.makeText(CalendarActivity.this, R.string.calendar_load_error,
                        Toast.LENGTH_SHORT).show();
                updatePersonsUi();
            }
        });
    }

    private void updatePersonsUi() {
        if (!loaded) {
            personsAdapter.submit(Collections.emptyList());
            personsRecyclerView.setVisibility(View.GONE);
            emptyView.setVisibility(View.GONE);
            return;
        }
        List<Person> personsOnDay = BirthdayCalendar.personsOn(persons, selectedDate);
        personsAdapter.submit(personsOnDay);
        boolean empty = personsOnDay.isEmpty();
        personsRecyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void openPersonDetails(@NonNull Person person) {
        startActivity(new Intent(this, DetailActivity.class)
                .putExtra(Constants.TIME_STAMP, person.getTimeStamp()));
        Utils.overrideOpenTransition(this, R.anim.activity_secondary_in,
                R.anim.activity_primary_out);
    }
}
